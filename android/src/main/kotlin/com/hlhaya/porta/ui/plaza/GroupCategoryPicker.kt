package com.hlhaya.porta.ui.plaza

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.PortaLiquidIndication
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.portaPressScale
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaMotion
import com.hlhaya.porta.ui.theme.LocalPortaShapes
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
        when {
            n.contains("claude") || n.contains("anthropic") || n.contains("fable") || ccWordRegex.containsMatchIn(n) -> return ApiGroupFamily.CLAUDE
            n.contains("gemini") || n.contains("google") || n.contains("gemma") || n.contains("helium") ||
                n.contains("grok") || n.contains("xai") || n.contains("x-ai") -> return ApiGroupFamily.GEMINI
            n.contains("国模") || n.contains("国产") || n.contains("deepseek") || dsWordRegex.containsMatchIn(n) ||
                n.contains("kimi") || n.contains("moonshot") || n.contains("智谱") || n.contains("glm") ||
                n.contains("qwen") || n.contains("千问") || n.contains("通义") || n.contains("minimax") ||
                n.contains("海螺") || n.contains("豆包") || n.contains("doubao") || n.contains("文心") ||
                n.contains("ernie") || n.contains("混元") || n.contains("hunyuan") || n.contains("星火") ||
                n.contains("阶跃") || n.contains("零一") -> return ApiGroupFamily.CN
            n.contains("gpt") || n.contains("openai") || n.contains("chatgpt") || n.contains("codex") -> return ApiGroupFamily.GPT
        }
        when {
            p == "anthropic" || p.contains("claude") -> return ApiGroupFamily.CLAUDE
            p == "gemini" || p.contains("google") || p == "grok" || p == "xai" || p == "x-ai" -> return ApiGroupFamily.GEMINI
            p in cnPlatforms -> return ApiGroupFamily.CN
            p == "openai" || p.contains("chatgpt") -> return ApiGroupFamily.GPT
        }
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
    val view = LocalView.current
    val motion = LocalPortaMotion.current
    val buckets = remember(items) {
        ApiGroupCatalog.bucketize(items).map { (family, list) -> family to list.sortedBy { it.rateSort } }
    }
    val familyOfSelected = buckets.firstOrNull { (_, list) -> list.any { it.id == selectedGroupId } }?.first
    var activeFamily by remember(buckets) {
        mutableStateOf(
            when {
                buckets.size == 1 -> buckets[0].first
                familyOfSelected != null && !collapseAfterSelect -> familyOfSelected
                startCollapsedWhenMultiple -> null
                else -> buckets.firstOrNull()?.first
            }
        )
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PortaSpacing.space2)) {
        if (buckets.size > 1) {
            buckets.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PortaSpacing.space2)) {
                    pair.forEach { (family, list) ->
                        VendorFamilyTile(
                            family = family,
                            groups = list,
                            active = activeFamily == family,
                            picked = list.firstOrNull { it.id == selectedGroupId },
                            modifier = Modifier.weight(1f),
                            onClick = {
                                PortaHaptics.tick(view)
                                activeFamily = if (activeFamily == family) null else family
                            },
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        val activeList = buckets.firstOrNull { it.first == activeFamily }?.second
        AnimatedContent(
            targetState = activeFamily,
            transitionSpec = {
                val from = buckets.indexOfFirst { it.first == initialState }
                val to = buckets.indexOfFirst { it.first == targetState }
                val dir = if (to >= from) 1 else -1
                val inMs = if (!motion.enabled) 0 else if (motion.isStepStyle) 110 else 180
                val outMs = if (!motion.enabled) 0 else if (motion.isStepStyle) 90 else 120
                (fadeIn(tween(inMs)) + slideInHorizontally(tween(inMs)) { it / 10 * dir }) togetherWith
                    (fadeOut(tween(outMs)) + slideOutHorizontally(tween(outMs)) { -it / 12 * dir }) using
                    SizeTransform(clip = true)
            },
            label = "group_family_detail",
        ) { family ->
            val list = buckets.firstOrNull { it.first == family }?.second
            if (family != null && list != null) {
                GroupDetailList(
                    list = list,
                    selectedGroupId = selectedGroupId,
                    onSelect = { id ->
                        PortaHaptics.tap(view)
                        onSelect(id)
                        if (collapseAfterSelect && buckets.size > 1) activeFamily = null
                    },
                )
            } else {
                Spacer(Modifier.height(0.dp))
            }
        }
        if (activeList == null && buckets.size > 1 && familyOfSelected == null) {
            Text(
                text = "先选模型厂商，再选具体分组",
                color = LocalPortaColors.current.textSecondary,
                style = PortaType.bodySmall,
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

@Composable
private fun VendorFamilyTile(
    family: ApiGroupFamily,
    groups: List<GroupChoiceItem>,
    active: Boolean,
    picked: GroupChoiceItem?,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val src = remember { MutableInteractionSource() }
    val shape = shapes.m
    val borderColor = when {
        active -> colors.primary
        picked != null -> colors.primary.copy(alpha = 0.55f)
        else -> colors.outline
    }
    Column(
        modifier = modifier
            .portaPressScale(src)
            .clip(shape)
            .background(if (active) colors.primaryContainer else colors.surfaceContainer)
            .border(if (active) 1.5.dp else 1.dp, borderColor, shape)
            .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark), role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VendorMark(vendor = family.vendor, size = 24.dp)
            Text(
                text = family.label,
                color = if (active) colors.onPrimaryContainer else colors.text,
                style = PortaType.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (picked != null) {
                Icon(Icons.Rounded.Check, contentDescription = "已选", tint = colors.primary, modifier = Modifier.size(16.dp))
            }
        }
        Text(
            text = picked?.let { "已选 ${it.name}" } ?: "${groups.size} 组 · ${ApiGroupCatalog.rateSummary(groups)}",
            color = if (picked != null) colors.primary else colors.textSecondary,
            style = PortaType.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GroupDetailList(
    list: List<GroupChoiceItem>,
    selectedGroupId: Long,
    onSelect: (Long) -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val shape = shapes.m
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.outline, shape),
    ) {
        list.forEachIndexed { idx, item ->
            val picked = item.id == selectedGroupId
            val src = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .background(if (picked) colors.primaryContainer else colors.surface)
                    .clickable(interactionSource = src, indication = PortaLiquidIndication(colors.isDark), role = Role.RadioButton) { onSelect(item.id) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(shapes.full)
                        .background(if (picked) colors.primaryFill else colors.surface)
                        .border(1.5.dp, if (picked) colors.primary else colors.outline, shapes.full),
                    contentAlignment = Alignment.Center,
                ) {
                    if (picked) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onPrimaryFill, modifier = Modifier.size(12.dp))
                    }
                }
                Text(
                    text = item.name,
                    color = if (picked) colors.onPrimaryContainer else colors.text,
                    style = PortaType.bodyMedium,
                    fontWeight = if (picked) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                StudioBadge(
                    text = item.rateText,
                    fg = colors.money,
                    bg = colors.moneyContainer,
                )
            }
            if (idx < list.lastIndex) GroupDivider(hasIcon = true, insetStart = 42.dp)
        }
    }
}
