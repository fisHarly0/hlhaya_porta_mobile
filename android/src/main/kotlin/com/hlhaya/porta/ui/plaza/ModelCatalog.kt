package com.hlhaya.porta.ui.plaza

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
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
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaColors
import com.hlhaya.porta.ui.theme.PortaSnapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ModelVendor(val label: String) {
    ANTHROPIC("Claude"),
    OPENAI("OpenAI"),
    GOOGLE("Gemini"),
    DEEPSEEK("DeepSeek"),
    XAI("Grok"),
    QWEN("Qwen"),
    META("Llama"),
    OTHER("其他"),
}

internal fun vendorTint(vendor: ModelVendor, colors: PortaColors): Color = when (vendor) {
    ModelVendor.ANTHROPIC -> colors.money
    ModelVendor.OPENAI -> colors.primary
    ModelVendor.GOOGLE -> colors.info
    ModelVendor.DEEPSEEK -> colors.info
    ModelVendor.XAI -> colors.text
    ModelVendor.QWEN -> colors.warning
    ModelVendor.META -> colors.info
    ModelVendor.OTHER -> colors.textSecondary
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
                "qwq" in tokens || "opus" in tokens || "argon" in tokens ||
                lower.matches(Regex("^o[1-9](-.*)?$"))
            ) add("推理")
            if ("haiku" in tokens || "flash" in tokens || "mini" in tokens ||
                "nano" in tokens || "lite" in tokens || "turbo" in tokens ||
                "helium" in tokens || "neon" in tokens
            ) add("轻量")
            if ("vision" in tokens || lower.contains("4o") || lower.contains("gemini-2") ||
                lower.contains("gemini-3") || lower.contains("gemini-4") || lower.contains("gemini-helium") ||
                lower.contains("claude-3-5") || lower.contains("claude-3-7") ||
                lower.contains("claude-sonnet-4") || lower.contains("claude-opus-4") ||
                lower.contains("claude-sonnet-5") || lower.contains("claude-opus-5") ||
                lower.contains("gpt-5") || lower.contains("gpt-6")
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
        val stripped = tail.replace(Regex("[-_]202\\d{5}$"), "")
        val parts = stripped.split('-', '_').filter { it.isNotBlank() }
        if (parts.isEmpty()) return tail
        val out = mutableListOf<String>()
        var i = 0
        while (i < parts.size) {
            val token = parts[i]
            val lower = token.lowercase()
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
                "glm" -> "GLM"
                "kimi" -> "Kimi"
                "minimax" -> "MiniMax"
                "fable" -> "Fable"
                else -> if (lower.startsWith("o") && lower.length == 2 && lower[1].isDigit()) lower else token.replaceFirstChar { it.uppercase() }
            }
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
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val tint = vendorTint(vendor, colors)
    val glyphSize = if (badgeStyle) size * 0.58f else size

    val content: @Composable () -> Unit = {
        Canvas(modifier = Modifier.size(glyphSize)) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = this.size.minDimension * 0.42f
            val stroke = Stroke(width = (this.size.minDimension * 0.115f).coerceAtLeast(1.4f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (vendor) {
                ModelVendor.ANTHROPIC -> {
                    for (k in 0 until 6) {
                        val a = (k * 60.0 - 90.0) * PI / 180.0
                        val len = if (k % 2 == 0) r else r * 0.72f
                        drawLine(tint, Offset(cx, cy), Offset(cx + (cos(a) * len).toFloat(), cy + (sin(a) * len).toFloat()), stroke.width, StrokeCap.Round)
                    }
                }
                ModelVendor.OPENAI -> {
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
                    drawCircle(tint, radius = r * 0.82f, center = Offset(cx, cy), style = stroke)
                    drawLine(tint, Offset(cx - r * 0.9f, cy + r * 0.9f), Offset(cx + r * 0.9f, cy - r * 0.9f), stroke.width, StrokeCap.Round)
                }
                ModelVendor.QWEN -> {
                    val d = Path().apply {
                        moveTo(cx, cy - r); lineTo(cx + r * 0.88f, cy); lineTo(cx, cy + r); lineTo(cx - r * 0.88f, cy); close()
                    }
                    drawPath(d, tint, style = stroke)
                    drawLine(tint, Offset(cx, cy - r * 0.45f), Offset(cx, cy + r * 0.45f), stroke.width, StrokeCap.Round)
                }
                ModelVendor.META -> {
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
        val badgeShape = if (size >= 28.dp) shapes.s else shapes.xs
        Box(
            modifier = modifier
                .size(size)
                .clip(badgeShape)
                .background(tint.copy(alpha = if (colors.isDark) 0.14f else 0.10f)),
            contentAlignment = Alignment.Center,
        ) { content() }
    } else {
        Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) { content() }
    }
}
