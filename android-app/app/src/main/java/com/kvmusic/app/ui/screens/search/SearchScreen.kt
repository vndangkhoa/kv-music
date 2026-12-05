package com.kvmusic.app.ui.screens.search

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvmusic.app.data.model.AlbumHit
import com.kvmusic.app.data.model.ArtistHit
import com.kvmusic.app.data.model.PlaylistHit
import com.kvmusic.app.data.model.Track
import com.kvmusic.app.data.repository.MusicRepository
import com.kvmusic.app.player.AudioCacheManager
import com.kvmusic.app.player.PlayerManager
import com.kvmusic.app.ui.components.AppleFilterChip
import com.kvmusic.app.ui.components.AppleGroupCard
import com.kvmusic.app.ui.components.AppleSectionHeader
import com.kvmusic.app.ui.components.TrackCardSquare
import com.kvmusic.app.ui.components.TrackListItem
import com.kvmusic.app.ui.components.YtmIcons
import com.kvmusic.app.ui.components.applePointerHover
import com.kvmusic.app.ui.theme.AppleTheme
import com.kvmusic.app.ui.theme.LocalAdaptiveLayout
import com.kvmusic.app.ui.theme.WindowTier
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class ExploreMoodTile(
    val label: String,
    val query: String,
    val stripeColor: Color
)

private val exploreMoodTiles = listOf(
    ExploreMoodTile("Energize", "Energize music", Color(0xFFD93E00)),
    ExploreMoodTile("Relax", "Relax chill music", Color(0xFF0A84FF)),
    ExploreMoodTile("Workout", "Workout gym hits", Color(0xFF30D158)),
    ExploreMoodTile("Commute", "Commute drive mix", Color(0xFFFF9F0A)),
    ExploreMoodTile("Focus", "Focus study lofi", Color(0xFFBF5AF2)),
    ExploreMoodTile("V-Pop", "V-Pop Hits", Color(0xFFFF453A)),
    ExploreMoodTile("Hip-Hop", "Hip Hop Rap", Color(0xFFFF6422)),
    ExploreMoodTile("Dance & EDM", "EDM Dance", Color(0xFF32ADE6)),
    ExploreMoodTile("R&B", "R&B Soul", Color(0xFFFF375F)),
    ExploreMoodTile("Romance", "Romantic love songs", Color(0xFF5E5CE6))
)

private data class ExploreRegionOption(
    val code: String,
    val queryPrefix: String
)

private val exploreRegions = listOf(
    ExploreRegionOption("VN", "V-Pop Top Hits"),
    ExploreRegionOption("US", "Billboard Top Hits"),
    ExploreRegionOption("KR", "K-Pop Top Hits"),
    ExploreRegionOption("JP", "J-Pop Anime Hits"),
    ExploreRegionOption("GB", "UK Top Charts")
)

private val searchFilterTabs = listOf("All", "Songs", "Videos", "Albums", "Artists", "Playlists")

@Composable
fun SearchScreen(
    musicRepo: MusicRepository,
    onArtistClick: (name: String, avatarUrl: String, subtitle: String) -> Unit = { _, _, _ -> },
    onAlbumClick: (id: String, title: String, coverUrl: String, subtitle: String) -> Unit = { _, _, _, _ -> },
    onPlaylistClick: (id: String, title: String, coverUrl: String, subtitle: String) -> Unit = { _, _, _, _ -> },
    topContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val layout = LocalAdaptiveLayout.current
    val hPad = layout.horizontalPadding

    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val coroutineScope = rememberCoroutineScope()
    val exploreListState = rememberLazyListState()

    var isSearchActive by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var activeFilterTab by remember { mutableStateOf("All") }
    var selectedRegion by remember { mutableStateOf(exploreRegions.first()) }

    var songs by remember { mutableStateOf<List<Track>>(emptyList()) }
    var albums by remember { mutableStateOf<List<AlbumHit>>(emptyList()) }
    var playlists by remember { mutableStateOf<List<PlaylistHit>>(emptyList()) }
    var artists by remember { mutableStateOf<List<ArtistHit>>(emptyList()) }

    var preSearchSongs by remember { mutableStateOf<List<Track>>(emptyList()) }
    var preSearchAlbums by remember { mutableStateOf<List<AlbumHit>>(emptyList()) }
    var preSearchNewReleases by remember { mutableStateOf<List<Track>>(emptyList()) }

    var recentSearches by remember { mutableStateOf(listOf("Lofi Chill", "V-Pop 2026", "HNGLE", "EDM Dance")) }
    var isLoading by remember { mutableStateOf(false) }
    var isExploreLoading by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }

    val likedIds by PlayerManager.likedTrackIds.collectAsState()

    fun loadExploreContentForRegion(region: ExploreRegionOption) {
        coroutineScope.launch {
            isExploreLoading = true
            val chartsRes = musicRepo.getCharts(region.code, "trending")
            if (chartsRes.isSuccess) {
                preSearchSongs = chartsRes.getOrDefault(emptyList())
            }
            val newRelRes = musicRepo.getNewReleases(region.code)
            if (newRelRes.isSuccess) {
                preSearchNewReleases = newRelRes.getOrDefault(emptyList())
            }
            val exploreRes = musicRepo.universalSearch(region.queryPrefix)
            if (exploreRes.isSuccess) {
                val data = exploreRes.getOrNull()
                if (data != null) {
                    preSearchAlbums = data.albums
                }
            }
            isExploreLoading = false
        }
    }

    LaunchedEffect(selectedRegion) {
        loadExploreContentForRegion(selectedRegion)
    }

    LaunchedEffect(songs) {
        if (songs.isNotEmpty()) {
            AudioCacheManager.preloadTracks(context, songs, maxCount = 3)
        }
    }

    LaunchedEffect(preSearchSongs) {
        if (preSearchSongs.isNotEmpty()) {
            AudioCacheManager.preloadTracks(context, preSearchSongs, maxCount = 2)
        }
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive && query.isEmpty()) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    fun performSearch(
        rawQuery: String,
        dismissKeyboard: Boolean = true,
        saveRecent: Boolean = true,
        debounceMs: Long = 0L
    ) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            searchJob?.cancel()
            isLoading = false
            return
        }
        if (dismissKeyboard) {
            focusManager.clearFocus()
        }
        searchJob?.cancel()
        searchJob = coroutineScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            if (dismissKeyboard || (songs.isEmpty() && albums.isEmpty() && playlists.isEmpty() && artists.isEmpty())) {
                isLoading = true
            }
            try {
                val res = musicRepo.universalSearch(trimmed)
                if (res.isSuccess) {
                    val data = res.getOrNull()
                    if (data != null) {
                        songs = data.songs
                        albums = data.albums
                        playlists = data.playlists
                        artists = data.artists
                    }
                } else {
                    val trackRes = musicRepo.search(trimmed)
                    if (trackRes.isSuccess) {
                        songs = trackRes.getOrDefault(emptyList())
                    }
                }
                if (saveRecent) {
                    recentSearches = (listOf(trimmed) + recentSearches.filterNot { it.equals(trimmed, ignoreCase = true) }).take(8)
                }
            } finally {
                isLoading = false
            }
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                isSearchActive = true
                query = spoken
                performSearch(spoken, dismissKeyboard = true, saveRecent = true)
            }
        }
    }

    fun startVoiceSearch() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Search songs, artists, podcasts")
        }
        try {
            voiceLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "Voice search unavailable on this device", Toast.LENGTH_SHORT).show()
        }
    }

    fun exitActiveSearch() {
        searchJob?.cancel()
        focusManager.clearFocus()
        isLoading = false
        isSearchActive = false
        query = ""
        songs = emptyList()
        albums = emptyList()
        playlists = emptyList()
        artists = emptyList()
    }

    val showingSearchMode = isSearchActive || query.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
    ) {
        if (!showingSearchMode) {
            LazyColumn(
                state = exploreListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = topContentPadding,
                    bottom = layout.bottomContentOverlayPadding
                ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 0: Explore Top Header + Apple Search Pill
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = layout.maxReadableWidth)
                            .then(if (!layout.useDesktopTopBar) Modifier.statusBarsPadding() else Modifier)
                            .padding(horizontal = hPad, vertical = 12.dp)
                    ) {
                        Text(
                            text = "Explore",
                            style = type.largeTitle,
                            color = colors.labelPrimary
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.bgTertiary)
                                .border(0.5.dp, colors.separator, RoundedCornerShape(14.dp))
                                .applePointerHover(RoundedCornerShape(14.dp))
                                .clickable { isSearchActive = true }
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = YtmIcons.SearchOutline,
                                contentDescription = "Search",
                                tint = colors.labelSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Artists, songs, albums, and more",
                                style = type.callout,
                                color = colors.labelTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { startVoiceSearch() },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = YtmIcons.Mic24,
                                    contentDescription = "Voice search",
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // 1: Quick Navigation Shortcut Buttons
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = layout.maxReadableWidth)
                            .padding(horizontal = hPad, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ExploreQuickActionCard(
                            label = "New Releases",
                            icon = YtmIcons.Album24,
                            onClick = { coroutineScope.launch { exploreListState.animateScrollToItem(4) } },
                            modifier = Modifier.weight(1f)
                        )
                        ExploreQuickActionCard(
                            label = "Charts",
                            icon = YtmIcons.Spark24,
                            onClick = {
                                coroutineScope.launch {
                                    exploreListState.animateScrollToItem(if (preSearchSongs.isNotEmpty()) 6 else 5)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ExploreQuickActionCard(
                            label = "Moods",
                            icon = YtmIcons.Mix24,
                            onClick = { coroutineScope.launch { exploreListState.animateScrollToItem(5) } },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 2: Region Filter Chips
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = layout.maxReadableWidth)
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = hPad, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(exploreRegions) { region ->
                                AppleFilterChip(
                                    label = region.code,
                                    selected = selectedRegion.code == region.code,
                                    onClick = { selectedRegion = region }
                                )
                            }
                        }
                    }
                }

                // 3: Recent Searches
                item {
                    if (recentSearches.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = layout.maxReadableWidth)
                                .padding(horizontal = hPad, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "RECENT SEARCHES",
                                    style = type.caption2,
                                    color = colors.labelTertiary
                                )
                                Text(
                                    text = "Clear",
                                    style = type.footnote,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { recentSearches = emptyList() }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            AppleGroupCard {
                                recentSearches.forEachIndexed { idx, itemQuery ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .applePointerHover(RoundedCornerShape(0.dp))
                                            .clickable {
                                                isSearchActive = true
                                                query = itemQuery
                                                performSearch(itemQuery, dismissKeyboard = true, saveRecent = true)
                                            }
                                            .padding(start = 14.dp, end = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = YtmIcons.SearchOutline,
                                            contentDescription = null,
                                            tint = colors.labelTertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = itemQuery,
                                            style = type.body,
                                            color = colors.labelPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { recentSearches = recentSearches - itemQuery },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = YtmIcons.CloseX24,
                                                contentDescription = "Remove search",
                                                tint = colors.labelTertiary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (idx < recentSearches.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 44.dp),
                                            thickness = 0.5.dp,
                                            color = colors.separator
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4: New Albums & Singles
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = layout.maxReadableWidth)
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(14.dp))
                            AppleSectionHeader(
                                title = "New Albums & Singles",
                                modifier = Modifier.padding(horizontal = hPad, vertical = 10.dp)
                            )

                            val albumTracks = remember(preSearchAlbums, preSearchNewReleases) {
                                if (preSearchAlbums.isNotEmpty()) {
                                    preSearchAlbums.map { album ->
                                        Track(
                                            id = album.id,
                                            title = album.title,
                                            artist = if (album.year.isNotBlank()) "Album • ${album.artist}" else album.artist,
                                            coverUrl = album.coverUrl
                                        ) to album
                                    }
                                } else {
                                    preSearchNewReleases.map { it to null }
                                }
                            }

                            if (isExploreLoading && albumTracks.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = colors.accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            } else if (layout.tier == WindowTier.COMPACT) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = hPad),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(albumTracks) { (track, album) ->
                                        TrackCardSquare(
                                            track = track,
                                            onClick = {
                                                if (album != null) {
                                                    onAlbumClick(album.id, album.title, album.coverUrl, album.artist)
                                                } else {
                                                    PlayerManager.playTrack(track, preSearchNewReleases)
                                                }
                                            }
                                        )
                                    }
                                }
                            } else {
                                val cols = layout.gridColumns
                                val rows = remember(albumTracks, cols) { albumTracks.take(cols * 2).chunked(cols) }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    rows.forEach { rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            rowItems.forEach { (track, album) ->
                                                TrackCardSquare(
                                                    track = track,
                                                    onClick = {
                                                        if (album != null) {
                                                            onAlbumClick(album.id, album.title, album.coverUrl, album.artist)
                                                        } else {
                                                            PlayerManager.playTrack(track, preSearchNewReleases)
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            repeat((cols - rowItems.size).coerceAtLeast(0)) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5: Moods & Genres Grid
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = layout.maxReadableWidth)
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(22.dp))
                            AppleSectionHeader(
                                title = "Moods & Genres",
                                modifier = Modifier.padding(horizontal = hPad, vertical = 10.dp)
                            )

                            val cols = layout.moodGridColumns
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = hPad),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                exploreMoodTiles.chunked(cols).forEach { rowTiles ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowTiles.forEach { tile ->
                                            Surface(
                                                onClick = {
                                                    isSearchActive = true
                                                    query = tile.label
                                                    activeFilterTab = "All"
                                                    performSearch(tile.query, dismissKeyboard = true, saveRecent = true)
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = colors.bgSecondary,
                                                border = BorderStroke(0.5.dp, colors.separator),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 52.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxSize(),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(6.dp)
                                                            .height(52.dp)
                                                            .background(tile.stripeColor)
                                                    )
                                                    Text(
                                                        text = tile.label,
                                                        style = type.subhead,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = colors.labelPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 12.dp)
                                                    )
                                                }
                                            }
                                        }
                                        repeat((cols - rowTiles.size).coerceAtLeast(0)) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 6: Trending in Region
                if (preSearchSongs.isNotEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = layout.maxReadableWidth)
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(24.dp))
                                AppleSectionHeader(
                                    title = "Trending in ${selectedRegion.code}",
                                    modifier = Modifier.padding(horizontal = hPad, vertical = 10.dp)
                                )

                                val trendingSlice = preSearchSongs.take(16)
                                if (layout.chartColumns == 1) {
                                    AppleGroupCard(
                                        modifier = Modifier.padding(horizontal = hPad)
                                    ) {
                                        trendingSlice.forEachIndexed { index, track ->
                                            TrackListItem(
                                                track = track,
                                                rankNumber = index + 1,
                                                onTrackClick = { PlayerManager.playTrack(track, trendingSlice) },
                                                isLiked = likedIds.contains(track.id),
                                                onLikeClick = { PlayerManager.toggleLike(track.id) }
                                            )
                                            if (index < trendingSlice.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(start = 96.dp, end = 12.dp),
                                                    thickness = 0.5.dp,
                                                    color = colors.separator
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    val splitIndex = remember(trendingSlice) { (trendingSlice.size + 1) / 2 }
                                    val leftTrending = trendingSlice.take(splitIndex)
                                    val rightTrending = trendingSlice.drop(splitIndex)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        listOf(0 to leftTrending, splitIndex to rightTrending).forEach { (startIdx, colTracks) ->
                                            if (colTracks.isNotEmpty()) {
                                                AppleGroupCard(
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(16.dp)
                                                ) {
                                                    colTracks.forEachIndexed { idx, track ->
                                                        TrackListItem(
                                                            track = track,
                                                            rankNumber = startIdx + idx + 1,
                                                            onTrackClick = { PlayerManager.playTrack(track, trendingSlice) },
                                                            isLiked = likedIds.contains(track.id),
                                                            onLikeClick = { PlayerManager.toggleLike(track.id) }
                                                        )
                                                        if (idx < colTracks.lastIndex) {
                                                            HorizontalDivider(
                                                                modifier = Modifier.padding(start = 94.dp, end = 12.dp),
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
                    }
                }
            }
        } else {
            // ACTIVE SEARCH STATE
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.bgSecondary)
                    .then(if (!layout.useDesktopTopBar) Modifier.statusBarsPadding() else Modifier)
                    .padding(top = topContentPadding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { exitActiveSearch() },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = YtmIcons.ArrowLeft24,
                            contentDescription = "Back",
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.bgTertiary)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Artists, songs, albums...",
                                    style = type.body,
                                    color = colors.labelTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { next ->
                                    query = next
                                    val trimmed = next.trim()
                                    if (trimmed.length >= 2) {
                                        performSearch(next, dismissKeyboard = false, saveRecent = false, debounceMs = 350L)
                                    } else {
                                        searchJob?.cancel()
                                        isLoading = false
                                        if (trimmed.isEmpty()) {
                                            songs = emptyList()
                                            albums = emptyList()
                                            playlists = emptyList()
                                            artists = emptyList()
                                        }
                                    }
                                },
                                singleLine = true,
                                textStyle = type.body.copy(color = colors.labelPrimary),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = { performSearch(query, dismissKeyboard = true, saveRecent = true) }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                            )
                        }
                        if (query.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    searchJob?.cancel()
                                    isLoading = false
                                    query = ""
                                    songs = emptyList()
                                    albums = emptyList()
                                    playlists = emptyList()
                                    artists = emptyList()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = YtmIcons.CloseX24,
                                    contentDescription = "Clear search",
                                    tint = colors.labelSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { startVoiceSearch() },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = YtmIcons.Mic24,
                            contentDescription = "Voice search",
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
            }

            if (query.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(searchFilterTabs) { tab ->
                        AppleFilterChip(
                            label = tab,
                            selected = activeFilterTab == tab,
                            onClick = { activeFilterTab = tab }
                        )
                    }
                }
            }

            if (query.isEmpty()) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = hPad,
                        vertical = 12.dp
                    )
                ) {
                    if (recentSearches.isNotEmpty()) {
                        item {
                            AppleGroupCard {
                                recentSearches.forEachIndexed { idx, itemQuery ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .clickable {
                                                query = itemQuery
                                                performSearch(itemQuery, dismissKeyboard = true, saveRecent = true)
                                            }
                                            .padding(start = 14.dp, end = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = YtmIcons.SearchOutline,
                                            contentDescription = null,
                                            tint = colors.labelTertiary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = itemQuery,
                                            style = type.body,
                                            color = colors.labelPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = { recentSearches = recentSearches - itemQuery },
                                            modifier = Modifier.size(44.dp)
                                        ) {
                                            Icon(
                                                imageVector = YtmIcons.CloseX24,
                                                contentDescription = "Remove",
                                                tint = colors.labelTertiary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    if (idx < recentSearches.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 44.dp),
                                            thickness = 0.5.dp,
                                            color = colors.separator
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(32.dp)
                    )
                }
            } else {
                val showArtists = (activeFilterTab == "All" || activeFilterTab == "Artists") && artists.isNotEmpty()
                val showSongs = (activeFilterTab == "All" || activeFilterTab == "Songs" || activeFilterTab == "Videos") && songs.isNotEmpty()
                val showAlbums = (activeFilterTab == "All" || activeFilterTab == "Albums") && albums.isNotEmpty()
                val showPlaylists = (activeFilterTab == "All" || activeFilterTab == "Playlists") && playlists.isNotEmpty()

                if (!showArtists && !showSongs && !showAlbums && !showPlaylists) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No results found for \"$query\"",
                            style = type.body,
                            color = colors.labelSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = layout.bottomContentOverlayPadding),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (showArtists) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = layout.maxReadableWidth)
                                        .padding(horizontal = hPad, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "Artists",
                                        style = type.title2,
                                        color = colors.labelPrimary,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                    val visibleArtists = if (activeFilterTab == "All") artists.take(4) else artists
                                    AppleGroupCard {
                                        visibleArtists.forEachIndexed { idx, artist ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .applePointerHover(RoundedCornerShape(0.dp))
                                                    .clickable {
                                                        onArtistClick(artist.name, artist.displayPhoto, artist.displayFollowers)
                                                    }
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                AsyncImage(
                                                    model = artist.displayPhoto,
                                                    contentDescription = artist.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(52.dp)
                                                        .clip(CircleShape)
                                                        .background(colors.bgTertiary)
                                                )
                                                Spacer(modifier = Modifier.width(14.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = artist.name,
                                                        style = type.callout,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = colors.labelPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = "Artist • ${artist.displayFollowers}",
                                                        style = type.footnote,
                                                        color = colors.labelSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Icon(
                                                    imageVector = YtmIcons.ChevronRight24,
                                                    contentDescription = null,
                                                    tint = colors.labelTertiary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            if (idx < visibleArtists.lastIndex) {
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

                        if (showSongs) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = layout.maxReadableWidth)
                                        .padding(horizontal = hPad, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = if (activeFilterTab == "Videos") "Videos" else "Songs",
                                        style = type.title2,
                                        color = colors.labelPrimary,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                    AppleGroupCard {
                                        songs.forEachIndexed { idx, track ->
                                            TrackListItem(
                                                track = track,
                                                onTrackClick = { PlayerManager.playTrack(track, songs) },
                                                isLiked = likedIds.contains(track.id),
                                                onLikeClick = { PlayerManager.toggleLike(track.id) }
                                            )
                                            if (idx < songs.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(start = 76.dp, end = 12.dp),
                                                    thickness = 0.5.dp,
                                                    color = colors.separator
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (showAlbums) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = layout.maxReadableWidth)
                                        .padding(vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "Albums",
                                        style = type.title2,
                                        color = colors.labelPrimary,
                                        modifier = Modifier.padding(horizontal = hPad, vertical = 8.dp)
                                    )
                                    if (activeFilterTab == "Albums" || layout.tier != WindowTier.COMPACT) {
                                        val cols = if (layout.tier == WindowTier.COMPACT) 2 else layout.gridColumns
                                        val rows = remember(albums, cols) { albums.chunked(cols) }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = hPad),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            rows.forEach { rowAlbums ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    rowAlbums.forEach { album ->
                                                        TrackCardSquare(
                                                            track = Track(
                                                                id = album.id,
                                                                title = album.title,
                                                                artist = album.artist,
                                                                coverUrl = album.coverUrl
                                                            ),
                                                            onClick = {
                                                                onAlbumClick(album.id, album.title, album.coverUrl, album.artist)
                                                            },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    repeat((cols - rowAlbums.size).coerceAtLeast(0)) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = hPad),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            items(albums) { album ->
                                                TrackCardSquare(
                                                    track = Track(
                                                        id = album.id,
                                                        title = album.title,
                                                        artist = album.artist,
                                                        coverUrl = album.coverUrl
                                                    ),
                                                    onClick = {
                                                        onAlbumClick(album.id, album.title, album.coverUrl, album.artist)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (showPlaylists) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = layout.maxReadableWidth)
                                        .padding(vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "Playlists",
                                        style = type.title2,
                                        color = colors.labelPrimary,
                                        modifier = Modifier.padding(horizontal = hPad, vertical = 8.dp)
                                    )
                                    if (activeFilterTab == "Playlists" || layout.tier != WindowTier.COMPACT) {
                                        val cols = if (layout.tier == WindowTier.COMPACT) 2 else layout.gridColumns
                                        val rows = remember(playlists, cols) { playlists.chunked(cols) }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = hPad),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            rows.forEach { rowPlaylists ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    rowPlaylists.forEach { playlist ->
                                                        TrackCardSquare(
                                                            track = Track(
                                                                id = playlist.id,
                                                                title = playlist.title,
                                                                artist = playlist.author.ifBlank { "Playlist" },
                                                                coverUrl = playlist.coverUrl
                                                            ),
                                                            onClick = {
                                                                onPlaylistClick(
                                                                    playlist.id,
                                                                    playlist.title,
                                                                    playlist.coverUrl,
                                                                    playlist.author.ifBlank { "Playlist" }
                                                                )
                                                            },
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                    repeat((cols - rowPlaylists.size).coerceAtLeast(0)) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = hPad),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            items(playlists) { playlist ->
                                                TrackCardSquare(
                                                    track = Track(
                                                        id = playlist.id,
                                                        title = playlist.title,
                                                        artist = playlist.author.ifBlank { "Playlist" },
                                                        coverUrl = playlist.coverUrl
                                                    ),
                                                    onClick = {
                                                        onPlaylistClick(
                                                            playlist.id,
                                                            playlist.title,
                                                            playlist.coverUrl,
                                                            playlist.author.ifBlank { "Playlist" }
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreQuickActionCard(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = colors.bgSecondary,
        border = BorderStroke(0.5.dp, colors.separator),
        modifier = modifier.heightIn(min = 56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = type.footnote,
                fontWeight = FontWeight.SemiBold,
                color = colors.labelPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
