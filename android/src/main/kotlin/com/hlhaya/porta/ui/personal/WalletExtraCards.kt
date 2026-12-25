package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.GroupDivider
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.LinkedGroup
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.portaGroupRow
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

data class PendingCardActivationItem(
    val activationId: Long, val revision: Long, val status: String,
    val activationDeadline: String, val sourceKind: String,
    val planName: String, val planKind: String, val days: Int,
)

data class PendingLotteryTicketItem(
    val id: Long, val remaining: Int, val poolIds: List<String>, val claimDeadline: String?,
)

data class StoredPeriodCardItem(
    val id: Long, val name: String, val state: String, val expiresAt: String,
)

data class WalletBenefitCardItem(
    val id: Long, val name: String, val kind: String, val days: Int,
    val rate: Double?, val amount: Double, val state: String, val source: String,
    val claimDeadline: String?, val expiresAt: String?,
    val groupNames: List<String>, val labelName: String,
)

data class WalletExtrasState(
    val activations: List<PendingCardActivationItem> = emptyList(),
    val activationsStatus: Int = 0, val activationsError: String = "",
    val inventory: List<StoredPeriodCardItem> = emptyList(),
    val inventoryStatus: Int = 0, val inventoryError: String = "",
    val walletCards: List<WalletBenefitCardItem> = emptyList(),
    val walletCardsStatus: Int = 0, val walletCardsError: String = "",
    val pendingTickets: List<PendingLotteryTicketItem> = emptyList(),
    val lotteryWalletStatus: Int = 0, val lotteryWalletError: String = "",
    val pendingBenefits: List<PendingBenefitIssueItem> = emptyList(),
    val benefitIssuesStatus: Int = 0, val benefitIssuesError: String = "",
)

private data class BundlePreviewState(
    val card: WalletBenefitCardItem, val fingerprint: String,
    val impactCount: Int, val creditMinor: Long, val claimDeadline: String?,
)

private fun optNullableClean(obj: JSONObject, key: String): String? {
    if (!obj.has(key) || obj.isNull(key)) return null
    return obj.optString(key, "").trim().ifEmpty { null }
}

private fun optStringList(obj: JSONObject, key: String): List<String> {
    val arr = obj.optJSONArray(key) ?: return emptyList()
    return List(arr.length()) { arr.optString(it, "").trim() }.filter { it.isNotEmpty() }
}

fun parseWalletExtras(rawJson: String): WalletExtrasState = runCatching {
    val root = JSONObject(rawJson)
    val actArr = if (root.optInt("cardActivationsStatus") == 200) root.optJSONArray("cardActivations") else null
    val invArr = if (root.optInt("inventoryCardsStatus") == 200) root.optJSONArray("inventoryCards") else null
    val walArr = if (root.optInt("walletCardsStatus") == 200) root.optJSONArray("walletCards") else null
    val lotObj = if (root.optInt("lotteryWalletStatus") == 200) root.optJSONObject("lotteryWallet") else null
    val benArr = if (root.optInt("benefitIssuesStatus") == 200) root.optJSONArray("benefitIssues") else null
    WalletExtrasState(
        activations = parseCardActivations(actArr),
        activationsStatus = root.optInt("cardActivationsStatus", 0),
        activationsError = root.optString("cardActivationsError", ""),
        inventory = parseInventoryCards(invArr),
        inventoryStatus = root.optInt("inventoryCardsStatus", 0),
        inventoryError = root.optString("inventoryCardsError", ""),
        walletCards = parseBenefitCards(walArr),
        walletCardsStatus = root.optInt("walletCardsStatus", 0),
        walletCardsError = root.optString("walletCardsError", ""),
        pendingTickets = parsePendingLotteryTickets(lotObj?.optJSONArray("tickets")),
        lotteryWalletStatus = root.optInt("lotteryWalletStatus", 0),
        lotteryWalletError = root.optString("lotteryWalletError", ""),
        pendingBenefits = parsePendingBenefitIssues(benArr),
        benefitIssuesStatus = root.optInt("benefitIssuesStatus", 0),
        benefitIssuesError = root.optString("benefitIssuesError", ""),
    )
}.getOrDefault(WalletExtrasState())

private fun parseCardActivations(arr: JSONArray?): List<PendingCardActivationItem> {
    if (arr == null) return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val activationId = o.optLong("activation_id", 0L).takeIf { it > 0L } ?: return@mapNotNull null
        val plan = o.optJSONObject("plan") ?: JSONObject()
        PendingCardActivationItem(
            activationId, o.optLong("revision", 0L), o.optString("status", "").trim(),
            optNullableClean(o, "activation_deadline").orEmpty(), o.optString("source_kind", "").trim(),
            plan.optString("name", "").trim().ifEmpty { "订阅卡" }, plan.optString("kind", "").trim(), plan.optInt("days", 0),
        )
    }
}

private fun parsePendingLotteryTickets(arr: JSONArray?): List<PendingLotteryTicketItem> {
    if (arr == null) return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val id = o.optLong("id", 0L)
        val remaining = o.optInt("remaining", 0)
        if (id <= 0L || remaining <= 0 || optNullableClean(o, "available_at") != null) return@mapNotNull null
        val spec = o.optJSONObject("spec") ?: JSONObject()
        PendingLotteryTicketItem(id, remaining, optStringList(spec, "pool_ids"), optNullableClean(o, "claim_deadline"))
    }
}

private fun parseInventoryCards(arr: JSONArray?): List<StoredPeriodCardItem> {
    if (arr == null) return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val id = o.optLong("id", 0L).takeIf { it > 0L } ?: return@mapNotNull null
        StoredPeriodCardItem(id, o.optString("name", "").trim().ifEmpty { "订阅卡" }, o.optString("state", "").trim(), optNullableClean(o, "expires_at").orEmpty())
    }
}

private fun parseBenefitCards(arr: JSONArray?): List<WalletBenefitCardItem> {
    if (arr == null) return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val id = o.optLong("id", 0L).takeIf { it > 0L } ?: return@mapNotNull null
        val tpl = o.optJSONObject("template") ?: JSONObject()
        val rateVal = if (tpl.has("rate") && !tpl.isNull("rate")) tpl.optDouble("rate").takeIf { it.isFinite() } else null
        WalletBenefitCardItem(
            id, tpl.optString("name", "").trim().ifEmpty { walletCardKindLabel(tpl.optString("kind", "")) },
            tpl.optString("kind", "").trim(), tpl.optInt("days", 0), rateVal,
            tpl.optDouble("amount", 0.0).takeIf { it.isFinite() } ?: 0.0,
            o.optString("state", "").trim(), o.optString("source", "").trim(),
            optNullableClean(o, "claim_deadline"), optNullableClean(o, "expires_at"),
            optStringList(o, "group_names"), optNullableClean(o, "label_name").orEmpty(),
        )
    }
}

private fun benefitSummary(card: WalletBenefitCardItem): String = buildString {
    if (card.days > 0) append("${card.days} 天")
    if (card.amount > 0.0) {
        if (isNotEmpty()) append(" · ")
        append(String.format(Locale.US, "¥%.2f", card.amount))
    }
    card.rate?.let { r ->
        if (isNotEmpty()) append(" · ")
        append(String.format(Locale.US, "%.2fx", r))
    }
    if (card.groupNames.isNotEmpty()) {
        if (isNotEmpty()) append(" · ")
        append(card.groupNames.joinToString("/"))
    }
    if (card.labelName.isNotBlank()) {
        if (isNotEmpty()) append(" · ")
        append(card.labelName)
    }
}

@Composable
internal fun WalletPendingAndBenefitSection(
    controller: PortaController,
    extras: WalletExtrasState,
    activatingKey: String?,
    onActivatingKeyChange: (String?) -> Unit,
    onResult: (notice: String, error: String) -> Unit,
    onReload: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val view = LocalView.current
    var bundlePreview by remember { mutableStateOf<BundlePreviewState?>(null) }

    val pendingActivations = extras.activations.filter { it.status == "pending" || it.status == "activation_review" }
    val pendingInv = extras.inventory.filter { it.state == "pending" }
    val pendingWal = extras.walletCards.filter { it.state == "pending" }
    val activeWal = extras.walletCards.filter { it.state == "active" }
    val otherInv = extras.inventory.filter { it.state == "refund_hold" || it.state == "disabled" }

    val partialErrors = listOfNotNull(
        extras.activationsError.ifBlank { "待激活订阅卡读取失败。" }.takeIf { extras.activationsStatus !in listOf(0, 200, 404) },
        extras.inventoryError.ifBlank { "待激活仓库卡读取失败。" }.takeIf { extras.inventoryStatus !in listOf(0, 200, 404) },
        extras.walletCardsError.ifBlank { "福利卡包读取失败。" }.takeIf { extras.walletCardsStatus !in listOf(0, 200, 404) },
    )
    if (partialErrors.isNotEmpty()) {
        StatusBanner(text = partialErrors.joinToString(" "), isError = true)
        Spacer(Modifier.height(8.dp))
    }

    fun finish(ok: Boolean, successMsg: String, err: String, fallback: String) {
        onActivatingKeyChange(null)
        if (ok) {
            PortaHaptics.confirm(view)
            onResult(successMsg, "")
            onReload()
        } else {
            onResult("", err.ifBlank { fallback })
        }
    }

    val hasAnyPending = pendingActivations.isNotEmpty() || pendingInv.isNotEmpty() ||
        pendingWal.isNotEmpty() || extras.pendingTickets.isNotEmpty() || extras.pendingBenefits.isNotEmpty()
    if (hasAnyPending) {
        GroupSectionHeader("待激活卡片", topPadding = 12.dp)
        LinkedGroup {
            var rowCount = 0
            pendingActivations.forEach { item ->
                if (rowCount++ > 0) GroupDivider(hasIcon = false)
                val key = "act-${item.activationId}"
                val isPending = item.status == "pending"
                val meta = listOfNotNull(
                    cardKindLabel(item.planKind),
                    "${item.days} 天".takeIf { item.days > 0 },
                    item.activationDeadline.takeIf { it.isNotBlank() }?.let { "截止 ${formatMessageTime(it)}" },
                ).joinToString(" · ")
                WalletCardRow(
                    title = item.planName,
                    badge = walletCardStateLabel(item.status),
                    meta = meta,
                    isPending = true,
                    actionText = if (!isPending) null else "激活",
                    actionLoading = activatingKey == key,
                    actionEnabled = isPending && activatingKey == null,
                    onAction = if (isPending) ({
                        if (activatingKey == null) {
                            onActivatingKeyChange(key); onResult("", "")
                            controller.commerce().activateSubscriptionCard(
                                UUID.randomUUID().toString(), item.activationId, item.revision
                            ) { res -> finish(res.ok, "已激活：${item.planName}", res.error, "激活订阅卡失败，请稍后重试。") }
                        }
                    }) else null,
                )
            }
            pendingInv.forEach { card ->
                if (rowCount++ > 0) GroupDivider(hasIcon = false)
                val key = "inv-${card.id}"
                WalletCardRow(
                    title = card.name,
                    badge = "待激活",
                    meta = if (card.expiresAt.isNotBlank()) "截止 ${formatMessageTime(card.expiresAt)}" else "激活后立即生效",
                    isPending = true,
                    actionText = "激活",
                    actionLoading = activatingKey == key,
                    actionEnabled = activatingKey == null,
                    onAction = {
                        if (activatingKey == null) {
                            onActivatingKeyChange(key); onResult("", "")
                            controller.commerce().activateInventoryCard(card.id) { res ->
                                finish(res.ok, "已激活：${card.name}", res.error, "激活订阅卡失败，请稍后重试。")
                            }
                        }
                    },
                )
            }
            pendingWal.forEach { card ->
                if (rowCount++ > 0) GroupDivider(hasIcon = false)
                val key = "wal-${card.id}"
                val meta = listOfNotNull(
                    walletCardKindLabel(card.kind),
                    benefitSummary(card).takeIf { it.isNotBlank() },
                    card.claimDeadline?.let { "截止 ${formatMessageTime(it)}" },
                ).joinToString(" · ")
                WalletCardRow(
                    title = card.name,
                    badge = "待激活",
                    meta = meta,
                    isPending = true,
                    actionText = "激活",
                    actionLoading = activatingKey == key,
                    actionEnabled = activatingKey == null,
                    onAction = {
                        if (activatingKey == null) {
                            onActivatingKeyChange(key); onResult("", "")
                            if (card.kind == "bundle") {
                                controller.commerce().previewWalletBundle(card.id) { res ->
                                    onActivatingKeyChange(null)
                                    val obj = if (res.ok) runCatching { JSONObject(res.json) }.getOrNull() else null
                                    val fp = obj?.optString("fingerprint", "").orEmpty().trim()
                                    if (obj != null && fp.isNotEmpty()) {
                                        bundlePreview = BundlePreviewState(
                                            card = card,
                                            fingerprint = fp,
                                            impactCount = obj.optJSONArray("impacts")?.length() ?: 0,
                                            creditMinor = obj.optLong("credit_minor", 0L),
                                            claimDeadline = optNullableClean(obj, "claim_deadline"),
                                        )
                                    } else {
                                        onResult("", res.error.ifBlank { "读取组合卡权益预览失败，请稍后重试。" })
                                    }
                                }
                            } else {
                                controller.commerce().activateWalletCard(card.id) { res ->
                                    finish(res.ok, "已激活：${card.name}", res.error, "激活福利卡失败，请稍后重试。")
                                }
                            }
                        }
                    },
                )
            }
            extras.pendingTickets.forEach { t ->
                if (rowCount++ > 0) GroupDivider(hasIcon = false)
                val key = "tkt-${t.id}"
                val meta = listOfNotNull(
                    lotteryTicketScopeLabel(t.poolIds),
                    t.claimDeadline?.let { "截止 ${formatMessageTime(it)}" },
                ).joinToString(" · ")
                WalletCardRow(
                    title = "${lotteryTicketKindLabel(t.poolIds)}（${t.remaining} 张）",
                    badge = "待激活",
                    meta = meta,
                    isPending = true,
                    actionText = "激活",
                    actionLoading = activatingKey == key,
                    actionEnabled = activatingKey == null,
                    onAction = {
                        if (activatingKey == null) {
                            onActivatingKeyChange(key); onResult("", "")
                            controller.commerce().activateLotteryTicket(t.id, UUID.randomUUID().toString()) { res ->
                                finish(res.ok, "已激活免费券（${t.remaining} 张）", res.error, "激活免费券失败，请稍后重试。")
                            }
                        }
                    },
                )
            }
            extras.pendingBenefits.forEach { b ->
                if (rowCount++ > 0) GroupDivider(hasIcon = false)
                val key = "ben-${b.id}"
                val meta = listOfNotNull(
                    b.summary.takeIf { it.isNotBlank() },
                    b.claimDeadline?.let { "截止 ${formatMessageTime(it)}" },
                ).joinToString(" · ")
                WalletCardRow(
                    title = b.title,
                    badge = "待激活",
                    meta = meta,
                    isPending = true,
                    actionText = "激活",
                    actionLoading = activatingKey == key,
                    actionEnabled = activatingKey == null,
                    onAction = {
                        if (activatingKey == null) {
                            onActivatingKeyChange(key); onResult("", "")
                            controller.commerce().activateBenefitIssue(b.id, UUID.randomUUID().toString()) { res ->
                                finish(res.ok, "已激活：${b.title}", res.error, "激活权益失败，请稍后重试。")
                            }
                        }
                    },
                )
            }
        }
    }

    if (activeWal.isNotEmpty()) {
        GroupSectionHeader("已生效福利卡")
        LinkedGroup {
            activeWal.forEachIndexed { idx, card ->
                if (idx > 0) GroupDivider(hasIcon = false)
                val meta = listOfNotNull(
                    walletCardKindLabel(card.kind),
                    benefitSummary(card).takeIf { it.isNotBlank() },
                    card.expiresAt?.let { "至 ${formatMessageTime(it)}" },
                ).joinToString(" · ")
                WalletCardRow(title = card.name, badge = walletCardStateLabel(card.state), meta = meta, isPending = false)
            }
        }
    }

    if (otherInv.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            otherInv.forEach { card ->
                Text("${card.name} · ${walletCardStateLabel(card.state)}", color = colors.subText, style = PortaType.micro)
            }
        }
        Spacer(Modifier.height(6.dp))
    }

    bundlePreview?.let { p ->
        val busy = activatingKey == "wal-${p.card.id}"
        StudioDialog(onDismiss = { if (!busy) bundlePreview = null }) {
            Text("激活组合卡", color = colors.text, style = PortaType.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(p.card.name, color = colors.text, style = PortaType.bodyLarge)
            val details = listOfNotNull(
                "包含 ${p.impactCount} 项权益",
                "含 ${formatFen(p.creditMinor)} 额度".takeIf { p.creditMinor > 0L },
                p.claimDeadline?.let { "截止 ${formatMessageTime(it)}" },
            ).joinToString(" · ")
            Spacer(Modifier.height(4.dp))
            Text(details, color = colors.textSecondary, style = PortaType.bodyMedium.tnum())
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                StudioTextButton("取消") { if (!busy) bundlePreview = null }
                PortaButton(
                    text = "激活",
                    variant = PortaButtonVariant.PRIMARY,
                    loading = busy,
                    enabled = activatingKey == null,
                    onClick = {
                        onActivatingKeyChange("wal-${p.card.id}"); onResult("", "")
                        controller.commerce().activateWalletBundle(p.card.id, p.fingerprint) { res ->
                            bundlePreview = null
                            finish(res.ok, "已激活组合卡：${p.card.name}", res.error, "激活组合卡失败，请稍后重试。")
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun WalletCardRow(
    title: String,
    badge: String,
    meta: String,
    isPending: Boolean,
    actionText: String? = null,
    actionLoading: Boolean = false,
    actionEnabled: Boolean = true,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalPortaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .portaGroupRow()
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, color = colors.text, style = PortaType.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                StudioBadge(
                    text = badge,
                    fg = if (isPending) colors.money else colors.onPrimaryContainer,
                    bg = if (isPending) colors.moneyContainer else colors.primaryContainer,
                )
            }
            if (meta.isNotBlank()) {
                Text(meta, color = colors.textSecondary, style = PortaType.bodySmall.tnum(), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (actionText != null && onAction != null) {
            PortaButton(
                text = actionText,
                onClick = onAction,
                variant = PortaButtonVariant.TONAL,
                enabled = actionEnabled,
                loading = actionLoading,
            )
        }
    }
}
