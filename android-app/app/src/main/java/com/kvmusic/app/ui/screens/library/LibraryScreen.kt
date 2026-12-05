package com.kvmusic.app.ui.screens.library

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvmusic.app.data.model.Track
import com.kvmusic.app.data.repository.AuthRepository
import com.kvmusic.app.data.repository.PlaylistManager
import com.kvmusic.app.data.repository.UserPlaylist
import com.kvmusic.app.player.PlayerManager
import com.kvmusic.app.ui.components.AppleCircleIconButton
import com.kvmusic.app.ui.components.AppleFilterChip
import com.kvmusic.app.ui.components.AppleGroupCard
import com.kvmusic.app.ui.components.CreatePlaylistDialog
import com.kvmusic.app.ui.components.TrackListItem
import com.kvmusic.app.ui.components.YtmIcons
import com.kvmusic.app.ui.components.applePointerHover
import com.kvmusic.app.ui.theme.AppleTheme
import com.kvmusic.app.ui.theme.LocalAdaptiveLayout
import com.kvmusic.app.ui.theme.MediaControlWhite
import com.kvmusic.app.ui.theme.WindowTier

private val libraryFilterChips = listOf(
    "Playlists",
    "Songs",
    "Albums",
    "Artists",
    "Downloads"
)

private enum class LibrarySortMode(val label: String) {
    RECENT_ACTIVITY("Recent Activity"),
    TITLE_AZ("A–Z"),
    ARTIST_AZ("Artist")
}

@Composable
fun LibraryScreen(
    authRepo: AuthRepository,
    modifier: Modifier = Modifier,
    initialFilter: String? = null,
    initialShowLikedOnly: Boolean = false,
    topContentPadding: Dp = 0.dp,
    onNavigateSearch: () -> Unit = {},
    onNavigateSettings: () -> Unit = {},
    onArtistClick: (name: String, avatarUrl: String, subtitle: String) -> Unit = { _, _, _ -> },
    onPlaylistClick: (id: String, title: String, coverUrl: String, subtitle: String) -> Unit = { _, _, _, _ -> }
) {
    val context = LocalContext.current
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val layout = LocalAdaptiveLayout.current
    val hPad = layout.horizontalPadding

    val currentUser by authRepo.currentUser.collectAsState()
    val likedIds by PlayerManager.likedTrackIds.collectAsState()
    val historyTracks by PlayerManager.recentlyPlayedHistory.collectAsState()
    val persistedDownloads by PlayerManager.downloadedTracks.collectAsState()
    val downloadProgress by PlayerManager.downloadProgress.collectAsState()
    val totalDownloadBytes by PlayerManager.totalDownloadBytes.collectAsState()
    val currentTrack by PlayerManager.currentTrack.collectAsState()
    val queueTracks by PlayerManager.queue.collectAsState()

    var activeFilter by remember { mutableStateOf(initialFilter) }
    var sortMode by remember { mutableStateOf(LibrarySortMode.RECENT_ACTIVITY) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistPendingDelete by remember { mutableStateOf<UserPlaylist?>(null) }
    var showInlineFilter by remember { mutableStateOf(false) }
    var inlineFilterQuery by remember { mutableStateOf("") }
    var showLikedCollectionOnly by remember { mutableStateOf(initialShowLikedOnly) }
    var showScopeMenu by remember { mutableStateOf(false) }

    LaunchedEffect(initialFilter, initialShowLikedOnly) {
        activeFilter = initialFilter
        showLikedCollectionOnly = initialShowLikedOnly
    }

    val userPlaylists by PlaylistManager.playlists.collectAsState()

    val displayedPlaylists = remember(userPlaylists, sortMode, inlineFilterQuery) {
        val filtered = if (inlineFilterQuery.isBlank()) {
            userPlaylists
        } else {
            val q = inlineFilterQuery.trim()
            userPlaylists.filter { it.name.contains(q, ignoreCase = true) }
        }
        when (sortMode) {
            LibrarySortMode.RECENT_ACTIVITY -> filtered
            LibrarySortMode.TITLE_AZ, LibrarySortMode.ARTIST_AZ -> filtered.sortedBy { it.name.lowercase() }
        }
    }

    val allKnownTracks = remember(historyTracks, queueTracks, persistedDownloads, currentTrack, currentUser) {
        (persistedDownloads + historyTracks + queueTracks + listOfNotNull(currentTrack) +
            (currentUser?.liked ?: emptyList()) + (currentUser?.history ?: emptyList()))
            .distinctBy { it.id }
    }

    val likedTracks = remember(allKnownTracks, likedIds) {
        allKnownTracks.filter { likedIds.contains(it.id) }
    }

    val downloadedTracks = persistedDownloads

    fun applySortAndQuery(tracks: List<Track>): List<Track> {
        val filtered = if (inlineFilterQuery.isBlank()) {
            tracks
        } else {
            val q = inlineFilterQuery.trim()
            tracks.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }
        }
        return when (sortMode) {
            LibrarySortMode.RECENT_ACTIVITY -> filtered
            LibrarySortMode.TITLE_AZ -> filtered.sortedBy { it.title.lowercase() }
            LibrarySortMode.ARTIST_AZ -> filtered.sortedBy { it.artist.lowercase() }
        }
    }

    val displayedSongs = remember(likedTracks, historyTracks, sortMode, inlineFilterQuery) {
        applySortAndQuery((likedTracks + historyTracks).distinctBy { it.id })
    }
    val displayedDownloads = remember(downloadedTracks, sortMode, inlineFilterQuery) {
        applySortAndQuery(downloadedTracks)
    }
    val displayedHistory = remember(historyTracks, sortMode, inlineFilterQuery) {
        applySortAndQuery(historyTracks)
    }

    val albumGroups = remember(allKnownTracks, inlineFilterQuery, sortMode) {
        val base = applySortAndQuery(allKnownTracks)
        base.groupBy { it.album.ifBlank { it.title } }
            .entries
            .map { (albumTitle, items) ->
                val lead = items.first()
                Triple(albumTitle, lead, items)
            }
    }

    val artistGroups = remember(allKnownTracks, inlineFilterQuery, sortMode) {
        val base = applySortAndQuery(allKnownTracks)
        base.filter { it.artist.isNotBlank() }
            .groupBy { it.artist }
            .entries
            .map { (artistName, items) -> artistName to items }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgPrimary),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = layout.maxReadableWidth)
                .then(if (!layout.useDesktopTopBar) Modifier.statusBarsPadding() else Modifier)
                .padding(top = topContentPadding)
                .padding(horizontal = hPad, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showScopeMenu = true }
                        .padding(vertical = 2.dp, horizontal = 2.dp)
                ) {
                    Text(
                        text = when {
                            showLikedCollectionOnly -> "Liked Music"
                            activeFilter == "Downloads" -> "Downloads"
                            else -> "Library"
                        },
                        style = type.largeTitle,
                        color = colors.labelPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = YtmIcons.ChevronDown18,
                        contentDescription = "Switch library scope",
                        tint = colors.labelSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = showScopeMenu,
                    onDismissRequest = { showScopeMenu = false },
                    modifier = Modifier.background(colors.bgElevated)
                ) {
                    DropdownMenuItem(
                        text = { Text("Library", color = colors.labelPrimary) },
                        onClick = {
                            activeFilter = null
                            showLikedCollectionOnly = false
                            showScopeMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Liked Music", color = colors.labelPrimary) },
                        onClick = {
                            activeFilter = null
                            showLikedCollectionOnly = true
                            showScopeMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Downloads", color = colors.labelPrimary) },
                        onClick = {
                            activeFilter = "Downloads"
                            showLikedCollectionOnly = false
                            showScopeMenu = false
                        }
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppleCircleIconButton(
                    icon = YtmIcons.SearchOutline,
                    contentDescription = "Filter library",
                    onClick = {
                        if (allKnownTracks.isNotEmpty() || userPlaylists.isNotEmpty()) {
                            showInlineFilter = !showInlineFilter
                            if (!showInlineFilter) inlineFilterQuery = ""
                        } else {
                            onNavigateSearch()
                        }
                    }
                )

                AppleCircleIconButton(
                    icon = YtmIcons.Add24,
                    contentDescription = "New playlist",
                    onClick = { showCreatePlaylistDialog = true },
                    tint = colors.accent
                )

                if (!layout.useSidebar) {
                    AppleCircleIconButton(
                        icon = YtmIcons.PersonAudio24,
                        contentDescription = "Account & Settings",
                        onClick = onNavigateSettings
                    )
                }
            }
        }

        // Optional inline filter bar
        if (showInlineFilter) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = layout.maxReadableWidth)
                    .padding(horizontal = hPad, vertical = 4.dp)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.bgTertiary)
                    .border(0.5.dp, colors.separator, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = YtmIcons.SearchOutline,
                    contentDescription = null,
                    tint = colors.labelTertiary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (inlineFilterQuery.isEmpty()) {
                        Text("Filter your library...", style = type.subhead, color = colors.labelTertiary)
                    }
                    BasicTextField(
                        value = inlineFilterQuery,
                        onValueChange = { inlineFilterQuery = it },
                        singleLine = true,
                        textStyle = type.subhead.copy(color = colors.labelPrimary),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (inlineFilterQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { inlineFilterQuery = "" },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = YtmIcons.CloseX24,
                            contentDescription = "Clear filter",
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 2. Filter Chip Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = layout.maxReadableWidth)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(libraryFilterChips) { chip ->
                    val isSelected = activeFilter == chip && !showLikedCollectionOnly
                    AppleFilterChip(
                        label = chip,
                        selected = isSelected,
                        onClick = {
                            activeFilter = if (isSelected) null else chip
                            showLikedCollectionOnly = false
                        }
                    )
                }
            }
        }

        // 3. Secondary Sort Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = layout.maxReadableWidth)
                .clickable {
                    val values = LibrarySortMode.entries
                    sortMode = values[(sortMode.ordinal + 1) % values.size]
                }
                .padding(horizontal = hPad, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = YtmIcons.Sort24,
                contentDescription = "Sort",
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = sortMode.label,
                style = type.subhead,
                fontWeight = FontWeight.SemiBold,
                color = colors.labelPrimary
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = YtmIcons.ChevronDown18,
                contentDescription = null,
                tint = colors.labelSecondary,
                modifier = Modifier.size(16.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = layout.bottomContentOverlayPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (showLikedCollectionOnly) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = layout.maxReadableWidth)
                            .padding(horizontal = hPad, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Liked Music (${likedTracks.size})",
                            style = type.title2,
                            color = colors.labelPrimary
                        )
                        TextButton(onClick = { showLikedCollectionOnly = false }) {
                            Text("All Library", color = colors.accent, style = type.subhead, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                if (likedTracks.isEmpty()) {
                    item {
                        EmptyLibraryNotice(
                            text = "Songs you like with the thumbs-up icon will appear here.",
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = layout.maxReadableWidth)
                                .padding(horizontal = hPad)
                        )
                    }
                } else {
                    item {
                        TrackCollectionAdaptiveList(
                            tracks = likedTracks,
                            likedIds = likedIds,
                            columns = layout.chartColumns,
                            horizontalPadding = hPad,
                            maxWidth = layout.maxReadableWidth
                        )
                    }
                }
            } else {
                // Playlists section
                if (activeFilter == null || activeFilter == "Playlists") {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = layout.maxReadableWidth)
                                .padding(horizontal = hPad, vertical = 6.dp)
                        ) {
                            AppleGroupCard {
                                // Pinned Liked Music row
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .applePointerHover(RoundedCornerShape(0.dp))
                                        .clickable { showLikedCollectionOnly = true }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    colors = listOf(Color(0xFFFF7A00), Color(0xFFD93E00))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = YtmIcons.ThumbUpFilled,
                                            contentDescription = "Liked Music",
                                            tint = MediaControlWhite,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Liked Music",
                                            style = type.callout,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.labelPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = YtmIcons.Pin24,
                                                contentDescription = "Pinned",
                                                tint = colors.accent,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (likedTracks.isEmpty()) "Auto Playlist" else "Auto Playlist • ${likedTracks.size} songs",
                                                style = type.footnote,
                                                color = colors.labelSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    if (likedTracks.isNotEmpty()) {
                                        IconButton(
                                            onClick = { PlayerManager.playTrack(likedTracks.first(), likedTracks) },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = YtmIcons.PlayCircle24,
                                                contentDescription = "Play Liked Music",
                                                tint = colors.accent,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }

                                // User playlists
                                displayedPlaylists.forEach { playlist ->
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 80.dp),
                                        thickness = 0.5.dp,
                                        color = colors.separator
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .applePointerHover(RoundedCornerShape(0.dp))
                                            .clickable {
                                                onPlaylistClick(
                                                    playlist.id,
                                                    playlist.name,
                                                    playlist.coverUrl,
                                                    "Your Playlist"
                                                )
                                            }
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.bgTertiary)
                                                .border(0.5.dp, colors.separator, RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val cover = playlist.coverUrl.ifBlank {
                                                playlist.tracks.firstOrNull()?.coverUrl.orEmpty()
                                            }
                                            if (cover.isNotBlank()) {
                                                AsyncImage(
                                                    model = cover,
                                                    contentDescription = playlist.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = YtmIcons.Mix24,
                                                    contentDescription = null,
                                                    tint = colors.labelTertiary,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(14.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = playlist.name,
                                                style = type.callout,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.labelPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            val count = playlist.tracks.size
                                            Text(
                                                text = "Playlist • $count ${if (count == 1) "song" else "songs"}",
                                                style = type.footnote,
                                                color = colors.labelSecondary,
                                                maxLines = 1
                                            )
                                        }

                                        if (playlist.tracks.isNotEmpty()) {
                                            IconButton(
                                                onClick = {
                                                    PlayerManager.playTrack(playlist.tracks.first(), playlist.tracks)
                                                },
                                                modifier = Modifier.size(44.dp)
                                            ) {
                                                Icon(
                                                    imageVector = YtmIcons.PlayCircle24,
                                                    contentDescription = "Play ${playlist.name}",
                                                    tint = colors.accent,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }

                                        IconButton(
                                            onClick = { playlistPendingDelete = playlist },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = YtmIcons.CloseX24,
                                                contentDescription = "Delete playlist",
                                                tint = colors.labelTertiary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 80.dp),
                                    thickness = 0.5.dp,
                                    color = colors.separator
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .applePointerHover(RoundedCornerShape(0.dp))
                                        .clickable { showCreatePlaylistDialog = true }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.accentSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = YtmIcons.Add24,
                                            contentDescription = "Create playlist",
                                            tint = colors.accent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Text(
                                        text = "New Playlist",
                                        style = type.callout,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.accent
                                    )
                                }
                            }
                        }
                    }
                }

                // Downloads section
                if (activeFilter == null || activeFilter == "Downloads") {
                    if (activeFilter == "Downloads" || displayedDownloads.isNotEmpty() || downloadProgress.isNotEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = layout.maxReadableWidth)
                                    .padding(horizontal = hPad, vertical = 10.dp)
                            ) {
                                Text(
                                    text = if (downloadProgress.isNotEmpty()) {
                                        "Downloads (${displayedDownloads.size}) • Downloading ${downloadProgress.size}..."
                                    } else {
                                        "Downloads (${displayedDownloads.size})"
                                    },
                                    style = type.title2,
                                    color = colors.labelPrimary
                                )
                                if (displayedDownloads.isNotEmpty()) {
                                    val sizeMb = totalDownloadBytes / (1024f * 1024f)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = String.format(
                                            java.util.Locale.getDefault(),
                                            "Saved offline in Music/KV Music • %.1f MB",
                                            sizeMb
                                        ),
                                        style = type.footnote,
                                        color = colors.labelSecondary
                                    )
                                }
                            }
                        }

                        if (displayedDownloads.isEmpty()) {
                            item {
                                EmptyLibraryNotice(
                                    text = "No offline tracks saved yet. Tap Download on any song or album to save it for offline listening.",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = layout.maxReadableWidth)
                                        .padding(horizontal = hPad)
                                )
                            }
                        } else {
                            item {
                                TrackCollectionAdaptiveList(
                                    tracks = displayedDownloads,
                                    likedIds = likedIds,
                                    columns = layout.chartColumns,
                                    horizontalPadding = hPad,
                                    maxWidth = layout.maxReadableWidth
                                )
                            }
                        }
                    }
                }

                // Songs section
                if (activeFilter == "Songs") {
                    if (displayedSongs.isEmpty()) {
                        item {
                            EmptyLibraryNotice(
                                text = "Your played and liked songs will appear here.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = layout.maxReadableWidth)
                                    .padding(horizontal = hPad)
                            )
                        }
                    } else {
                        item {
                            TrackCollectionAdaptiveList(
                                tracks = displayedSongs,
                                likedIds = likedIds,
                                columns = layout.chartColumns,
                                horizontalPadding = hPad,
                                maxWidth = layout.maxReadableWidth
                            )
                        }
                    }
                }

                // Albums section
                if (activeFilter == "Albums") {
                    if (albumGroups.isEmpty()) {
                        item {
                            EmptyLibraryNotice(
                                text = "Albums from your listening history and likes will appear here.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = layout.maxReadableWidth)
                                    .padding(horizontal = hPad)
                            )
                        }
                    } else {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = layout.maxReadableWidth)
                                    .padding(horizontal = hPad)
                            ) {
                                if (layout.tier == WindowTier.COMPACT) {
                                    AppleGroupCard {
                                        albumGroups.forEachIndexed { idx, (albumTitle, lead, items) ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { PlayerManager.playTrack(lead, items) }
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                AsyncImage(
                                                    model = lead.coverUrl,
                                                    contentDescription = albumTitle,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(52.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(colors.bgTertiary)
                                                )
                                                Spacer(modifier = Modifier.width(14.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = albumTitle,
                                                        style = type.callout,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = colors.labelPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = "Album • ${lead.artist}",
                                                        style = type.footnote,
                                                        color = colors.labelSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                            if (idx < albumGroups.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(start = 80.dp),
                                                    thickness = 0.5.dp,
                                                    color = colors.separator
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    val cols = layout.gridColumns
                                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                        albumGroups.chunked(cols).forEach { rowAlbums ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                rowAlbums.forEach { (albumTitle, lead, items) ->
                                                    Column(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .applePointerHover(RoundedCornerShape(14.dp))
                                                            .clickable { PlayerManager.playTrack(lead, items) }
                                                            .padding(4.dp)
                                                    ) {
                                                        AsyncImage(
                                                            model = lead.coverUrl,
                                                            contentDescription = albumTitle,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .aspectRatio(1f)
                                                                .clip(RoundedCornerShape(12.dp))
                                                                .background(colors.bgTertiary)
                                                        )
                                                        Spacer(modifier = Modifier.height(8.dp))
                                                        Text(
                                                            text = albumTitle,
                                                            style = type.subhead,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = colors.labelPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = lead.artist,
                                                            style = type.footnote,
                                                            color = colors.labelSecondary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                repeat((cols - rowAlbums.size).coerceAtLeast(0)) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Artists section
                if (activeFilter == "Artists") {
                    if (artistGroups.isEmpty()) {
                        item {
                            EmptyLibraryNotice(
                                text = "Artists you listen to will appear here.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = layout.maxReadableWidth)
                                    .padding(horizontal = hPad)
                            )
                        }
                    } else {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = layout.maxReadableWidth)
                                    .padding(horizontal = hPad)
                            ) {
                                AppleGroupCard {
                                    artistGroups.forEachIndexed { idx, (artistName, items) ->
                                        val lead = items.first()
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .applePointerHover(RoundedCornerShape(0.dp))
                                                .clickable {
                                                    onArtistClick(
                                                        artistName,
                                                        lead.coverUrl,
                                                        "${items.size} songs in library"
                                                    )
                                                }
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = lead.coverUrl,
                                                contentDescription = artistName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.bgTertiary)
                                            )
                                            Spacer(modifier = Modifier.width(14.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = artistName,
                                                    style = type.callout,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.labelPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "Artist • ${items.size} songs",
                                                    style = type.footnote,
                                                    color = colors.labelSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                            Icon(
                                                imageVector = YtmIcons.ChevronRight24,
                                                contentDescription = null,
                                                tint = colors.labelTertiary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        if (idx < artistGroups.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(start = 80.dp),
                                                thickness = 0.5.dp,
                                                color = colors.separator
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Recently played history in default Overview
                if (activeFilter == null) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = layout.maxReadableWidth)
                                .padding(horizontal = hPad, vertical = 12.dp)
                        ) {
                            Text(
                                text = "Recently Played",
                                style = type.title2,
                                color = colors.labelPrimary
                            )
                        }
                    }

                    if (displayedHistory.isEmpty()) {
                        item {
                            EmptyLibraryNotice(
                                text = "No listening history yet. Play any track from Home or Explore to build your library.",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = layout.maxReadableWidth)
                                    .padding(horizontal = hPad)
                            )
                        }
                    } else {
                        item {
                            TrackCollectionAdaptiveList(
                                tracks = displayedHistory,
                                likedIds = likedIds,
                                columns = layout.chartColumns,
                                horizontalPadding = hPad,
                                maxWidth = layout.maxReadableWidth
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            title = "New Playlist",
            confirmLabel = "Create",
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { trimmed ->
                if (trimmed.isNotEmpty()) {
                    val created = PlaylistManager.createPlaylist(trimmed)
                    showCreatePlaylistDialog = false
                    Toast.makeText(context, "Created '${created.name}'", Toast.LENGTH_SHORT).show()
                    onPlaylistClick(created.id, created.name, created.coverUrl, "Your Playlist")
                }
            }
        )
    }

    val targetDelete = playlistPendingDelete
    if (targetDelete != null) {
        AlertDialog(
            onDismissRequest = { playlistPendingDelete = null },
            containerColor = colors.bgElevated,
            titleContentColor = colors.labelPrimary,
            textContentColor = colors.labelSecondary,
            title = {
                Text(
                    text = "Delete \"${targetDelete.name}\"?",
                    style = type.title3,
                    color = colors.labelPrimary
                )
            },
            text = {
                Text(
                    text = "This playlist will be removed from your library. Downloaded songs stay on your device.",
                    style = type.subhead,
                    color = colors.labelSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        PlaylistManager.deletePlaylist(targetDelete.id)
                        Toast.makeText(context, "Deleted '${targetDelete.name}'", Toast.LENGTH_SHORT).show()
                        playlistPendingDelete = null
                    }
                ) {
                    Text("Delete", color = colors.signalRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { playlistPendingDelete = null }) {
                    Text("Cancel", color = colors.labelSecondary)
                }
            }
        )
    }
}

@Composable
private fun TrackCollectionAdaptiveList(
    tracks: List<Track>,
    likedIds: Set<String>,
    columns: Int,
    horizontalPadding: Dp,
    maxWidth: Dp
) {
    val colors = AppleTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = maxWidth)
            .padding(horizontal = horizontalPadding)
    ) {
        if (columns <= 1) {
            AppleGroupCard {
                tracks.forEachIndexed { idx, track ->
                    TrackListItem(
                        track = track,
                        onTrackClick = { PlayerManager.playTrack(track, tracks) },
                        isLiked = likedIds.contains(track.id),
                        onLikeClick = { PlayerManager.toggleLike(track.id) }
                    )
                    if (idx < tracks.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 76.dp, end = 12.dp),
                            thickness = 0.5.dp,
                            color = colors.separator
                        )
                    }
                }
            }
        } else {
            val splitIndex = remember(tracks) { (tracks.size + 1) / 2 }
            val leftTracks = tracks.take(splitIndex)
            val rightTracks = tracks.drop(splitIndex)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                listOf(leftTracks, rightTracks).forEach { colTracks ->
                    if (colTracks.isNotEmpty()) {
                        AppleGroupCard(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            colTracks.forEachIndexed { idx, track ->
                                TrackListItem(
                                    track = track,
                                    onTrackClick = { PlayerManager.playTrack(track, tracks) },
                                    isLiked = likedIds.contains(track.id),
                                    onLikeClick = { PlayerManager.toggleLike(track.id) }
                                )
                                if (idx < colTracks.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 72.dp, end = 12.dp),
                                        thickness = 0.5.dp,
                                        color = colors.separator
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryNotice(
    text: String,
    modifier: Modifier = Modifier
) {
    AppleGroupCard(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = text,
                style = AppleTheme.typography.subhead,
                color = AppleTheme.colors.labelSecondary
            )
        }
    }
}
