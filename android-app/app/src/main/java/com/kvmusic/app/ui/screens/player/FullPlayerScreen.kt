package com.kvmusic.app.ui.screens.player

import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.kvmusic.app.KVMusicApp
import com.kvmusic.app.data.model.ArtistHit
import com.kvmusic.app.data.model.LyricLine
import com.kvmusic.app.data.model.Track
import com.kvmusic.app.data.repository.MusicRepository
import com.kvmusic.app.data.repository.PlaylistManager
import com.kvmusic.app.player.PlayerManager
import com.kvmusic.app.ui.components.AppleCircleIconButton
import com.kvmusic.app.ui.components.AppleGlassSurface
import com.kvmusic.app.ui.components.GlassVariant
import com.kvmusic.app.ui.components.SaveToPlaylistBottomSheet
import com.kvmusic.app.ui.components.YtmIcons
import com.kvmusic.app.ui.theme.AppleTheme
import com.kvmusic.app.ui.theme.FoldPosture
import com.kvmusic.app.ui.theme.LocalAdaptiveLayout
import com.kvmusic.app.ui.theme.MediaControlSecondary
import com.kvmusic.app.ui.theme.MediaControlWhite
import com.kvmusic.app.ui.theme.MediaScrimDark
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun FullPlayerScreen(
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    musicRepo: MusicRepository? = null
) {
    val resolvedRepo = musicRepo ?: remember {
        try {
            KVMusicApp.instance.musicRepository
        } catch (_: Exception) {
            MusicRepository()
        }
    }
    FullPlayerScreen(
        musicRepo = resolvedRepo,
        onMinimize = onCollapse,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerScreen(
    musicRepo: MusicRepository,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val layout = LocalAdaptiveLayout.current

    val track by PlayerManager.currentTrack.collectAsState()
    val isPlaying by PlayerManager.isPlaying.collectAsState()
    val positionMs by PlayerManager.currentPosition.collectAsState()
    val durationMs by PlayerManager.duration.collectAsState()
    val waveformBars by PlayerManager.waveformBars.collectAsState()
    val isShuffle by PlayerManager.isShuffle.collectAsState()
    val isRepeat by PlayerManager.isRepeat.collectAsState()
    val queue by PlayerManager.queue.collectAsState()
    val queueIndex by PlayerManager.queueIndex.collectAsState()
    val likedTrackIds by PlayerManager.likedTrackIds.collectAsState()
    val downloadedIds by PlayerManager.downloadedTrackIds.collectAsState()
    val downloadProgress by PlayerManager.downloadProgress.collectAsState()

    val isVideoMode by WatchPageStateHolder.isVideoMode.collectAsState()
    val dislikedIds by WatchPageStateHolder.dislikedTrackIds.collectAsState()
    val userPlaylists by PlaylistManager.playlists.collectAsState()
    val sleepTimerSec by WatchPageStateHolder.sleepTimerRemainingSec.collectAsState()
    val sleepTimerEndTrackId by WatchPageStateHolder.sleepTimerEndOfTrackId.collectAsState()
    val repeatOneMode by WatchPageStateHolder.repeatOneMode.collectAsState()

    val currentTrack = track ?: return

    val isLiked = likedTrackIds.contains(currentTrack.id)
    val isDisliked = dislikedIds.contains(currentTrack.id)
    val isDownloaded = downloadedIds.contains(currentTrack.id)
    val currentDownloadProgress = downloadProgress[currentTrack.id]
    val isSaved = isLiked || userPlaylists.any { pl -> pl.tracks.any { it.id == currentTrack.id } }

    var isBuffering by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        val player = try {
            PlayerManager.getExoPlayer(context)
        } catch (_: Exception) {
            null
        }
        isBuffering = player?.playbackState == Player.STATE_BUFFERING
        if (player?.repeatMode == Player.REPEAT_MODE_ONE && !repeatOneMode) {
            WatchPageStateHolder.setRepeatOne(true)
        }
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
            }
        }
        player?.addListener(listener)
        onDispose {
            player?.removeListener(listener)
        }
    }

    LaunchedEffect(isRepeat) {
        if (!isRepeat && repeatOneMode) {
            WatchPageStateHolder.setRepeatOne(false)
            try {
                PlayerManager.getExoPlayer(context).repeatMode = Player.REPEAT_MODE_OFF
            } catch (_: Exception) {
            }
        }
    }

    var isBottomSheetOpen by remember { mutableStateOf(false) }
    var activeSheetTab by remember { mutableStateOf(WatchSheetTab.UP_NEXT) }
    var showOverflowSheet by remember { mutableStateOf(false) }
    var showSaveSheet by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showCastSheet by remember { mutableStateOf(false) }
    var isStartingRadio by remember { mutableStateOf(false) }

    var showVideoOverlay by remember { mutableStateOf(true) }
    LaunchedEffect(isVideoMode, showVideoOverlay, isPlaying, currentTrack.id) {
        if (isVideoMode && showVideoOverlay && isPlaying) {
            delay(3000L)
            showVideoOverlay = false
        }
    }

    var lyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var isLyricsLoading by remember { mutableStateOf(false) }
    var relatedTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var relatedArtists by remember { mutableStateOf<List<ArtistHit>>(emptyList()) }
    var isRelatedLoading by remember { mutableStateOf(false) }
    var queueContextLabel by remember { mutableStateOf("Now Playing Queue") }

    LaunchedEffect(currentTrack.id) {
        isLyricsLoading = true
        isRelatedLoading = true
        lyrics = emptyList()
        relatedTracks = emptyList()
        relatedArtists = emptyList()
        queueContextLabel = if (currentTrack.album.isNotBlank()) {
            currentTrack.album
        } else {
            "${currentTrack.artist} Mix"
        }

        coroutineScope {
            launch {
                lyrics = fetchLyricsWithFallback(musicRepo, currentTrack)
                isLyricsLoading = false
            }
            launch {
                val (tracks, artists) = fetchRelatedWithFallback(musicRepo, currentTrack)
                relatedTracks = tracks
                relatedArtists = artists
                isRelatedLoading = false
            }
        }
    }

    var swipeOffsetY by remember { mutableFloatStateOf(0f) }
    val animatedOffsetY by animateFloatAsState(
        targetValue = swipeOffsetY,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "playerSwipeOffset"
    )
    val collapseThresholdPx = with(density) { 110.dp.toPx() }

    DisposableEffect(Unit) {
        onDispose { swipeOffsetY = 0f }
    }

    BackHandler(
        enabled = showSleepTimerDialog ||
            showSaveSheet ||
            showOverflowSheet ||
            showCastSheet ||
            isBottomSheetOpen
    ) {
        when {
            showSleepTimerDialog -> showSleepTimerDialog = false
            showSaveSheet -> showSaveSheet = false
            showOverflowSheet -> showOverflowSheet = false
            showCastSheet -> showCastSheet = false
            isBottomSheetOpen -> isBottomSheetOpen = false
        }
    }

    val effectiveDurationMs = if (durationMs > 0L) durationMs else currentTrack.duration.toLong() * 1000L
    val progressFraction = if (effectiveDurationMs > 0L) {
        (positionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    fun startRadioForTrack(target: Track) {
        if (isStartingRadio) return
        isStartingRadio = true
        coroutineScope.launch {
            try {
                val (recs, _) = fetchRelatedWithFallback(musicRepo, target)
                val radioQueue = listOf(target) + recs.filter { it.id != target.id }
                if (radioQueue.size > 1) {
                    queueContextLabel = "${target.title} Radio"
                    PlayerManager.playTrack(radioQueue[1], radioQueue)
                    Toast.makeText(
                        context,
                        "Started ${target.title} radio (${radioQueue.size} tracks)",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(context, "Couldn't find radio tracks right now", Toast.LENGTH_SHORT).show()
                }
            } finally {
                isStartingRadio = false
            }
        }
    }

    fun shareTrack(target: Track) {
        val shareUrl = "https://sp.khoavo.myds.me/track/${target.id}"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(
                Intent.EXTRA_TEXT,
                "Listen to '${target.title}' by ${target.artist} on KV Music:\n$shareUrl"
            )
            setType("text/plain")
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share Track"))
    }

    fun shareLyrics() {
        val preview = lyrics.take(4).joinToString("\n") { it.text }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(
                Intent.EXTRA_TEXT,
                "\"$preview\"\n— ${currentTrack.title} by ${currentTrack.artist}"
            )
            setType("text/plain")
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share Lyrics"))
    }

    fun cycleRepeatMode() {
        val player = try {
            PlayerManager.getExoPlayer(context)
        } catch (_: Exception) {
            null
        }
        when {
            !isRepeat -> {
                WatchPageStateHolder.setRepeatOne(false)
                player?.repeatMode = Player.REPEAT_MODE_OFF
                PlayerManager.toggleRepeat()
            }
            isRepeat && !repeatOneMode -> {
                WatchPageStateHolder.setRepeatOne(true)
                player?.repeatMode = Player.REPEAT_MODE_ONE
            }
            else -> {
                WatchPageStateHolder.setRepeatOne(false)
                player?.repeatMode = Player.REPEAT_MODE_OFF
                PlayerManager.toggleRepeat()
            }
        }
    }

    val artworkScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.94f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "artworkPlayScale"
    )

    // Permanently dark immersive media surface (`dark-mode.md`)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0C))
            .graphicsLayer { translationY = animatedOffsetY }
            .pointerInput(currentTrack.id) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (swipeOffsetY > collapseThresholdPx) {
                            onMinimize()
                        } else {
                            swipeOffsetY = 0f
                        }
                    },
                    onDragCancel = { swipeOffsetY = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        val next = (swipeOffsetY + dragAmount).coerceAtLeast(0f)
                        if (next > 0f || dragAmount > 0f) {
                            change.consume()
                        }
                        swipeOffsetY = next
                    }
                )
            }
    ) {
        // 1. Ambient Blurred Artwork Backdrop + High-Contrast Dark Scrim
        AsyncImage(
            model = currentTrack.coverUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.blur(radius = 80.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                    } else {
                        Modifier
                    }
                ),
            alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.56f else 0.30f
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x660A0A0C),
                        0.45f to MediaScrimDark,
                        0.85f to Color(0xEB0A0A0C),
                        1.0f to Color(0xF50A0A0C)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            PlayerTopBar(
                isVideoMode = isVideoMode,
                onCollapse = onMinimize,
                onSelectMode = { video ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    WatchPageStateHolder.setVideoMode(video)
                    if (video) showVideoOverlay = true
                },
                onCastClick = { showCastSheet = true },
                onOverflowClick = { showOverflowSheet = true }
            )

            if (layout.useTwoPanePlayer && layout.foldPosture == FoldPosture.TABLETOP) {
                // FOLDABLE TABLETOP POSTURE: Artwork above hinge, controls below hinge
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        PlayerArtworkOrVideoViewport(
                            track = currentTrack,
                            isVideoMode = isVideoMode,
                            isPlaying = isPlaying,
                            isBuffering = isBuffering,
                            artworkScale = artworkScale,
                            waveformBars = waveformBars,
                            progressFraction = progressFraction,
                            showVideoOverlay = showVideoOverlay,
                            onToggleVideoOverlay = { showVideoOverlay = !showVideoOverlay },
                            onTogglePlayPause = { PlayerManager.togglePlayPause() },
                            onPrevious = { PlayerManager.playPrevious() },
                            onNext = { PlayerManager.playNext() },
                            maxW = maxWidth,
                            maxH = maxHeight
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 560.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        PlayerMetadataHeader(
                            track = currentTrack,
                            isLiked = isLiked,
                            onToggleLike = {
                                WatchPageStateHolder.clearDislike(currentTrack.id)
                                PlayerManager.toggleLike(currentTrack.id)
                            }
                        )
                        AppleLinearSeekBar(
                            positionMs = positionMs,
                            durationMs = effectiveDurationMs,
                            accentColor = colors.accent,
                            onSeekTo = { PlayerManager.seekTo(it) }
                        )
                        PlayerControlsRow(
                            isPlaying = isPlaying,
                            isBuffering = isBuffering,
                            isShuffle = isShuffle,
                            isRepeat = isRepeat,
                            isRepeatOne = repeatOneMode,
                            onShuffleClick = { PlayerManager.toggleShuffle() },
                            onPreviousClick = { PlayerManager.playPrevious() },
                            onPlayPauseClick = { PlayerManager.togglePlayPause() },
                            onNextClick = { PlayerManager.playNext() },
                            onRepeatClick = { cycleRepeatMode() }
                        )
                        DockedPlayerBottomSheetBar(
                            selectedTab = activeSheetTab,
                            isSheetOpen = isBottomSheetOpen,
                            onOpenTab = { tab ->
                                activeSheetTab = tab
                                isBottomSheetOpen = true
                            },
                            onSwipeUp = { isBottomSheetOpen = true },
                            includeNavInsets = false
                        )
                    }
                }
            } else if (layout.useTwoPanePlayer) {
                // TWO-PANE CINEMA LAYOUT (Foldable Book/Flat, Tablet, Desktop)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = layout.horizontalPadding, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    // Left pane: Artwork + Metadata + Actions + Seek + Transport
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            PlayerArtworkOrVideoViewport(
                                track = currentTrack,
                                isVideoMode = isVideoMode,
                                isPlaying = isPlaying,
                                isBuffering = isBuffering,
                                artworkScale = artworkScale,
                                waveformBars = waveformBars,
                                progressFraction = progressFraction,
                                showVideoOverlay = showVideoOverlay,
                                onToggleVideoOverlay = { showVideoOverlay = !showVideoOverlay },
                                onTogglePlayPause = { PlayerManager.togglePlayPause() },
                                onPrevious = { PlayerManager.playPrevious() },
                                onNext = { PlayerManager.playNext() },
                                maxW = maxWidth,
                                maxH = maxHeight
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Column(
                            modifier = Modifier
                                .widthIn(max = 520.dp)
                                .fillMaxWidth()
                        ) {
                            PlayerMetadataHeader(
                                track = currentTrack,
                                isLiked = isLiked,
                                onToggleLike = {
                                    WatchPageStateHolder.clearDislike(currentTrack.id)
                                    PlayerManager.toggleLike(currentTrack.id)
                                }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            PlayerActionPillBar(
                                track = currentTrack,
                                isLiked = isLiked,
                                isDisliked = isDisliked,
                                isDownloaded = isDownloaded,
                                downloadProgress = currentDownloadProgress,
                                isSaved = isSaved,
                                isStartingRadio = isStartingRadio,
                                horizontalPadding = 0.dp,
                                onToggleLike = {
                                    WatchPageStateHolder.clearDislike(currentTrack.id)
                                    PlayerManager.toggleLike(currentTrack.id)
                                },
                                onToggleDislike = { WatchPageStateHolder.toggleDislike(currentTrack.id) },
                                onLyricsClick = { activeSheetTab = WatchSheetTab.LYRICS },
                                onSaveClick = { showSaveSheet = true },
                                onShareClick = { shareTrack(currentTrack) },
                                onDownloadClick = { PlayerManager.toggleDownload(context, currentTrack) },
                                onRadioClick = { startRadioForTrack(currentTrack) }
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            AppleLinearSeekBar(
                                positionMs = positionMs,
                                durationMs = effectiveDurationMs,
                                accentColor = colors.accent,
                                onSeekTo = { PlayerManager.seekTo(it) },
                                horizontalPadding = 0.dp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            PlayerControlsRow(
                                isPlaying = isPlaying,
                                isBuffering = isBuffering,
                                isShuffle = isShuffle,
                                isRepeat = isRepeat,
                                isRepeatOne = repeatOneMode,
                                onShuffleClick = { PlayerManager.toggleShuffle() },
                                onPreviousClick = { PlayerManager.playPrevious() },
                                onPlayPauseClick = { PlayerManager.togglePlayPause() },
                                onNextClick = { PlayerManager.playNext() },
                                onRepeatClick = { cycleRepeatMode() },
                                horizontalPadding = 0.dp
                            )
                        }
                    }

                    // Right pane: Persistent Clear Liquid Glass panel (Up Next | Lyrics | Related)
                    AppleGlassSurface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        variant = GlassVariant.CLEAR,
                        shape = RoundedCornerShape(24.dp),
                        elevation = 16.dp
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0x26FFFFFF))
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                WatchSheetTab.entries.forEach { tab ->
                                    val selected = activeSheetTab == tab
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) Color(0x38FFFFFF) else Color.Transparent)
                                            .clickable { activeSheetTab = tab }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = tab.label,
                                            style = type.subhead,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) MediaControlWhite else MediaControlSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(thickness = 0.5.dp, color = Color(0x24FFFFFF))

                            Box(modifier = Modifier.weight(1f)) {
                                when (activeSheetTab) {
                                    WatchSheetTab.UP_NEXT -> SharedUpNextTabContent(
                                        currentTrack = currentTrack,
                                        queue = queue,
                                        queueIndex = queueIndex,
                                        contextLabel = queueContextLabel,
                                        onPlayQueueIndex = { idx, list ->
                                            if (idx in list.indices) PlayerManager.playTrack(list[idx], list)
                                        },
                                        onSaveClick = { showSaveSheet = true },
                                        onDarkMediaSurface = true
                                    )
                                    WatchSheetTab.LYRICS -> SharedLyricsTabContent(
                                        lyrics = lyrics,
                                        isLoading = isLyricsLoading,
                                        currentPositionMs = positionMs,
                                        onSeekToMs = { PlayerManager.seekTo(it) },
                                        onShareLyrics = { shareLyrics() },
                                        onDarkMediaSurface = true,
                                        fadeBackgroundColor = Color.Transparent
                                    )
                                    WatchSheetTab.RELATED -> SharedRelatedTabContent(
                                        relatedTracks = relatedTracks,
                                        relatedArtists = relatedArtists,
                                        isLoading = isRelatedLoading,
                                        onTrackClick = { clicked ->
                                            val playList = relatedTracks.ifEmpty { listOf(clicked) }
                                            PlayerManager.playTrack(clicked, playList)
                                        },
                                        onArtistClick = { artist ->
                                            coroutineScope.launch {
                                                val res = musicRepo.search(artist.name)
                                                val tracks = res.getOrDefault(emptyList())
                                                tracks.firstOrNull()?.let { first ->
                                                    queueContextLabel = "${artist.name} Mix"
                                                    PlayerManager.playTrack(first, tracks)
                                                }
                                            }
                                        },
                                        onDarkMediaSurface = true
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // COMPACT MOBILE SINGLE-COLUMN NOW PLAYING
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    PlayerArtworkOrVideoViewport(
                        track = currentTrack,
                        isVideoMode = isVideoMode,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        artworkScale = artworkScale,
                        waveformBars = waveformBars,
                        progressFraction = progressFraction,
                        showVideoOverlay = showVideoOverlay,
                        onToggleVideoOverlay = { showVideoOverlay = !showVideoOverlay },
                        onTogglePlayPause = { PlayerManager.togglePlayPause() },
                        onPrevious = { PlayerManager.playPrevious() },
                        onNext = { PlayerManager.playNext() },
                        maxW = maxWidth,
                        maxH = maxHeight
                    )
                }

                PlayerMetadataHeader(
                    track = currentTrack,
                    isLiked = isLiked,
                    onToggleLike = {
                        WatchPageStateHolder.clearDislike(currentTrack.id)
                        PlayerManager.toggleLike(currentTrack.id)
                    },
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))

                PlayerActionPillBar(
                    track = currentTrack,
                    isLiked = isLiked,
                    isDisliked = isDisliked,
                    isDownloaded = isDownloaded,
                    downloadProgress = currentDownloadProgress,
                    isSaved = isSaved,
                    isStartingRadio = isStartingRadio,
                    horizontalPadding = 24.dp,
                    onToggleLike = {
                        WatchPageStateHolder.clearDislike(currentTrack.id)
                        PlayerManager.toggleLike(currentTrack.id)
                    },
                    onToggleDislike = { WatchPageStateHolder.toggleDislike(currentTrack.id) },
                    onLyricsClick = {
                        activeSheetTab = WatchSheetTab.LYRICS
                        isBottomSheetOpen = true
                    },
                    onSaveClick = { showSaveSheet = true },
                    onShareClick = { shareTrack(currentTrack) },
                    onDownloadClick = { PlayerManager.toggleDownload(context, currentTrack) },
                    onRadioClick = { startRadioForTrack(currentTrack) }
                )

                Spacer(modifier = Modifier.height(14.dp))

                AppleLinearSeekBar(
                    positionMs = positionMs,
                    durationMs = effectiveDurationMs,
                    accentColor = colors.accent,
                    onSeekTo = { PlayerManager.seekTo(it) },
                    horizontalPadding = 24.dp
                )

                Spacer(modifier = Modifier.height(12.dp))

                PlayerControlsRow(
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    isShuffle = isShuffle,
                    isRepeat = isRepeat,
                    isRepeatOne = repeatOneMode,
                    onShuffleClick = { PlayerManager.toggleShuffle() },
                    onPreviousClick = { PlayerManager.playPrevious() },
                    onPlayPauseClick = { PlayerManager.togglePlayPause() },
                    onNextClick = { PlayerManager.playNext() },
                    onRepeatClick = { cycleRepeatMode() },
                    horizontalPadding = 20.dp
                )

                Spacer(modifier = Modifier.height(14.dp))

                DockedPlayerBottomSheetBar(
                    selectedTab = activeSheetTab,
                    isSheetOpen = isBottomSheetOpen,
                    onOpenTab = { tab ->
                        activeSheetTab = tab
                        isBottomSheetOpen = true
                    },
                    onSwipeUp = { isBottomSheetOpen = true },
                    includeNavInsets = true
                )
            }
        }

        // Expanded Bottom Sheet: Up Next | Lyrics | Related (Compact / Tabletop)
        if (isBottomSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = { isBottomSheetOpen = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.bgElevated,
                contentColor = colors.labelPrimary,
                tonalElevation = 0.dp,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp, bottom = 6.dp)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.labelTertiary.copy(alpha = 0.4f))
                    )
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.88f)
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isBottomSheetOpen = false }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = currentTrack.coverUrl,
                            contentDescription = currentTrack.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.bgTertiary)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTrack.title,
                                style = type.subhead,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentTrack.artist,
                                style = type.footnote,
                                color = colors.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { PlayerManager.togglePlayPause() },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) YtmIcons.Pause24 else YtmIcons.Play24,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = colors.labelPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        TextButton(onClick = { isBottomSheetOpen = false }) {
                            Text("Close", color = colors.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.bgTertiary)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        WatchSheetTab.entries.forEach { tab ->
                            val isSelected = activeSheetTab == tab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (isSelected) colors.bgSecondary else Color.Transparent)
                                    .clickable { activeSheetTab = tab }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.label,
                                    style = type.subhead,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) colors.labelPrimary else colors.labelSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = colors.separator)

                    when (activeSheetTab) {
                        WatchSheetTab.UP_NEXT -> SharedUpNextTabContent(
                            currentTrack = currentTrack,
                            queue = queue,
                            queueIndex = queueIndex,
                            contextLabel = queueContextLabel,
                            onPlayQueueIndex = { idx, list ->
                                if (idx in list.indices) PlayerManager.playTrack(list[idx], list)
                            },
                            onSaveClick = { showSaveSheet = true },
                            onDarkMediaSurface = false
                        )
                        WatchSheetTab.LYRICS -> SharedLyricsTabContent(
                            lyrics = lyrics,
                            isLoading = isLyricsLoading,
                            currentPositionMs = positionMs,
                            onSeekToMs = { PlayerManager.seekTo(it) },
                            onShareLyrics = { shareLyrics() },
                            onDarkMediaSurface = false,
                            fadeBackgroundColor = colors.bgElevated
                        )
                        WatchSheetTab.RELATED -> SharedRelatedTabContent(
                            relatedTracks = relatedTracks,
                            relatedArtists = relatedArtists,
                            isLoading = isRelatedLoading,
                            onTrackClick = { clicked ->
                                val playList = relatedTracks.ifEmpty { listOf(clicked) }
                                PlayerManager.playTrack(clicked, playList)
                            },
                            onArtistClick = { artist ->
                                coroutineScope.launch {
                                    val res = musicRepo.search(artist.name)
                                    val tracks = res.getOrDefault(emptyList())
                                    tracks.firstOrNull()?.let { first ->
                                        queueContextLabel = "${artist.name} Mix"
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

        // Overflow Menu Sheet
        if (showOverflowSheet) {
            ModalBottomSheet(
                onDismissRequest = { showOverflowSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.bgElevated,
                contentColor = colors.labelPrimary,
                tonalElevation = 0.dp,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            ) {
                TrackOverflowMenuContent(
                    track = currentTrack,
                    isDownloaded = isDownloaded,
                    isSaved = isSaved,
                    sleepTimerRemainingSec = sleepTimerSec,
                    isEndOfTrackSleep = sleepTimerEndTrackId != null,
                    onStartRadio = {
                        showOverflowSheet = false
                        startRadioForTrack(currentTrack)
                    },
                    onSaveToPlaylist = {
                        showOverflowSheet = false
                        showSaveSheet = true
                    },
                    onToggleDownload = {
                        showOverflowSheet = false
                        PlayerManager.toggleDownload(context, currentTrack)
                    },
                    onSleepTimer = {
                        showOverflowSheet = false
                        showSleepTimerDialog = true
                    },
                    onViewLyrics = {
                        showOverflowSheet = false
                        activeSheetTab = WatchSheetTab.LYRICS
                        if (!layout.useTwoPanePlayer || layout.foldPosture == FoldPosture.TABLETOP) {
                            isBottomSheetOpen = true
                        }
                    },
                    onShare = {
                        showOverflowSheet = false
                        shareTrack(currentTrack)
                    },
                    onDismiss = { showOverflowSheet = false }
                )
            }
        }

        if (showSaveSheet) {
            SaveToPlaylistBottomSheet(
                track = currentTrack,
                onDismiss = { showSaveSheet = false }
            )
        }

        if (showSleepTimerDialog) {
            SleepTimerDialog(
                currentRemainingSec = sleepTimerSec,
                isEndOfTrackActive = sleepTimerEndTrackId != null,
                onSelectMinutes = { mins ->
                    WatchPageStateHolder.startMinutesSleepTimer(context, mins)
                    showSleepTimerDialog = false
                    Toast.makeText(context, "Sleep timer set for $mins min", Toast.LENGTH_SHORT).show()
                },
                onSelectEndOfTrack = {
                    WatchPageStateHolder.startEndOfTrackSleepTimer(currentTrack.id)
                    showSleepTimerDialog = false
                    Toast.makeText(context, "Playback will pause after this track", Toast.LENGTH_SHORT).show()
                },
                onTurnOff = {
                    WatchPageStateHolder.cancelSleepTimer()
                    showSleepTimerDialog = false
                    Toast.makeText(context, "Sleep timer turned off", Toast.LENGTH_SHORT).show()
                },
                onDismiss = { showSleepTimerDialog = false }
            )
        }

        if (showCastSheet) {
            ModalBottomSheet(
                onDismissRequest = { showCastSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = colors.bgElevated,
                contentColor = colors.labelPrimary,
                tonalElevation = 0.dp,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Audio Output",
                            style = type.title3,
                            color = colors.labelPrimary
                        )
                        TextButton(onClick = { showCastSheet = false }) {
                            Text("Close", color = colors.accent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.bgTertiary)
                            .clickable { showCastSheet = false }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = YtmIcons.Headset24,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "This Device",
                                style = type.headline,
                                color = colors.labelPrimary
                            )
                            Text(
                                text = "Active playback output",
                                style = type.footnote,
                                color = colors.accent
                            )
                        }
                        Icon(
                            imageVector = YtmIcons.Check24,
                            contentDescription = "Selected",
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Bluetooth headphones, AirPlay/Cast speakers, and USB DACs connected in Android system audio play automatically.",
                        style = type.footnote,
                        color = colors.labelSecondary
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun PlayerArtworkOrVideoViewport(
    track: Track,
    isVideoMode: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    artworkScale: Float,
    waveformBars: List<Float>,
    progressFraction: Float,
    showVideoOverlay: Boolean,
    onToggleVideoOverlay: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    maxW: androidx.compose.ui.unit.Dp,
    maxH: androidx.compose.ui.unit.Dp
) {
    AnimatedContent(
        targetState = isVideoMode,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
        label = "songVideoViewport"
    ) { video ->
        if (!video) {
            val artSize = minOf(maxW - 48.dp, maxH - 12.dp).coerceAtLeast(136.dp)
            Surface(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 6.dp)
                    .size(artSize)
                    .graphicsLayer {
                        scaleX = artworkScale
                        scaleY = artworkScale
                    },
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF161619),
                shadowElevation = 24.dp,
                tonalElevation = 0.dp
            ) {
                AsyncImage(
                    model = track.coverUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            val availableW = (maxW - 24.dp).coerceAtLeast(160.dp)
            val availableH = (maxH - 12.dp).coerceAtLeast(90.dp)
            val videoW = minOf(availableW, availableH * (16f / 9f))
            val videoH = videoW * (9f / 16f)

            VideoViewportCanvas(
                track = track,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                waveformBars = waveformBars,
                progressFraction = progressFraction,
                showOverlay = showVideoOverlay,
                onToggleOverlay = onToggleVideoOverlay,
                onTogglePlayPause = onTogglePlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .width(videoW)
                    .height(videoH)
            )
        }
    }
}

@Composable
private fun PlayerMetadataHeader(
    track: Track,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    modifier: Modifier = Modifier
) {
    val type = AppleTheme.typography
    val colors = AppleTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = type.title2,
                color = MediaControlWhite,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = track.artist,
                style = type.callout,
                color = MediaControlSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        AppleCircleIconButton(
            icon = if (isLiked) YtmIcons.ThumbUpFilled else YtmIcons.ThumbUpOutline,
            contentDescription = if (isLiked) "Unlike" else "Like",
            onClick = onToggleLike,
            onDarkMediaSurface = true,
            tint = if (isLiked) colors.accent else MediaControlWhite
        )
    }
}

@Composable
private fun PlayerTopBar(
    isVideoMode: Boolean,
    onCollapse: () -> Unit,
    onSelectMode: (Boolean) -> Unit,
    onCastClick: () -> Unit,
    onOverflowClick: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        val showBalancingSpacer = maxWidth >= 392.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppleCircleIconButton(
                icon = YtmIcons.ChevronDown24,
                contentDescription = "Minimize player",
                onClick = onCollapse,
                onDarkMediaSurface = true
            )

            if (showBalancingSpacer) {
                Spacer(modifier = Modifier.size(44.dp))
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                AudioVideoSwitcherPill(
                    isVideoMode = isVideoMode,
                    onSelectMode = onSelectMode
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppleCircleIconButton(
                    icon = YtmIcons.Cast24,
                    contentDescription = "Audio output",
                    onClick = onCastClick,
                    onDarkMediaSurface = true
                )
                AppleCircleIconButton(
                    icon = YtmIcons.OverflowVertical24,
                    contentDescription = "More options",
                    onClick = onOverflowClick,
                    onDarkMediaSurface = true
                )
            }
        }
    }
}

@Composable
private fun AudioVideoSwitcherPill(
    isVideoMode: Boolean,
    onSelectMode: (Boolean) -> Unit
) {
    val segmentWidth = 84.dp
    val totalWidth = segmentWidth * 2
    val pillHeight = 38.dp
    val indicatorOffset by animateDpAsState(
        targetValue = if (isVideoMode) segmentWidth else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "avSwitcherOffset"
    )

    AppleGlassSurface(
        modifier = Modifier
            .width(totalWidth)
            .height(pillHeight),
        variant = GlassVariant.CLEAR,
        shape = RoundedCornerShape(100.dp),
        elevation = 8.dp
    ) {
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .padding(3.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(Color(0x38FFFFFF))
        )

        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelectMode(false) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = YtmIcons.Headset24,
                    contentDescription = null,
                    tint = if (!isVideoMode) MediaControlWhite else MediaControlSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Song",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (!isVideoMode) MediaControlWhite else MediaControlSecondary,
                    maxLines = 1
                )
            }

            Row(
                modifier = Modifier
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onSelectMode(true) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = YtmIcons.Video24,
                    contentDescription = null,
                    tint = if (isVideoMode) MediaControlWhite else MediaControlSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Video",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (isVideoMode) MediaControlWhite else MediaControlSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun VideoViewportCanvas(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    waveformBars: List<Float>,
    progressFraction: Float,
    showOverlay: Boolean,
    onToggleOverlay: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val infiniteTransition = rememberInfiniteTransition(label = "videoEq")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "videoEqPhase"
    )
    val playScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.04f else 1.0f,
        animationSpec = tween(durationMillis = 700),
        label = "videoZoom"
    )

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleOverlay
            ),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0A0A0C),
        shadowElevation = 20.dp,
        tonalElevation = 0.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = track.coverUrl,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x66000000), Color(0x8C000000), Color(0xCC000000))
                        )
                    )
            )

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                val count = 28
                val gap = 4.dp.toPx()
                val totalGap = gap * (count - 1)
                val barW = ((size.width - totalGap) / count).coerceAtLeast(2.dp.toPx())
                val radius = CornerRadius(barW / 2f, barW / 2f)

                for (i in 0 until count) {
                    val base = if (waveformBars.isNotEmpty()) {
                        waveformBars[(i * waveformBars.size) / count]
                    } else {
                        0.45f
                    }
                    val modulation = if (isPlaying) {
                        val wave = sin(phase + i * 0.48f).toFloat()
                        (0.45f + 0.55f * ((wave + 1f) / 2f)) * base
                    } else {
                        0.18f + 0.15f * base
                    }
                    val barH = (size.height * modulation.coerceIn(0.12f, 1.0f))
                    val x = i * (barW + gap)
                    val y = size.height - barH
                    val normPos = i.toFloat() / count.toFloat()
                    val color = if (normPos <= progressFraction) {
                        colors.accent.copy(alpha = 0.95f)
                    } else {
                        MediaControlWhite.copy(alpha = 0.35f)
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = radius
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(8.dp),
                color = Color(0x99000000),
                border = BorderStroke(0.5.dp, Color(0x33FFFFFF))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "VIDEO • HD",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MediaControlWhite
                    )
                }
            }

            AnimatedVisibility(
                visible = showOverlay,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(200)),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x55000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = YtmIcons.SkipPrevious36,
                                contentDescription = "Previous track",
                                tint = MediaControlWhite,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Surface(
                            onClick = onTogglePlayPause,
                            shape = CircleShape,
                            color = Color(0x99000000),
                            border = BorderStroke(0.5.dp, Color(0x4DFFFFFF)),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isBuffering && !isPlaying) {
                                    CircularProgressIndicator(
                                        color = MediaControlWhite,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(26.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isPlaying) YtmIcons.Pause36 else YtmIcons.Play36,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = MediaControlWhite,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }

                        IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = YtmIcons.SkipNext36,
                                contentDescription = "Next track",
                                tint = MediaControlWhite,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color(0x33FFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                        .background(colors.accent)
                )
            }
        }
    }
}

@Composable
private fun PlayerActionPillBar(
    track: Track,
    isLiked: Boolean,
    isDisliked: Boolean,
    isDownloaded: Boolean,
    downloadProgress: Float?,
    isSaved: Boolean,
    isStartingRadio: Boolean,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onLyricsClick: () -> Unit,
    onSaveClick: () -> Unit,
    onShareClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onRadioClick: () -> Unit
) {
    val colors = AppleTheme.colors
    val likeLabel = remember(track.likeCount, isLiked) {
        val baseCount = track.likeCount ?: 0L
        val effective = if (baseCount > 0L) baseCount + (if (isLiked) 1L else 0L) else 0L
        if (effective > 0L) formatCompactCount(effective) else "Like"
    }

    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0x24FFFFFF),
                border = BorderStroke(0.5.dp, Color(0x2EFFFFFF)),
                tonalElevation = 0.dp,
                modifier = Modifier.height(38.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clickable(onClick = onToggleLike)
                            .padding(start = 14.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isLiked) YtmIcons.ThumbUpFilled else YtmIcons.ThumbUpOutline,
                            contentDescription = "Like",
                            tint = if (isLiked) colors.accent else MediaControlWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = likeLabel,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = MediaControlWhite,
                            maxLines = 1
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(18.dp)
                            .background(Color(0x33FFFFFF))
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clickable(onClick = onToggleDislike)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isDisliked) YtmIcons.ThumbDownFilled else YtmIcons.ThumbDownOutline,
                            contentDescription = "Dislike",
                            tint = MediaControlWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        item {
            ActionPillChip(icon = YtmIcons.LyricsBubble24, label = "Lyrics", onClick = onLyricsClick)
        }
        item {
            ActionPillChip(
                icon = if (isSaved) YtmIcons.Check24 else YtmIcons.PlaylistAdd24,
                label = if (isSaved) "Saved" else "Save",
                iconTint = if (isSaved) colors.accent else MediaControlWhite,
                onClick = onSaveClick
            )
        }
        item {
            ActionPillChip(icon = YtmIcons.Share24, label = "Share", onClick = onShareClick)
        }
        item {
            if (downloadProgress != null) {
                Surface(
                    onClick = onDownloadClick,
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0x24FFFFFF),
                    border = BorderStroke(0.5.dp, Color(0x2EFFFFFF)),
                    modifier = Modifier.height(38.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(color = MediaControlWhite, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        val pct = (downloadProgress * 100f).toInt().coerceIn(1, 99)
                        Text(text = "Saving $pct%", fontWeight = FontWeight.Medium, fontSize = 14.sp, color = MediaControlWhite, maxLines = 1)
                    }
                }
            } else {
                ActionPillChip(
                    icon = if (isDownloaded) YtmIcons.Downloaded24 else YtmIcons.Download24,
                    label = if (isDownloaded) "Downloaded" else "Download",
                    iconTint = if (isDownloaded) colors.signalGreen else MediaControlWhite,
                    onClick = onDownloadClick
                )
            }
        }
        item {
            Surface(
                onClick = onRadioClick,
                enabled = !isStartingRadio,
                shape = RoundedCornerShape(20.dp),
                color = Color(0x24FFFFFF),
                border = BorderStroke(0.5.dp, Color(0x2EFFFFFF)),
                modifier = Modifier.height(38.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isStartingRadio) {
                        CircularProgressIndicator(color = MediaControlWhite, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Icon(imageVector = YtmIcons.RadioLive24, contentDescription = null, tint = MediaControlWhite, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Radio", fontWeight = FontWeight.Medium, fontSize = 14.sp, color = MediaControlWhite, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ActionPillChip(
    icon: ImageVector,
    label: String,
    iconTint: Color = MediaControlWhite,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color(0x24FFFFFF),
        border = BorderStroke(0.5.dp, Color(0x2EFFFFFF)),
        tonalElevation = 0.dp,
        modifier = Modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = label, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = MediaControlWhite, maxLines = 1)
        }
    }
}

@Composable
private fun AppleLinearSeekBar(
    positionMs: Long,
    durationMs: Long,
    accentColor: Color,
    onSeekTo: (Long) -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp = 24.dp
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val liveFraction = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val displayFraction = if (isDragging) dragFraction else liveFraction
    val displayPositionMs = if (isDragging && durationMs > 0L) {
        (dragFraction * durationMs).toLong()
    } else {
        positionMs
    }

    val trackHeightDp by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 3.5.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "seekTrackHeight"
    )
    val thumbDiameterDp by animateDpAsState(
        targetValue = if (isDragging) 16.dp else 11.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "seekThumbDiameter"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0L) {
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeekTo((frac * durationMs).toLong())
                        }
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            if (durationMs > 0L) {
                                onSeekTo((dragFraction * durationMs).toLong())
                            }
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackHeightPx = trackHeightDp.toPx()
                val centerY = size.height / 2f
                val thumbRadiusPx = (thumbDiameterDp / 2f).toPx()
                val usableWidth = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
                val thumbX = thumbRadiusPx + usableWidth * displayFraction.coerceIn(0f, 1f)

                drawLine(
                    color = Color(0x4DFFFFFF),
                    start = Offset(0f, centerY),
                    end = Offset(size.width, centerY),
                    strokeWidth = trackHeightPx,
                    cap = StrokeCap.Round
                )

                drawLine(
                    color = if (isDragging) accentColor else MediaControlWhite,
                    start = Offset(0f, centerY),
                    end = Offset(thumbX, centerY),
                    strokeWidth = trackHeightPx,
                    cap = StrokeCap.Round
                )

                drawCircle(
                    color = MediaControlWhite,
                    radius = thumbRadiusPx,
                    center = Offset(thumbX, centerY)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatPlaybackTime(displayPositionMs),
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = MediaControlSecondary
            )
            Text(
                text = formatPlaybackTime(durationMs),
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = MediaControlSecondary
            )
        }
    }
}

@Composable
private fun PlayerControlsRow(
    isPlaying: Boolean,
    isBuffering: Boolean,
    isShuffle: Boolean,
    isRepeat: Boolean,
    isRepeatOne: Boolean,
    onShuffleClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onRepeatClick: () -> Unit,
    horizontalPadding: androidx.compose.ui.unit.Dp = 20.dp
) {
    val colors = AppleTheme.colors
    val isRepeatActive = isRepeat || isRepeatOne

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onShuffleClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = YtmIcons.Shuffle24,
                contentDescription = "Shuffle",
                tint = if (isShuffle) colors.accent else MediaControlSecondary,
                modifier = Modifier.size(24.dp)
            )
            if (isShuffle) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                )
            }
        }

        IconButton(onClick = onPreviousClick, modifier = Modifier.size(52.dp)) {
            Icon(
                imageVector = YtmIcons.SkipPrevious36,
                contentDescription = "Previous track",
                tint = MediaControlWhite,
                modifier = Modifier.size(38.dp)
            )
        }

        Surface(
            onClick = onPlayPauseClick,
            shape = CircleShape,
            color = MediaControlWhite,
            tonalElevation = 0.dp,
            shadowElevation = 12.dp,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                if (isBuffering && !isPlaying) {
                    CircularProgressIndicator(
                        color = Color(0xFF0A0A0C),
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) YtmIcons.Pause36 else YtmIcons.Play36,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color(0xFF0A0A0C),
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }

        IconButton(onClick = onNextClick, modifier = Modifier.size(52.dp)) {
            Icon(
                imageVector = YtmIcons.SkipNext36,
                contentDescription = "Next track",
                tint = MediaControlWhite,
                modifier = Modifier.size(38.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onRepeatClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isRepeatOne) YtmIcons.RepeatOne24 else YtmIcons.Repeat24,
                contentDescription = when {
                    isRepeatOne -> "Repeat one"
                    isRepeat -> "Repeat all"
                    else -> "Repeat off"
                },
                tint = if (isRepeatActive) colors.accent else MediaControlSecondary,
                modifier = Modifier.size(24.dp)
            )
            if (isRepeatActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                )
            }
        }
    }
}

@Composable
private fun DockedPlayerBottomSheetBar(
    selectedTab: WatchSheetTab,
    isSheetOpen: Boolean,
    onOpenTab: (WatchSheetTab) -> Unit,
    onSwipeUp: () -> Unit,
    includeNavInsets: Boolean
) {
    AppleGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .then(if (includeNavInsets) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
            .pointerInput(Unit) {
                var accumDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { accumDrag = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        accumDrag += dragAmount
                        if (dragAmount < 0f) change.consume()
                        if (accumDrag < -36f) {
                            accumDrag = 0f
                            onSwipeUp()
                        }
                    }
                )
            },
        variant = GlassVariant.CLEAR,
        shape = RoundedCornerShape(22.dp),
        elevation = 10.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 2.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0x52FFFFFF))
                    .clickable(onClick = onSwipeUp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WatchSheetTab.entries.forEach { tab ->
                    val isActive = isSheetOpen && selectedTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clickable { onOpenTab(tab) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = if (isActive) MediaControlWhite else MediaControlSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackOverflowMenuContent(
    track: Track,
    isDownloaded: Boolean,
    isSaved: Boolean,
    sleepTimerRemainingSec: Int?,
    isEndOfTrackSleep: Boolean,
    onStartRadio: () -> Unit,
    onSaveToPlaylist: () -> Unit,
    onToggleDownload: () -> Unit,
    onSleepTimer: () -> Unit,
    onViewLyrics: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = track.coverUrl,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.bgTertiary)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = type.headline,
                    color = colors.labelPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = type.footnote,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onDismiss) {
                Text("Close", color = colors.accent, fontWeight = FontWeight.SemiBold)
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
        Spacer(modifier = Modifier.height(6.dp))

        OverflowMenuRow(icon = YtmIcons.RadioLive24, title = "Start Radio", onClick = onStartRadio)
        OverflowMenuRow(
            icon = YtmIcons.PlaylistAdd24,
            title = if (isSaved) "Saved to Playlist" else "Save to Playlist",
            onClick = onSaveToPlaylist
        )
        OverflowMenuRow(
            icon = if (isDownloaded) YtmIcons.Downloaded24 else YtmIcons.Download24,
            title = if (isDownloaded) "Remove Download" else "Download",
            onClick = onToggleDownload
        )
        OverflowMenuRow(icon = YtmIcons.LyricsBubble24, title = "Lyrics", onClick = onViewLyrics)
        val timerSubtitle = when {
            sleepTimerRemainingSec != null -> formatPlaybackTime(sleepTimerRemainingSec * 1000L)
            isEndOfTrackSleep -> "End of track"
            else -> null
        }
        OverflowMenuRow(
            icon = YtmIcons.SleepTimer24,
            title = "Sleep Timer",
            trailingLabel = timerSubtitle,
            onClick = onSleepTimer
        )
        OverflowMenuRow(icon = YtmIcons.Share24, title = "Share", onClick = onShare)

        val qualityText = buildList {
            track.codec?.takeIf { it.isNotBlank() }?.let { add(it.uppercase()) }
            track.bitrate?.takeIf { it > 0 }?.let { add("${it} kbps") }
        }.joinToString(" • ").ifEmpty { "M4A • Hi-Res" }

        OverflowMenuRow(
            icon = YtmIcons.Album24,
            title = "Audio Stream",
            trailingLabel = qualityText,
            onClick = onDismiss
        )
    }
}

@Composable
private fun OverflowMenuRow(
    icon: ImageVector,
    title: String,
    trailingLabel: String? = null,
    onClick: () -> Unit
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.labelPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = title,
            style = type.body,
            color = colors.labelPrimary,
            modifier = Modifier.weight(1f)
        )
        if (!trailingLabel.isNullOrBlank()) {
            Text(
                text = trailingLabel,
                style = type.footnote,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent
            )
        }
    }
}

@Composable
private fun SleepTimerDialog(
    currentRemainingSec: Int?,
    isEndOfTrackActive: Boolean,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onTurnOff: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val options = listOf(5, 15, 30, 45, 60)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.bgElevated,
        titleContentColor = colors.labelPrimary,
        textContentColor = colors.labelPrimary,
        title = {
            Column {
                Text(text = "Sleep Timer", style = type.title3, color = colors.labelPrimary)
                if (currentRemainingSec != null) {
                    Text(
                        text = "Time left: ${formatPlaybackTime(currentRemainingSec * 1000L)}",
                        style = type.footnote,
                        color = colors.accent
                    )
                } else if (isEndOfTrackActive) {
                    Text(
                        text = "Stops at end of current track",
                        style = type.footnote,
                        color = colors.accent
                    )
                }
            }
        },
        text = {
            Column {
                options.forEach { mins ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clickable { onSelectMinutes(mins) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = false,
                            onClick = { onSelectMinutes(mins) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = colors.accent,
                                unselectedColor = colors.labelSecondary
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "$mins minutes", style = type.body, color = colors.labelPrimary)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clickable(onClick = onSelectEndOfTrack),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isEndOfTrackActive,
                        onClick = onSelectEndOfTrack,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = colors.accent,
                            unselectedColor = colors.labelSecondary
                        )
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "End of track", style = type.body, color = colors.labelPrimary)
                }
            }
        },
        confirmButton = {
            if (currentRemainingSec != null || isEndOfTrackActive) {
                TextButton(onClick = onTurnOff) {
                    Text("Turn Off Timer", color = colors.signalRed, fontWeight = FontWeight.SemiBold)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            if (currentRemainingSec != null || isEndOfTrackActive) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = colors.labelSecondary)
                }
            }
        }
    )
}
