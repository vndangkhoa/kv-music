package com.kvmusic.app.ui.screens.player

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kvmusic.app.KVMusicApp
import com.kvmusic.app.data.api.RetrofitClient
import com.kvmusic.app.data.model.ArtistHit
import com.kvmusic.app.data.model.LyricLine
import com.kvmusic.app.data.model.SyncedLyricsResponse
import com.kvmusic.app.data.model.Track
import com.kvmusic.app.data.repository.MusicRepository
import com.kvmusic.app.player.PlayerManager
import com.kvmusic.app.ui.components.YtmIcons
import com.kvmusic.app.ui.theme.AppleTheme
import com.kvmusic.app.ui.theme.MediaControlSecondary
import com.kvmusic.app.ui.theme.MediaControlWhite
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

internal enum class WatchSheetTab(val label: String) {
    UP_NEXT("Up Next"),
    LYRICS("Lyrics"),
    RELATED("Related")
}

/**
 * Holds Watch Page local UI state & sleep timer coroutine across sheet collapse/expand cycles
 * without modifying [PlayerManager].
 */
internal object WatchPageStateHolder {
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var timerJob: Job? = null

    private val _isVideoMode = MutableStateFlow(false)
    val isVideoMode: StateFlow<Boolean> = _isVideoMode

    private val _dislikedTrackIds = MutableStateFlow<Set<String>>(emptySet())
    val dislikedTrackIds: StateFlow<Set<String>> = _dislikedTrackIds

    private val _sleepTimerRemainingSec = MutableStateFlow<Int?>(null)
    val sleepTimerRemainingSec: StateFlow<Int?> = _sleepTimerRemainingSec

    private val _sleepTimerEndOfTrackId = MutableStateFlow<String?>(null)
    val sleepTimerEndOfTrackId: StateFlow<String?> = _sleepTimerEndOfTrackId

    private val _repeatOneMode = MutableStateFlow(false)
    val repeatOneMode: StateFlow<Boolean> = _repeatOneMode

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    init {
        scope.launch {
            var prevTrackId: String? = PlayerManager.currentTrack.value?.id
            PlayerManager.currentTrack.collect { track ->
                val targetId = _sleepTimerEndOfTrackId.value
                val newId = track?.id
                if (targetId != null && prevTrackId == targetId && newId != targetId) {
                    _sleepTimerEndOfTrackId.value = null
                    if (PlayerManager.isPlaying.value) {
                        PlayerManager.togglePlayPause()
                    }
                    Toast.makeText(
                        KVMusicApp.instance,
                        "Sleep timer paused playback",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                prevTrackId = newId
            }
        }
    }

    fun setVideoMode(video: Boolean) {
        _isVideoMode.value = video
    }

    fun setRepeatOne(enabled: Boolean) {
        _repeatOneMode.value = enabled
    }

    fun toggleDislike(trackId: String) {
        val current = _dislikedTrackIds.value.toMutableSet()
        if (current.contains(trackId)) {
            current.remove(trackId)
        } else {
            current.add(trackId)
            if (PlayerManager.isTrackLiked(trackId)) {
                PlayerManager.toggleLike(trackId)
            }
        }
        _dislikedTrackIds.value = current
    }

    fun clearDislike(trackId: String) {
        if (_dislikedTrackIds.value.contains(trackId)) {
            _dislikedTrackIds.value = _dislikedTrackIds.value - trackId
        }
    }

    fun startMinutesSleepTimer(context: Context, minutes: Int) {
        timerJob?.cancel()
        _sleepTimerEndOfTrackId.value = null
        val totalSeconds = minutes * 60
        _sleepTimerRemainingSec.value = totalSeconds
        timerJob = scope.launch {
            var remaining = totalSeconds
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining -= 1
                _sleepTimerRemainingSec.value = remaining
            }
            if (isActive && remaining <= 0) {
                _sleepTimerRemainingSec.value = null
                if (PlayerManager.isPlaying.value) {
                    PlayerManager.togglePlayPause()
                }
                Toast.makeText(
                    context.applicationContext,
                    "Sleep timer paused playback",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun startEndOfTrackSleepTimer(trackId: String) {
        timerJob?.cancel()
        _sleepTimerRemainingSec.value = null
        _sleepTimerEndOfTrackId.value = trackId
    }

    fun cancelSleepTimer() {
        timerJob?.cancel()
        _sleepTimerRemainingSec.value = null
        _sleepTimerEndOfTrackId.value = null
    }
}

internal suspend fun fetchLyricsWithFallback(
    musicRepo: MusicRepository,
    track: Track
): List<LyricLine> {
    val repoRes = musicRepo.getLyrics(track.id, track.title, track.artist)
    val repoLines = repoRes.getOrDefault(SyncedLyricsResponse()).lyrics
    if (repoLines.isNotEmpty()) return repoLines

    return withContext(Dispatchers.IO) {
        val cleanTrack = track.title.split("|").firstOrNull()?.trim().orEmpty().ifEmpty { track.title }
        val cleanArtist = track.artist
            .removeSuffix(" Official")
            .removeSuffix(" VEVO")
            .removeSuffix(" Topic")
            .trim()
        val encodedTrack = URLEncoder.encode(cleanTrack, "UTF-8")
        val encodedArtist = URLEncoder.encode(cleanArtist, "UTF-8")
        val encodedId = URLEncoder.encode(track.id, "UTF-8")

        val candidateUrls = listOf(
            "${RetrofitClient.getBaseUrl()}/api/lyrics?track=$encodedTrack&artist=$encodedArtist&video_id=$encodedId",
            "https://lrclib.net/api/search?artist_name=$encodedArtist&track_name=$encodedTrack"
        )

        for (url in candidateUrls) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "KVMusic-Android/1.2")
                    .build()
                WatchPageStateHolder.httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) return@use
                    val parsed = parseLyricsJsonPayload(body)
                    if (parsed.isNotEmpty()) return@withContext parsed
                }
            } catch (_: Exception) {
                // Try next source
            }
        }
        emptyList()
    }
}

private fun parseLyricsJsonPayload(rawJson: String): List<LyricLine> {
    val trimmed = rawJson.trim()
    val obj = when {
        trimmed.startsWith("[") -> {
            val arr = JSONArray(trimmed)
            if (arr.length() == 0) return emptyList()
            arr.getJSONObject(0)
        }
        trimmed.startsWith("{") -> JSONObject(trimmed)
        else -> return emptyList()
    }

    val synced = obj.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" }
    if (!synced.isNullOrBlank()) {
        val lrcLines = parseLrcLines(synced)
        if (lrcLines.isNotEmpty()) return lrcLines
    }

    val plain = obj.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" }
    if (!plain.isNullOrBlank()) {
        return plain.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { LyricLine(time = 0.0, text = it) }
    }
    return emptyList()
}

private val lrcLineRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?](.*)""")

private fun parseLrcLines(lrc: String): List<LyricLine> {
    val result = mutableListOf<LyricLine>()
    lrc.lines().forEach { rawLine ->
        val match = lrcLineRegex.find(rawLine.trim()) ?: return@forEach
        val min = match.groupValues[1].toDoubleOrNull() ?: return@forEach
        val sec = match.groupValues[2].toDoubleOrNull() ?: return@forEach
        val fracRaw = match.groupValues[3]
        val fracSec = if (fracRaw.isNotEmpty()) {
            fracRaw.padEnd(3, '0').take(3).toDoubleOrNull()?.div(1000.0) ?: 0.0
        } else {
            0.0
        }
        val text = match.groupValues[4].trim()
        if (text.isNotEmpty()) {
            result.add(LyricLine(time = min * 60.0 + sec + fracSec, text = text))
        }
    }
    return result.sortedBy { it.time }
}

internal suspend fun fetchRelatedWithFallback(
    musicRepo: MusicRepository,
    track: Track
): Pair<List<Track>, List<ArtistHit>> {
    return coroutineScope {
        val recTracks = musicRepo.getRecommendations(track.id)
            .getOrDefault(emptyList())
            .filter { it.id != track.id }

        val universal = musicRepo.universalSearch(track.artist).getOrNull()
        val artistSongs = universal?.songs.orEmpty().filter { it.id != track.id }
        val combinedTracks = (recTracks + artistSongs)
            .distinctBy { it.id }
            .filter { it.id != track.id }

        val finalTracks = if (combinedTracks.isNotEmpty()) {
            combinedTracks
        } else {
            musicRepo.search("${track.artist} ${track.title}")
                .getOrDefault(emptyList())
                .filter { it.id != track.id }
        }

        val artistsFromSearch = universal?.artists.orEmpty()
        val finalArtists = if (artistsFromSearch.isNotEmpty()) {
            artistsFromSearch
        } else {
            musicRepo.getArtists("vn").getOrDefault(emptyList())
        }

        finalTracks to finalArtists
    }
}

internal fun formatPlaybackTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }
}

internal fun formatCompactCount(count: Long): String {
    return when {
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0).replace(".0M", "M")
        count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0).replace(".0K", "K")
        else -> count.toString()
    }
}

@Composable
internal fun SharedUpNextTabContent(
    currentTrack: Track,
    queue: List<Track>,
    queueIndex: Int,
    contextLabel: String,
    onPlayQueueIndex: (Int, List<Track>) -> Unit,
    onSaveClick: () -> Unit,
    onDarkMediaSurface: Boolean = false
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val primaryText = if (onDarkMediaSurface) MediaControlWhite else colors.labelPrimary
    val secondaryText = if (onDarkMediaSurface) MediaControlSecondary else colors.labelSecondary
    val rowActiveBg = if (onDarkMediaSurface) Color(0x26FFFFFF) else colors.accentSoft
    val rowSurface = if (onDarkMediaSurface) Color(0x14FFFFFF) else colors.bgTertiary
    val dividerColor = if (onDarkMediaSurface) Color(0x24FFFFFF) else colors.separator

    val displayQueue = if (queue.isNotEmpty()) queue else listOf(currentTrack)
    val safeActiveIndex = if (queue.isNotEmpty()) queueIndex.coerceIn(0, displayQueue.lastIndex) else 0

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Playing From",
                    style = type.caption1,
                    color = secondaryText
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = contextLabel,
                    style = type.headline,
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                onClick = onSaveClick,
                shape = RoundedCornerShape(18.dp),
                color = rowSurface,
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = YtmIcons.PlaylistAdd24,
                        contentDescription = null,
                        tint = primaryText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Save",
                        style = type.footnote,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText
                    )
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            thickness = 0.5.dp,
            color = dividerColor
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
        ) {
            itemsIndexed(
                items = displayQueue,
                key = { index, item -> "${index}_${item.id}" }
            ) { index, item ->
                val isCurrent = index == safeActiveIndex && item.id == currentTrack.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isCurrent) rowActiveBg else Color.Transparent)
                        .clickable { onPlayQueueIndex(index, displayQueue) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(rowSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = item.coverUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x88000000)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = YtmIcons.WaveformMusic18,
                                    contentDescription = "Playing",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = type.subhead,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCurrent && !onDarkMediaSurface) colors.accent else primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val durLabel = if (item.duration > 0) {
                            " • ${formatPlaybackTime(item.duration.toLong() * 1000L)}"
                        } else {
                            ""
                        }
                        Text(
                            text = "${item.artist}$durLabel",
                            style = type.footnote,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SharedLyricsTabContent(
    lyrics: List<LyricLine>,
    isLoading: Boolean,
    currentPositionMs: Long,
    onSeekToMs: (Long) -> Unit,
    onShareLyrics: () -> Unit,
    onDarkMediaSurface: Boolean = false,
    fadeBackgroundColor: Color = AppleTheme.colors.bgElevated
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val primaryText = if (onDarkMediaSurface) MediaControlWhite else colors.labelPrimary
    val secondaryText = if (onDarkMediaSurface) MediaControlSecondary else colors.labelSecondary
    val inactiveLyric = if (onDarkMediaSurface) Color(0x66F5F5F7) else colors.labelTertiary.copy(alpha = 0.55f)
    val buttonBg = if (onDarkMediaSurface) Color(0x2EFFFFFF) else colors.bgTertiary

    val listState = rememberLazyListState()
    val isSynced = remember(lyrics) { lyrics.any { it.time > 0.0 } }
    val currentSec = currentPositionMs / 1000.0
    val activeIndex = if (isSynced) {
        lyrics.indexOfLast { it.time <= currentSec }.coerceAtLeast(0)
    } else {
        -1
    }

    LaunchedEffect(activeIndex, isSynced) {
        if (isSynced && lyrics.isNotEmpty() && activeIndex in lyrics.indices) {
            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
        }
    }

    when {
        isLoading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = colors.accent)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading synced lyrics...",
                        style = type.subhead,
                        color = secondaryText
                    )
                }
            }
        }

        lyrics.isEmpty() -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = YtmIcons.LyricsBubble24,
                        contentDescription = null,
                        tint = secondaryText,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No Lyrics Available",
                        style = type.headline,
                        color = primaryText,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Synced lyrics aren't available for this track yet.",
                        style = type.footnote,
                        color = secondaryText,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        else -> {
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 76.dp)
                ) {
                    itemsIndexed(items = lyrics, key = { index, _ -> index }) { index, line ->
                        val isActive = isSynced && index == activeIndex
                        val targetColor = when {
                            !isSynced -> primaryText.copy(alpha = 0.9f)
                            isActive -> primaryText
                            else -> inactiveLyric
                        }
                        val animatedColor by animateColorAsState(
                            targetValue = targetColor,
                            animationSpec = tween(durationMillis = 180),
                            label = "sharedLyricColor"
                        )
                        Text(
                            text = line.text,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                            fontSize = if (isActive) 23.sp else 18.sp,
                            lineHeight = if (isActive) 31.sp else 25.sp,
                            color = animatedColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(enabled = isSynced && line.time >= 0.0) {
                                    onSeekToMs((line.time * 1000.0).toLong())
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                        )
                    }

                    item(key = "lyrics_attribution") {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Lyrics provided by LRCLIB • KV Music",
                            style = type.caption1,
                            color = secondaryText
                        )
                    }
                }

                if (fadeBackgroundColor != Color.Transparent) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(16.dp)
                            .background(Brush.verticalGradient(colors = listOf(fadeBackgroundColor, Color.Transparent)))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(32.dp)
                            .background(Brush.verticalGradient(colors = listOf(Color.Transparent, fadeBackgroundColor)))
                    )
                }

                Surface(
                    onClick = onShareLyrics,
                    shape = RoundedCornerShape(18.dp),
                    color = buttonBg,
                    border = BorderStroke(0.5.dp, if (onDarkMediaSurface) Color(0x33FFFFFF) else colors.separator),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                        .heightIn(min = 38.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = YtmIcons.Share24,
                            contentDescription = "Share lyrics",
                            tint = primaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Share",
                            style = type.footnote,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SharedRelatedTabContent(
    relatedTracks: List<Track>,
    relatedArtists: List<ArtistHit>,
    isLoading: Boolean,
    onTrackClick: (Track) -> Unit,
    onArtistClick: (ArtistHit) -> Unit,
    onDarkMediaSurface: Boolean = false
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val primaryText = if (onDarkMediaSurface) MediaControlWhite else colors.labelPrimary
    val secondaryText = if (onDarkMediaSurface) MediaControlSecondary else colors.labelSecondary
    val placeholderBg = if (onDarkMediaSurface) Color(0x1FFFFFFF) else colors.bgTertiary

    if (isLoading && relatedTracks.isEmpty() && relatedArtists.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.accent)
        }
        return
    }

    val uniqueTracks = remember(relatedTracks) { relatedTracks.distinctBy { it.id }.take(12) }
    val uniqueArtists = remember(relatedArtists) {
        relatedArtists.distinctBy { it.id.ifEmpty { it.name } }.take(10)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        item(key = "related_header") {
            Text(
                text = "You Might Also Like",
                style = type.headline,
                color = primaryText,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        if (uniqueTracks.isEmpty()) {
            item(key = "related_empty") {
                Text(
                    text = "No related tracks found for this song yet.",
                    style = type.subhead,
                    color = secondaryText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        } else {
            items(items = uniqueTracks, key = { it.id }) { rec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onTrackClick(rec) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = rec.coverUrl,
                        contentDescription = rec.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(placeholderBg)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rec.title,
                            style = type.subhead,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = rec.artist,
                            style = type.footnote,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = YtmIcons.Play24,
                        contentDescription = "Play ${rec.title}",
                        tint = secondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (uniqueArtists.isNotEmpty()) {
            item(key = "related_artists_section") {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Related Artists",
                    style = type.headline,
                    color = primaryText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(items = uniqueArtists, key = { it.id.ifEmpty { it.name } }) { artist ->
                        Column(
                            modifier = Modifier
                                .width(88.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onArtistClick(artist) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AsyncImage(
                                model = artist.displayPhoto,
                                contentDescription = artist.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(placeholderBg)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = artist.name,
                                style = type.footnote,
                                fontWeight = FontWeight.Medium,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = artist.displayFollowers,
                                style = type.caption2,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}
