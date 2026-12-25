package com.hlhaya.porta.ui.personal

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hlhaya.porta.OfficialCommerceOps
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.PortaButton
import com.hlhaya.porta.ui.components.PortaButtonVariant
import com.hlhaya.porta.ui.components.PortaEmptyState
import com.hlhaya.porta.ui.components.PortaListSkeleton
import com.hlhaya.porta.ui.components.StudioBadge
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.copyPlainText
import com.hlhaya.porta.ui.theme.tnum
import java.time.Instant
import java.util.UUID

private data class PendingCheckoutOp(
    val operationId: String,
    val productId: Long,
    val revision: Long,
    val title: String,
    val couponInMemory: String,
)

/**
 * Limited Shop & Orders tab inside PersonalScreen:
 * - Lists /api/v1/shop/products with exact integer-fen pricing & checkout_enabled guard
 * - Idempotent checkout with memory-only optional coupon_code and safe HTTPS external payment link
 * - Pending unknown-result recovery (retry with same operation_id, refresh orders, discard)
 * - My Orders with cancel confirmation & claim delivery codes (memory-only, cleared on dismiss)
 * NOTE: Wallet recharge remains strictly redeem-code-only.
 */
@Composable
fun ShopTab(
    controller: PortaController,
    accountKey: String,
    onRedeemStandardCode: (String) -> Unit,
    onRedeemCardCode: (String) -> Unit,
    onGoToSubscriptions: () -> Unit = {},
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val context = LocalContext.current
    val view = LocalView.current
    val fontScale = LocalDensity.current.fontScale

    var loading by remember(accountKey) { mutableStateOf(true) }
    var bundle by remember(accountKey) { mutableStateOf(ShopBundle()) }
    var buyingProduct by remember(accountKey) { mutableStateOf<ShopProductItem?>(null) }
    var couponInput by remember(accountKey) { mutableStateOf("") }
    var checkoutBusy by remember(accountKey) { mutableStateOf(false) }
    var checkoutError by remember(accountKey) { mutableStateOf("") }
    var pendingCheckout by remember(accountKey) { mutableStateOf<PendingCheckoutOp?>(null) }
    var lastCheckout by remember(accountKey) { mutableStateOf<ShopCheckoutResult?>(null) }
    var payLinks by remember(accountKey) { mutableStateOf<Map<String, String>>(emptyMap()) }

    var busyOrderId by remember(accountKey) { mutableStateOf("") }
    var cancelTarget by remember(accountKey) { mutableStateOf<ShopOrderItem?>(null) }
    var claimedCodes by remember(accountKey) { mutableStateOf<List<ShopDeliveryCodeItem>>(emptyList()) }
    var noticeText by remember(accountKey) { mutableStateOf("") }
    var errorText by remember(accountKey) { mutableStateOf("") }
    var ordersExpanded by remember(accountKey) { mutableStateOf(false) }
    var selectedCategory by remember(accountKey) { mutableStateOf("ALL") }

    fun reloadShop() {
        loading = true
        controller.commerce().loadShop { res ->
            loading = false
            if (res.ok) bundle = parseShopBundle(res.json)
            else if (res.error.isNotBlank()) errorText = res.error
        }
    }

    LaunchedEffect(accountKey) { reloadShop() }

    fun openSafePaymentUrl(url: String) {
        val safe = OfficialCommerceOps.safeHttpsCheckoutUrl(url)
        if (safe.isEmpty()) {
            errorText = "未获取到安全的 HTTPS 付款链接，请取消后重新下单。"
            return
        }
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safe)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            errorText = "无法打开系统浏览器进行付款。"
        }
    }

    fun isOverdue(order: ShopOrderItem): Boolean {
        if (order.state != "pending" || order.expiresAt.isBlank()) return false
        return runCatching { Instant.parse(order.expiresAt).toEpochMilli() <= System.currentTimeMillis() }.getOrDefault(false)
    }

    fun submitOrder(product: ShopProductItem, coupon: String, existingOpId: String? = null) {
        if (checkoutBusy) return
        val opId = existingOpId ?: UUID.randomUUID().toString()
        val op = PendingCheckoutOp(opId, product.id, product.revision, product.title, coupon.trim())
        checkoutBusy = true
        checkoutError = ""
        errorText = ""
        noticeText = ""
        controller.commerce().createShopOrder(product.id, product.revision, opId, op.couponInMemory) { res ->
            checkoutBusy = false
            if (res.ok) {
                pendingCheckout = null
                buyingProduct = null
                couponInput = ""
                val result = parseShopCheckout(res.json)
                if (result != null) {
                    lastCheckout = result
                    if (result.checkoutUrl.isNotEmpty()) {
                        payLinks = payLinks + (result.order.id to result.checkoutUrl)
                    }
                    PortaHaptics.confirm(view)
                }
                reloadShop()
            } else if (res.unknown) {
                pendingCheckout = op
                buyingProduct = null
                couponInput = ""
                errorText = "下单结果未知，请按原编号重试或刷新订单核对，不要另起新单。"
            } else {
                pendingCheckout = null
                val msg = when (res.status) {
                    400 -> if (op.couponInMemory.isNotEmpty()) "优惠码无效、已用完或不适用于该商品，未创建订单。" else "下单参数无效，请刷新商品后重试。"
                    402 -> "主钱包可用余额不足，未创建订单也未扣款。"
                    403 -> "暂时不能购买：可能缺少购买资格券、已达限购或待付款订单过多。"
                    409 -> "商品价格、库存或状态已变化，请刷新后重新确认。"
                    503 -> "当前未开放在线或余额结账。"
                    else -> res.error.ifBlank { "下单失败，请稍后重试。" }
                }
                if (buyingProduct != null) checkoutError = msg else errorText = msg
                if (res.status == 409) reloadShop()
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // Pending unknown checkout recovery banner
    pendingCheckout?.let { op ->
        Column(
            modifier = Modifier.fillMaxWidth().clip(shapes.m).background(colors.warningContainer).border(1.dp, colors.warning, shapes.m).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("「${op.title}」下单结果未知", color = colors.text, style = PortaType.titleMedium)
            Text("网络中断或无响应，订单可能已创建。请先按原编号重试或刷新订单核对。", color = colors.textSecondary, style = PortaType.bodyMedium)
            Text("请求编号：${op.operationId}", color = colors.textSecondary, style = PortaType.bodySmall.tnum())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PortaButton("原编号重试", loading = checkoutBusy, enabled = !checkoutBusy, variant = PortaButtonVariant.TONAL, onClick = {
                    val tempProduct = ShopProductItem(op.productId, op.title, "", "", 0L, "CNY", 0L, 1L, 0L, op.revision, "")
                    submitOrder(tempProduct, op.couponInMemory, op.operationId)
                })
                PortaButton("核对订单", variant = PortaButtonVariant.OUTLINED, onClick = { reloadShop() })
                StudioTextButton("放弃") { pendingCheckout = null }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (errorText.isNotBlank()) { StatusBanner(text = errorText, isError = true); Spacer(Modifier.height(8.dp)) }
    if (noticeText.isNotBlank()) { StatusBanner(text = noticeText, isError = false); Spacer(Modifier.height(8.dp)) }

    // Last checkout banner with direct-delivery / wallet-paid / safe HTTPS link states
    lastCheckout?.let { created ->
        val isPaid = created.order.state == "paid"
        val isDirect = created.order.isDirectEntitlement
        Column(
            modifier = Modifier.fillMaxWidth().clip(shapes.m).background(colors.primaryContainer).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val headTitle = when {
                isPaid && isDirect -> "已扣款并直接生效：${created.order.title}"
                isPaid -> "订单已付款：${created.order.title}"
                else -> "订单已创建：${created.order.title}"
            }
            Text(headTitle, color = colors.onPrimaryContainer, style = PortaType.titleMedium)
            Text("实付 ${formatFen(created.order.priceMinor)} · ${shopOrderStateLabel(created.order.state)}", color = colors.money, style = PortaType.bodyMedium.tnum())
            if (isPaid && isDirect) {
                Text("订阅或权益已直接发放到账，无需手动输入兑换码。", color = colors.textSecondary, style = PortaType.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PortaButton("前往卡包查看", variant = PortaButtonVariant.TONAL, onClick = onGoToSubscriptions)
                    StudioTextButton("查看订单") { ordersExpanded = true }
                }
            } else if (isPaid) {
                Text("已从主钱包完成扣款，可在下方订单列表领取或前往卡包激活。", color = colors.textSecondary, style = PortaType.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PortaButton("查看我的订单", variant = PortaButtonVariant.TONAL) { ordersExpanded = true }
                    StudioTextButton("前往卡包", onClick = onGoToSubscriptions)
                }
            } else if (created.checkoutUrl.isNotEmpty() && created.order.state == "pending") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PortaButton("去付款", variant = PortaButtonVariant.TONAL, onClick = { openSafePaymentUrl(created.checkoutUrl) })
                    StudioTextButton("查看订单") { ordersExpanded = true }
                }
                Text("付款链接仅留存在当前页面内存中；离开后如需付款请取消重下。", color = colors.textSecondary, style = PortaType.bodySmall)
            } else if (created.order.state == "pending") {
                Text("未获取到付款链接，请取消后重新下单。", color = colors.textSecondary, style = PortaType.bodyMedium)
                StudioTextButton("查看订单") { ordersExpanded = true }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    // 2-column shop product catalog + collapsible bottom orders section (DESIGN.md §7.6)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        GroupSectionHeader("在售商品", topPadding = 12.dp)
        StudioTextButton(if (loading) "刷新中" else "刷新") { reloadShop() }
    }

    val catalog = bundle.catalog
    if (loading && catalog == null && bundle.catalogStatus == 0) {
        PortaListSkeleton(rows = 2)
    } else if (bundle.catalogStatus != 200) {
        StatusBanner(text = bundle.catalogError.ifBlank { "读取商店商品失败，请稍后重试。" }, isError = true)
    } else if (catalog != null) {
        if (!catalog.isAnyCheckoutOpen) {
            StatusBanner(text = "商店结账暂未开放，商品仅供浏览。", isError = false)
            Spacer(Modifier.height(8.dp))
        } else if (catalog.isWalletOnlyCheckout) {
            StatusBanner(text = "当前支持主钱包余额直购：订阅直发即刻生效，签到卡与工具卡自动入卡包。", isError = false)
            Spacer(Modifier.height(8.dp))
        }
        val categoryTabs = remember(catalog.items) { buildShopCategoryTabs(catalog.items) }
        val activeCategory = if (selectedCategory == "ALL" || categoryTabs.any { it.first == selectedCategory }) selectedCategory else "ALL"
        if (categoryTabs.isNotEmpty()) {
            ShopCategoryFilterRow(
                tabs = categoryTabs,
                selectedKey = activeCategory,
                onSelect = { selectedCategory = it },
            )
            Spacer(Modifier.height(12.dp))
        }
        val filteredItems = remember(catalog.items, activeCategory) {
            if (activeCategory == "ALL") catalog.items
            else catalog.items.filter { productCategoryKey(it) == activeCategory }
        }
        if (filteredItems.isEmpty()) {
            PortaEmptyState(title = "暂无在售商品", description = "稍后刷新可查看最新上架商品")
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cols = if (maxWidth >= 330.dp && fontScale < 1.25f) 2 else 1
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filteredItems.chunked(cols).forEach { rowItems ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            rowItems.forEach { p ->
                                val canBuy = catalog.isAnyCheckoutOpen && p.available > 0 && p.qualificationAllowed && pendingCheckout == null && !checkoutBusy
                                ShopPlanCard(
                                    product = p,
                                    checkoutEnabled = catalog.isAnyCheckoutOpen,
                                    canBuy = canBuy,
                                    onBuy = { buyingProduct = p; couponInput = ""; checkoutError = "" },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (cols == 2 && rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    // Collapsible Orders section at the bottom of the Shop page (DESIGN.md §7.6)
    Spacer(Modifier.height(24.dp))
    val hasPendingOrders = bundle.orders.any { it.state == "pending" || it.state == "paid" }
    LaunchedEffect(hasPendingOrders) {
        if (hasPendingOrders) ordersExpanded = true
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.m)
            .background(colors.surface)
            .then(if (colors.groupBorder != Color.Transparent) Modifier.border(1.dp, colors.groupBorder, shapes.m) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable { ordersExpanded = !ordersExpanded },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (bundle.orders.isNotEmpty()) "我的订单（${bundle.orders.size}）" else "我的订单",
                color = colors.text,
                style = PortaType.titleMedium,
            )
            Icon(
                if (ordersExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        if (ordersExpanded) {
            Spacer(Modifier.height(10.dp))
            if (bundle.ordersStatus != 200 && bundle.ordersStatus != 0) {
                StatusBanner(text = bundle.ordersError.ifBlank { "读取订单失败。" }, isError = true)
            } else if (bundle.orders.isEmpty()) {
                Text("暂无商店订单", color = colors.textSecondary, style = PortaType.bodyMedium)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    bundle.orders.forEach { o ->
                        val overdue = isOverdue(o)
                        val link = payLinks[o.id].orEmpty()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.s)
                                .background(colors.surfaceContainer)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(o.title, color = colors.text, style = PortaType.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                StudioBadge(
                                    text = shopOrderStateLabel(o.state),
                                    fg = if (o.state == "paid") colors.onPrimaryContainer else colors.textSecondary,
                                    bg = if (o.state == "paid") colors.primaryContainer else colors.surface,
                                )
                            }
                            Text(
                                "${formatFen(o.priceMinor)}" +
                                    (o.listPriceMinor?.takeIf { it > 0 && it != o.priceMinor }?.let { "（原价 ${formatFen(it)}）" } ?: "") +
                                    " · ${o.createdAt.take(16).replace('T', ' ')}",
                                color = colors.money,
                                style = PortaType.bodySmall.tnum(),
                            )
                            Text(
                                if (overdue) "已过付款截止时间，刷新后将过期，请勿再付款。" else shopOrderStateHint(o.state, o.fulfillmentMode),
                                color = colors.textSecondary,
                                style = PortaType.bodySmall,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (o.state == "pending" && !overdue && link.isNotEmpty()) {
                                    PortaButton("去付款", variant = PortaButtonVariant.TONAL, onClick = { openSafePaymentUrl(link) })
                                }
                                if (o.state == "pending") {
                                    StudioTextButton(if (busyOrderId == o.id) "处理中…" else "取消订单") {
                                        if (busyOrderId.isEmpty()) cancelTarget = o
                                    }
                                }
                                if (o.state == "paid" && o.isDirectEntitlement) {
                                    PortaButton(
                                        text = "前往卡包查看",
                                        variant = PortaButtonVariant.TONAL,
                                        onClick = onGoToSubscriptions,
                                    )
                                } else if (o.state == "paid") {
                                    PortaButton(
                                        text = "领取交付",
                                        loading = busyOrderId == o.id,
                                        enabled = busyOrderId.isEmpty(),
                                        variant = PortaButtonVariant.TONAL,
                                        onClick = {
                                            busyOrderId = o.id
                                            errorText = ""
                                            controller.commerce().claimShopDelivery(o.id) { res ->
                                                busyOrderId = ""
                                                if (res.ok) {
                                                    val codes = parseShopDeliveryCodes(res.json)
                                                    if (codes.any { it.fulfillmentMode == "direct_entitlement" } && codes.none { it.code.isNotBlank() }) {
                                                        controller.toast("该订单权益已直接发放到账")
                                                        onGoToSubscriptions()
                                                    } else if (codes.any { it.code.isNotBlank() }) {
                                                        claimedCodes = codes
                                                    } else {
                                                        noticeText = "该订单已直接入卡包，可在「卡包」页查看或激活。"
                                                    }
                                                } else {
                                                    errorText = if (res.status == 409) "订单当前不能领取（可能正在退款或核对），请刷新查看状态。" else res.error.ifBlank { "领取失败。" }
                                                    if (res.status == 409) reloadShop()
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Checkout Confirm Dialog (coupon kept strictly in memory)
    buyingProduct?.let { p ->
        StudioDialog(onDismiss = { if (!checkoutBusy) buyingProduct = null }) {
            Text("确认下单", color = colors.text, style = PortaType.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(p.title, color = colors.text, style = PortaType.bodyLarge)
            Text("价格 ${formatFen(p.priceMinor)} · ${shopKindLabel(p.kind)}", color = colors.money, style = PortaType.bodyMedium.tnum())
            Spacer(Modifier.height(12.dp))
            StudioTextField(
                value = couponInput,
                onValueChange = { couponInput = it.take(120) },
                label = "优惠码（可选）",
                placeholder = "仅本次内存发送，不落盘",
                errorText = checkoutError,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(6.dp))
            val checkoutNote = when {
                catalog?.isWalletOnlyCheckout == true && p.isDirectEntitlement -> "确认后立即从主钱包余额扣款并直接生效，无需兑换码。"
                catalog?.isWalletOnlyCheckout == true -> "确认后立即从主钱包余额扣款并发放入卡包。"
                else -> "实付金额以服务端返回为准。"
            }
            Text(checkoutNote, color = colors.textSecondary, style = PortaType.bodySmall)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                StudioTextButton("取消", enabled = !checkoutBusy) { buyingProduct = null }
                PortaButton(
                    text = "提交订单",
                    loading = checkoutBusy,
                    enabled = !checkoutBusy,
                    onClick = { submitOrder(p, couponInput) },
                )
            }
        }
    }

    // Cancel Order Confirm Dialog
    cancelTarget?.let { target ->
        StudioDialog(onDismiss = { cancelTarget = null }) {
            Text("取消订单？", color = colors.text, style = PortaType.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text("取消「${target.title}」后，预留库存与优惠码次数将立即释放。", color = colors.textSecondary, style = PortaType.bodyMedium)
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                StudioTextButton("返回") { cancelTarget = null }
                PortaButton("取消订单", variant = PortaButtonVariant.DANGER, onClick = {
                    val o = target
                    cancelTarget = null
                    busyOrderId = o.id
                    errorText = ""
                    controller.commerce().cancelShopOrder(o.id) { res ->
                        busyOrderId = ""
                        if (res.ok) {
                            payLinks = payLinks - o.id
                            noticeText = "已取消「${o.title}」。"
                        } else {
                            errorText = if (res.status == 409) "订单状态已变化（可能已付款），不能取消。" else res.error.ifBlank { "取消失败。" }
                        }
                        reloadShop()
                    }
                })
            }
        }
    }

    // Claimed Delivery Codes Dialog (strictly in-memory; wiped on dismiss)
    if (claimedCodes.isNotEmpty()) {
        ClaimedDeliveryCodesDialog(
            claimedCodes = claimedCodes,
            controller = controller,
            onDismiss = { claimedCodes = emptyList() },
            onRedeemStandardCode = onRedeemStandardCode,
            onRedeemCardCode = onRedeemCardCode,
        )
    }
}
