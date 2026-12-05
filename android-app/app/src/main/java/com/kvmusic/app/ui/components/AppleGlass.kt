package com.kvmusic.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kvmusic.app.ui.theme.AppleTheme
import com.kvmusic.app.ui.theme.MediaControlWhite

enum class GlassVariant {
    REGULAR,
    CLEAR
}

/**
 * Apple Liquid Glass functional layer surface (`liquid-glass.md`).
 * Used exclusively on floating navigation, toolbars, sidebars, MiniPlayer, and media overlays —
 * NEVER on content-layer cards, rows, or backgrounds.
 */
@Composable
fun AppleGlassSurface(
    modifier: Modifier = Modifier,
    variant: GlassVariant = GlassVariant.REGULAR,
    shape: Shape = RoundedCornerShape(24.dp),
    elevation: Dp = 14.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = AppleTheme.colors
    val fillColor = when (variant) {
        GlassVariant.REGULAR -> colors.glassRegular
        GlassVariant.CLEAR -> colors.glassClear
    }
    val borderBrush = if (variant == GlassVariant.CLEAR) {
        Brush.verticalGradient(
            colors = listOf(Color(0x4DFFFFFF), Color(0x1AFFFFFF))
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(colors.glassBorderTop, colors.glassBorderBottom)
        )
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.16f),
                spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.50f else 0.14f)
            )
            .clip(shape)
            .background(fillColor)
            .border(width = 1.dp, brush = borderBrush, shape = shape),
        content = content
    )
}

/**
 * Scroll edge effect fading content softly into `bgPrimary` beneath floating Liquid Glass bars.
 */
@Composable
fun ScrollEdgeFade(
    isTop: Boolean,
    height: Dp,
    modifier: Modifier = Modifier
) {
    val bg = AppleTheme.colors.bgPrimary
    val stops = if (isTop) {
        listOf(bg, bg.copy(alpha = 0.88f), Color.Transparent)
    } else {
        listOf(Color.Transparent, bg.copy(alpha = 0.88f), bg)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(colors = stops))
    )
}

/**
 * Opaque grouped content card (`color.md` + `liquid-glass.md`: content layer never uses glass).
 */
@Composable
fun AppleGroupCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = AppleTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.bgSecondary,
        border = BorderStroke(0.5.dp, colors.separator),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(content = content)
    }
}

@Composable
fun AppleSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            if (!eyebrow.isNullOrBlank()) {
                Text(
                    text = eyebrow.uppercase(),
                    style = type.caption2,
                    color = colors.labelTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = title,
                style = type.title2,
                color = colors.labelPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Surface(
                onClick = onActionClick,
                shape = RoundedCornerShape(20.dp),
                color = colors.bgTertiary,
                border = BorderStroke(0.5.dp, colors.separator),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = type.footnote,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun AppleFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppleTheme.colors
    val type = AppleTheme.typography
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val containerColor = when {
        selected -> colors.accentButtonBg
        isHovered -> colors.hoverOverlay
        else -> colors.bgSecondary
    }
    val textColor = if (selected) colors.accentButtonText else colors.labelPrimary

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = if (selected) null else BorderStroke(0.5.dp, colors.separator),
        modifier = modifier.heightIn(min = 38.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = type.subhead,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun AppleCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDarkMediaSurface: Boolean = false,
    tint: Color? = null,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp
) {
    val colors = AppleTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val resolvedBg = when {
        onDarkMediaSurface && isHovered -> Color(0x3DFFFFFF)
        onDarkMediaSurface -> Color(0x24FFFFFF)
        isHovered -> colors.hoverOverlay
        else -> colors.bgTertiary
    }
    val resolvedTint = tint ?: if (onDarkMediaSurface) MediaControlWhite else colors.labelPrimary

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(resolvedBg)
            .border(
                width = 0.5.dp,
                color = if (onDarkMediaSurface) Color(0x2EFFFFFF) else colors.separator,
                shape = CircleShape
            )
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = resolvedTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun Modifier.applePointerHover(shape: Shape = RoundedCornerShape(12.dp)): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val overlay = AppleTheme.colors.hoverOverlay
    return this
        .clip(shape)
        .hoverable(interactionSource)
        .then(if (isHovered) Modifier.background(overlay) else Modifier)
}

/**
 * Vector rendition of KV Music's squircle emblem:
 * flame-vermilion gradient squircle, obsidian studio disc, and 7 harmonic waveform bars.
 */
@Composable
fun KvMusicBrandMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension / 512f
        val squircleOffset = Offset(16f * s, 16f * s)
        val squircleSize = Size(480f * s, 480f * s)
        val squircleRadius = CornerRadius(112f * s, 112f * s)

        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFF7A00),
                    Color(0xFFFF5500),
                    Color(0xFFCC3700)
                ),
                start = Offset(48f * s, 24f * s),
                end = Offset(464f * s, 488f * s)
            ),
            topLeft = squircleOffset,
            size = squircleSize,
            cornerRadius = squircleRadius
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color.White.copy(alpha = 0.02f),
                    Color.Black.copy(alpha = 0.18f)
                )
            ),
            topLeft = squircleOffset,
            size = squircleSize,
            cornerRadius = squircleRadius
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.20f),
            topLeft = Offset(20f * s, 20f * s),
            size = Size(472f * s, 472f * s),
            cornerRadius = CornerRadius(108f * s, 108f * s),
            style = Stroke(width = 4f * s)
        )

        val center = Offset(256f * s, 256f * s)
        drawCircle(color = Color(0xFF111318), radius = 178f * s, center = center)
        drawCircle(
            color = Color(0xFFFF6A00).copy(alpha = 0.36f),
            radius = 178f * s,
            center = center,
            style = Stroke(width = 4f * s)
        )
        drawCircle(
            color = Color(0xFFFF6A00).copy(alpha = 0.22f),
            radius = 156f * s,
            center = center,
            style = Stroke(width = 2.5f * s)
        )

        val barWidth = 20f * s
        val barCorner = CornerRadius(10f * s, 10f * s)
        val bars = listOf(
            Triple(150f, 218f, 76f) to Color(0xF5FFE8D6),
            Triple(182f, 190f, 132f) to Color(0xF5FFFFFF),
            Triple(214f, 160f, 192f) to Color(0xFFFF6A00),
            Triple(246f, 144f, 224f) to Color(0xFFFFFFFF),
            Triple(278f, 170f, 172f) to Color(0xFFFF6A00),
            Triple(310f, 200f, 112f) to Color(0xF5FFFFFF),
            Triple(342f, 223f, 66f) to Color(0xF5FFE8D6)
        )
        bars.forEach { (rect, color) ->
            val (x, y, h) = rect
            drawRoundRect(
                color = color,
                topLeft = Offset(x * s, y * s),
                size = Size(barWidth, h * s),
                cornerRadius = barCorner
            )
        }
    }
}
