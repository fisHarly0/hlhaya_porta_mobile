package com.hlhaya.porta.ui.plaza

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.HexMark
import com.hlhaya.porta.ui.components.MonoTag
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
import com.hlhaya.porta.ui.theme.PortaType

enum class ApiGroupFamily(
    val label: String,
    val subtitle: String,
    val vendor: ModelVendor,
) {
    GPT("GPT", "OpenAI / Codex", ModelVendor.OPENAI),
    CN("国模", "DeepSeek / Kimi / GLM / Qwen", ModelVendor.DEEPSEEK),
    CLAUDE("Claude", "Anthropic / CC", ModelVendor.ANTHROPIC),
    GEMINI("Gemini / Grok", "Google Gemini / xAI Grok", ModelVendor.GOOGLE),
    OTHER("其他", "综合 / 其他分组", ModelVendor.OTHER),
}

data class GroupChoiceItem(
    val id: Long,
    val name: String,
    val platform: String,
    val rateText: String,
    val rateSort: Double,
    val family: ApiGroupFamily,
)

object ApiGroupCatalog {
    private val ccWordRegex = Regex("(^|[^a-z])cc($|[^a-z]|max|pro|plus|mini|lite|std|vip|[0-9])")
    private val dsWordRegex = Regex("(^|[^a-z])ds($|[^a-z]|[0-9])")
    private val cnPlatforms = setOf(
        "deepseek", "kimi", "zhipu", "minimax", "qwen", "glm", "moonshot",
        "doubao", "hunyuan", "baichuan", "yi", "step", "ernie", "spark",
    )

    fun classify(name: String, platform: String = "", modelIds: List<String> = emptyList()): ApiGroupFamily {
        val n = name.trim().lowercase()
        val p = platform.trim().lowercase()
        // Check explicit family keywords in group name first (covers composite / antigravity pools).
        when {
            n.contains("claude") || n.contains("anthropic") || ccWordRegex.containsMatchIn(n) -> return ApiGroupFamily.CLAUDE
            n.contains("gemini") || n.contains("google") || n.contains("gemma") ||
                n.contains("grok") || n.contains("xai") || n.contains("x-ai") -> return ApiGroupFamily.GEMINI
            n.contains("国模") || n.contains("国产") || n.contains("deepseek") || dsWordRegex.containsMatchIn(n) ||
                n.contains("kimi") || n.contains("moonshot") || n.contains("智谱") || n.contains("glm") ||
                n.contains("qwen") || n.contains("千问") || n.contains("通义") || n.contains("minimax") ||
                n.contains("海螺") || n.contains("豆包") || n.contains("doubao") || n.contains("文心") ||
                n.contains("ernie") || n.contains("混元") || n.contains("hunyuan") || n.contains("星火") ||
                n.contains("阶跃") || n.contains("零一") -> return ApiGroupFamily.CN
            n.contains("gpt") || n.contains("openai") || n.contains("chatgpt") || n.contains("codex") -> return ApiGroupFamily.GPT
        }
        // Fallback to backend platform field.
        when {
            p == "anthropic" || p.contains("claude") -> return ApiGroupFamily.CLAUDE
            p == "gemini" || p.contains("google") || p == "grok" || p == "xai" || p == "x-ai" -> return ApiGroupFamily.GEMINI
            p in cnPlatforms -> return ApiGroupFamily.CN
            p == "openai" || p.contains("chatgpt") -> return ApiGroupFamily.GPT
        }
        // Fallback to majority model vendor when model list is available (Plaza multi-group catalog).
        if (modelIds.isNotEmpty()) {
            val counts = mutableMapOf<ApiGroupFamily, Int>()
            for (id in modelIds) {
                val mapped = when (ModelCatalog.inferVendor(id)) {
                    ModelVendor.ANTHROPIC -> ApiGroupFamily.CLAUDE
                    ModelVendor.OPENAI -> ApiGroupFamily.GPT
                    ModelVendor.GOOGLE, ModelVendor.XAI -> ApiGroupFamily.GEMINI
                    ModelVendor.DEEPSEEK, ModelVendor.QWEN -> ApiGroupFamily.CN
                    else -> null
                }
                if (mapped != null) counts[mapped] = (counts[mapped] ?: 0) + 1
            }
            val top = counts.maxByOrNull { it.value }?.key
            if (top != null) return top
        }
        return ApiGroupFamily.OTHER
    }

    fun bucketize(items: List<GroupChoiceItem>): List<Pair<ApiGroupFamily, List<GroupChoiceItem>>> {
        val grouped = items.groupBy { it.family }
        return ApiGroupFamily.entries.mapNotNull { family ->
            val slice = grouped[family].orEmpty()
            if (slice.isEmpty()) null else family to slice
        }
    }

    fun rateSummary(items: List<GroupChoiceItem>): String {
        if (items.isEmpty()) return ""
        if (items.size == 1) return items[0].rateText
        val minItem = items.minBy { it.rateSort }
        val maxItem = items.maxBy { it.rateSort }
        return if (minItem.rateText == maxItem.rateText) minItem.rateText else "${minItem.rateText} 起"
    }
}

@Composable
internal fun ExpandableGroupFamilyPicker(
    items: List<GroupChoiceItem>,
    selectedGroupId: Long,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
    startCollapsedWhenMultiple: Boolean = true,
    collapseAfterSelect: Boolean = false,
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val view = LocalView.current
    val buckets = remember(items) { ApiGroupCatalog.bucketize(items) }
    var expandedFamily by remember(buckets) {
        val initial = when {
            buckets.size == 1 -> buckets[0].first
            startCollapsedWhenMultiple -> null
            else -> buckets.firstOrNull { (_, list) -> list.any { it.id == selectedGroupId } }?.first
                ?: buckets.firstOrNull()?.first
        }
        mutableStateOf(initial)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PortaSpacing.space2),
    ) {
        buckets.forEach { (family, list) ->
            val isExpanded = expandedFamily == family
            val pickedInFamily = list.firstOrNull { it.id == selectedGroupId }
            val hasSelection = pickedInFamily != null
            val chevronDeg by animateFloatAsState(
                targetValue = if (isExpanded) 180f else 0f,
                label = "group_family_chevron_${family.name}",
            )
            val headerSrc = remember { MutableInteractionSource() }
            val cardShape = PortaSpacing.shapeM

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(if (isExpanded) colors.panelHi else colors.surfaceSunken)
                    .border(
                        width = if (hasSelection || isExpanded) 1.dp else PortaSpacing.hairline,
                        color = when {
                            hasSelection -> colors.accent
                            isExpanded -> colors.border
                            else -> colors.hairline
                        },
                        shape = cardShape,
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = PortaSpacing.touchTarget)
                        .clickable(
                            interactionSource = headerSrc,
                            indication = PortaLiquidIndication(colors.isDark),
                            role = Role.Button,
                        ) {
                            PortaHaptics.tick(view)
                            expandedFamily = if (isExpanded) null else family
                        }
                        .padding(horizontal = PortaSpacing.space3, vertical = PortaSpacing.space2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2),
                ) {
                    VendorMark(vendor = family.vendor, size = 26.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = family.label,
                                color = if (hasSelection) colors.accent else colors.text,
                                style = PortaType.label,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            MonoTag(
                                text = "${list.size} 组",
                                fg = colors.subText,
                                bg = colors.panel,
                            )
                        }
                        val subLine = if (pickedInFamily != null && !isExpanded) {
                            "已选：${pickedInFamily.name}"
                        } else {
                            "${family.subtitle} · ${ApiGroupCatalog.rateSummary(list)}"
                        }
                        Text(
                            text = subLine,
                            color = if (pickedInFamily != null && !isExpanded) colors.accent else colors.subText,
                            style = PortaType.micro,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (pickedInFamily != null && !isExpanded) {
                        MonoTag(
                            text = pickedInFamily.rateText,
                            fg = colors.copperText,
                            bg = colors.copperSoft,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "收起${family.label}分组" else "展开${family.label}分组",
                        tint = if (isExpanded || hasSelection) colors.accent else colors.subText,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(if (motion.enabled) chevronDeg else if (isExpanded) 180f else 0f),
                    )
                }

                AnimatedVisibility(
                    visible = isExpanded,
                    enter = if (motion.enabled) fadeIn() + expandVertically() else fadeIn(),
                    exit = if (motion.enabled) fadeOut() + shrinkVertically() else fadeOut(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.panel)
                            .padding(vertical = 2.dp),
                    ) {
                        GroupDivider(hasIcon = false)
                        list.forEachIndexed { idx, item ->
                            val picked = item.id == selectedGroupId
                            val rowSrc = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = PortaSpacing.touchTarget)
                                    .background(if (picked) colors.accentSoft else colors.panel)
                                    .clickable(
                                        interactionSource = rowSrc,
                                        indication = PortaLiquidIndication(colors.isDark),
                                        role = Role.Button,
                                    ) {
                                        PortaHaptics.tick(view)
                                        onSelect(item.id)
                                        if (collapseAfterSelect) expandedFamily = null
                                    }
                                    .padding(horizontal = PortaSpacing.space3, vertical = PortaSpacing.space2),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2),
                            ) {
                                Text(
                                    text = item.name,
                                    color = if (picked) colors.accent else colors.text,
                                    style = PortaType.caption,
                                    fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                MonoTag(
                                    text = item.rateText,
                                    fg = if (picked) colors.accent else colors.copperText,
                                    bg = if (picked) colors.panel else colors.copperSoft,
                                )
                                if (picked) {
                                    HexMark(size = 18.dp, color = colors.accent, checked = true)
                                }
                            }
                            if (idx < list.lastIndex) {
                                GroupDivider(hasIcon = false)
                            }
                        }
                    }
                }
            }
        }
    }
}
