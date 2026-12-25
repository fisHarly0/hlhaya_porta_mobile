package com.hlhaya.porta.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Unified Porta Studio 2 typography scale (DESIGN.md §3.2).
 * Leaves `fontFamily = null` on semantic roles so MaterialTheme's root `ProvideTextStyle`
 * switches seamlessly between system sans-serif (Studio) and `FontFamily.Monospace` (Terminal).
 */
@Immutable
object PortaType {
    val displaySmall: TextStyle = TextStyle(
        fontSize = 32.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )

    val headlineSmall: TextStyle = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
    )

    val titleLarge: TextStyle = TextStyle(
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
    )

    val titleMedium: TextStyle = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
    )

    val bodyLarge: TextStyle = TextStyle(
        fontSize = 16.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Normal,
    )

    val bodyMedium: TextStyle = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
    )

    val bodySmall: TextStyle = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
    )

    val labelLarge: TextStyle = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    )

    val labelMedium: TextStyle = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    )

    val labelSmall: TextStyle = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
    )

    /** Reserved strictly for code blocks and aligned numeric tokens (DESIGN.md §3.1). */
    val code: TextStyle = TextStyle(
        fontSize = 13.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        fontFamily = FontFamily.Monospace,
        fontFeatureSettings = "tnum",
    )

    // Compatibility aliases mapped cleanly to v2 roles (zero decorative tracking)
    val display: TextStyle = displaySmall
    val title: TextStyle = titleLarge
    val body: TextStyle = bodyLarge
    val label: TextStyle = labelLarge
    val caption: TextStyle = bodyMedium
    val micro: TextStyle = labelMedium
    val mono: TextStyle = code
    val monoMicro: TextStyle = labelMedium.tnum()

    fun toMaterialTypography(family: FontFamily = FontFamily.Default): Typography = Typography(
        displaySmall = displaySmall.copy(fontFamily = family),
        headlineSmall = headlineSmall.copy(fontFamily = family),
        titleLarge = titleLarge.copy(fontFamily = family),
        titleMedium = titleMedium.copy(fontFamily = family),
        bodyLarge = bodyLarge.copy(fontFamily = family),
        bodyMedium = bodyMedium.copy(fontFamily = family),
        bodySmall = bodySmall.copy(fontFamily = family),
        labelLarge = labelLarge.copy(fontFamily = family),
        labelMedium = labelMedium.copy(fontFamily = family),
        labelSmall = labelSmall.copy(fontFamily = family),
    )
}

fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")
