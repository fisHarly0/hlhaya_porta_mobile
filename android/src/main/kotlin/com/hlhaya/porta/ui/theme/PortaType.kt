package com.hlhaya.porta.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Unified Porta typography scale (Visual Spec v1 §2).
 * Every text element under ui/ consumes one of these 8 semantic roles instead of bare `.sp` literals.
 */
@Immutable
object PortaType {
    val display: TextStyle = TextStyle(
        fontSize = 34.sp,
        lineHeight = 40.sp,
        fontWeight = FontWeight.Medium,
        fontFeatureSettings = "tnum",
    )

    val title: TextStyle = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
    )

    val body: TextStyle = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
    )

    val label: TextStyle = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
    )

    val caption: TextStyle = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
    )

    val micro: TextStyle = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
    )

    val mono: TextStyle = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum",
    )

    val monoMicro: TextStyle = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = FontFamily.Monospace,
        letterSpacing = 1.6.sp,
        fontFeatureSettings = "tnum",
    )

    fun toMaterialTypography(): Typography = Typography(
        displaySmall = display,
        headlineSmall = title,
        titleLarge = title,
        titleMedium = label,
        bodyLarge = body,
        bodyMedium = label,
        bodySmall = caption,
        labelLarge = label,
        labelMedium = caption,
        labelSmall = micro,
    )
}

fun TextStyle.tnum(): TextStyle = copy(fontFeatureSettings = "tnum")
