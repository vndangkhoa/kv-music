package com.kvmusic.app.ui.screens.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvmusic.app.data.model.ArtistHit
import com.kvmusic.app.data.model.Track
import com.kvmusic.app.data.repository.MusicRepository
import com.kvmusic.app.player.AudioCacheManager
import com.kvmusic.app.player.PlayerManager
import com.kvmusic.app.ui.components.AppleCircleIconButton
import com.kvmusic.app.ui.components.AppleFilterChip
import com.kvmusic.app.ui.components.AppleGroupCard
import com.kvmusic.app.ui.components.AppleSectionHeader
import com.kvmusic.app.ui.components.KvMusicBrandMark
import com.kvmusic.app.ui.components.TrackCardSquare
import com.kvmusic.app.ui.components.TrackListItem
import com.kvmusic.app.ui.components.YtmIcons
import com.kvmusic.app.ui.components.applePointerHover
import com.kvmusic.app.ui.theme.AppleTheme
import com.kvmusic.app.ui.theme.LocalAdaptiveLayout
import com.kvmusic.app.ui.theme.WindowTier
import kotlinx.coroutines.launch

private val homeMoodChips = listOf(
    "Energize",
    "Relax",
    "Workout",
    "Commute",
    "Focus",
    "Podcasts",
    "Romance",
    "Party"
)

private val artistRegions = listOf("VN", "US", "KR", "CN")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    musicRepo: MusicRepository,
    onNavigateSettings: () -> Unit = {},
    onArtistClick: (name: String, avatarUrl: String, subtitle: String) -> Unit = { _, _, _ -> },
    onNavigateSearch: () -> Unit = {},
    topContentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val layout = LocalAdaptiveLayout.current

    var feedTracks by remember { mutableStateOf(musicRepo.getCachedCharts("VN", "trending")) }
    var newReleaseTracks by remember { mutableStateOf(musicRepo.getCachedNewReleases("VN")) }
    var trendingCharts by remember { mutableStateOf(musicRepo.getCachedCharts("VN", "trending")) }
    var topArtists by remember { mutableStateOf(musicRepo.getCachedArtists("vn")) }

    var selectedMood by remember { mutableStateOf<String?>(null) }
    val moodTrackCache = remember { mutableStateMapOf<String, List<Track>>() }
    var isMoodLoading by remember { mutableStateOf(false) }

    var selectedArtistRegion by remember { mutableStateOf("VN") }
    var isArtistsLoading by remember { mutableStateOf(false) }
    var isLoading by remember {
        mutableStateOf(feedTracks.isEmpty() && newReleaseTracks.isEmpty() && trendingCharts.isEmpty())
    }
    var showCastDialog by remember { mutableStateOf(false) }

    val likedIds by PlayerManager.likedTrackIds.collectAsState()
    val listState = rememberLazyListState()
    val quickPicksCarouselState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    fun loadArtistsForRegion(region: String) {
        coroutineScope.launch {
            isArtistsLoading = true
            val res = musicRepo.getArtists(region.lowercase())
            if (res.isSuccess) {
                topArtists = res.getOrDefault(emptyList())
            }
            isArtistsLoading = false
        }
    }

    fun selectMood(mood: String) {
        if (selectedMood == mood) {
            selectedMood = null
            return
        }
        selectedMood = mood
        if (moodTrackCache.containsKey(mood)) {
            return
        }
        coroutineScope.launch {
            isMoodLoading = true
            val query = if (mood == "Podcasts") "music podcast episode" else "$mood music"
            val res = musicRepo.search(query)
            if (res.isSuccess) {
                moodTrackCache[mood] = res.getOrDefault(emptyList())
            }
            isMoodLoading = false
        }
    }

    LaunchedEffect(Unit) {
        if (feedTracks.isEmpty() && newReleaseTracks.isEmpty()) {
            isLoading = true
        }
        val chartsJob = launch {
            val res = musicRepo.getCharts("VN", "trending")
            if (res.isSuccess) {
                val list = res.getOrDefault(emptyList())
                feedTracks = list
                trendingCharts = list
            }
            isLoading = false
        }
        val releasesJob = launch {
            val res = musicRepo.getNewReleases("VN")
            if (res.isSuccess) {
                newReleaseTracks = res.getOrDefault(emptyList())
            }
            if (newReleaseTracks.isNotEmpty()) {
                isLoading = false
            }
        }
        val artistsJob = launch {
            val res = musicRepo.getArtists("vn")
            if (res.isSuccess) {
                topArtists = res.getOrDefault(emptyList())
            }
        }
        chartsJob.join()
        releasesJob.join()
        artistsJob.join()
        isLoading = false
    }

    val activeMoodTracks = selectedMood?.let { moodTrackCache[it] }.orEmpty()
    val quickPicks = remember(selectedMood, activeMoodTracks, feedTracks, newReleaseTracks) {
        if (selectedMood != null && activeMoodTracks.isNotEmpty()) {
            activeMoodTracks.take(16)
        } else {
            (feedTracks + newReleaseTracks).distinctBy { it.id }.take(16)
        }
    }
    val mixedForYou = remember(selectedMood, activeMoodTracks, newReleaseTracks, feedTracks) {
        if (selectedMood != null && activeMoodTracks.isNotEmpty()) {
            activeMoodTracks.drop(4).ifEmpty { activeMoodTracks }.take(12)
        } else {
            newReleaseTracks.ifEmpty { feedTracks.asReversed() }.take(12)
        }
    }

    LaunchedEffect(quickPicks) {
        if (quickPicks.isNotEmpty()) {
            AudioCacheManager.preloadTracks(context, quickPicks, maxCount = 4)
        }
    }

    LaunchedEffect(mixedForYou) {
        if (mixedForYou.isNotEmpty()) {
            AudioCacheManager.preloadTracks(context, mixedForYou, maxCount = 2)
        }
    }

    val ambientFadeAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 0f
            else (1f - (listState.firstVisibleItemScrollOffset / 420f)).coerceIn(0f, 1f)
        }
    }

    val hPad = layout.horizontalPadding

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgPrimary)
    ) {
        // Subtle brand ambient wash at top that recedes on scroll
        if (ambientFadeAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.accent.copy(alpha = (if (colors.isDark) 0.16f else 0.09f) * ambientFadeAlpha),
                                Color.Transparent
                            ),
                            center = Offset(180f, 60f),
                            radius = 780f
                        )
                    )
            )
        }

        if (isLoading) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!layout.useDesktopTopBar) Modifier.statusBarsPadding() else Modifier)
                    .padding(top = topContentPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppleHomeHeader(
                    horizontalPadding = hPad,
                    showUtilityButtons = layout.useBottomTabBar,
                    onCastClick = { showCastDialog = true },
                    onSearchClick = onNavigateSearch,
                    onProfileClick = onNavigateSettings
                )
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = topContentPadding,
                    bottom = layout.bottomContentOverlayPadding
                ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Apple Large Title Header
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = layout.maxReadableWidth)
                            .then(if (!layout.useDesktopTopBar) Modifier.statusBarsPadding() else Modifier)
                    ) {
                        AppleHomeHeader(
                            horizontalPadding = hPad,
                            showUtilityButtons = layout.useBottomTabBar,
                            onCastClick = { showCastDialog = true },
                            onSearchClick = onNavigateSearch,
                            onProfileClick = onNavigateSettings
                        )
                    }
                }

                // 2. Horizontal Mood Filter Chips
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = layout.maxReadableWidth)
                    ) {
                        Column {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = hPad, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(homeMoodChips) { mood ->
                                    AppleFilterChip(
                                        label = mood,
                                        selected = selectedMood == mood,
                                        onClick = { selectMood(mood) }
                                    )
                                }
                            }

                            if (isMoodLoading) {
                                LinearProgressIndicator(
                                    color = colors.accent,
                                    trackColor = colors.separator,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = hPad)
                                        .height(2.dp)
                                )
                            }
                        }
                    }
                }

                // 3. Shelf 1 — Quick Picks
                if (quickPicks.isNotEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = layout.maxReadableWidth)
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                AppleSectionHeader(
                                    eyebrow = selectedMood?.let { "$it Radio" } ?: "Start Radio From a Song",
                                    title = "Quick Picks",
                                    actionLabel = "Play All",
                                    onActionClick = {
                                        quickPicks.firstOrNull()?.let { first ->
                                            PlayerManager.playTrack(first, quickPicks)
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = hPad, vertical = 8.dp)
                                )

                                if (!layout.useGroupedTwoColumnQuickPicks) {
                                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                        val columnWidth = (maxWidth - 48.dp).coerceIn(300.dp, 380.dp)
                                        val columns = remember(quickPicks) { quickPicks.chunked(4) }
                                        LazyRow(
                                            state = quickPicksCarouselState,
                                            flingBehavior = rememberSnapFlingBehavior(lazyListState = quickPicksCarouselState),
                                            contentPadding = PaddingValues(horizontal = hPad),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(columns) { columnTracks ->
                                                AppleGroupCard(
                                                    modifier = Modifier.width(columnWidth)
                                                ) {
                                                    columnTracks.forEachIndexed { idx, track ->
                                                        TrackListItem(
                                                            track = track,
                                                            onTrackClick = { PlayerManager.playTrack(track, quickPicks) },
                                                            isLiked = likedIds.contains(track.id),
                                                            onLikeClick = { PlayerManager.toggleLike(track.id) }
                                                        )
                                                        if (idx < columnTracks.lastIndex) {
                                                            HorizontalDivider(
                                                                modifier = Modifier.padding(start = 72.dp, end = 12.dp),
                                                                thickness = 0.5.dp,
                                                                color = colors.separator
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // Two side-by-side grouped panels on wide Tablet / Desktop (>= 760dp)
                                    val visiblePicks = remember(quickPicks) { quickPicks.take(10) }
                                    val splitIndex = remember(visiblePicks) { (visiblePicks.size + 1) / 2 }
                                    val leftPicks = visiblePicks.take(splitIndex)
                                    val rightPicks = visiblePicks.drop(splitIndex)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        listOf(leftPicks, rightPicks).forEach { columnTracks ->
                                            if (columnTracks.isNotEmpty()) {
                                                AppleGroupCard(
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(16.dp)
                                                ) {
                                                    columnTracks.forEachIndexed { idx, track ->
                                                        TrackListItem(
                                                            track = track,
                                                            onTrackClick = { PlayerManager.playTrack(track, quickPicks) },
                                                            isLiked = likedIds.contains(track.id),
                                                            onLikeClick = { PlayerManager.toggleLike(track.id) }
                                                        )
                                                        if (idx < columnTracks.lastIndex) {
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
                    }
                }

                // 4. Shelf 2 — Mixed For You
                if (mixedForYou.isNotEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = layout.maxReadableWidth)
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(22.dp))
                                AppleSectionHeader(
                                    title = selectedMood?.let { "$it Mixes" } ?: "Mixed For You",
                                    modifier = Modifier.padding(horizontal = hPad, vertical = 10.dp)
                                )

                                if (layout.tier == WindowTier.COMPACT) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = hPad),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(mixedForYou) { track ->
                                            TrackCardSquare(
                                                track = track,
                                                onClick = { PlayerManager.playTrack(track, mixedForYou) }
                                            )
                                        }
                                    }
                                } else {
                                    val cols = layout.gridColumns
                                    val rows = remember(mixedForYou, cols) { mixedForYou.take(cols * 2).chunked(cols) }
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
                                                rowItems.forEach { track ->
                                                    TrackCardSquare(
                                                        track = track,
                                                        onClick = { PlayerManager.playTrack(track, mixedForYou) },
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
                }

                // 5. Shelf 3 — Recommended Artists
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = layout.maxReadableWidth)
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(24.dp))
                            AppleSectionHeader(
                                title = "Recommended Artists",
                                modifier = Modifier.padding(horizontal = hPad, vertical = 8.dp)
                            )

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = hPad, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(artistRegions) { region ->
                                    AppleFilterChip(
                                        label = region,
                                        selected = selectedArtistRegion == region,
                                        onClick = {
                                            if (selectedArtistRegion != region) {
                                                selectedArtistRegion = region
                                                loadArtistsForRegion(region)
                                            }
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            if (isArtistsLoading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = colors.accent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            } else if (topArtists.isNotEmpty()) {
                                if (layout.tier == WindowTier.COMPACT) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = hPad),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(topArtists) { artist ->
                                            ArtistGridTile(
                                                artist = artist,
                                                onClick = {
                                                    onArtistClick(artist.name, artist.displayPhoto, artist.displayFollowers)
                                                },
                                                modifier = Modifier.width(128.dp)
                                            )
                                        }
                                    }
                                } else {
                                    val cols = layout.artistGridColumns
                                    val rows = remember(topArtists, cols) { topArtists.take(cols * 2).chunked(cols) }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        rows.forEach { rowItems ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                                            ) {
                                                rowItems.forEach { artist ->
                                                    ArtistGridTile(
                                                        artist = artist,
                                                        onClick = {
                                                            onArtistClick(
                                                                artist.name,
                                                                artist.displayPhoto,
                                                                artist.displayFollowers
                                                            )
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
                }

                // 6. Shelf 4 — Top Charts
                if (trendingCharts.isNotEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = layout.maxReadableWidth)
                        ) {
                            Column {
                                Spacer(modifier = Modifier.height(24.dp))
                                AppleSectionHeader(
                                    title = "Top Charts",
                                    actionLabel = "Play All",
                                    onActionClick = {
                                        trendingCharts.firstOrNull()?.let { first ->
                                            PlayerManager.playTrack(first, trendingCharts)
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = hPad, vertical = 10.dp)
                                )

                                val chartSlice = trendingCharts.take(16)
                                if (layout.chartColumns == 1) {
                                    AppleGroupCard(
                                        modifier = Modifier.padding(horizontal = hPad)
                                    ) {
                                        chartSlice.forEachIndexed { index, track ->
                                            TrackListItem(
                                                track = track,
                                                rankNumber = index + 1,
                                                onTrackClick = { PlayerManager.playTrack(track, chartSlice) },
                                                isLiked = likedIds.contains(track.id),
                                                onLikeClick = { PlayerManager.toggleLike(track.id) }
                                            )
                                            if (index < chartSlice.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(start = 96.dp, end = 12.dp),
                                                    thickness = 0.5.dp,
                                                    color = colors.separator
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    val splitIndex = remember(chartSlice) { (chartSlice.size + 1) / 2 }
                                    val leftCharts = chartSlice.take(splitIndex)
                                    val rightCharts = chartSlice.drop(splitIndex)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = hPad),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        listOf(0 to leftCharts, splitIndex to rightCharts).forEach { (startIdx, colTracks) ->
                                            if (colTracks.isNotEmpty()) {
                                                AppleGroupCard(
                                                    modifier = Modifier.weight(1f),
                                                    shape = RoundedCornerShape(16.dp)
                                                ) {
                                                    colTracks.forEachIndexed { idx, track ->
                                                        TrackListItem(
                                                            track = track,
                                                            rankNumber = startIdx + idx + 1,
                                                            onTrackClick = { PlayerManager.playTrack(track, chartSlice) },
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
        }
    }

    if (showCastDialog) {
        AlertDialog(
            onDismissRequest = { showCastDialog = false },
            containerColor = colors.bgElevated,
            titleContentColor = colors.labelPrimary,
            textContentColor = colors.labelSecondary,
            title = {
                Text(
                    text = "Audio Output",
                    style = type.title3,
                    color = colors.labelPrimary
                )
            },
            text = {
                Text(
                    text = "Playback is routed through this device. Use Android system media output or Bluetooth settings to switch speakers or headphones.",
                    style = type.subhead,
                    color = colors.labelSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showCastDialog = false }) {
                    Text("Done", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
private fun AppleHomeHeader(
    horizontalPadding: Dp,
    showUtilityButtons: Boolean,
    onCastClick: () -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showUtilityButtons) {
                KvMusicBrandMark(modifier = Modifier.size(32.dp))
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = "Home",
                style = type.largeTitle,
                color = colors.labelPrimary
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppleCircleIconButton(
                icon = YtmIcons.Cast24,
                contentDescription = "Audio output",
                onClick = onCastClick
            )
            if (showUtilityButtons) {
                AppleCircleIconButton(
                    icon = YtmIcons.SearchOutline,
                    contentDescription = "Search",
                    onClick = onSearchClick
                )
                AppleCircleIconButton(
                    icon = YtmIcons.PersonAudio24,
                    contentDescription = "Settings & Account",
                    onClick = onProfileClick,
                    tint = colors.accent
                )
            }
        }
    }
}

@Composable
private fun ArtistGridTile(
    artist: ArtistHit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .applePointerHover(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(6.dp)
    ) {
        AsyncImage(
            model = artist.displayPhoto,
            contentDescription = artist.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .widthIn(max = 140.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(colors.bgTertiary)
                .border(0.5.dp, colors.separator, CircleShape)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = artist.name,
            style = type.subhead,
            fontWeight = FontWeight.SemiBold,
            color = colors.labelPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = "Artist",
            style = type.caption1,
            color = colors.labelSecondary,
            maxLines = 1,
            textAlign = TextAlign.Center
        )
    }
}
