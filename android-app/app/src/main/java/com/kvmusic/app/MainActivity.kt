package com.kvmusic.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kvmusic.app.data.repository.AuthRepository
import com.kvmusic.app.data.repository.MusicRepository
import com.kvmusic.app.player.PlayerManager
import com.kvmusic.app.ui.components.AppleDesktopTopBar
import com.kvmusic.app.ui.components.AppleFloatingTabBar
import com.kvmusic.app.ui.components.AppleNavigationRail
import com.kvmusic.app.ui.components.AppleSidebar
import com.kvmusic.app.ui.components.AppleTabletTopTabPill
import com.kvmusic.app.ui.components.DesktopInspectorPanel
import com.kvmusic.app.ui.components.MiniPlayer
import com.kvmusic.app.ui.components.NavScreen
import com.kvmusic.app.ui.components.ScrollEdgeFade
import com.kvmusic.app.ui.screens.detail.DetailScreen
import com.kvmusic.app.ui.screens.home.HomeScreen
import com.kvmusic.app.ui.screens.library.LibraryScreen
import com.kvmusic.app.ui.screens.player.FullPlayerScreen
import com.kvmusic.app.ui.screens.search.SearchScreen
import com.kvmusic.app.ui.screens.settings.SettingsScreen
import com.kvmusic.app.ui.theme.AppleTheme
import com.kvmusic.app.ui.theme.KVMusicTheme
import com.kvmusic.app.ui.theme.ProvideAdaptiveLayout
import com.kvmusic.app.ui.theme.WindowTier

data class ActiveDetailData(
    val id: String,
    val title: String,
    val coverUrl: String,
    val subtitle: String,
    val type: String
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }

        PlayerManager.getExoPlayer(this)

        val app = application as KVMusicApp
        val musicRepo = app.musicRepository
        val authRepo = app.authRepository

        setContent {
            val currentTrack by PlayerManager.currentTrack.collectAsState()
            val isPlaying by PlayerManager.isPlaying.collectAsState()
            val positionMs by PlayerManager.currentPosition.collectAsState()
            val durationMs by PlayerManager.duration.collectAsState()

            ProvideAdaptiveLayout(hasMiniPlayer = currentTrack != null) { layout ->
                KVMusicTheme(isDesktop = layout.tier == WindowTier.DESKTOP) {
                    val colors = AppleTheme.colors
                    val navController = rememberNavController()
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val currentRoute = navBackStackEntry?.destination?.route ?: NavScreen.Home.route

                    var isFullPlayerExpanded by remember { mutableStateOf(false) }
                    var activeDetail by remember { mutableStateOf<ActiveDetailData?>(null) }
                    var sidebarExpanded by remember { mutableStateOf(true) }
                    var desktopInspectorOpen by remember { mutableStateOf(false) }
                    var libraryFilter by remember { mutableStateOf<String?>(null) }
                    var libraryLikedOnly by remember { mutableStateOf(false) }

                    val progressFraction = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f

                    val navigateToTab: (String) -> Unit = { route ->
                        activeDetail = null
                        if (route != NavScreen.Library.route) {
                            libraryFilter = null
                            libraryLikedOnly = false
                        }
                        if (currentRoute != route) {
                            navController.navigate(route) {
                                popUpTo(NavScreen.Home.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }

                    BackHandler(enabled = isFullPlayerExpanded || activeDetail != null) {
                        when {
                            isFullPlayerExpanded -> isFullPlayerExpanded = false
                            activeDetail != null -> activeDetail = null
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.bgPrimary)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown) {
                                    when {
                                        event.key == Key.Escape -> {
                                            when {
                                                isFullPlayerExpanded -> {
                                                    isFullPlayerExpanded = false
                                                    true
                                                }
                                                activeDetail != null -> {
                                                    activeDetail = null
                                                    true
                                                }
                                                else -> false
                                            }
                                        }
                                        event.isCtrlPressed && event.key == Key.F -> {
                                            navigateToTab(NavScreen.Search.route)
                                            true
                                        }
                                        event.isCtrlPressed && event.key == Key.Comma -> {
                                            navigateToTab(NavScreen.Settings.route)
                                            true
                                        }
                                        else -> false
                                    }
                                } else {
                                    false
                                }
                            }
                    ) {
                        when {
                            // 1. DESKTOP: Unified Top Glass Toolbar + Collapsible Sidebar + Content + Optional Inspector
                            layout.useDesktopTopBar -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    AppleDesktopTopBar(
                                        currentRoute = currentRoute,
                                        hasActiveDetail = activeDetail != null,
                                        sidebarExpanded = sidebarExpanded,
                                        inspectorOpen = desktopInspectorOpen,
                                        currentTrack = currentTrack,
                                        isPlaying = isPlaying,
                                        progressFraction = progressFraction,
                                        onToggleSidebar = { sidebarExpanded = !sidebarExpanded },
                                        onBackDetail = { activeDetail = null },
                                        onPrevTrack = { PlayerManager.playPrevious() },
                                        onTogglePlay = { PlayerManager.togglePlayPause() },
                                        onNextTrack = { PlayerManager.playNext() },
                                        onExpandPlayer = { isFullPlayerExpanded = true },
                                        onNavigateSearch = { navigateToTab(NavScreen.Search.route) },
                                        onToggleInspector = { desktopInspectorOpen = !desktopInspectorOpen }
                                    )

                                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                        AnimatedVisibility(visible = sidebarExpanded) {
                                            AppleSidebar(
                                                currentRoute = currentRoute,
                                                activeLibrarySection = when {
                                                    libraryLikedOnly -> "LIKED"
                                                    else -> libraryFilter
                                                },
                                                activePlaylistId = activeDetail?.takeIf { it.type == "playlist" }?.id,
                                                isDesktop = true,
                                                onNavigate = { route ->
                                                    libraryFilter = null
                                                    libraryLikedOnly = false
                                                    navigateToTab(route)
                                                },
                                                onSelectLibrarySection = { filter, likedOnly ->
                                                    libraryFilter = if (likedOnly) null else filter
                                                    libraryLikedOnly = likedOnly
                                                    navigateToTab(NavScreen.Library.route)
                                                },
                                                onSelectPlaylist = { pl ->
                                                    activeDetail = ActiveDetailData(
                                                        id = pl.id,
                                                        title = pl.name,
                                                        coverUrl = pl.coverUrl,
                                                        subtitle = "Your Playlist",
                                                        type = "playlist"
                                                    )
                                                },
                                                onCollapseSidebar = { sidebarExpanded = false }
                                            )
                                        }

                                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                            AppNavigationHost(
                                                navController = navController,
                                                musicRepo = musicRepo,
                                                authRepo = authRepo,
                                                libraryFilter = libraryFilter,
                                                libraryLikedOnly = libraryLikedOnly,
                                                topContentPadding = 0.dp,
                                                onNavigateTab = navigateToTab,
                                                onOpenDetail = { activeDetail = it },
                                                activeDetail = activeDetail,
                                                onCloseDetail = { activeDetail = null }
                                            )
                                        }

                                        AnimatedVisibility(visible = desktopInspectorOpen) {
                                            DesktopInspectorPanel(
                                                musicRepo = musicRepo,
                                                onClose = { desktopInspectorOpen = false }
                                            )
                                        }
                                    }
                                }
                            }

                            // 2. TABLET (`EXPANDED`): Collapsible Sidebar OR Top Tab Pill + Floating Bottom-Center MiniPlayer
                            layout.useSidebar -> {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    AnimatedVisibility(visible = sidebarExpanded) {
                                        AppleSidebar(
                                            currentRoute = currentRoute,
                                            activeLibrarySection = when {
                                                libraryLikedOnly -> "LIKED"
                                                else -> libraryFilter
                                            },
                                            activePlaylistId = activeDetail?.takeIf { it.type == "playlist" }?.id,
                                            isDesktop = false,
                                            onNavigate = { route ->
                                                libraryFilter = null
                                                libraryLikedOnly = false
                                                navigateToTab(route)
                                            },
                                            onSelectLibrarySection = { filter, likedOnly ->
                                                libraryFilter = if (likedOnly) null else filter
                                                libraryLikedOnly = likedOnly
                                                navigateToTab(NavScreen.Library.route)
                                            },
                                            onSelectPlaylist = { pl ->
                                                activeDetail = ActiveDetailData(
                                                    id = pl.id,
                                                    title = pl.name,
                                                    coverUrl = pl.coverUrl,
                                                    subtitle = "Your Playlist",
                                                    type = "playlist"
                                                )
                                            },
                                            onCollapseSidebar = { sidebarExpanded = false }
                                        )
                                    }

                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        val topOffset = if (!sidebarExpanded) 58.dp else 0.dp
                                        AppNavigationHost(
                                            navController = navController,
                                            musicRepo = musicRepo,
                                            authRepo = authRepo,
                                            libraryFilter = libraryFilter,
                                            libraryLikedOnly = libraryLikedOnly,
                                            topContentPadding = topOffset,
                                            onNavigateTab = navigateToTab,
                                            onOpenDetail = { activeDetail = it },
                                            activeDetail = activeDetail,
                                            onCloseDetail = { activeDetail = null }
                                        )

                                        if (!sidebarExpanded) {
                                            ScrollEdgeFade(
                                                isTop = true,
                                                height = 84.dp,
                                                modifier = Modifier.align(Alignment.TopCenter)
                                            )
                                            AppleTabletTopTabPill(
                                                currentRoute = currentRoute,
                                                onNavigate = navigateToTab,
                                                onExpandSidebar = { sidebarExpanded = true },
                                                modifier = Modifier.align(Alignment.TopCenter)
                                            )
                                        } else {
                                            ScrollEdgeFade(
                                                isTop = true,
                                                height = 56.dp,
                                                modifier = Modifier.align(Alignment.TopCenter)
                                            )
                                        }

                                        ScrollEdgeFade(
                                            isTop = true,
                                            height = 56.dp,
                                            modifier = Modifier.align(Alignment.TopCenter)
                                        )

                                        if (currentTrack != null) {
                                            ScrollEdgeFade(
                                                isTop = false,
                                                height = 96.dp,
                                                modifier = Modifier.align(Alignment.BottomCenter)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .navigationBarsPadding()
                                                    .padding(bottom = 12.dp)
                                            ) {
                                                MiniPlayer(
                                                    track = currentTrack,
                                                    isPlaying = isPlaying,
                                                    progressFraction = progressFraction,
                                                    onTogglePlay = { PlayerManager.togglePlayPause() },
                                                    onSkipNext = { PlayerManager.playNext() },
                                                    onClickExpand = { isFullPlayerExpanded = true }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. FOLDABLE / LANDSCAPE PHONE (`MEDIUM`): Vertical Floating Glass Navigation Rail + Floating MiniPlayer
                            layout.useNavigationRail -> {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    AppleNavigationRail(
                                        currentRoute = currentRoute,
                                        onNavigate = navigateToTab
                                    )

                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                        AppNavigationHost(
                                            navController = navController,
                                            musicRepo = musicRepo,
                                            authRepo = authRepo,
                                            libraryFilter = libraryFilter,
                                            libraryLikedOnly = libraryLikedOnly,
                                            topContentPadding = 0.dp,
                                            onNavigateTab = navigateToTab,
                                            onOpenDetail = { activeDetail = it },
                                            activeDetail = activeDetail,
                                            onCloseDetail = { activeDetail = null }
                                        )

                                        ScrollEdgeFade(
                                            isTop = true,
                                            height = 56.dp,
                                            modifier = Modifier.align(Alignment.TopCenter)
                                        )

                                        if (currentTrack != null) {
                                            ScrollEdgeFade(
                                                isTop = false,
                                                height = 96.dp,
                                                modifier = Modifier.align(Alignment.BottomCenter)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .navigationBarsPadding()
                                                    .padding(bottom = 12.dp)
                                            ) {
                                                MiniPlayer(
                                                    track = currentTrack,
                                                    isPlaying = isPlaying,
                                                    progressFraction = progressFraction,
                                                    onTogglePlay = { PlayerManager.togglePlayPause() },
                                                    onSkipNext = { PlayerManager.playNext() },
                                                    onClickExpand = { isFullPlayerExpanded = true }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. MOBILE (`COMPACT`): Edge-to-Edge Content + ScrollEdgeFade + Floating MiniPlayer + Floating Glass TabBar
                            else -> {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    AppNavigationHost(
                                        navController = navController,
                                        musicRepo = musicRepo,
                                        authRepo = authRepo,
                                        libraryFilter = libraryFilter,
                                        libraryLikedOnly = libraryLikedOnly,
                                        topContentPadding = 0.dp,
                                        onNavigateTab = navigateToTab,
                                        onOpenDetail = { activeDetail = it },
                                        activeDetail = activeDetail,
                                        onCloseDetail = { activeDetail = null }
                                    )

                                    ScrollEdgeFade(
                                        isTop = true,
                                        height = 56.dp,
                                        modifier = Modifier.align(Alignment.TopCenter)
                                    )

                                    ScrollEdgeFade(
                                        isTop = false,
                                        height = if (currentTrack != null) 168.dp else 96.dp,
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )

                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .navigationBarsPadding()
                                    ) {
                                        MiniPlayer(
                                            track = currentTrack,
                                            isPlaying = isPlaying,
                                            progressFraction = progressFraction,
                                            onTogglePlay = { PlayerManager.togglePlayPause() },
                                            onSkipNext = { PlayerManager.playNext() },
                                            onClickExpand = { isFullPlayerExpanded = true },
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        if (activeDetail == null) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            AppleFloatingTabBar(
                                                currentRoute = currentRoute,
                                                onNavigate = navigateToTab
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.height(10.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // Full-Window Now Playing Overlay
                        AnimatedVisibility(
                            visible = isFullPlayerExpanded && currentTrack != null,
                            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                        ) {
                            FullPlayerScreen(
                                musicRepo = musicRepo,
                                onMinimize = { isFullPlayerExpanded = false }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppNavigationHost(
    navController: NavHostController,
    musicRepo: MusicRepository,
    authRepo: AuthRepository,
    libraryFilter: String?,
    libraryLikedOnly: Boolean,
    topContentPadding: Dp,
    onNavigateTab: (String) -> Unit,
    onOpenDetail: (ActiveDetailData) -> Unit,
    activeDetail: ActiveDetailData?,
    onCloseDetail: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = NavScreen.Home.route
        ) {
            composable(NavScreen.Home.route) {
                HomeScreen(
                    musicRepo = musicRepo,
                    topContentPadding = topContentPadding,
                    onNavigateSettings = { onNavigateTab(NavScreen.Settings.route) },
                    onArtistClick = { name, avatarUrl, subtitle ->
                        onOpenDetail(
                            ActiveDetailData(
                                id = name,
                                title = name,
                                coverUrl = avatarUrl,
                                subtitle = subtitle,
                                type = "artist"
                            )
                        )
                    },
                    onNavigateSearch = { onNavigateTab(NavScreen.Search.route) }
                )
            }
            composable(NavScreen.Search.route) {
                SearchScreen(
                    musicRepo = musicRepo,
                    topContentPadding = topContentPadding,
                    onArtistClick = { name, avatarUrl, subtitle ->
                        onOpenDetail(
                            ActiveDetailData(
                                id = name,
                                title = name,
                                coverUrl = avatarUrl,
                                subtitle = subtitle,
                                type = "artist"
                            )
                        )
                    },
                    onAlbumClick = { id, title, coverUrl, subtitle ->
                        onOpenDetail(
                            ActiveDetailData(
                                id = id,
                                title = title,
                                coverUrl = coverUrl,
                                subtitle = subtitle,
                                type = "album"
                            )
                        )
                    },
                    onPlaylistClick = { id, title, coverUrl, subtitle ->
                        onOpenDetail(
                            ActiveDetailData(
                                id = id,
                                title = title,
                                coverUrl = coverUrl,
                                subtitle = subtitle,
                                type = "playlist"
                            )
                        )
                    }
                )
            }
            composable(NavScreen.Library.route) {
                LibraryScreen(
                    authRepo = authRepo,
                    initialFilter = libraryFilter,
                    initialShowLikedOnly = libraryLikedOnly,
                    topContentPadding = topContentPadding,
                    onNavigateSearch = { onNavigateTab(NavScreen.Search.route) },
                    onNavigateSettings = { onNavigateTab(NavScreen.Settings.route) },
                    onArtistClick = { name, avatarUrl, subtitle ->
                        onOpenDetail(
                            ActiveDetailData(
                                id = name,
                                title = name,
                                coverUrl = avatarUrl,
                                subtitle = subtitle,
                                type = "artist"
                            )
                        )
                    },
                    onPlaylistClick = { id, title, coverUrl, subtitle ->
                        onOpenDetail(
                            ActiveDetailData(
                                id = id,
                                title = title,
                                coverUrl = coverUrl,
                                subtitle = subtitle,
                                type = "playlist"
                            )
                        )
                    }
                )
            }
            composable(NavScreen.Settings.route) {
                SettingsScreen(
                    authRepo = authRepo,
                    topContentPadding = topContentPadding
                )
            }
        }

        AnimatedVisibility(
            visible = activeDetail != null,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
        ) {
            val d = activeDetail
            if (d != null) {
                DetailScreen(
                    id = d.id,
                    title = d.title,
                    coverUrl = d.coverUrl,
                    subtitle = d.subtitle,
                    type = d.type,
                    musicRepo = musicRepo,
                    topContentPadding = topContentPadding,
                    onBack = onCloseDetail
                )
            }
        }
    }
}
