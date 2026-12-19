package com.hlhaya.porta.ui.plaza

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaSnapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ModelVendor(val label: String, val lightTint: Color, val darkTint: Color) {
    ANTHROPIC("Claude", Color(0xFFB85A34), Color(0xFFE28A62)),
    OPENAI("OpenAI", Color(0xFF0F6B48), Color(0xFF3FD18C)),
    GOOGLE("Gemini", Color(0xFF2860B8), Color(0xFF6DA6FF)),
    DEEPSEEK("DeepSeek", Color(0xFF3B4BB8), Color(0xFF7D8FFF)),
    XAI("Grok", Color(0xFF2E3136), Color(0xFFD0D5DC)),
    QWEN("Qwen", Color(0xFF6B46B8), Color(0xFFA988FF)),
    META("Llama", Color(0xFF2A628F), Color(0xFF6BAEE0)),
    OTHER("其他", Color(0xFF5D625E), Color(0xFF9EA49F)),
}

data class ModelMeta(
    val rawId: String,
    val displayName: String,
    val vendor: ModelVendor,
    val tags: List<String>,
)

data class ParsedBalance(
    val label: String,
    val amount: String,
    val unit: String,
    val available: Boolean,
)

object ModelCatalog {
    fun inferVendor(rawId: String): ModelVendor {
        val id = rawId.trim().lowercase()
        val tail = id.substringAfterLast('/')
        return when {
            tail.contains("claude") || id.startsWith("anthropic/") -> ModelVendor.ANTHROPIC
            tail.startsWith("gpt") || tail.startsWith("chatgpt") ||
                tail.matches(Regex("^o[1-9](-.*)?$")) || id.startsWith("openai/") -> ModelVendor.OPENAI
            tail.contains("gemini") || tail.contains("gemma") || id.startsWith("google/") -> ModelVendor.GOOGLE
            tail.contains("deepseek") -> ModelVendor.DEEPSEEK
            tail.contains("grok") || id.startsWith("x-ai/") -> ModelVendor.XAI
            tail.contains("qwen") || tail.contains("qwq") -> ModelVendor.QWEN
            tail.contains("llama") || id.startsWith("meta-") -> ModelVendor.META
            else -> ModelVendor.OTHER
        }
    }

    fun vendorFromProvider(serverProvider: String): ModelVendor? {
        val p = serverProvider.trim().lowercase()
        if (p.isEmpty()) return null
        return when {
            p.contains("anthropic") || p.contains("claude") -> ModelVendor.ANTHROPIC
            p.contains("openai") || p.contains("chatgpt") -> ModelVendor.OPENAI
            p.contains("google") || p.contains("gemini") -> ModelVendor.GOOGLE
            p.contains("deepseek") -> ModelVendor.DEEPSEEK
            p.contains("xai") || p.contains("x-ai") || p.contains("grok") -> ModelVendor.XAI
            p.contains("qwen") || p.contains("alibaba") || p.contains("aliyun") -> ModelVendor.QWEN
            p.contains("meta") || p.contains("llama") -> ModelVendor.META
            else -> null
        }
    }

    fun formatContextWindow(tokens: Long): String = when {
        tokens >= 1_000_000L && tokens % 1_000_000L == 0L -> "${tokens / 1_000_000L}M"
        tokens >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", tokens / 1_000_000.0)
        tokens >= 1_000L -> "${tokens / 1_000L}K"
        else -> tokens.toString()
    }

    fun inspect(rawId: String, serverProvider: String = "", contextWindow: Long? = null): ModelMeta {
        val clean = rawId.trim()
        val vendor = vendorFromProvider(serverProvider) ?: inferVendor(clean)
        val tail = clean.substringAfterLast('/')
        val lower = tail.lowercase()
        val tokens = lower.split('-', '_', '.', '/')
        val tags = buildList {
            if (contextWindow != null && contextWindow >= 1_000L) {
                add("${formatContextWindow(contextWindow)} 上下文")
            }
            if ("r1" in tokens || "thinking" in tokens || "reasoner" in tokens ||
                "qwq" in tokens || "opus" in tokens || lower.matches(Regex("^o[1-9](-.*)?$"))
            ) add("推理")
            if ("haiku" in tokens || "flash" in tokens || "mini" in tokens ||
                "nano" in tokens || "lite" in tokens || "turbo" in tokens
            ) add("轻量")
            if ("vision" in tokens || lower.contains("4o") || lower.contains("gemini-2") ||
                lower.contains("gemini-3") || lower.contains("claude-3-5") || lower.contains("claude-3-7") ||
                lower.contains("claude-sonnet-4") || lower.contains("claude-opus-4") || lower.contains("gpt-5")
            ) add("多模态")
        }
        return ModelMeta(
            rawId = clean,
            displayName = formatDisplayName(tail),
            vendor = vendor,
            tags = tags.take(2),
        )
    }

    fun shortName(rawId: String): String {
        if (rawId.isBlank()) return ""
        return formatDisplayName(rawId.trim().substringAfterLast('/'))
    }

    private fun formatDisplayName(tail: String): String {
        if (tail.isBlank()) return ""
        // Strip trailing YYYYMMDD date stamps like -20241022 or -20250514 for clean editorial display
        val stripped = tail.replace(Regex("[-_]202\\d{5}$"), "")
        val parts = stripped.split('-', '_').filter { it.isNotBlank() }
        if (parts.isEmpty()) return tail
        val out = mutableListOf<String>()
        var i = 0
        while (i < parts.size) {
            val token = parts[i]
            val lower = token.lowercase()
            // Merge adjacent single-digit version pairs like claude-sonnet-4-6 -> 4.6, claude-3-5 -> 3.5
            if (token.length == 1 && token[0].isDigit() &&
                i + 1 < parts.size && parts[i + 1].length == 1 && parts[i + 1][0].isDigit()
            ) {
                out.add("$token.${parts[i + 1]}")
                i += 2
                continue
            }
            val pretty = when (lower) {
                "gpt" -> "GPT"
                "chatgpt" -> "ChatGPT"
                "claude" -> "Claude"
                "sonnet" -> "Sonnet"
                "opus" -> "Opus"
                "haiku" -> "Haiku"
                "gemini" -> "Gemini"
                "deepseek" -> "DeepSeek"
                "grok" -> "Grok"
                "qwen" -> "Qwen"
                "qwq" -> "QwQ"
                "llama" -> "Llama"
                "pro" -> "Pro"
                "flash" -> "Flash"
                "mini" -> "Mini"
                "nano" -> "Nano"
                "lite" -> "Lite"
                "max" -> "Max"
                "plus" -> "Plus"
                "turbo" -> "Turbo"
                "preview" -> "Preview"
                "thinking" -> "Thinking"
                "reasoner" -> "Reasoner"
                "chat" -> "Chat"
                "coder" -> "Coder"
                "r1" -> "R1"
                "v3" -> "V3"
                "4o" -> "4o"
                else -> if (lower.startsWith("o") && lower.length == 2 && lower[1].isDigit()) lower else token.replaceFirstChar { it.uppercase() }
            }
            // Merge GPT + version like "GPT" + "5.4" -> "GPT-5.4"
            if (out.isNotEmpty() && (out.last() == "GPT" || out.last() == "Grok" || out.last() == "Qwen") &&
                pretty.firstOrNull()?.isDigit() == true
            ) {
                out[out.lastIndex] = "${out.last()}-$pretty"
            } else {
                out.add(pretty)
            }
            i++
        }
        return out.joinToString(" ")
    }

    fun resolveBalanceHeadline(snapshot: PortaSnapshot): String {
        val raw = snapshot.balance.trim()
        val acct = snapshot.account.balanceText.trim()
        return when {
            snapshot.account.signedIn && acct.isNotEmpty() &&
                (raw.isEmpty() || raw == "额度暂不可用" || raw.startsWith("钱包余额")) -> acct
            raw.isNotEmpty() && raw != "额度暂不可用" -> raw
            acct.isNotEmpty() -> acct
            else -> ""
        }
    }

    fun parseBalance(raw: String): ParsedBalance {
        val text = raw.trim()
        if (text.isEmpty() || text == "额度暂不可用") {
            return ParsedBalance("可用余额", "—", "", false)
        }
        if (text.contains("不限")) {
            return ParsedBalance("订阅方案", "不限额度", "", true)
        }
        val parts = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.size >= 3) {
            val label = parts[0]
            val unit = parts.last().takeIf { it == "CNY" || it == "USD" }.orEmpty()
            val amtRaw = parts.drop(1).let { if (unit.isNotEmpty()) it.dropLast(1) else it }.joinToString(" ")
            val cleanAmt = amtRaw.removePrefix("¥").removePrefix("$")
            val sym = when {
                amtRaw.startsWith("¥") || unit == "CNY" -> "¥"
                amtRaw.startsWith("$") || unit == "USD" -> "$"
                else -> ""
            }
            return ParsedBalance(label, "$sym$cleanAmt", unit, true)
        }
        return ParsedBalance("账户额度", text, "", true)
    }
}

object FavoriteModelsStore {
    private const val PREFS = "porta_model_prefs"
    private const val KEY_FAVS = "favorite_models"

    fun load(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_FAVS, emptySet())
            ?.toSet()
            ?: emptySet()

    fun toggle(context: Context, modelId: String): Set<String> {
        val next = load(context).toMutableSet()
        if (!next.add(modelId)) next.remove(modelId)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_FAVS, next).apply()
        return next
    }
}

@Composable
fun VendorMark(
    vendor: ModelVendor,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    badgeStyle: Boolean = true,
) {
    val isDark = LocalPortaColors.current.isDark
    val tint = if (isDark) vendor.darkTint else vendor.lightTint
    val glyphSize = if (badgeStyle) size * 0.58f else size

    val content: @Composable () -> Unit = {
        Canvas(modifier = Modifier.size(glyphSize)) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = this.size.minDimension * 0.42f
            val stroke = Stroke(width = (this.size.minDimension * 0.115f).coerceAtLeast(1.4f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (vendor) {
                ModelVendor.ANTHROPIC -> {
                    // 6-ray architectural starburst
                    for (k in 0 until 6) {
                        val a = (k * 60.0 - 90.0) * PI / 180.0
                        val len = if (k % 2 == 0) r else r * 0.72f
                        drawLine(tint, Offset(cx, cy), Offset(cx + (cos(a) * len).toFloat(), cy + (sin(a) * len).toFloat()), stroke.width, StrokeCap.Round)
                    }
                }
                ModelVendor.OPENAI -> {
                    // Clean hexagonal ring with inner core dot
                    val hex = Path().apply {
                        for (k in 0 until 6) {
                            val a = (k * 60.0 - 90.0) * PI / 180.0
                            val x = cx + (cos(a) * r).toFloat()
                            val y = cy + (sin(a) * r).toFloat()
                            if (k == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        close()
                    }
                    drawPath(hex, tint, style = stroke)
                    drawCircle(tint, radius = r * 0.24f, center = Offset(cx, cy))
                }
                ModelVendor.GOOGLE -> {
                    // Crisp 4-point diamond spark
                    val spark = Path().apply {
                        moveTo(cx, cy - r)
                        quadraticTo(cx, cy, cx + r, cy)
                        quadraticTo(cx, cy, cx, cy + r)
                        quadraticTo(cx, cy, cx - r, cy)
                        quadraticTo(cx, cy, cx, cy - r)
                        close()
                    }
                    drawPath(spark, tint)
                }
                ModelVendor.DEEPSEEK -> {
                    // Twin parallel wave arcs
                    val p = Path().apply {
                        moveTo(cx - r, cy - r * 0.2f)
                        quadraticTo(cx - r * 0.3f, cy - r * 0.9f, cx + r * 0.2f, cy - r * 0.2f)
                        quadraticTo(cx + r * 0.6f, cy + r * 0.3f, cx + r, cy - r * 0.25f)
                        moveTo(cx - r * 0.85f, cy + r * 0.45f)
                        quadraticTo(cx - r * 0.15f, cy - r * 0.15f, cx + r * 0.35f, cy + r * 0.45f)
                        quadraticTo(cx + r * 0.7f, cy + r * 0.85f, cx + r * 0.95f, cy + r * 0.4f)
                    }
                    drawPath(p, tint, style = stroke)
                }
                ModelVendor.XAI -> {
                    // Orbital ring with crisp diagonal slash
                    drawCircle(tint, radius = r * 0.82f, center = Offset(cx, cy), style = stroke)
                    drawLine(tint, Offset(cx - r * 0.9f, cy + r * 0.9f), Offset(cx + r * 0.9f, cy - r * 0.9f), stroke.width, StrokeCap.Round)
                }
                ModelVendor.QWEN -> {
                    // Faceted diamond prism
                    val d = Path().apply {
                        moveTo(cx, cy - r); lineTo(cx + r * 0.88f, cy); lineTo(cx, cy + r); lineTo(cx - r * 0.88f, cy); close()
                    }
                    drawPath(d, tint, style = stroke)
                    drawLine(tint, Offset(cx, cy - r * 0.45f), Offset(cx, cy + r * 0.45f), stroke.width, StrokeCap.Round)
                }
                ModelVendor.META -> {
                    // Balanced twin-loop ribbon
                    val m = Path().apply {
                        moveTo(cx - r * 0.95f, cy + r * 0.2f)
                        cubicTo(cx - r * 0.95f, cy - r * 0.85f, cx - r * 0.15f, cy - r * 0.85f, cx, cy)
                        cubicTo(cx + r * 0.15f, cy + r * 0.85f, cx + r * 0.95f, cy + r * 0.85f, cx + r * 0.95f, cy - r * 0.2f)
                    }
                    drawPath(m, tint, style = stroke)
                }
                ModelVendor.OTHER -> {
                    drawCircle(tint, radius = r * 0.72f, center = Offset(cx, cy), style = stroke)
                }
            }
        }
    }

    if (badgeStyle) {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.30f))
                .background(tint.copy(alpha = if (isDark) 0.16f else 0.11f)),
            contentAlignment = Alignment.Center,
        ) { content() }
    } else {
        Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) { content() }
    }
}
