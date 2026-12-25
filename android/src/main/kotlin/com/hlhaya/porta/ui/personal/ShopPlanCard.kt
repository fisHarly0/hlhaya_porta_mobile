package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.OfficialCommerceOps
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.copyPlainText
import com.hlhaya.porta.ui.theme.tnum
import java.math.BigInteger
import org.json.JSONArray
import org.json.JSONObject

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
    val fulfillmentMode: String = "",
    val hiddenUntilUnlocked: Boolean = false,
    val qualificationAllowed: Boolean = true,
    val qualificationReason: String = "",
    val bonusDrawTickets: Int = 0,
) {
    val isDirectEntitlement: Boolean get() = fulfillmentMode == "direct_entitlement"
}

data class ShopCatalogState(
    val items: List<ShopProductItem> = emptyList(),
    val currency: String = "CNY",
    val checkoutEnabled: Boolean = false,
    val walletCheckoutEnabled: Boolean = false,
    val externalCheckoutEnabled: Boolean = false,
) {
    val isAnyCheckoutOpen: Boolean get() = checkoutEnabled || walletCheckoutEnabled || externalCheckoutEnabled
    val isWalletOnlyCheckout: Boolean get() = walletCheckoutEnabled && !externalCheckoutEnabled
}

data class ShopOrderItem(
    val id: String,
    val title: String,
    val state: String,
    val priceMinor: Long,
    val listPriceMinor: Long?,
    val createdAt: String,
    val expiresAt: String,
    val fulfillmentMode: String = "",
    val deliveryMode: String = "",
) {
    val isDirectEntitlement: Boolean get() = fulfillmentMode == "direct_entitlement"
}

data class ShopCheckoutResult(
    val order: ShopOrderItem,
    val checkoutUrl: String,
    val paymentMethod: String = "",
)

data class ShopDeliveryCodeItem(
    val id: String,
    val kind: String,
    val code: String,
    val fulfillmentMode: String = "",
)

data class ShopBundle(
    val catalog: ShopCatalogState? = null,
    val catalogStatus: Int = 0,
    val catalogError: String = "",
    val orders: List<ShopOrderItem> = emptyList(),
    val ordersStatus: Int = 0,
    val ordersError: String = "",
)

fun shopKindLabel(kind: String): String = when (kind) {
    "balance" -> "余额兑换码"
    "subscription" -> "订阅兑换码"
    "membership" -> "身份码"
    "invitation" -> "注册邀请码"
    "coupon" -> "商店优惠码"
    "card" -> "订阅卡"
    "item" -> "权益道具"
    else -> kind.ifBlank { "商品" }
}

fun shopKindUsage(kind: String): String = when (kind) {
    "balance" -> "兑换为账户余额"
    "subscription" -> "兑换为分组订阅"
    "membership" -> "兑换为会员身份"
    "invitation" -> "注册新账号时填写"
    "coupon" -> "在本商店下单时填写"
    "card" -> "在卡包页兑换"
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

fun shopOrderStateHint(state: String, fulfillmentMode: String = ""): String = when {
    state == "paid" && fulfillmentMode == "direct_entitlement" -> "付款已确认，订阅或权益已直接生效，无需兑换码。"
    state == "pending" -> "库存已预留，请在截止时间前完成付款。"
    state == "paid" -> "付款已确认，点击领取查看交付内容。"
    state == "expired" -> "超时未付款，预留库存已释放。"
    state == "canceled" -> "订单已取消，未发生付款。"
    state == "payment_review" -> "付款信息人工核对中，请勿重复付款。"
    state == "fulfillment_review" -> "已收到付款，发货处理中，请勿重复付款。"
    state == "refund_pending" -> "退款处理中，暂不可领取。"
    state == "refund_review" -> "退款人工审核中，暂不可领取。"
    state == "refunded" -> "退款已确认。"
    else -> "未识别状态，请刷新确认。"
}

private fun parseShopOrder(o: JSONObject): ShopOrderItem = ShopOrderItem(
    id = o.optString("id", ""),
    title = o.optString("title", "商店订单"),
    state = o.optString("state", ""),
    priceMinor = o.optLong("price_minor", 0L),
    listPriceMinor = if (o.has("list_price_minor") && !o.isNull("list_price_minor")) o.optLong("list_price_minor") else null,
    createdAt = o.optString("created_at", ""),
    expiresAt = o.optString("expires_at", ""),
    fulfillmentMode = o.optString("fulfillment_mode", ""),
    deliveryMode = o.optString("delivery_mode", ""),
)

fun parseShopBundle(rawJson: String): ShopBundle = runCatching {
    val root = JSONObject(rawJson)
    val catObj = if (root.optInt("catalogStatus") == 200) root.optJSONObject("catalog") else null
    val catalog = catObj?.let { c ->
        val arr = c.optJSONArray("items") ?: JSONArray()
        val parsedItems = (0 until arr.length()).mapNotNull { idx ->
            val p = arr.optJSONObject(idx) ?: return@mapNotNull null
            val elig = p.optJSONObject("eligibility")
            val qual = p.optJSONObject("qualification")
            val hidden = elig?.optBoolean("hidden_until_unlocked", false) ?: false
            val allowed = qual?.let { !it.has("allowed") || it.optBoolean("allowed", true) } ?: true
            if (hidden && !allowed) return@mapNotNull null
            val bonusTickets = p.optJSONObject("subscription_plan")
                ?.optJSONObject("full_attendance_bonus")
                ?.optInt("draw_ticket_count", 0) ?: 0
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
                fulfillmentMode = p.optString("fulfillment_mode", ""),
                hiddenUntilUnlocked = hidden,
                qualificationAllowed = allowed,
                qualificationReason = qual?.optString("reason", "").orEmpty(),
                bonusDrawTickets = bonusTickets,
            )
        }
        ShopCatalogState(
            items = parsedItems,
            currency = c.optString("currency", "CNY"),
            checkoutEnabled = c.optBoolean("checkout_enabled", false),
            walletCheckoutEnabled = c.optBoolean("wallet_checkout_enabled", false),
            externalCheckoutEnabled = c.optBoolean("external_checkout_enabled", false),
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
        paymentMethod = obj.optString("payment_method", ""),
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
            fulfillmentMode = c.optString("fulfillment_mode", ""),
        )
    }.filter { it.code.isNotBlank() || it.fulfillmentMode == "direct_entitlement" }
}.getOrDefault(emptyList())

/** Splits integer-fen price into `(yuanPart, decimalPart)` for typographic pricing. */
fun splitFenParts(minor: Long): Pair<String, String> {
    val value = BigInteger.valueOf(minor)
    val neg = value.signum() < 0
    val abs = value.abs()
    val hundred = BigInteger.valueOf(100L)
    val yuan = abs.divide(hundred).toString()
    val fen = abs.remainder(hundred).toString().padStart(2, '0')
    return (if (neg) "-$yuan" else yuan) to ".$fen"
}

/** Splits multiline product descriptions into clean feature bullets. */
fun splitShopDescriptionBullets(description: String): List<String> =
    description
        .split(Regex("\\r?\\n"))
        .map { line -> line.trim().replace(Regex("^[-•·*▪]+\\s*"), "").trim() }
        .filter { it.isNotEmpty() }

/** Derives a stable category filter key from a shop product. */
fun productCategoryKey(product: ShopProductItem): String =
    product.category.trim().ifBlank { product.kind.trim().ifBlank { "other" } }

/** Builds shop category filter tabs in appearance order. */
fun buildShopCategoryTabs(items: List<ShopProductItem>): List<Pair<String, String>> {
    val seen = LinkedHashMap<String, String>()
    items.forEach { item ->
        val key = productCategoryKey(item)
        if (!seen.containsKey(key)) {
            val label = item.category.trim().ifBlank { shopKindLabel(item.kind) }
            seen[key] = label
        }
    }
    if (seen.size <= 1) return emptyList()
    return listOf("ALL" to "全部") + seen.entries.map { it.key to it.value }
}

@Composable
internal fun ShopCategoryFilterRow(
    tabs: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    if (tabs.isEmpty()) return
    if (tabs.size <= 3) {
        PortaSlidingSegment(
            options = tabs,
            selected = selectedKey,
            compact = true,
            onSelect = onSelect,
            modifier = modifier.fillMaxWidth(),
        )
    } else {
        Row(
            modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEach { (key, label) ->
                val active = key == selectedKey
                Box(
                    modifier = Modifier
                        .clip(shapes.button)
                        .background(if (active) colors.primaryContainer else colors.surfaceContainer)
                        .then(
                            if (active && colors.primaryFillBorder != Color.Transparent) {
                                Modifier.border(1.dp, colors.primary, shapes.button)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(role = Role.Tab) { onSelect(key) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = label,
                        color = if (active) colors.onPrimaryContainer else colors.textSecondary,
                        style = PortaType.labelMedium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * Compact shop product card tailored for 2-column grid (DESIGN.md §7.6):
 * product name (`titleMedium`), price in `money` (`tnum`), stock status, key description, and tonal buy button.
 */
@Composable
internal fun ShopPlanCard(
    product: ShopProductItem,
    checkoutEnabled: Boolean,
    canBuy: Boolean,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val bullets = splitShopDescriptionBullets(product.description)
    val ctaLabel = when {
        product.available <= 0 -> "已售罄"
        !product.qualificationAllowed -> "需资格券"
        !checkoutEnabled -> "暂未开放"
        else -> "购买"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.l)
            .background(colors.surface)
            .then(
                if (colors.groupBorder != Color.Transparent) Modifier.border(1.dp, colors.groupBorder, shapes.l) else Modifier
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = product.title,
                    color = colors.text,
                    style = PortaType.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                )
                StudioBadge(
                    text = if (product.isDirectEntitlement) "直发生效" else shopKindLabel(product.kind),
                    fg = colors.onPrimaryContainer,
                    bg = colors.primaryContainer,
                )
            }

            // Price in `money` color (`tnum`) + stock
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = formatFen(product.priceMinor),
                    color = colors.money,
                    style = PortaType.titleLarge.tnum(),
                    maxLines = 1,
                )
                val stockLine = buildString {
                    append(if (product.available > 0) "库存 ${product.available}" else "已售罄")
                    if (product.perUserLimit > 0) append(" · 限购 ${product.perUserLimit}")
                    if (product.bonusDrawTickets > 0) append(" · 全勤赠${product.bonusDrawTickets}券")
                }
                Text(
                    text = stockLine,
                    color = if (product.available > 0) colors.textSecondary else colors.danger,
                    style = PortaType.bodySmall.tnum(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (bullets.isNotEmpty()) {
                Text(
                    text = bullets.take(2).joinToString(" · "),
                    color = colors.textSecondary,
                    style = PortaType.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        PortaButton(
            text = ctaLabel,
            onClick = onBuy,
            variant = if (canBuy) PortaButtonVariant.TONAL else PortaButtonVariant.OUTLINED,
            enabled = canBuy,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun ClaimedDeliveryCodesDialog(
    claimedCodes: List<ShopDeliveryCodeItem>,
    controller: PortaController,
    onDismiss: () -> Unit,
    onRedeemStandardCode: (String) -> Unit,
    onRedeemCardCode: (String) -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val context = LocalContext.current
    val view = LocalView.current
    StudioDialog(onDismiss = onDismiss) {
        Text("已领取兑换码", color = colors.text, style = PortaType.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text("请立即复制保存或前往兑换。关闭弹窗后本机不保留明文。", color = colors.textSecondary, style = PortaType.bodyMedium)
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            claimedCodes.filter { it.code.isNotBlank() }.forEach { c ->
                Column(
                    modifier = Modifier.fillMaxWidth().clip(shapes.s).background(colors.codeBg).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("${shopKindLabel(c.kind)} · ${shopKindUsage(c.kind)}", color = colors.textSecondary, style = PortaType.bodySmall)
                    Text(c.code, color = colors.codeText, style = PortaType.code)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioTextButton("复制") {
                            copyPlainText(context, c.code)
                            PortaHaptics.confirm(view)
                            controller.toast("已复制兑换码")
                        }
                        if (c.kind == "card" || OfficialCommerceOps.isCardCode(c.code)) {
                            StudioTextButton("去卡包兑换") {
                                val code = c.code
                                onDismiss()
                                onRedeemCardCode(code)
                            }
                        } else if (c.kind in listOf("balance", "subscription", "membership")) {
                            StudioTextButton("去充值兑换") {
                                val code = c.code
                                onDismiss()
                                onRedeemStandardCode(code)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        PortaButton("我已保存", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
    }
}
