package com.kvmusic.app.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kvmusic.app.data.model.ArtistHit
import com.kvmusic.app.data.model.LyricLine
import com.kvmusic.app.data.model.Track
import com.kvmusic.app.data.repository.MusicRepository
import com.kvmusic.app.player.PlayerManager
import com.kvmusic.app.ui.screens.player.SharedLyricsTabContent
import com.kvmusic.app.ui.screens.player.SharedRelatedTabContent
import com.kvmusic.app.ui.screens.player.SharedUpNextTabContent
import com.kvmusic.app.ui.screens.player.WatchSheetTab
import com.kvmusic.app.ui.screens.player.fetchLyricsWithFallback
import com.kvmusic.app.ui.screens.player.fetchRelatedWithFallback
import com.kvmusic.app.ui.theme.AppleTheme
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Desktop (`DESKTOP`) trailing Liquid Glass inspector pane showing Up Next, Lyrics, and Related.
 */
@Composable
fun DesktopInspectorPanel(
    musicRepo: MusicRepository,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val coroutineScope = rememberCoroutineScope()

    val currentTrack by PlayerManager.currentTrack.collectAsState()
    val queue by PlayerManager.queue.collectAsState()
    val queueIndex by PlayerManager.queueIndex.collectAsState()
    val positionMs by PlayerManager.currentPosition.collectAsState()

    var activeTab by remember { mutableStateOf(WatchSheetTab.UP_NEXT) }
    var lyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var isLyricsLoading by remember { mutableStateOf(false) }
    var relatedTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var relatedArtists by remember { mutableStateOf<List<ArtistHit>>(emptyList()) }
    var isRelatedLoading by remember { mutableStateOf(false) }
    var showSaveSheet by remember { mutableStateOf(false) }

    LaunchedEffect(currentTrack?.id) {
        val t = currentTrack ?: return@LaunchedEffect
        isLyricsLoading = true
        isRelatedLoading = true
        lyrics = emptyList()
        relatedTracks = emptyList()
        relatedArtists = emptyList()

        coroutineScope {
            launch {
                lyrics = fetchLyricsWithFallback(musicRepo, t)
                isLyricsLoading = false
            }
            launch {
                val (tracks, artists) = fetchRelatedWithFallback(musicRepo, t)
                relatedTracks = tracks
                relatedArtists = artists
                isRelatedLoading = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(end = 12.dp, top = 10.dp, bottom = 10.dp)
    ) {
        AppleGlassSurface(
            modifier = Modifier
                .width(340.dp)
                .fillMaxHeight(),
            shape = RoundedCornerShape(22.dp),
            elevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Playing Next & Lyrics",
                        style = type.headline,
                        color = colors.labelPrimary
                    )
                    IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                        Icon(
                            imageVector = YtmIcons.CloseX24,
                            contentDescription = "Close inspector",
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Segmented control
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.bgTertiary)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    WatchSheetTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) colors.bgSecondary else Color.Transparent)
                                .clickable { activeTab = tab }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                style = type.caption1,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) colors.labelPrimary else colors.labelSecondary
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = colors.separator)

                val track = currentTrack
                if (track == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Start playing a track to view the queue, synced lyrics, and related recommendations.",
                            style = type.subhead,
                            color = colors.labelSecondary
                        )
                    }
                } else {
                    when (activeTab) {
                        WatchSheetTab.UP_NEXT -> SharedUpNextTabContent(
                            currentTrack = track,
                            queue = queue,
                            queueIndex = queueIndex,
                            contextLabel = track.album.ifBlank { "${track.artist} Mix" },
                            onPlayQueueIndex = { idx, list ->
                                if (idx in list.indices) {
                                    PlayerManager.playTrack(list[idx], list)
                                }
                            },
                            onSaveClick = { showSaveSheet = true },
                            onDarkMediaSurface = false
                        )

                        WatchSheetTab.LYRICS -> SharedLyricsTabContent(
                            lyrics = lyrics,
                            isLoading = isLyricsLoading,
                            currentPositionMs = positionMs,
                            onSeekToMs = { PlayerManager.seekTo(it) },
                            onShareLyrics = {
                                val preview = lyrics.take(4).joinToString("\n") { it.text }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "\"$preview\"\n— ${track.title} by ${track.artist}"
                                    )
                                    setType("text/plain")
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Lyrics"))
                            },
                            onDarkMediaSurface = false,
                            fadeBackgroundColor = Color.Transparent
                        )

                        WatchSheetTab.RELATED -> SharedRelatedTabContent(
                            relatedTracks = relatedTracks,
                            relatedArtists = relatedArtists,
                            isLoading = isRelatedLoading,
                            onTrackClick = { clicked ->
                                val list = relatedTracks.ifEmpty { listOf(clicked) }
                                PlayerManager.playTrack(clicked, list)
                            },
                            onArtistClick = { artist ->
                                coroutineScope.launch {
                                    val res = musicRepo.search(artist.name)
                                    val tracks = res.getOrDefault(emptyList())
                                    tracks.firstOrNull()?.let { first ->
                                        PlayerManager.playTrack(first, tracks)
                                    }
                                }
                            },
                            onDarkMediaSurface = false
                        )
                    }
                }
            }
        }
    }

    val saveTrack = currentTrack
    if (showSaveSheet && saveTrack != null) {
        SaveToPlaylistBottomSheet(
            track = saveTrack,
            onDismiss = { showSaveSheet = false }
        )
    }
}
