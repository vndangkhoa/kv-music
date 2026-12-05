package com.kvmusic.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewSidebar
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kvmusic.app.data.model.Track
import com.kvmusic.app.data.repository.PlaylistManager
import com.kvmusic.app.data.repository.UserPlaylist
import com.kvmusic.app.ui.theme.AppleTheme

private val topNavItems = listOf(
    NavScreen.Home,
    NavScreen.Search,
    NavScreen.Library,
    NavScreen.Settings
)

/**
 * Mobile (`COMPACT`): Floating Liquid Glass capsule tab bar (`tab-bars.md › Phone`).
 */
@Composable
fun AppleFloatingTabBar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography

    AppleGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(28.dp),
        elevation = 16.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            topNavItems.forEach { screen ->
                val isSelected = currentRoute == screen.route
                val tint = if (isSelected) colors.accent else colors.labelSecondary
                val tabIcon = if (isSelected) screen.icon else screen.unselectedIcon
                val interactionSource = remember { MutableInteractionSource() }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (isSelected) colors.accentSoft else Color.Transparent)
                        .selectable(
                            selected = isSelected,
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onNavigate(screen.route) }
                        )
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tabIcon,
                        contentDescription = screen.title,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = screen.title,
                        style = type.caption2,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Foldable / Compact-Height (`MEDIUM`): Vertical floating Liquid Glass rail on leading edge
 * (`designing-for-iphone-duo.md › Vertical controls`).
 */
@Composable
fun AppleNavigationRail(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography

    Box(
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        AppleGlassSurface(
            modifier = Modifier.width(72.dp),
            shape = RoundedCornerShape(28.dp),
            elevation = 14.dp
        ) {
            Column(
                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                KvMusicBrandMark(modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(
                    modifier = Modifier.width(28.dp),
                    thickness = 0.5.dp,
                    color = colors.separator
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    topNavItems.forEach { screen ->
                        val isSelected = currentRoute == screen.route
                        val tint = if (isSelected) colors.accent else colors.labelSecondary
                        val tabIcon = if (isSelected) screen.icon else screen.unselectedIcon
                        val interactionSource = remember { MutableInteractionSource() }
                        val isHovered by interactionSource.collectIsHoveredAsState()

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 54.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    when {
                                        isSelected -> colors.accentSoft
                                        isHovered -> colors.hoverOverlay
                                        else -> Color.Transparent
                                    }
                                )
                                .hoverable(interactionSource)
                                .selectable(
                                    selected = isSelected,
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { onNavigate(screen.route) }
                                )
                                .padding(vertical = 7.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tabIcon,
                                contentDescription = screen.title,
                                tint = tint,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = screen.title,
                                style = type.caption2,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = tint,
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

/**
 * Tablet (`EXPANDED`) & Desktop (`DESKTOP`): Leading Liquid Glass Sidebar (`sidebars.md`).
 * Max 2 hierarchy levels, all destinations in the scrollable list (never pinned to the bottom edge).
 */
@Composable
fun AppleSidebar(
    currentRoute: String,
    activeLibrarySection: String?,
    activePlaylistId: String?,
    isDesktop: Boolean,
    onNavigate: (String) -> Unit,
    onSelectLibrarySection: (filter: String?, likedOnly: Boolean) -> Unit,
    onSelectPlaylist: (UserPlaylist) -> Unit,
    onCollapseSidebar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val playlists by PlaylistManager.playlists.collectAsState()

    Box(
        modifier = modifier
            .fillMaxHeight()
            .then(if (!isDesktop) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp)
    ) {
        AppleGlassSurface(
            modifier = Modifier
                .width(if (isDesktop) 252.dp else 244.dp)
                .fillMaxHeight(),
            shape = RoundedCornerShape(22.dp),
            elevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        KvMusicBrandMark(modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "KV Music",
                            style = type.title3,
                            color = colors.labelPrimary
                        )
                    }

                    IconButton(
                        onClick = onCollapseSidebar,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ViewSidebar,
                            contentDescription = "Hide sidebar",
                            tint = colors.labelSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                SidebarSectionLabel("Browse")

                SidebarNavRow(
                    label = "Home",
                    icon = YtmIcons.HomeFilled,
                    selected = currentRoute == NavScreen.Home.route && activePlaylistId == null,
                    onClick = { onNavigate(NavScreen.Home.route) }
                )
                SidebarNavRow(
                    label = "Explore",
                    icon = YtmIcons.ExploreFilled,
                    selected = currentRoute == NavScreen.Search.route && activePlaylistId == null,
                    onClick = { onNavigate(NavScreen.Search.route) }
                )

                Spacer(modifier = Modifier.height(14.dp))
                SidebarSectionLabel("Library")

                SidebarNavRow(
                    label = "All Library",
                    icon = YtmIcons.LibraryFilled,
                    selected = currentRoute == NavScreen.Library.route &&
                        activeLibrarySection == null && activePlaylistId == null,
                    onClick = { onSelectLibrarySection(null, false) }
                )
                SidebarNavRow(
                    label = "Liked Music",
                    icon = YtmIcons.ThumbUpFilled,
                    selected = currentRoute == NavScreen.Library.route &&
                        activeLibrarySection == "LIKED" && activePlaylistId == null,
                    onClick = { onSelectLibrarySection("LIKED", true) }
                )
                SidebarNavRow(
                    label = "Downloads",
                    icon = YtmIcons.Downloaded24,
                    selected = currentRoute == NavScreen.Library.route &&
                        activeLibrarySection == "Downloads" && activePlaylistId == null,
                    onClick = { onSelectLibrarySection("Downloads", false) }
                )

                if (playlists.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    SidebarSectionLabel("Playlists")
                    playlists.take(12).forEach { playlist ->
                        SidebarNavRow(
                            label = playlist.name,
                            icon = YtmIcons.Mix24,
                            selected = activePlaylistId == playlist.id,
                            onClick = { onSelectPlaylist(playlist) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
                Spacer(modifier = Modifier.height(10.dp))

                SidebarNavRow(
                    label = "Settings",
                    icon = YtmIcons.SettingsGear24,
                    selected = currentRoute == NavScreen.Settings.route && activePlaylistId == null,
                    onClick = { onNavigate(NavScreen.Settings.route) }
                )
            }
        }
    }
}

@Composable
private fun SidebarSectionLabel(title: String) {
    Text(
        text = title.uppercase(),
        style = AppleTheme.typography.caption2,
        color = AppleTheme.colors.labelTertiary,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
private fun SidebarNavRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val bg = when {
        selected -> colors.accentSoft
        isHovered -> colors.hoverOverlay
        else -> Color.Transparent
    }
    val fg = if (selected) colors.accent else colors.labelPrimary
    val iconTint = if (selected) colors.accent else colors.labelSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = type.subhead,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Tablet (`EXPANDED`) collapsed sidebar fallback: Top floating Liquid Glass tab bar
 * (`tab-bars.md › Tablet (iPadOS)`).
 */
@Composable
fun AppleTabletTopTabPill(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onExpandSidebar: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 10.dp, start = 12.dp, end = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        AppleGlassSurface(
            shape = RoundedCornerShape(24.dp),
            elevation = 12.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)
            ) {
                IconButton(
                    onClick = onExpandSidebar,
                    modifier = Modifier.size(if (compact) 36.dp else 40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "Show sidebar",
                        tint = colors.labelPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                topNavItems.forEach { screen ->
                    val isSelected = currentRoute == screen.route
                    val tint = if (isSelected) colors.accent else colors.labelSecondary
                    Row(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isSelected) colors.accentSoft else Color.Transparent)
                            .clickable { onNavigate(screen.route) }
                            .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isSelected) screen.icon else screen.unselectedIcon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(if (compact) 5.dp else 6.dp))
                        Text(
                            text = screen.title,
                            style = type.subhead,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Desktop (`DESKTOP`): macOS Apple Music–style Top Unified Liquid Glass Toolbar.
 * Holds Sidebar toggle, Back navigation, centered Now Playing Transport Capsule, Search & Inspector toggle.
 * Never places critical playback controls at the bottom window edge (`layout.md › Desktop`).
 */
@Composable
fun AppleDesktopTopBar(
    currentRoute: String,
    hasActiveDetail: Boolean,
    sidebarExpanded: Boolean,
    inspectorOpen: Boolean,
    currentTrack: Track?,
    isPlaying: Boolean,
    progressFraction: Float,
    onToggleSidebar: () -> Unit,
    onNavigateTab: (String) -> Unit,
    onBackDetail: () -> Unit,
    onPrevTrack: () -> Unit,
    onTogglePlay: () -> Unit,
    onNextTrack: () -> Unit,
    onExpandPlayer: () -> Unit,
    onNavigateSearch: () -> Unit,
    onToggleInspector: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val routeTitle = when {
        hasActiveDetail -> "Collection"
        currentRoute == NavScreen.Home.route -> "Home"
        currentRoute == NavScreen.Search.route -> "Explore"
        currentRoute == NavScreen.Library.route -> "Library"
        currentRoute == NavScreen.Settings.route -> "Settings"
        else -> "KV Music"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        AppleGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
            shape = RoundedCornerShape(18.dp),
            elevation = 10.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Leading controls: Sidebar toggle + inline tabs (when collapsed) or Back + title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onToggleSidebar,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ViewSidebar,
                            contentDescription = if (sidebarExpanded) "Hide sidebar" else "Show sidebar",
                            tint = if (sidebarExpanded) colors.accent else colors.labelPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (hasActiveDetail) {
                        IconButton(
                            onClick = onBackDetail,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = YtmIcons.ArrowLeft24,
                                contentDescription = "Back",
                                tint = colors.labelPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = routeTitle,
                            style = type.headline,
                            color = colors.labelPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (sidebarExpanded) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = routeTitle,
                            style = type.headline,
                            color = colors.labelPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Spacer(modifier = Modifier.width(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            topNavItems.forEach { screen ->
                                val isSelected = currentRoute == screen.route
                                val tint = if (isSelected) colors.accent else colors.labelSecondary
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (isSelected) colors.accentSoft else Color.Transparent)
                                        .clickable { onNavigateTab(screen.route) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) screen.icon else screen.unselectedIcon,
                                        contentDescription = null,
                                        tint = tint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = screen.title,
                                        style = type.subhead,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = tint,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Center: macOS Now Playing Transport Capsule
                Box(
                    modifier = Modifier
                        .widthIn(min = 320.dp, max = 500.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.bgTertiary.copy(alpha = 0.85f))
                        .clickable(enabled = currentTrack != null, onClick = onExpandPlayer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onPrevTrack,
                            enabled = currentTrack != null,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = YtmIcons.SkipPrevious24,
                                contentDescription = "Previous",
                                tint = if (currentTrack != null) colors.labelPrimary else colors.labelTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onTogglePlay,
                            enabled = currentTrack != null,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) YtmIcons.Pause24 else YtmIcons.Play24,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = if (currentTrack != null) colors.labelPrimary else colors.labelTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onNextTrack,
                            enabled = currentTrack != null,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = YtmIcons.SkipNext24,
                                contentDescription = "Next",
                                tint = if (currentTrack != null) colors.labelPrimary else colors.labelTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.bgSecondary),
                            contentAlignment = Alignment.Center
                        ) {
                            if (currentTrack != null && currentTrack.coverUrl.isNotBlank()) {
                                AsyncImage(
                                    model = currentTrack.coverUrl,
                                    contentDescription = currentTrack.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                KvMusicBrandMark(modifier = Modifier.size(22.dp))
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTrack?.title ?: "KV Music",
                                style = type.subhead,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.labelPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentTrack?.artist ?: "Select a song to play",
                                style = type.caption1,
                                color = colors.labelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (currentTrack != null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(colors.separator)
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

                // Trailing: Search shortcut & Up Next/Lyrics Inspector toggle
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateSearch,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = YtmIcons.SearchOutline,
                            contentDescription = "Search",
                            tint = colors.labelPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleInspector,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (inspectorOpen) colors.accentSoft else Color.Transparent)
                    ) {
                        Icon(
                            imageVector = YtmIcons.Queue24,
                            contentDescription = "Toggle Queue & Lyrics Panel",
                            tint = if (inspectorOpen) colors.accent else colors.labelPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
