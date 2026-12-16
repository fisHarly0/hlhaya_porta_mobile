package com.hlhaya.porta.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Unified 4dp spatial grid, corner radii, hairline stroke, and minimum touch target (Visual Spec v1 §3).
 */
@Immutable
object PortaSpacing {
    val space1: Dp = 4.dp
    val space2: Dp = 8.dp
    val space3: Dp = 12.dp
    val space4: Dp = 16.dp
    val space6: Dp = 24.dp
    val space8: Dp = 32.dp

    val hairline: Dp = 0.5.dp
    val touchTarget: Dp = 48.dp

    val radiusS: Dp = 8.dp
    val radiusM: Dp = 12.dp
    val radiusL: Dp = 20.dp
    val radiusFull: Dp = 999.dp

    val shapeS: RoundedCornerShape = RoundedCornerShape(radiusS)
    val shapeM: RoundedCornerShape = RoundedCornerShape(radiusM)
    val shapeL: RoundedCornerShape = RoundedCornerShape(radiusL)
    val shapeFull: RoundedCornerShape = RoundedCornerShape(radiusFull)
}
