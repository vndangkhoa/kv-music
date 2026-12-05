package com.kvmusic.app.ui.screens.detail

import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvmusic.app.data.model.Track
import com.kvmusic.app.data.repository.MusicRepository
import com.kvmusic.app.data.repository.PlaylistManager
import com.kvmusic.app.data.repository.UserPlaylist
import com.kvmusic.app.player.AudioCacheManager
import com.kvmusic.app.player.PlayerManager
import com.kvmusic.app.ui.components.AppleCircleIconButton
import com.kvmusic.app.ui.components.AppleGroupCard
import com.kvmusic.app.ui.components.CreatePlaylistDialog
import com.kvmusic.app.ui.components.TrackListItem
import com.kvmusic.app.ui.components.YtmIcons
import com.kvmusic.app.ui.theme.AppleTheme
import com.kvmusic.app.ui.theme.LocalAdaptiveLayout
import com.kvmusic.app.ui.theme.WindowTier
import kotlinx.coroutines.launch

@Composable
fun DetailScreen(
    id: String,
    title: String,
    coverUrl: String,
    subtitle: String,
    type: String,
    musicRepo: MusicRepository,
    onBack: () -> Unit,
    topContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = AppleTheme.colors
    val typo = AppleTheme.typography
    val layout = LocalAdaptiveLayout.current
    val coroutineScope = rememberCoroutineScope()

    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var showInlineSearch by remember { mutableStateOf(false) }
    var filterQuery by remember { mutableStateOf("") }
    var showOverflowMenu by remember { mutableStateOf(false) }

    var showAddSongsPanel by remember(id) { mutableStateOf(false) }
    var addSongQuery by remember(id) { mutableStateOf("") }
    var addSongResults by remember(id) { mutableStateOf<List<Track>>(emptyList()) }
    var isSearchingAddSongs by remember(id) { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val likedIds by PlayerManager.likedTrackIds.collectAsState()
    val downloadedIds by PlayerManager.downloadedTrackIds.collectAsState()
    val localPlaylists by PlaylistManager.playlists.collectAsState()
    val localPlaylist = remember(localPlaylists, id) { localPlaylists.firstOrNull { it.id == id } }

    val displayTitle = localPlaylist?.name ?: title
    val displayCover = localPlaylist?.coverUrl?.takeIf { it.isNotBlank() }
        ?: localPlaylist?.tracks?.firstOrNull()?.coverUrl?.takeIf { it.isNotBlank() }
        ?: coverUrl

    LaunchedEffect(id, title, type, localPlaylist) {
        if (localPlaylist != null) {
            tracks = localPlaylist.tracks
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        val query = title.ifEmpty { id }
        val res = musicRepo.search(query)
        val found = if (res.isSuccess) res.getOrDefault(emptyList()) else emptyList()
        tracks = if (found.isNotEmpty()) {
            found
        } else {
            musicRepo.universalSearch(query).getOrNull()?.songs ?: emptyList()
        }
        if (tracks.isNotEmpty()) {
            AudioCacheManager.preloadTracks(context, tracks, maxCount = 3)
        }
        isLoading = false
    }

    val filteredTracks = remember(tracks, filterQuery) {
        if (filterQuery.isBlank()) tracks
        else {
            val q = filterQuery.trim()
            tracks.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true)
            }
        }
    }

    val isArtist = localPlaylist == null && type.equals("artist", ignoreCase = true)
    val typeLabel = when {
        localPlaylist != null -> "Your Playlist"
        isArtist -> "Artist"
        type.equals("album", ignoreCase = true) -> "Album"
        else -> "Playlist"
    }
    val headerSubtitle = remember(typeLabel, subtitle, tracks.size) {
        if (subtitle.isNotBlank() && isArtist) {
            "$typeLabel • $subtitle • ${tracks.size} songs"
        } else {
            "$typeLabel • ${tracks.size} ${if (tracks.size == 1) "song" else "songs"}"
        }
    }
    val allDownloaded = tracks.isNotEmpty() && tracks.all { downloadedIds.contains(it.id) }

    fun shareEntity() {
        val shareUrl = "https://sp.khoavo.myds.me/track/$id"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, "Check out '$displayTitle' on KV Music:\n$shareUrl")
            setType("text/plain")
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share $typeLabel"))
    }

    fun saveToLibraryPlaylist() {
        val saved = PlaylistManager.saveExternalPlaylist(
            id = id,
            name = title,
            coverUrl = coverUrl,
            tracks = tracks
        )
        Toast.makeText(context, "Saved '${saved.name}' to Library", Toast.LENGTH_SHORT).show()
    }

    fun searchSongsToAdd() {
        val q = addSongQuery.trim()
        if (q.isEmpty() || isSearchingAddSongs) return
        coroutineScope.launch {
            isSearchingAddSongs = true
            val res = musicRepo.search(q)
            val songs = res.getOrDefault(emptyList())
            addSongResults = if (songs.isNotEmpty()) {
                songs.take(15)
            } else {
                musicRepo.universalSearch(q).getOrNull()?.songs?.take(15) ?: emptyList()
            }
            isSearchingAddSongs = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
    ) {
        if (isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!layout.useDesktopTopBar) Modifier.statusBarsPadding() else Modifier)
                    .padding(top = topContentPadding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppleCircleIconButton(
                        icon = YtmIcons.ArrowLeft24,
                        contentDescription = "Back",
                        onClick = onBack
                    )
                }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accent, strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
                }
            }
        } else if (layout.useSplitDetail) {
            // TWO-PANE SPLIT VIEW FOR FOLDABLE / TABLET / DESKTOP (`split-views.md`)
            val heroWidth = when (layout.tier) {
                WindowTier.DESKTOP -> 340.dp
                WindowTier.EXPANDED -> 300.dp
                else -> 264.dp
            }
            val heroArtSize = when (layout.tier) {
                WindowTier.DESKTOP -> 208.dp
                WindowTier.EXPANDED -> 188.dp
                else -> 160.dp
            }
            val paneSpacing = if (layout.tier == WindowTier.MEDIUM) 18.dp else 24.dp
            val heroInnerPadding = if (layout.tier == WindowTier.MEDIUM) 16.dp else 20.dp

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!layout.useDesktopTopBar) Modifier.statusBarsPadding() else Modifier)
                    .padding(top = topContentPadding)
                    .padding(horizontal = layout.horizontalPadding, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(paneSpacing)
            ) {
                // Leading sticky hero pane
                Box(
                    modifier = Modifier
                        .width(heroWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.bgSecondary)
                        .border(0.5.dp, colors.separator, RoundedCornerShape(24.dp))
                ) {
                    if (displayCover.isNotBlank()) {
                        AsyncImage(
                            model = displayCover,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .alpha(if (colors.isDark) 0.28f else 0.16f)
                                .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(40.dp) else Modifier)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(270.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, colors.bgSecondary)
                                    )
                                )
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = heroInnerPadding,
                                end = heroInnerPadding,
                                top = heroInnerPadding,
                                bottom = layout.bottomContentOverlayPadding
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppleCircleIconButton(
                                icon = YtmIcons.ArrowLeft24,
                                contentDescription = "Back",
                                onClick = onBack
                            )
                            Box {
                                AppleCircleIconButton(
                                    icon = YtmIcons.OverflowVertical24,
                                    contentDescription = "More options",
                                    onClick = { showOverflowMenu = true }
                                )
                                DetailOverflowDropdown(
                                    expanded = showOverflowMenu,
                                    onDismiss = { showOverflowMenu = false },
                                    tracks = tracks,
                                    localPlaylist = localPlaylist,
                                    showAddSongsPanel = showAddSongsPanel,
                                    onToggleAddSongs = { showAddSongsPanel = !showAddSongsPanel },
                                    onRename = { showRenameDialog = true },
                                    onDelete = { showDeleteConfirm = true },
                                    onSaveToLibrary = { saveToLibraryPlaylist() },
                                    onShare = { shareEntity() }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        DetailArtworkBox(
                            coverUrl = displayCover,
                            title = displayTitle,
                            isArtist = isArtist,
                            size = heroArtSize
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Text(
                            text = displayTitle,
                            style = typo.title2,
                            color = colors.labelPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = headerSubtitle,
                            style = typo.footnote,
                            color = colors.labelSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        DetailPlayShufflePills(
                            onPlay = { tracks.firstOrNull()?.let { PlayerManager.playTrack(it, tracks) } },
                            onShuffle = {
                                val shuffled = tracks.shuffled()
                                shuffled.firstOrNull()?.let { PlayerManager.playTrack(it, shuffled) }
                            }
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        DetailSecondaryIconRow(
                            allDownloaded = allDownloaded,
                            isLocalPlaylist = localPlaylist != null,
                            onDownload = { if (tracks.isNotEmpty()) PlayerManager.downloadTracks(context, tracks) },
                            onAddOrSave = {
                                if (localPlaylist != null) showAddSongsPanel = !showAddSongsPanel else saveToLibraryPlaylist()
                            },
                            onShare = { shareEntity() }
                        )
                    }
                }

                // Trailing scrollable tracklist pane
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = layout.bottomContentOverlayPadding)
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Tracks",
                                style = typo.title2,
                                color = colors.labelPrimary
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            DetailFilterPill(
                                query = filterQuery,
                                onQueryChange = { filterQuery = it },
                                placeholder = "Filter in $displayTitle",
                                modifier = Modifier
                                    .widthIn(min = 148.dp, max = 240.dp)
                                    .weight(1.4f, fill = false)
                            )
                        }
                    }

                    if (localPlaylist != null && (showAddSongsPanel || tracks.isEmpty())) {
                        item {
                            AddSongsPanel(
                                localPlaylist = localPlaylist,
                                showDoneButton = tracks.isNotEmpty(),
                                addSongQuery = addSongQuery,
                                onAddSongQueryChange = { addSongQuery = it },
                                onSearch = { searchSongsToAdd() },
                                isSearching = isSearchingAddSongs,
                                results = addSongResults,
                                onDone = { showAddSongsPanel = false }
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                        }
                    }

                    if (filteredTracks.isEmpty()) {
                        item {
                            AppleGroupCard {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = when {
                                            filterQuery.isNotBlank() -> "No matching tracks"
                                            localPlaylist != null -> "Search above to add songs to this playlist."
                                            else -> "No tracks found"
                                        },
                                        style = typo.subhead,
                                        color = colors.labelSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            AppleGroupCard {
                                filteredTracks.forEachIndexed { index, track ->
                                    TrackListItem(
                                        track = track,
                                        rankNumber = index + 1,
                                        onTrackClick = { PlayerManager.playTrack(track, filteredTracks) },
                                        isLiked = likedIds.contains(track.id),
                                        onLikeClick = { PlayerManager.toggleLike(track.id) },
                                        onRemoveFromPlaylist = localPlaylist?.let { pl ->
                                            {
                                                PlaylistManager.removeTrack(pl.id, track.id)
                                                Toast.makeText(context, "Removed '${track.title}'", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                    if (index < filteredTracks.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 96.dp, end = 12.dp),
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
        } else {
            // COMPACT MOBILE SINGLE-COLUMN DETAIL
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = layout.bottomContentOverlayPadding)
            ) {
                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (displayCover.isNotBlank()) {
                            AsyncImage(
                                model = displayCover,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(420.dp)
                                    .alpha(if (colors.isDark) 0.42f else 0.24f)
                                    .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(42.dp) else Modifier)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(430.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            colors.bgPrimary.copy(alpha = 0.72f),
                                            colors.bgPrimary
                                        )
                                    )
                                )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(top = topContentPadding),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(horizontal = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppleCircleIconButton(
                                    icon = YtmIcons.ArrowLeft24,
                                    contentDescription = "Back",
                                    onClick = onBack
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AppleCircleIconButton(
                                        icon = YtmIcons.SearchOutline,
                                        contentDescription = "Filter tracks",
                                        onClick = {
                                            showInlineSearch = !showInlineSearch
                                            if (!showInlineSearch) filterQuery = ""
                                        }
                                    )
                                    Box {
                                        AppleCircleIconButton(
                                            icon = YtmIcons.OverflowVertical24,
                                            contentDescription = "More options",
                                            onClick = { showOverflowMenu = true }
                                        )
                                        DetailOverflowDropdown(
                                            expanded = showOverflowMenu,
                                            onDismiss = { showOverflowMenu = false },
                                            tracks = tracks,
                                            localPlaylist = localPlaylist,
                                            showAddSongsPanel = showAddSongsPanel,
                                            onToggleAddSongs = { showAddSongsPanel = !showAddSongsPanel },
                                            onRename = { showRenameDialog = true },
                                            onDelete = { showDeleteConfirm = true },
                                            onSaveToLibrary = { saveToLibraryPlaylist() },
                                            onShare = { shareEntity() }
                                        )
                                    }
                                }
                            }

                            if (showInlineSearch) {
                                DetailFilterPill(
                                    query = filterQuery,
                                    onQueryChange = { filterQuery = it },
                                    placeholder = "Search in $displayTitle",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            DetailArtworkBox(
                                coverUrl = displayCover,
                                title = displayTitle,
                                isArtist = isArtist,
                                size = 212.dp
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            Text(
                                text = displayTitle,
                                style = typo.title1,
                                color = colors.labelPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = headerSubtitle,
                                style = typo.subhead,
                                color = colors.labelSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            DetailPlayShufflePills(
                                onPlay = { tracks.firstOrNull()?.let { PlayerManager.playTrack(it, tracks) } },
                                onShuffle = {
                                    val shuffled = tracks.shuffled()
                                    shuffled.firstOrNull()?.let { PlayerManager.playTrack(it, shuffled) }
                                },
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            DetailSecondaryIconRow(
                                allDownloaded = allDownloaded,
                                isLocalPlaylist = localPlaylist != null,
                                onDownload = { if (tracks.isNotEmpty()) PlayerManager.downloadTracks(context, tracks) },
                                onAddOrSave = {
                                    if (localPlaylist != null) showAddSongsPanel = !showAddSongsPanel else saveToLibraryPlaylist()
                                },
                                onShare = { shareEntity() }
                            )

                            Spacer(modifier = Modifier.height(18.dp))
                        }
                    }
                }

                if (localPlaylist != null && (showAddSongsPanel || tracks.isEmpty())) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            AddSongsPanel(
                                localPlaylist = localPlaylist,
                                showDoneButton = tracks.isNotEmpty(),
                                addSongQuery = addSongQuery,
                                onAddSongQueryChange = { addSongQuery = it },
                                onSearch = { searchSongsToAdd() },
                                isSearching = isSearchingAddSongs,
                                results = addSongResults,
                                onDone = { showAddSongsPanel = false }
                            )
                        }
                    }
                }

                if (filteredTracks.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when {
                                    filterQuery.isNotBlank() -> "No matching tracks"
                                    localPlaylist != null -> "Search above to add songs to this playlist."
                                    else -> "No tracks found"
                                },
                                style = typo.subhead,
                                color = colors.labelSecondary
                            )
                        }
                    }
                } else {
                    item {
                        AppleGroupCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                            filteredTracks.forEachIndexed { index, track ->
                                TrackListItem(
                                    track = track,
                                    rankNumber = index + 1,
                                    onTrackClick = { PlayerManager.playTrack(track, filteredTracks) },
                                    isLiked = likedIds.contains(track.id),
                                    onLikeClick = { PlayerManager.toggleLike(track.id) },
                                    onRemoveFromPlaylist = localPlaylist?.let { pl ->
                                        {
                                            PlaylistManager.removeTrack(pl.id, track.id)
                                            Toast.makeText(context, "Removed '${track.title}'", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                                if (index < filteredTracks.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 96.dp, end = 12.dp),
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
    }

    if (showRenameDialog && localPlaylist != null) {
        CreatePlaylistDialog(
            title = "Rename Playlist",
            initialName = localPlaylist.name,
            confirmLabel = "Save",
            onDismiss = { showRenameDialog = false },
            onConfirm = { nextName ->
                PlaylistManager.renamePlaylist(localPlaylist.id, nextName)
                showRenameDialog = false
                Toast.makeText(context, "Renamed to '$nextName'", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showDeleteConfirm && localPlaylist != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.bgElevated,
            titleContentColor = colors.labelPrimary,
            textContentColor = colors.labelSecondary,
            title = { Text("Delete \"${localPlaylist.name}\"?", style = typo.title3, color = colors.labelPrimary) },
            text = {
                Text(
                    "This playlist will be permanently deleted from your library.",
                    style = typo.subhead,
                    color = colors.labelSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        PlaylistManager.deletePlaylist(localPlaylist.id)
                        Toast.makeText(context, "Deleted '${localPlaylist.name}'", Toast.LENGTH_SHORT).show()
                        showDeleteConfirm = false
                        onBack()
                    }
                ) {
                    Text("Delete", color = colors.signalRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = colors.labelSecondary)
                }
            }
        )
    }
}

@Composable
private fun DetailArtworkBox(
    coverUrl: String,
    title: String,
    isArtist: Boolean,
    size: Dp
) {
    val colors = AppleTheme.colors
    val shape = if (isArtist) CircleShape else RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .size(size)
            .shadow(elevation = 20.dp, shape = shape, ambientColor = Color.Black.copy(alpha = 0.3f))
            .clip(shape)
            .background(colors.bgTertiary)
            .border(0.5.dp, colors.separator, shape),
        contentAlignment = Alignment.Center
    ) {
        if (coverUrl.isNotBlank()) {
            AsyncImage(
                model = coverUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = YtmIcons.Mix24,
                contentDescription = title,
                tint = colors.labelTertiary,
                modifier = Modifier.size(64.dp)
            )
        }
    }
}

@Composable
private fun DetailPlayShufflePills(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onPlay,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.accentButtonBg,
                contentColor = colors.accentButtonText
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
        ) {
            Icon(
                imageVector = YtmIcons.Play24,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Play",
                style = type.headline,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false
            )
        }

        Surface(
            onClick = onShuffle,
            color = colors.bgTertiary,
            border = BorderStroke(0.5.dp, colors.separator),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = YtmIcons.Shuffle24,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Shuffle",
                    style = type.headline,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun DetailSecondaryIconRow(
    allDownloaded: Boolean,
    isLocalPlaylist: Boolean,
    onDownload: () -> Unit,
    onAddOrSave: () -> Unit,
    onShare: () -> Unit
) {
    val colors = AppleTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppleCircleIconButton(
            icon = if (allDownloaded) YtmIcons.Downloaded24 else YtmIcons.Download24,
            contentDescription = "Download all",
            tint = if (allDownloaded) colors.signalGreen else colors.labelPrimary,
            onClick = onDownload
        )
        AppleCircleIconButton(
            icon = YtmIcons.PlaylistAdd24,
            contentDescription = if (isLocalPlaylist) "Add songs" else "Save to library",
            onClick = onAddOrSave
        )
        AppleCircleIconButton(
            icon = YtmIcons.Share24,
            contentDescription = "Share",
            onClick = onShare
        )
    }
}

@Composable
private fun DetailFilterPill(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bgTertiary)
            .border(0.5.dp, colors.separator, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = YtmIcons.SearchOutline,
            contentDescription = null,
            tint = colors.labelTertiary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(placeholder, style = type.subhead, color = colors.labelTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = type.subhead.copy(color = colors.labelPrimary),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = YtmIcons.CloseX24,
                    contentDescription = "Clear",
                    tint = colors.labelSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun DetailOverflowDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    tracks: List<Track>,
    localPlaylist: UserPlaylist?,
    showAddSongsPanel: Boolean,
    onToggleAddSongs: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onSaveToLibrary: () -> Unit,
    onShare: () -> Unit
) {
    val colors = AppleTheme.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.background(colors.bgElevated)
    ) {
        DropdownMenuItem(
            text = { Text("Play All", color = colors.labelPrimary) },
            onClick = {
                onDismiss()
                tracks.firstOrNull()?.let { PlayerManager.playTrack(it, tracks) }
            }
        )
        DropdownMenuItem(
            text = { Text("Shuffle Play", color = colors.labelPrimary) },
            onClick = {
                onDismiss()
                val shuffled = tracks.shuffled()
                shuffled.firstOrNull()?.let { PlayerManager.playTrack(it, shuffled) }
            }
        )
        if (localPlaylist != null) {
            DropdownMenuItem(
                text = { Text(if (showAddSongsPanel) "Hide Add Songs" else "Add Songs", color = colors.labelPrimary) },
                onClick = {
                    onDismiss()
                    onToggleAddSongs()
                }
            )
            DropdownMenuItem(
                text = { Text("Rename Playlist", color = colors.labelPrimary) },
                onClick = {
                    onDismiss()
                    onRename()
                }
            )
            DropdownMenuItem(
                text = { Text("Delete Playlist", color = colors.signalRed) },
                onClick = {
                    onDismiss()
                    onDelete()
                }
            )
        } else {
            DropdownMenuItem(
                text = { Text("Save to Library", color = colors.labelPrimary) },
                onClick = {
                    onDismiss()
                    onSaveToLibrary()
                }
            )
        }
        DropdownMenuItem(
            text = { Text("Share", color = colors.labelPrimary) },
            onClick = {
                onDismiss()
                onShare()
            }
        )
    }
}

@Composable
private fun AddSongsPanel(
    localPlaylist: UserPlaylist,
    showDoneButton: Boolean,
    addSongQuery: String,
    onAddSongQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    isSearching: Boolean,
    results: List<Track>,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val colors = AppleTheme.colors
    val type = AppleTheme.typography

    AppleGroupCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Add Songs to Playlist",
                    style = type.headline,
                    color = colors.labelPrimary
                )
                if (showDoneButton) {
                    TextButton(onClick = onDone) {
                        Text("Done", color = colors.accent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.bgTertiary)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = YtmIcons.SearchOutline,
                        contentDescription = null,
                        tint = colors.labelTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (addSongQuery.isEmpty()) {
                            Text("Search songs or artists...", style = type.subhead, color = colors.labelTertiary)
                        }
                        BasicTextField(
                            value = addSongQuery,
                            onValueChange = onAddSongQueryChange,
                            singleLine = true,
                            textStyle = type.subhead.copy(color = colors.labelPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onSearch,
                    enabled = addSongQuery.trim().isNotEmpty() && !isSearching,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accentButtonBg,
                        contentColor = colors.accentButtonText
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 42.dp)
                ) {
                    Text(if (isSearching) "..." else "Search", style = type.footnote, fontWeight = FontWeight.SemiBold)
                }
            }

            if (results.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                results.forEach { candidate ->
                    val alreadyIn = localPlaylist.tracks.any { it.id == candidate.id }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = candidate.coverUrl,
                            contentDescription = candidate.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.bgTertiary)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = candidate.title,
                                style = type.subhead,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = candidate.artist,
                                style = type.footnote,
                                color = colors.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (!alreadyIn) {
                                    PlaylistManager.addTrack(localPlaylist.id, candidate)
                                    Toast.makeText(context, "Added '${candidate.title}'", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !alreadyIn,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (alreadyIn) colors.bgTertiary else colors.accentButtonBg,
                                contentColor = if (alreadyIn) colors.labelTertiary else colors.accentButtonText
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Text(if (alreadyIn) "Added" else "Add", style = type.caption1, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
