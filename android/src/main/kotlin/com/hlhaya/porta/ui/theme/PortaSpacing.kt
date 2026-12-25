package com.hlhaya.porta.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Unified 4dp spatial grid, 6-tier corner radii, 1dp outline stroke, and 48dp touch target (DESIGN.md §4).
 * Composable surfaces should prefer `LocalPortaShapes.current` so Terminal mode zeroes corner radii automatically.
 */
@Immutable
object PortaSpacing {
    val space1: Dp = 4.dp
    val space2: Dp = 8.dp
    val space3: Dp = 12.dp
    val space4: Dp = 16.dp
    val space6: Dp = 24.dp
    val space8: Dp = 32.dp

    val gutter: Dp = 16.dp
    val gutterWide: Dp = 24.dp
    val sectionGap: Dp = 28.dp
    val headerToContent: Dp = 8.dp
    val rowPaddingV: Dp = 12.dp
    val stackGap: Dp = 12.dp
    val inline: Dp = 8.dp

    val hairline: Dp = 1.dp
    val touchTarget: Dp = 48.dp

    val radiusXs: Dp = 6.dp
    val radiusS: Dp = 10.dp
    val radiusM: Dp = 14.dp
    val radiusL: Dp = 20.dp
    val radiusXl: Dp = 28.dp
    val radiusFull: Dp = 999.dp

    val shapeXs: RoundedCornerShape = StudioShapes.xs
    val shapeS: RoundedCornerShape = StudioShapes.s
    val shapeM: RoundedCornerShape = StudioShapes.m
    val shapeL: RoundedCornerShape = StudioShapes.l
    val shapeXl: RoundedCornerShape = StudioShapes.xl
    val shapeFull: RoundedCornerShape = StudioShapes.full
}
