package com.hlhaya.porta.ui.personal

import com.hlhaya.porta.OfficialCommerceOps
import org.json.JSONArray
import org.json.JSONObject

data class CardPlanItem(
    val id: Long,
    val revision: Long,
    val name: String,
    val kind: String, // checkin | monthly | pass | unlimited | timed_unlimited | reward_credit
    val days: Int,
    val groupIds: List<Long>?,
    val allModels: Boolean,
    val modelNames: List<String>?,
    val dailyCreditMinor: Long,
    val cycleCreditMinor: Long,
    val creditValidDays: Int,
    val stackable: Boolean,
    val enabled: Boolean,
    val durationSeconds: Long = 0L,
    val payoutTarget: String = "",
    val walletBonusMinor: Long = 0L,
    val drawTicketCount: Int = 0,
    val drawTicketPools: List<String> = emptyList(),
)

data class CardClaimItem(
    val id: Long,
    val contractId: Long,
    val periodId: Long,
    val day: String,
    val amountMinor: Long,
    val payoutTarget: String = "",
    val walletBonusMinor: Long = 0L,
    val drawTicketCount: Int = 0,
    val windowResetCount: Int = 0,
    val hasEligibilityBonus: Boolean = false,
)

data class CardPeriodItem(
    val contractId: Long,
    val periodId: Long,
    val plan: CardPlanItem,
    val startsAt: String,
    val expiresAt: String,
    val revokedAt: String?,
    val status: String, // active | scheduled | expired | revoked
    val todayClaim: CardClaimItem?,
    val remainingClaims: Int,
    val canCheckIn: Boolean,
    val checkInReason: String,
)

data class CreditScopeItem(
    val groupIds: List<Long>?,
    val allModels: Boolean,
    val modelNames: List<String>?,
)

data class CreditLotItem(
    val id: Long,
    val periodId: Long,
    val originalCny: String?,
    val remainingCny: String?,
    val availableAt: String,
    val expiresAt: String,
    val revoked: Boolean,
    val scope: CreditScopeItem?,
)

data class MyCardsState(
    val items: List<CardPeriodItem> = emptyList(),
    val hasMore: Boolean = false,
    val creditLots: List<CreditLotItem> = emptyList(),
    val availableCreditCny: String? = null,
    val reservedCreditCny: String? = null,
    val unlimited: Boolean = false,
    val serverTime: String = "",
    val today: String = "",
)

data class CardUsageItem(
    val id: String,
    val referenceKind: String,
    val referenceId: String,
    val model: String,
    val state: String,
    val reservedCny: String?,
    val cardCoveredCny: String?,
    val nominalCny: String?,
    val balanceChargedCny: String?,
    val unlimited: Boolean,
    val createdAt: String,
)

data class CardUsagePage(
    val items: List<CardUsageItem> = emptyList(),
    val hasMore: Boolean = false,
)

data class GroupSubscriptionItem(
    val id: Long,
    val groupId: Long,
    val groupName: String,
    val platform: String,
    val description: String,
    val status: String,
    val rateMultiplier: Double,
    val expiresAt: String?,
    val dailyUsed: Double,
    val dailyLimit: Double?,
    val weeklyUsed: Double,
    val weeklyLimit: Double?,
    val monthlyUsed: Double,
    val monthlyLimit: Double?,
)

data class BalanceSummaryState(
    val permanentBalanceCny: String = "0",
    val generalTempCny: String = "0",
    val generalLotteryTempCny: String? = null,
    val generalPermanentCreditCny: String? = null,
    val generalAvailableCny: String = "0",
    val scopedCreditsTotalCny: String = "0",
    val generalTempEarliestExpiresAt: String? = null,
)

data class PendingBenefitIssueItem(
    val id: Long,
    val kind: String,
    val title: String,
    val summary: String,
    val claimDeadline: String?,
)

data class SubscriptionsBundle(
    val activeCards: MyCardsState? = null,
    val activeCardsStatus: Int = 0,
    val activeCardsError: String = "",
    val historyCards: List<CardPeriodItem> = emptyList(),
    val historyHasMore: Boolean = false,
    val historyCardsStatus: Int = 0,
    val historyCardsError: String = "",
    val subscriptions: List<GroupSubscriptionItem> = emptyList(),
    val subscriptionsStatus: Int = 0,
    val subscriptionsError: String = "",
    val balanceSummary: BalanceSummaryState? = null,
    val balanceSummaryStatus: Int = 0,
)

fun formatFen(minor: Long): String = OfficialCommerceOps.formatFen(minor)

fun formatCnyNullable(raw: String?): String =
    if (raw.isNullOrBlank()) "待确认" else "¥${raw.trim().removePrefix("¥")}"

private val KIND_ORDER = mapOf(
    "unlimited" to 0,
    "timed_unlimited" to 0,
    "reward_credit" to 1,
    "monthly" to 1,
    "checkin" to 2,
    "pass" to 3,
)

fun sortActiveCards(items: List<CardPeriodItem>): List<CardPeriodItem> =
    items.sortedWith(compareBy({ KIND_ORDER[it.plan.kind] ?: 9 }, { it.periodId }))

fun cardKindLabel(kind: String): String = when (kind) {
    "checkin" -> "签到卡"
    "monthly" -> "额度包"
    "reward_credit" -> "调用额度"
    "pass" -> "通行卡"
    "unlimited" -> "畅用卡"
    "timed_unlimited" -> "限时畅用"
    else -> kind.ifBlank { "订阅卡" }
}

fun cardStatusLabel(status: String): String = when (status) {
    "active" -> "生效中"
    "scheduled" -> "待开始"
    "expired" -> "已到期"
    "revoked" -> "已撤销"
    else -> status.ifBlank { "未知" }
}

fun walletCardKindLabel(kind: String): String = when (kind.trim()) {
    "subscription" -> "订阅卡"
    "reset" -> "重置卡"
    "discount" -> "折扣卡"
    "balance" -> "余额卡"
    "identity" -> "身份卡"
    "bundle" -> "组合卡"
    else -> "福利卡"
}

fun walletCardStateLabel(state: String): String = when (state.trim()) {
    "pending" -> "待激活"
    "activation_review" -> "待审核"
    "active" -> "生效中"
    "used" -> "已使用"
    "expired" -> "已过期"
    "revoked" -> "已撤回"
    "refund_hold" -> "退款冻结"
    "disabled" -> "已停用"
    else -> state.ifBlank { "未知" }
}

fun checkInReasonLabel(reason: String): String = when (reason) {
    "not_checkin" -> "此卡无需签到"
    "active" -> "可签到"
    "scheduled" -> "尚未开始"
    "expired" -> "已到期"
    "revoked" -> "已撤销"
    "already_claimed" -> "今日已领取"
    "claim_limit" -> "本周期次数已用完"
    "stacking_disabled" -> "今日已领不可叠加签到卡"
    else -> "当前不可签到"
}

fun cardBenefitText(plan: CardPlanItem): String = when (plan.kind) {
    "checkin" -> buildString {
        val dest = if (plan.payoutTarget == "wallet") "至永久余额" else ""
        append("每天签到领 ${formatFen(plan.dailyCreditMinor)}$dest，共 ${plan.days} 天，漏签不补")
        if (plan.walletBonusMinor > 0L) append(" · 全勤赠 ${formatFen(plan.walletBonusMinor)}")
        if (plan.drawTicketCount > 0) {
            val scope = if (plan.drawTicketPools.isEmpty()) "通用" else "指定池"
            append(" · 全勤赠 ${plan.drawTicketCount} 张${scope}抽奖券")
        }
    }
    "monthly" -> "周期发 ${formatFen(plan.cycleCreditMinor)} 额度，周期 ${plan.days} 天"
    "reward_credit" -> {
        val validity = when {
            plan.durationSeconds > 0L -> "${plan.durationSeconds} 秒有效"
            plan.days > 0 -> "${plan.days} 天有效"
            plan.creditValidDays > 0 -> "${plan.creditValidDays} 天有效"
            else -> "永久有效"
        }
        "调用额度 ${formatFen(plan.cycleCreditMinor)}，$validity"
    }
    "pass" -> "${plan.days} 天专属分组权限，调用照常计费"
    "unlimited" -> "${plan.days} 天内当前已开放全部模型，不设卡内额度"
    "timed_unlimited" -> "限时畅用当前已开放全部模型，不设卡内额度"
    else -> if (plan.days > 0) "有效周期 ${plan.days} 天" else "永久有效"
}

fun cardScopeText(allModels: Boolean, groupIds: List<Long>?, modelNames: List<String>?): String {
    val g = if (allModels) "范围：全部已开放模型" else "范围：${groupIds?.size ?: 0} 个指定分组"
    val m = if (!modelNames.isNullOrEmpty()) " · 限 ${modelNames.size} 个模型" else ""
    return g + m
}

private fun JSONObject.optNullableString(key: String): String? =
    if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

private fun JSONObject.optLongList(key: String): List<Long>? {
    if (!has(key) || isNull(key)) return null
    val arr = optJSONArray(key) ?: return null
    return List(arr.length()) { arr.optLong(it) }
}

private fun JSONObject.optStringList(key: String): List<String>? {
    if (!has(key) || isNull(key)) return null
    val arr = optJSONArray(key) ?: return null
    return List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
}

fun parseCardClaim(obj: JSONObject?): CardClaimItem? {
    if (obj == null) return null
    val id = obj.optLong("id", 0L)
    if (id <= 0L && !obj.has("amount_minor")) return null
    val bonus = obj.optJSONObject("full_attendance_bonus")
        ?: obj.optJSONObject("bonus_receipt")
        ?: obj.optJSONObject("bonus")
    return CardClaimItem(
        id = id,
        contractId = obj.optLong("contract_id", 0L),
        periodId = obj.optLong("period_id", 0L),
        day = obj.optString("day", ""),
        amountMinor = obj.optLong("amount_minor", 0L),
        payoutTarget = obj.optString("payout_target", ""),
        walletBonusMinor = bonus?.optLong("wallet_bonus_minor", 0L) ?: 0L,
        drawTicketCount = bonus?.optInt("draw_ticket_count", 0) ?: obj.optInt("draw_ticket_count", 0),
        windowResetCount = bonus?.optJSONArray("window_reset_issue_ids")?.length() ?: 0,
        hasEligibilityBonus = (bonus?.optLong("eligibility_issue_id", 0L) ?: 0L) > 0L,
    )
}

internal fun parseCardPlan(obj: JSONObject): CardPlanItem {
    val bonus = obj.optJSONObject("full_attendance_bonus")
    return CardPlanItem(
        id = obj.optLong("id", 0L),
        revision = obj.optLong("revision", 0L),
        name = obj.optString("name", "订阅卡"),
        kind = obj.optString("kind", "pass"),
        days = obj.optInt("days", 0),
        groupIds = obj.optLongList("group_ids"),
        allModels = obj.optBoolean("all_models", false),
        modelNames = obj.optStringList("model_names"),
        dailyCreditMinor = obj.optLong("daily_credit_minor", 0L),
        cycleCreditMinor = obj.optLong("cycle_credit_minor", 0L),
        creditValidDays = obj.optInt("credit_valid_days", 0),
        stackable = obj.optBoolean("stackable", false),
        enabled = obj.optBoolean("enabled", true),
        durationSeconds = obj.optLong("duration_seconds", 0L),
        payoutTarget = obj.optString("payout_target", ""),
        walletBonusMinor = bonus?.optLong("wallet_bonus_minor", 0L) ?: 0L,
        drawTicketCount = bonus?.optInt("draw_ticket_count", 0) ?: 0,
        drawTicketPools = bonus?.optStringList("draw_ticket_pools").orEmpty(),
    )
}

private fun parseCardPeriod(obj: JSONObject): CardPeriodItem = CardPeriodItem(
    contractId = obj.optLong("id", 0L),
    periodId = obj.optLong("period_id", 0L),
    plan = parseCardPlan(obj.optJSONObject("plan") ?: JSONObject()),
    startsAt = obj.optString("starts_at", ""),
    expiresAt = obj.optString("expires_at", ""),
    revokedAt = obj.optNullableString("revoked_at"),
    status = obj.optString("status", "active"),
    todayClaim = parseCardClaim(obj.optJSONObject("today_claim")),
    remainingClaims = obj.optInt("remaining_claims", 0),
    canCheckIn = obj.optBoolean("can_check_in", false),
    checkInReason = obj.optString("check_in_reason", ""),
)

fun parseMyCardsState(obj: JSONObject?): MyCardsState? {
    if (obj == null) return null
    val itemsArr = obj.optJSONArray("items") ?: JSONArray()
    val lotsArr = obj.optJSONArray("credit_lots") ?: JSONArray()
    val items = List(itemsArr.length()) { parseCardPeriod(itemsArr.getJSONObject(it)) }
    val lots = List(lotsArr.length()) { idx ->
        val lot = lotsArr.getJSONObject(idx)
        val scopeObj = lot.optJSONObject("scope")
        val scope = scopeObj?.let {
            CreditScopeItem(it.optLongList("group_ids"), it.optBoolean("all_models", false), it.optStringList("model_names"))
        }
        CreditLotItem(
            id = lot.optLong("id", 0L),
            periodId = lot.optLong("period_id", 0L),
            originalCny = lot.optNullableString("original_cny"),
            remainingCny = lot.optNullableString("remaining_cny"),
            availableAt = lot.optString("available_at", ""),
            expiresAt = lot.optString("expires_at", ""),
            revoked = lot.optBoolean("revoked", false),
            scope = scope,
        )
    }
    return MyCardsState(
        items = items,
        hasMore = obj.optBoolean("has_more", false),
        creditLots = lots,
        availableCreditCny = obj.optNullableString("available_credit_cny"),
        reservedCreditCny = obj.optNullableString("reserved_credit_cny"),
        unlimited = obj.optBoolean("unlimited", false),
        serverTime = obj.optString("server_time", ""),
        today = obj.optString("today", ""),
    )
}

fun parseCardUsagePage(rawJson: String): CardUsagePage = runCatching {
    val obj = JSONObject(rawJson)
    val arr = obj.optJSONArray("items") ?: JSONArray()
    CardUsagePage(
        items = List(arr.length()) { idx ->
            val u = arr.getJSONObject(idx)
            CardUsageItem(
                id = u.optString("id", "$idx"),
                referenceKind = u.optString("reference_kind", ""),
                referenceId = u.optString("reference_id", ""),
                model = u.optString("model", ""),
                state = u.optString("state", ""),
                reservedCny = u.optNullableString("reserved_cny"),
                cardCoveredCny = u.optNullableString("card_covered_cny"),
                nominalCny = u.optNullableString("nominal_cny"),
                balanceChargedCny = u.optNullableString("balance_charged_cny"),
                unlimited = u.optBoolean("unlimited", false),
                createdAt = u.optString("created_at", ""),
            )
        },
        hasMore = obj.optBoolean("has_more", false),
    )
}.getOrDefault(CardUsagePage())

fun parseBalanceSummary(obj: JSONObject?): BalanceSummaryState? {
    if (obj == null) return null
    return BalanceSummaryState(
        permanentBalanceCny = obj.optString("permanent_balance_cny", "0"),
        generalTempCny = obj.optString("general_temp_cny", "0"),
        generalLotteryTempCny = obj.optNullableString("general_lottery_temp_cny"),
        generalPermanentCreditCny = obj.optNullableString("general_permanent_credit_cny"),
        generalAvailableCny = obj.optString("general_available_cny", "0"),
        scopedCreditsTotalCny = obj.optString("scoped_credits_total_cny", "0"),
        generalTempEarliestExpiresAt = obj.optNullableString("general_temp_earliest_expires_at"),
    )
}

private val WINDOW_TOOL_KINDS = setOf("subscription_period_reset", "subscription_window_reset", "subscription_window_lift")

fun benefitIssueKindLabel(kind: String): String = when (kind.trim()) {
    "purchase_eligibility" -> "隐藏商品购买资格券"
    "call_credit" -> "调用额度权益"
    "balance" -> "余额赠礼"
    "draw_ticket" -> "抽卡免费券"
    "subscription_card" -> "订阅卡权益"
    "subscription" -> "分组订阅权益"
    "concurrency", "concurrency_bonus" -> "并发加成权益"
    "identity" -> "身份权益"
    "vip" -> "会员等级权益"
    else -> "待激活权益"
}

fun parsePendingBenefitIssues(arr: JSONArray?): List<PendingBenefitIssueItem> {
    if (arr == null) return emptyList()
    return (0 until arr.length()).mapNotNull { idx ->
        val o = arr.optJSONObject(idx) ?: return@mapNotNull null
        val id = o.optLong("id", 0L).takeIf { it > 0L } ?: return@mapNotNull null
        if (o.optString("state", "").trim() != "pending") return@mapNotNull null
        val spec = o.optJSONObject("spec") ?: JSONObject()
        val kind = spec.optString("kind", "").trim()
        if (kind in WINDOW_TOOL_KINDS) return@mapNotNull null
        val count = if (spec.has("count") && !spec.isNull("count")) spec.optInt("count", 0) else 0
        val dur = if (spec.has("duration_seconds") && !spec.isNull("duration_seconds")) spec.optLong("duration_seconds", 0L) else 0L
        val creditMinor = spec.optJSONObject("credit")?.optLong("amount_minor", 0L) ?: 0L
        val amtCny = spec.optNullableString("amount_cny")
        val validPart = when {
            dur >= 86_400L -> "${Math.round(dur / 86_400.0)} 天有效"
            dur > 0L -> "${maxOf(1L, Math.round(dur / 3_600.0))} 小时有效"
            else -> "永久有效"
        }
        val valuePart = when {
            creditMinor > 0L -> formatFen(creditMinor)
            !amtCny.isNullOrBlank() -> "¥${amtCny.removePrefix("¥")}"
            kind == "purchase_eligibility" -> if (count > 0) "可购 $count 次" else "有效期内不限次"
            count > 0 -> "$count 份"
            else -> null
        }
        PendingBenefitIssueItem(
            id = id,
            kind = kind,
            title = benefitIssueKindLabel(kind),
            summary = listOfNotNull(valuePart, validPart).joinToString(" · "),
            claimDeadline = o.optNullableString("claim_deadline"),
        )
    }
}

fun parseSubscriptionsBundle(rawJson: String): SubscriptionsBundle = runCatching {
    val root = JSONObject(rawJson)
    val active = if (root.optInt("activeCardsStatus") == 200) parseMyCardsState(root.optJSONObject("activeCards")) else null
    val hist = if (root.optInt("historyCardsStatus") == 200) parseMyCardsState(root.optJSONObject("historyCards")) else null
    val balSum = if (root.optInt("balanceSummaryStatus") == 200) parseBalanceSummary(root.optJSONObject("balanceSummary")) else null
    val subsArr = if (root.optInt("subscriptionsStatus") == 200) root.optJSONArray("subscriptions") else null
    val subs = if (subsArr == null) emptyList() else List(subsArr.length()) { idx ->
        val s = subsArr.getJSONObject(idx)
        val g = s.optJSONObject("group")
        GroupSubscriptionItem(
            id = s.optLong("id", 0L),
            groupId = s.optLong("group_id", 0L),
            groupName = g?.optString("name", "").orEmpty().ifBlank { "分组 #${s.optLong("group_id", 0L)}" },
            platform = g?.optString("platform", "").orEmpty(),
            description = g?.optString("description", "").orEmpty(),
            status = s.optString("status", "active"),
            rateMultiplier = g?.optDouble("rate_multiplier", 1.0)?.takeIf { it.isFinite() } ?: 1.0,
            expiresAt = s.optNullableString("expires_at"),
            dailyUsed = s.optDouble("daily_usage_usd", 0.0).takeIf { it.isFinite() } ?: 0.0,
            dailyLimit = g?.takeIf { it.has("daily_limit_usd") && !it.isNull("daily_limit_usd") }?.optDouble("daily_limit_usd"),
            weeklyUsed = s.optDouble("weekly_usage_usd", 0.0).takeIf { it.isFinite() } ?: 0.0,
            weeklyLimit = g?.takeIf { it.has("weekly_limit_usd") && !it.isNull("weekly_limit_usd") }?.optDouble("weekly_limit_usd"),
            monthlyUsed = s.optDouble("monthly_usage_usd", 0.0).takeIf { it.isFinite() } ?: 0.0,
            monthlyLimit = g?.takeIf { it.has("monthly_limit_usd") && !it.isNull("monthly_limit_usd") }?.optDouble("monthly_limit_usd"),
        )
    }
    SubscriptionsBundle(
        activeCards = active,
        activeCardsStatus = root.optInt("activeCardsStatus", 0),
        activeCardsError = root.optString("activeCardsError", ""),
        historyCards = hist?.items ?: emptyList(),
        historyHasMore = hist?.hasMore ?: false,
        historyCardsStatus = root.optInt("historyCardsStatus", 0),
        historyCardsError = root.optString("historyCardsError", ""),
        subscriptions = subs,
        subscriptionsStatus = root.optInt("subscriptionsStatus", 0),
        subscriptionsError = root.optString("subscriptionsError", ""),
        balanceSummary = balSum,
        balanceSummaryStatus = root.optInt("balanceSummaryStatus", 0),
    )
}.getOrDefault(SubscriptionsBundle())
