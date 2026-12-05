package com.kvmusic.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

enum class WindowTier {
    COMPACT,
    MEDIUM,
    EXPANDED,
    DESKTOP
}

enum class FoldPosture {
    FLAT,
    BOOK,
    TABLETOP
}

@Immutable
data class AdaptiveLayoutInfo(
    val tier: WindowTier = WindowTier.COMPACT,
    val foldPosture: FoldPosture = FoldPosture.FLAT,
    val widthDp: Dp = 400.dp,
    val heightDp: Dp = 800.dp,
    val hasMiniPlayer: Boolean = false,
    val isDetailOpen: Boolean = false
) {
    val gridColumns: Int
        get() = when (tier) {
            WindowTier.COMPACT -> 2
            WindowTier.MEDIUM -> if (widthDp >= 660.dp || foldPosture == FoldPosture.BOOK) 4 else 3
            WindowTier.EXPANDED -> if (widthDp >= 960.dp) 5 else 4
            WindowTier.DESKTOP -> if (widthDp >= 1440.dp) 6 else 5
        }

    val artistGridColumns: Int
        get() = when (tier) {
            WindowTier.COMPACT -> 3
            WindowTier.MEDIUM -> 4
            WindowTier.EXPANDED -> if (widthDp >= 960.dp) 6 else 5
            WindowTier.DESKTOP -> if (widthDp >= 1440.dp) 7 else 6
        }

    val moodGridColumns: Int
        get() = when (tier) {
            WindowTier.COMPACT -> 2
            WindowTier.MEDIUM -> if (widthDp >= 660.dp || foldPosture == FoldPosture.BOOK) 4 else 3
            WindowTier.EXPANDED -> 4
            WindowTier.DESKTOP -> 5
        }

    val chartColumns: Int
        get() = if (widthDp >= 740.dp) 2 else 1

    val useGroupedTwoColumnQuickPicks: Boolean
        get() = widthDp >= 740.dp

    val horizontalPadding: Dp
        get() = when (tier) {
            WindowTier.COMPACT -> 16.dp
            WindowTier.MEDIUM -> 20.dp
            WindowTier.EXPANDED -> 28.dp
            WindowTier.DESKTOP -> 36.dp
        }

    val maxReadableWidth: Dp
        get() = when (tier) {
            WindowTier.COMPACT -> Dp.Unspecified
            WindowTier.MEDIUM -> 820.dp
            WindowTier.EXPANDED -> 1160.dp
            WindowTier.DESKTOP -> 1440.dp
        }

    val useBottomTabBar: Boolean
        get() = tier == WindowTier.COMPACT

    val useTopFloatingTabBar: Boolean
        get() = tier == WindowTier.MEDIUM || tier == WindowTier.EXPANDED

    val useNavigationRail: Boolean
        get() = false

    val useSidebar: Boolean
        get() = tier == WindowTier.MEDIUM || tier == WindowTier.EXPANDED || tier == WindowTier.DESKTOP

    val useDesktopTopBar: Boolean
        get() = tier == WindowTier.DESKTOP

    val useSplitDetail: Boolean
        get() = (tier == WindowTier.MEDIUM && (widthDp >= 600.dp || foldPosture == FoldPosture.BOOK)) ||
            tier == WindowTier.EXPANDED ||
            tier == WindowTier.DESKTOP

    val useTwoPanePlayer: Boolean
        get() = tier == WindowTier.MEDIUM || tier == WindowTier.EXPANDED || tier == WindowTier.DESKTOP

    val bottomContentOverlayPadding: Dp
        get() = when {
            useDesktopTopBar -> 28.dp
            useBottomTabBar && !isDetailOpen && hasMiniPlayer -> 164.dp
            useBottomTabBar && !isDetailOpen -> 96.dp
            hasMiniPlayer -> 100.dp
            else -> 28.dp
        }
}

val LocalAdaptiveLayout = staticCompositionLocalOf { AdaptiveLayoutInfo() }

@Composable
fun ProvideAdaptiveLayout(
    hasMiniPlayer: Boolean = false,
    isDetailOpen: Boolean = false,
    content: @Composable (AdaptiveLayoutInfo) -> Unit
) {
    val context = LocalContext.current
    var foldPosture by remember { mutableStateOf(FoldPosture.FLAT) }

    LaunchedEffect(context) {
        val activity = context as? Activity ?: return@LaunchedEffect
        try {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .collect { layoutInfo ->
                    val foldingFeature = layoutInfo.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull()
                    foldPosture = when {
                        foldingFeature == null -> FoldPosture.FLAT
                        foldingFeature.state == FoldingFeature.State.HALF_OPENED &&
                            foldingFeature.orientation == FoldingFeature.Orientation.VERTICAL -> FoldPosture.BOOK
                        foldingFeature.state == FoldingFeature.State.HALF_OPENED &&
                            foldingFeature.orientation == FoldingFeature.Orientation.HORIZONTAL -> FoldPosture.TABLETOP
                        else -> FoldPosture.FLAT
                    }
                }
        } catch (_: Throwable) {
            foldPosture = FoldPosture.FLAT
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val tier = when {
            w >= 1200.dp -> WindowTier.DESKTOP
            w >= 840.dp -> WindowTier.EXPANDED
            w >= 600.dp || (w >= 520.dp && h < 480.dp) || foldPosture != FoldPosture.FLAT -> WindowTier.MEDIUM
            else -> WindowTier.COMPACT
        }
        val info = remember(tier, foldPosture, w, h, hasMiniPlayer, isDetailOpen) {
            AdaptiveLayoutInfo(
                tier = tier,
                foldPosture = foldPosture,
                widthDp = w,
                heightDp = h,
                hasMiniPlayer = hasMiniPlayer,
                isDetailOpen = isDetailOpen
            )
        }
        CompositionLocalProvider(LocalAdaptiveLayout provides info) {
            content(info)
        }
    }
}
