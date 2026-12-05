package com.kvmusic.app.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kvmusic.app.data.model.Track
import com.kvmusic.app.data.repository.PlaylistManager
import com.kvmusic.app.player.PlayerManager
import com.kvmusic.app.ui.theme.AppleTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveToPlaylistBottomSheet(
    track: Track,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val playlists by PlaylistManager.playlists.collectAsState()
    val likedIds by PlayerManager.likedTrackIds.collectAsState()
    val downloadedIds by PlayerManager.downloadedTrackIds.collectAsState()

    val isLiked = likedIds.contains(track.id)
    val isDownloaded = downloadedIds.contains(track.id)

    var showCreateDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.bgElevated,
        contentColor = colors.labelPrimary,
        tonalElevation = 0.dp,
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
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Cancel",
                        style = type.subhead,
                        color = colors.labelSecondary
                    )
                }

                Text(
                    text = "Save to Playlist",
                    style = type.headline,
                    color = colors.labelPrimary
                )

                TextButton(onClick = { showCreateDialog = true }) {
                    Icon(
                        imageVector = YtmIcons.Add24,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "New",
                        style = type.subhead,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
            Spacer(modifier = Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                SaveCheckRow(
                    label = "Liked Music",
                    subtitle = null,
                    checked = isLiked,
                    onToggle = { PlayerManager.toggleLike(track.id) }
                )
                SaveCheckRow(
                    label = "Offline Downloads",
                    subtitle = null,
                    checked = isDownloaded,
                    onToggle = { PlayerManager.toggleDownload(context, track) }
                )
                playlists.forEach { pl ->
                    val inPlaylist = pl.tracks.any { it.id == track.id }
                    val songCount = pl.tracks.size
                    SaveCheckRow(
                        label = pl.name,
                        subtitle = "$songCount ${if (songCount == 1) "song" else "songs"}",
                        checked = inPlaylist,
                        onToggle = {
                            val added = PlaylistManager.toggleTrackInPlaylist(pl.id, track)
                            Toast.makeText(
                                context,
                                if (added) "Saved to '${pl.name}'" else "Removed from '${pl.name}'",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accentButtonBg,
                    contentColor = colors.accentButtonText
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
            ) {
                Text(
                    text = "Done",
                    style = type.headline,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
    }

    if (showCreateDialog) {
        CreatePlaylistDialog(
            title = "New Playlist",
            confirmLabel = "Create & Save",
            onDismiss = { showCreateDialog = false },
            onConfirm = { name ->
                val created = PlaylistManager.createPlaylist(name = name, initialTrack = track)
                showCreateDialog = false
                Toast.makeText(context, "Saved to '${created.name}'", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
private fun SaveCheckRow(
    label: String,
    subtitle: String?,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = colors.accentButtonBg,
                uncheckedColor = colors.labelTertiary,
                checkmarkColor = colors.accentButtonText
            )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = type.body,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = type.footnote,
                    color = colors.labelSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    title: String = "New Playlist",
    initialName: String = "",
    confirmLabel: String = "Create",
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    var name by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.bgElevated,
        titleContentColor = colors.labelPrimary,
        textContentColor = colors.labelPrimary,
        title = {
            Text(
                text = title,
                style = type.title3,
                color = colors.labelPrimary
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Playlist title", color = colors.labelTertiary) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.separator,
                    focusedTextColor = colors.labelPrimary,
                    unfocusedTextColor = colors.labelPrimary,
                    cursorColor = colors.accent
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim()) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text(
                    text = confirmLabel,
                    color = if (name.trim().isNotEmpty()) colors.accent else colors.labelTertiary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.labelSecondary)
            }
        }
    )
}
