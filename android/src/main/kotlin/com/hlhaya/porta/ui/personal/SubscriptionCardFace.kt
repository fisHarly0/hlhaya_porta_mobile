package com.hlhaya.porta.ui.personal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import kotlinx.coroutines.launch

internal fun cardAccentColor(kind: String, isDark: Boolean): Color = when (kind) {
    "checkin" -> if (isDark) Color(0xFF67E8F9) else Color(0xFF0E7490)
    "monthly" -> if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    "unlimited" -> if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
    else -> if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857) // pass
}

internal fun cardBorderBrush(kind: String, isDark: Boolean, accent: Color): Brush =
    if (kind == "unlimited") {
        val gold1 = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
        val gold2 = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
        val gold3 = if (isDark) Color(0xFFB45309) else Color(0xFF92400E)
        Brush.linearGradient(listOf(gold1, gold3, gold1, gold3, gold2))
    } else {
        Brush.linearGradient(listOf(accent.copy(alpha = 0.42f), accent.copy(alpha = 0.28f)))
    }

internal fun cardSurfaceBrush(kind: String, isDark: Boolean, panel: Color, bg: Color): Brush =
    if (kind == "unlimited") {
        if (isDark) {
            Brush.linearGradient(listOf(Color(0xFF2B1C06), panel, bg))
        } else {
            Brush.linearGradient(listOf(Color(0xFFFFF8E6), panel, panel))
        }
    } else {
        Brush.linearGradient(listOf(panel, panel))
    }

/**
 * Clean-room Jetpack Compose credential card matching live harly-api subscription-card.css:
 * - Sharp rectangular frame with 4-corner 14dp reticle marks and subtle vertical grid lines
 * - Unlimited (active): metallic gold gradient border, 12s diagonal 8-deg sheen, 6s title glint
 * - Check-in success: 650ms cyan diagonal sweep, reticle glow pulse, spring-stamped badge
 */
@Composable
fun SubscriptionCardFace(
    period: CardPeriodItem,
    justCheckedInAmountMinor: Long? = null,
    celebrationSeq: Int = 0,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val plan = period.plan
    val isDark = colors.isDark
    val isUnlimited = plan.kind == "unlimited"
    val isActive = period.status == "active"

    val accent = cardAccentColor(plan.kind, isDark)
    val gold1 = if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)

    // Unlimited card low-frequency animations matching CSS: 12s sheen + 6s title glint
    val unlimitedSheen = if (isUnlimited && isActive && motion.enabled) {
        rememberInfiniteTransition(label = "sc_unlimited_sheen").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(12_000, easing = LinearEasing), RepeatMode.Restart),
            label = "sheen_cycle",
        ).value
    } else -1f

    val unlimitedGlint = if (isUnlimited && isActive && motion.enabled) {
        rememberInfiniteTransition(label = "sc_unlimited_glint").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(6_000, easing = LinearEasing), RepeatMode.Restart),
            label = "glint_cycle",
        ).value
    } else 0f

    // Check-in celebration sweep & corner-reticle flash
    val checkInSweep = remember(period.periodId) { Animatable(0f) }
    val reticleFlash = remember(period.periodId) { Animatable(0f) }
    LaunchedEffect(celebrationSeq) {
        if (celebrationSeq > 0 && justCheckedInAmountMinor != null && motion.enabled) {
            launch {
                checkInSweep.snapTo(0f)
                checkInSweep.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
            }
            launch {
                reticleFlash.snapTo(1f)
                reticleFlash.animateTo(0f, tween(520, easing = FastOutSlowInEasing))
            }
        }
    }

    val cardAlpha = if (period.status in listOf("scheduled", "expired", "revoked")) 0.64f else 1f
    val borderBrush = cardBorderBrush(plan.kind, isDark, accent)
    val surfaceBrush = cardSurfaceBrush(plan.kind, isDark, colors.panel, colors.bg)
    val serial = remember(plan.id, period.periodId) {
        "${plan.id.toString().padStart(4, '0')}-${period.periodId.toString().padStart(6, '0')}"
    }
    val shape = RoundedCornerShape(2.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .alpha(cardAlpha)
            .clip(shape)
            .background(surfaceBrush)
            .border(width = if (isUnlimited) 1.2.dp else 1.dp, brush = borderBrush, shape = shape)
            .heightIn(min = if (isUnlimited) 172.dp else 156.dp),
    ) {
        // Vertical 24dp hairline grid + 4-corner 14dp precision reticle marks + diagonal sheen sweeps
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val gridStep = 24.dp.toPx()
            val gridColor = if (isDark) Color.White.copy(alpha = 0.032f) else Color.Black.copy(alpha = 0.035f)
            var x = gridStep
            while (x < w) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                x += gridStep
            }

            // 4-corner precision reticles (inset 6dp, arm 14dp, thickness 1.2dp)
            val inset = 6.dp.toPx()
            val arm = 14.dp.toPx()
            val stroke = 1.2.dp.toPx() + reticleFlash.value * 1.4.dp.toPx()
            val retAlpha = ((if (isUnlimited) 1f else 0.8f) + reticleFlash.value * 0.2f).coerceIn(0f, 1f)
            val retColor = accent.copy(alpha = retAlpha)
            // Top-left
            drawLine(retColor, Offset(inset, inset), Offset(inset + arm, inset), stroke)
            drawLine(retColor, Offset(inset, inset), Offset(inset, inset + arm), stroke)
            // Top-right
            drawLine(retColor, Offset(w - inset - arm, inset), Offset(w - inset, inset), stroke)
            drawLine(retColor, Offset(w - inset, inset), Offset(w - inset, inset + arm), stroke)
            // Bottom-left
            drawLine(retColor, Offset(inset, h - inset), Offset(inset + arm, h - inset), stroke)
            drawLine(retColor, Offset(inset, h - inset - arm), Offset(inset, h - inset), stroke)
            // Bottom-right
            drawLine(retColor, Offset(w - inset - arm, h - inset), Offset(w - inset, h - inset), stroke)
            drawLine(retColor, Offset(w - inset, h - inset - arm), Offset(w - inset, h - inset), stroke)

            // Unlimited card 12s sheen sweep (runs during 0..17% of cycle at 8 deg)
            if (unlimitedSheen in 0f..0.17f) {
                val t = (unlimitedSheen / 0.16f).coerceIn(0f, 1f)
                val eased = FastOutSlowInEasing.transform(t)
                val alphaFactor = when {
                    unlimitedSheen < 0.04f -> unlimitedSheen / 0.04f
                    unlimitedSheen > 0.16f -> (0.17f - unlimitedSheen) / 0.01f
                    else -> 1f
                }.coerceIn(0f, 1f)
                val bandW = w * 0.36f
                val bandX = -bandW + (w + bandW * 2.2f) * eased
                rotate(degrees = 8f, pivot = Offset(bandX + bandW / 2f, h / 2f)) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFFFECB4).copy(alpha = 0.14f * alphaFactor),
                                Color(0xFFFFF8E1).copy(alpha = 0.24f * alphaFactor),
                                Color(0xFFFFECB4).copy(alpha = 0.14f * alphaFactor),
                                Color.Transparent,
                            ),
                            startX = bandX,
                            endX = bandX + bandW,
                        ),
                        topLeft = Offset(bandX, -h * 0.4f),
                        size = Size(bandW, h * 1.8f),
                    )
                }
            }

            // Check-in celebration 650ms cyan sheen sweep
            if (checkInSweep.value > 0.001f && checkInSweep.value < 0.999f) {
                val t = checkInSweep.value
                val bandW = w * 0.42f
                val bandX = -bandW + (w + bandW * 2.2f) * t
                val alphaFactor = (1f - kotlin.math.abs(t - 0.5f) * 1.8f).coerceIn(0f, 1f)
                rotate(degrees = 8f, pivot = Offset(bandX + bandW / 2f, h / 2f)) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                accent.copy(alpha = 0.18f * alphaFactor),
                                Color.White.copy(alpha = if (isDark) 0.26f * alphaFactor else 0.45f * alphaFactor),
                                accent.copy(alpha = 0.18f * alphaFactor),
                                Color.Transparent,
                            ),
                            startX = bandX,
                            endX = bandX + bandW,
                        ),
                        topLeft = Offset(bandX, -h * 0.4f),
                        size = Size(bandW, h * 1.8f),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header row: kind tracking label + plan name + status badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = cardKindLabel(plan.kind),
                        color = accent,
                        fontSize = 10.sp,
                        letterSpacing = if (isUnlimited) 4.sp else 2.6.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Spacer(Modifier.height(3.dp))
                    val titleStyle = if (isUnlimited) {
                        val shimmerPos = when {
                            unlimitedGlint in 0.70f..0.85f -> (unlimitedGlint - 0.70f) / 0.15f
                            unlimitedGlint > 0.85f -> 1f - (unlimitedGlint - 0.85f) / 0.15f
                            else -> 0f
                        }
                        val hiColor = if (isDark) Color(0xFFFFF7DC) else Color(0xFFD97706)
                        val titleBrush = Brush.horizontalGradient(
                            colorStops = arrayOf(
                                0f to gold1,
                                shimmerPos.coerceIn(0.05f, 0.95f) to hiColor,
                                1f to gold1,
                            ),
                        )
                        TextStyle(
                            brush = titleBrush,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                    } else {
                        PortaType.title.copy(
                            fontSize = 17.sp,
                            lineHeight = 22.sp,
                            textDecoration = if (period.status == "revoked") TextDecoration.LineThrough else TextDecoration.None,
                        )
                    }
                    Text(
                        text = plan.name,
                        style = titleStyle,
                        color = if (isUnlimited) Color.Unspecified else colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(2.dp))
                        .background(accent.copy(alpha = 0.10f), RoundedCornerShape(2.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = cardStatusLabel(period.status),
                        color = accent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Core benefit description (never labels anything as free)
            Text(
                text = cardBenefitText(plan),
                color = accent,
                style = PortaType.caption,
                fontWeight = FontWeight.Medium,
            )

            // Footer: scope, date window, serial + check-in stamped badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = cardScopeText(plan.allModels, plan.groupIds, plan.modelNames),
                        color = colors.subText,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${period.startsAt.take(10).ifBlank { "—" }} → ${period.expiresAt.take(10).ifBlank { "—" }}",
                        color = colors.subText,
                        style = PortaType.monoMicro.tnum(),
                    )
                    Text(
                        text = "№ $serial",
                        color = colors.subText.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                AnimatedVisibility(
                    visible = justCheckedInAmountMinor != null,
                    enter = fadeIn(tween(180)) + scaleIn(
                        initialScale = 0.72f,
                        animationSpec = spring(dampingRatio = 0.56f, stiffness = 520f),
                    ),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .border(1.dp, accent, RoundedCornerShape(2.dp))
                            .background(accent.copy(alpha = 0.16f), RoundedCornerShape(2.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = accent, modifier = Modifier.size(13.dp))
                        Text(
                            text = "今日已签收 +${formatFen(justCheckedInAmountMinor ?: 0L)}",
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = PortaType.micro.tnum(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun GroupSubscriptionCard(sub: GroupSubscriptionItem, onRenewByCode: () -> Unit) {
    val colors = LocalPortaColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PortaSpacing.shapeL)
            .background(colors.panel)
            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeL)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(sub.groupName, color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
                Text("倍率 ×${sub.rateMultiplier}" + (sub.expiresAt?.let { " · 到期 ${it.take(10)}" } ?: " · 永久有效"), color = colors.subText, fontSize = 11.sp, style = PortaType.micro.tnum())
            }
            if (sub.status == "active") StudioTextButton("兑换码续期", onClick = onRenewByCode)
        }
        val rows = listOfNotNull(
            sub.dailyLimit?.takeIf { it > 0 }?.let { Triple("日额度", sub.dailyUsed, it) },
            sub.weeklyLimit?.takeIf { it > 0 }?.let { Triple("周额度", sub.weeklyUsed, it) },
            sub.monthlyLimit?.takeIf { it > 0 }?.let { Triple("月额度", sub.monthlyUsed, it) },
        )
        rows.forEach { (label, used, limit) ->
            val ratio = (used / limit).toFloat().coerceIn(0f, 1f)
            val barColor = when {
                ratio >= 0.90f -> colors.error
                ratio >= 0.70f -> Color(0xFFF59E0B)
                else -> colors.accent
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, color = colors.subText, fontSize = 11.sp)
                    Text("¥${"%.2f".format(used)} / ¥${"%.2f".format(limit)}", color = colors.text, fontSize = 11.sp, style = PortaType.monoMicro.tnum())
                }
                Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(colors.surfaceSunken)) {
                    Box(Modifier.fillMaxWidth(ratio.coerceAtLeast(0.02f)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(barColor))
                }
            }
        }
    }
}

@Composable
internal fun LedgerStat(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalPortaColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = colors.subText, fontSize = 11.sp)
        Text(value, color = colors.text, style = PortaType.label.tnum(), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun StatusBanner(text: String, isError: Boolean) {
    val colors = LocalPortaColors.current
    val tint = if (isError) colors.error else colors.accent
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PortaSpacing.shapeM)
            .background(tint.copy(alpha = 0.09f))
            .border(1.dp, tint.copy(alpha = 0.35f), PortaSpacing.shapeM)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(text = text, color = colors.text, style = PortaType.caption)
    }
}
