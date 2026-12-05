package com.kvmusic.app.ui.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvmusic.app.data.model.Track
import com.kvmusic.app.player.PlayerManager
import com.kvmusic.app.ui.theme.AppleTheme
import com.kvmusic.app.ui.theme.MediaControlWhite
import java.util.Locale

internal fun formatDuration(durationSeconds: Int): String {
    if (durationSeconds <= 0) return ""
    val hours = durationSeconds / 3600
    val minutes = (durationSeconds % 3600) / 60
    val seconds = durationSeconds % 60
    return if (hours > 0) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }
}

private fun shareTrack(context: Context, track: Track) {
    val shareUrl = "https://sp.khoavo.myds.me/track/${track.id}"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        putExtra(
            Intent.EXTRA_TEXT,
            "Listen to '${track.title}' by ${track.artist} on KV Music:\n$shareUrl"
        )
        type = "text/plain"
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share Track"))
}

@Composable
fun TrackListItem(
    track: Track,
    onTrackClick: () -> Unit,
    rankNumber: Int? = null,
    isLiked: Boolean = false,
    onLikeClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    queue: List<Track> = emptyList(),
    onPlayNext: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val currentTrack by PlayerManager.currentTrack.collectAsState()
    val isPlayerPlaying by PlayerManager.isPlaying.collectAsState()
    val downloadedIds by PlayerManager.downloadedTrackIds.collectAsState()
    val downloadProgress by PlayerManager.downloadProgress.collectAsState()
    val likedIds by PlayerManager.likedTrackIds.collectAsState()

    val isCurrentPlaying = currentTrack?.id == track.id && isPlayerPlaying
    val isCurrentTrack = currentTrack?.id == track.id
    val isDownloaded = downloadedIds.contains(track.id)
    val trackDownloadProgress = downloadProgress[track.id]

    var likedOverride by remember(track.id, isLiked) { mutableStateOf<Boolean?>(null) }
    val effectiveLiked = likedOverride ?: (isLiked || likedIds.contains(track.id))

    var showMenuSheet by remember { mutableStateOf(false) }
    var showSaveToPlaylistSheet by remember { mutableStateOf(false) }

    val formattedDuration = formatDuration(track.duration)
    val subtitleText = buildString {
        if (track.artist.isNotBlank()) append(track.artist)
        if (formattedDuration.isNotEmpty()) {
            if (isNotEmpty()) append(" • ")
            append(formattedDuration)
        }
    }

    val toggleLikeAction: () -> Unit = {
        val nextLiked = !effectiveLiked
        if (onLikeClick != null) {
            onLikeClick()
        } else {
            PlayerManager.toggleLike(track.id)
        }
        likedOverride = nextLiked
        Toast.makeText(
            context,
            if (nextLiked) "Saved '${track.title}' to library" else "Removed '${track.title}' from library",
            Toast.LENGTH_SHORT
        ).show()
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .applePointerHover(RoundedCornerShape(12.dp))
            .clickable { onTrackClick() }
            .padding(start = 12.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (rankNumber != null) {
            Text(
                text = "$rankNumber",
                style = type.subhead,
                fontWeight = FontWeight.SemiBold,
                color = if (rankNumber <= 3) colors.accent else colors.labelSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(26.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.bgTertiary)
                .border(0.5.dp, colors.separator, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = track.coverUrl,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrentPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = YtmIcons.WaveformMusic18,
                        contentDescription = "Playing",
                        tint = MediaControlWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, end = 4.dp)
        ) {
            Text(
                text = track.title,
                style = type.callout,
                fontWeight = FontWeight.SemiBold,
                color = if (isCurrentTrack) colors.accent else colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (trackDownloadProgress != null) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        strokeWidth = 1.5.dp,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                } else if (isDownloaded) {
                    Icon(
                        imageVector = YtmIcons.Downloaded24,
                        contentDescription = "Downloaded",
                        tint = colors.signalGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = subtitleText,
                    style = type.footnote,
                    color = colors.labelSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = { showMenuSheet = true },
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = YtmIcons.OverflowVertical24,
                contentDescription = "Track options",
                tint = colors.labelSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }

    if (showMenuSheet) {
        TrackMenuBottomSheet(
            track = track,
            isLiked = effectiveLiked,
            isDownloaded = isDownloaded,
            downloadProgress = trackDownloadProgress,
            onDismiss = { showMenuSheet = false },
            onPlayNext = {
                if (onPlayNext != null) {
                    onPlayNext()
                } else {
                    val baseQueue = queue.ifEmpty { PlayerManager.queue.value }
                    val nextQueue = if (baseQueue.isEmpty()) {
                        listOf(track)
                    } else {
                        listOf(track) + baseQueue.filterNot { it.id == track.id }
                    }
                    PlayerManager.playTrack(track, nextQueue)
                }
                showMenuSheet = false
            },
            onToggleLike = toggleLikeAction,
            onToggleDownload = {
                PlayerManager.toggleDownload(context, track)
                showMenuSheet = false
            },
            onSaveToPlaylist = {
                showMenuSheet = false
                showSaveToPlaylistSheet = true
            },
            onRemoveFromPlaylist = onRemoveFromPlaylist?.let { removeCb ->
                {
                    showMenuSheet = false
                    removeCb()
                }
            },
            onShare = {
                shareTrack(context, track)
                showMenuSheet = false
            }
        )
    }

    if (showSaveToPlaylistSheet) {
        SaveToPlaylistBottomSheet(
            track = track,
            onDismiss = { showSaveToPlaylistSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackMenuBottomSheet(
    track: Track,
    isLiked: Boolean,
    isDownloaded: Boolean,
    downloadProgress: Float?,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDownload: () -> Unit,
    onSaveToPlaylist: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onShare: () -> Unit
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.bgElevated,
        contentColor = colors.labelPrimary,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.labelTertiary.copy(alpha = 0.4f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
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
                        maxLines = 2,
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

                IconButton(onClick = onToggleLike, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = if (isLiked) YtmIcons.ThumbUpFilled else YtmIcons.ThumbUpOutline,
                        contentDescription = if (isLiked) "Unlike" else "Like",
                        tint = if (isLiked) colors.accent else colors.labelPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Close",
                        style = type.subhead,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.separator)

            TrackMenuItem(
                icon = YtmIcons.QueueNext24,
                label = "Play Next",
                onClick = onPlayNext
            )
            TrackMenuItem(
                icon = if (isLiked) YtmIcons.CheckCircle24 else YtmIcons.ThumbUpOutline,
                label = if (isLiked) "Remove from Liked Music" else "Add to Liked Music",
                onClick = {
                    onToggleLike()
                    onDismiss()
                }
            )
            TrackMenuItem(
                icon = YtmIcons.PlaylistAdd24,
                label = "Save to Playlist",
                onClick = onSaveToPlaylist
            )
            if (onRemoveFromPlaylist != null) {
                TrackMenuItem(
                    icon = YtmIcons.CloseX24,
                    label = "Remove from Playlist",
                    tint = colors.signalRed,
                    onClick = onRemoveFromPlaylist
                )
            }
            TrackMenuItem(
                icon = if (isDownloaded) YtmIcons.Downloaded24 else YtmIcons.Download24,
                label = when {
                    downloadProgress != null -> "Downloading ${(downloadProgress * 100).toInt().coerceIn(1, 99)}% (Tap to Cancel)"
                    isDownloaded -> "Remove Offline Download"
                    else -> "Save to Device (Music/KV Music)"
                },
                onClick = onToggleDownload
            )
            TrackMenuItem(
                icon = YtmIcons.Share24,
                label = "Share",
                onClick = onShare
            )
        }
    }
}

@Composable
private fun TrackMenuItem(
    icon: ImageVector,
    label: String,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val itemColor = tint ?: colors.labelPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .applePointerHover(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = itemColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = label,
            style = type.body,
            color = itemColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Responsive Apple Music artwork card.
 * Pass `Modifier.fillMaxWidth()` in multi-column grids, or omit width for horizontal carousels (defaults to 156dp).
 */
@Composable
fun TrackCardSquare(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(156.dp)
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val currentTrack by PlayerManager.currentTrack.collectAsState()
    val isPlayerPlaying by PlayerManager.isPlaying.collectAsState()
    val isCurrentPlaying = currentTrack?.id == track.id && isPlayerPlaying

    Column(
        modifier = modifier
            .applePointerHover(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.bgTertiary)
                .border(0.5.dp, colors.separator, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = track.coverUrl,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrentPlaying) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = YtmIcons.WaveformMusic18,
                        contentDescription = "Playing",
                        tint = MediaControlWhite,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = track.title,
            style = type.subhead,
            fontWeight = FontWeight.SemiBold,
            color = if (currentTrack?.id == track.id) colors.accent else colors.labelPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = track.artist,
            style = type.footnote,
            color = colors.labelSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
