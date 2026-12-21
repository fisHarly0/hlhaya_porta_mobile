package com.hlhaya.porta.ui.personal

import com.hlhaya.porta.OfficialCommerceOps
import org.json.JSONArray
import org.json.JSONObject

data class CardPlanItem(
    val id: Long,
    val revision: Long,
    val name: String,
    val kind: String, // checkin | monthly | pass | unlimited
    val days: Int,
    val groupIds: List<Long>?,
    val allModels: Boolean,
    val modelNames: List<String>?,
    val dailyCreditMinor: Long,
    val cycleCreditMinor: Long,
    val creditValidDays: Int,
    val stackable: Boolean,
    val enabled: Boolean,
)

data class CardClaimItem(
    val id: Long,
    val contractId: Long,
    val periodId: Long,
    val day: String,
    val amountMinor: Long,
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
)

data class ShopProductItem(
    val id: Long,
    val title: String,
    val description: String,
    val category: String,
    val priceMinor: Long,
    val currency: String,
    val stockTotal: Long,
    val available: Long,
    val perUserLimit: Long,
    val revision: Long,
    val kind: String,
)

data class ShopCatalogState(
    val items: List<ShopProductItem> = emptyList(),
    val currency: String = "CNY",
    val checkoutEnabled: Boolean = false,
)

data class ShopOrderItem(
    val id: String,
    val title: String,
    val state: String,
    val priceMinor: Long,
    val listPriceMinor: Long?,
    val createdAt: String,
    val expiresAt: String,
)

data class ShopCheckoutResult(
    val order: ShopOrderItem,
    val checkoutUrl: String,
)

data class ShopDeliveryCodeItem(
    val id: String,
    val kind: String,
    val code: String,
)

data class ShopBundle(
    val catalog: ShopCatalogState? = null,
    val catalogStatus: Int = 0,
    val catalogError: String = "",
    val orders: List<ShopOrderItem> = emptyList(),
    val ordersStatus: Int = 0,
    val ordersError: String = "",
)

fun formatFen(minor: Long): String = OfficialCommerceOps.formatFen(minor)

fun formatCnyNullable(raw: String?): String =
    if (raw.isNullOrBlank()) "待确认" else "¥${raw.trim().removePrefix("¥")}"

private val KIND_ORDER = mapOf("unlimited" to 0, "monthly" to 1, "checkin" to 2, "pass" to 3)

fun sortActiveCards(items: List<CardPeriodItem>): List<CardPeriodItem> =
    items.sortedWith(compareBy({ KIND_ORDER[it.plan.kind] ?: 9 }, { it.periodId }))

fun cardKindLabel(kind: String): String = when (kind) {
    "checkin" -> "签到卡"
    "monthly" -> "额度包"
    "pass" -> "通行卡"
    "unlimited" -> "畅用卡"
    else -> kind.ifBlank { "订阅卡" }
}

fun cardStatusLabel(status: String): String = when (status) {
    "active" -> "生效中"
    "scheduled" -> "待开始"
    "expired" -> "已到期"
    "revoked" -> "已撤销"
    else -> status.ifBlank { "未知" }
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
    "checkin" -> "每天签到领 ${formatFen(plan.dailyCreditMinor)}，共 ${plan.days} 天，漏签不补"
    "monthly" -> "周期发 ${formatFen(plan.cycleCreditMinor)} 额度，周期 ${plan.days} 天"
    "pass" -> "${plan.days} 天专属分组权限，调用照常计费"
    "unlimited" -> "${plan.days} 天内当前已开放全部模型，不设卡内额度"
    else -> "有效周期 ${plan.days} 天"
}

fun cardScopeText(allModels: Boolean, groupIds: List<Long>?, modelNames: List<String>?): String {
    val g = if (allModels) "范围：全部已开放模型" else "范围：${groupIds?.size ?: 0} 个指定分组"
    val m = if (!modelNames.isNullOrEmpty()) " · 限 ${modelNames.size} 个模型" else ""
    return g + m
}

fun shopKindLabel(kind: String): String = when (kind) {
    "balance" -> "余额兑换码"
    "subscription" -> "订阅兑换码"
    "membership" -> "身份码"
    "invitation" -> "注册邀请码"
    "coupon" -> "商店优惠码"
    "card" -> "订阅卡码"
    else -> kind.ifBlank { "兑换码" }
}

fun shopKindUsage(kind: String): String = when (kind) {
    "balance" -> "兑换为账户余额"
    "subscription" -> "兑换为分组订阅"
    "membership" -> "兑换为会员身份"
    "invitation" -> "注册新账号时填写"
    "coupon" -> "在本商店下单时填写"
    "card" -> "在订阅签到页兑换"
    else -> "按商品说明使用"
}

fun shopOrderStateLabel(state: String): String = when (state) {
    "pending" -> "待付款"
    "paid" -> "已付款"
    "expired" -> "已过期"
    "canceled" -> "已取消"
    "payment_review" -> "付款核对中"
    "fulfillment_review" -> "发货处理中"
    "refund_pending" -> "退款处理中"
    "refund_review" -> "退款审核中"
    "refunded" -> "已退款"
    else -> state.ifBlank { "未知" }
}

fun shopOrderStateHint(state: String): String = when (state) {
    "pending" -> "库存已预留，请在截止时间前完成付款。"
    "paid" -> "付款已确认，点击领取查看兑换码。"
    "expired" -> "超时未付款，预留库存已释放。"
    "canceled" -> "订单已取消，未发生付款。"
    "payment_review" -> "付款信息人工核对中，请勿重复付款。"
    "fulfillment_review" -> "已收到付款，兑换码处理中，请勿重复付款。"
    "refund_pending" -> "退款处理中，暂不可领取兑换码。"
    "refund_review" -> "退款人工审核中，暂不可领取兑换码。"
    "refunded" -> "退款已确认。"
    else -> "未识别状态，请刷新确认。"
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
    return CardClaimItem(
        id = id,
        contractId = obj.optLong("contract_id", 0L),
        periodId = obj.optLong("period_id", 0L),
        day = obj.optString("day", ""),
        amountMinor = obj.optLong("amount_minor", 0L),
    )
}

private fun parseCardPlan(obj: JSONObject): CardPlanItem = CardPlanItem(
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
)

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

fun parseSubscriptionsBundle(rawJson: String): SubscriptionsBundle = runCatching {
    val root = JSONObject(rawJson)
    val active = if (root.optInt("activeCardsStatus") == 200) parseMyCardsState(root.optJSONObject("activeCards")) else null
    val hist = if (root.optInt("historyCardsStatus") == 200) parseMyCardsState(root.optJSONObject("historyCards")) else null
    val subsArr = if (root.optInt("subscriptionsStatus") == 200) root.optJSONArray("subscriptions") else null
    val subs = if (subsArr == null) emptyList() else List(subsArr.length()) { idx ->
        val s = subsArr.getJSONObject(idx)
        val g = s.optJSONObject("group")
        GroupSubscriptionItem(
            id = s.optLong("id", 0L),
            groupId = s.optLong("group_id", 0L),
            groupName = g?.optString("name", "").orEmpty().ifBlank { "Group #${s.optLong("group_id", 0L)}" },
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
    )
}.getOrDefault(SubscriptionsBundle())

private fun parseShopOrder(o: JSONObject): ShopOrderItem = ShopOrderItem(
    id = o.optString("id", ""),
    title = o.optString("title", "商店订单"),
    state = o.optString("state", ""),
    priceMinor = o.optLong("price_minor", 0L),
    listPriceMinor = if (o.has("list_price_minor") && !o.isNull("list_price_minor")) o.optLong("list_price_minor") else null,
    createdAt = o.optString("created_at", ""),
    expiresAt = o.optString("expires_at", ""),
)

fun parseShopBundle(rawJson: String): ShopBundle = runCatching {
    val root = JSONObject(rawJson)
    val catObj = if (root.optInt("catalogStatus") == 200) root.optJSONObject("catalog") else null
    val catalog = catObj?.let { c ->
        val arr = c.optJSONArray("items") ?: JSONArray()
        ShopCatalogState(
            items = List(arr.length()) { idx ->
                val p = arr.getJSONObject(idx)
                ShopProductItem(
                    id = p.optLong("id", 0L),
                    title = p.optString("title", ""),
                    description = p.optString("description", ""),
                    category = p.optString("category", ""),
                    priceMinor = p.optLong("price_minor", 0L),
                    currency = p.optString("currency", "CNY"),
                    stockTotal = p.optLong("stock_total", 0L),
                    available = p.optLong("available", 0L),
                    perUserLimit = p.optLong("per_user_limit", 0L),
                    revision = p.optLong("revision", 0L),
                    kind = p.optString("kind", ""),
                )
            },
            currency = c.optString("currency", "CNY"),
            checkoutEnabled = c.optBoolean("checkout_enabled", false),
        )
    }
    val ordersArr = if (root.optInt("ordersStatus") == 200) root.optJSONArray("orders") else null
    val orders = if (ordersArr == null) emptyList() else List(ordersArr.length()) { parseShopOrder(ordersArr.getJSONObject(it)) }
    ShopBundle(
        catalog = catalog,
        catalogStatus = root.optInt("catalogStatus", 0),
        catalogError = root.optString("catalogError", ""),
        orders = orders,
        ordersStatus = root.optInt("ordersStatus", 0),
        ordersError = root.optString("ordersError", ""),
    )
}.getOrDefault(ShopBundle())

fun parseShopCheckout(rawJson: String): ShopCheckoutResult? = runCatching {
    val obj = JSONObject(rawJson)
    val orderObj = obj.optJSONObject("order") ?: return null
    ShopCheckoutResult(
        order = parseShopOrder(orderObj),
        checkoutUrl = OfficialCommerceOps.safeHttpsCheckoutUrl(obj.optString("checkout_url", "")),
    )
}.getOrNull()

fun parseShopDeliveryCodes(rawJson: String): List<ShopDeliveryCodeItem> = runCatching {
    val arr = JSONObject(rawJson).optJSONArray("items") ?: JSONArray()
    List(arr.length()) { idx ->
        val c = arr.getJSONObject(idx)
        ShopDeliveryCodeItem(
            id = c.optString("id", "$idx"),
            kind = c.optString("kind", ""),
            code = c.optString("code", ""),
        )
    }.filter { it.code.isNotBlank() }
}.getOrDefault(emptyList())
