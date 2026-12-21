package com.hlhaya.porta.ui.personal

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.OfficialCommerceOps
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.GroupSectionHeader
import com.hlhaya.porta.ui.components.PortaSlidingSegment
import com.hlhaya.porta.ui.components.StudioDialog
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.components.StudioTextButton
import com.hlhaya.porta.ui.components.StudioTextField
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.PortaHaptics
import com.hlhaya.porta.ui.theme.PortaSpacing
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
) {
    val colors = LocalPortaColors.current
    val context = LocalContext.current
    val view = LocalView.current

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
    var shopSection by remember(accountKey) { mutableIntStateOf(0) } // 0=在售商品, 1=我的订单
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
                    403 -> "暂时不能购买：可能已达限购、待付款订单过多或账号受限。"
                    409 -> "商品价格、库存或状态已变化，请刷新后重新确认。"
                    503 -> "在线付款尚未开放。"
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
            modifier = Modifier
                .fillMaxWidth()
                .clip(PortaSpacing.shapeM)
                .background(colors.panelHi)
                .border(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f), PortaSpacing.shapeM)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("「${op.title}」下单结果未知", color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
            Text("网络中断或无响应，订单可能已创建。请先按原编号重试或刷新订单核对。", color = colors.subText, style = PortaType.caption)
            Text("请求编号：${op.operationId}", color = colors.subText, style = PortaType.monoMicro)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioPillButton(if (checkoutBusy) "重试中…" else "原编号重试", primary = true, enabled = !checkoutBusy) {
                    val tempProduct = ShopProductItem(op.productId, op.title, "", "", 0L, "CNY", 0L, 1L, 0L, op.revision, "")
                    submitOrder(tempProduct, op.couponInMemory, op.operationId)
                }
                StudioPillButton("核对订单", primary = false) { reloadShop() }
                StudioTextButton("放弃") { pendingCheckout = null }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (errorText.isNotBlank()) { StatusBanner(text = errorText, isError = true); Spacer(Modifier.height(8.dp)) }
    if (noticeText.isNotBlank()) { StatusBanner(text = noticeText, isError = false); Spacer(Modifier.height(8.dp)) }

    // Last checkout banner with safe HTTPS link
    lastCheckout?.let { created ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PortaSpacing.shapeM)
                .background(colors.accent.copy(alpha = 0.08f))
                .border(1.dp, colors.accent.copy(alpha = 0.45f), PortaSpacing.shapeM)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("订单已创建：${created.order.title}", color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
            Text("本单实付 ${formatFen(created.order.priceMinor)} · ${shopOrderStateLabel(created.order.state)}", color = colors.accent, style = PortaType.caption.tnum())
            if (created.checkoutUrl.isNotEmpty() && created.order.state == "pending") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StudioPillButton("去付款", primary = true) { openSafePaymentUrl(created.checkoutUrl) }
                    StudioTextButton("查看订单") { shopSection = 1 }
                }
                Text("付款链接仅留存在当前页面内存中；离开后如需付款请取消重下。", color = colors.subText, fontSize = 11.sp)
            } else if (created.order.state == "pending") {
                Text("未获取到付款链接，请取消后重新下单。", color = colors.subText, style = PortaType.caption)
                StudioTextButton("查看订单") { shopSection = 1 }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    val ordersTabLabel = if (bundle.orders.isNotEmpty()) "我的订单 (${bundle.orders.size})" else "我的订单"
    PortaSlidingSegment(
        options = listOf(0 to "在售商品", 1 to ordersTabLabel),
        selected = shopSection,
        compact = true,
        onSelect = { shopSection = it },
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(6.dp))

    if (shopSection == 0) {
        // Catalog Section (ChatGPT pricing-plan layout)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            GroupSectionHeader("选择方案", terminalTag = "SHOP CATALOG")
            StudioTextButton(if (loading) "刷新中…" else "刷新") { reloadShop() }
        }

        val catalog = bundle.catalog
        if (loading && catalog == null && bundle.catalogStatus == 0) {
            Text("正在读取商品列表…", color = colors.subText, style = PortaType.caption)
        } else if (bundle.catalogStatus != 200) {
            StatusBanner(text = bundle.catalogError.ifBlank { "读取商店商品失败，请稍后重试。" }, isError = true)
        } else if (catalog != null) {
            if (!catalog.checkoutEnabled) {
                StatusBanner(text = "在线付款尚未开放：商品可浏览，开放后恢复下单按钮。", isError = false)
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
                Text("暂时没有在售商品。", color = colors.subText, style = PortaType.caption)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    filteredItems.forEach { p ->
                        val canBuy = catalog.checkoutEnabled && p.available > 0 && pendingCheckout == null && !checkoutBusy
                        ShopPlanCard(
                            product = p,
                            checkoutEnabled = catalog.checkoutEnabled,
                            canBuy = canBuy,
                            onBuy = {
                                buyingProduct = p
                                couponInput = ""
                                checkoutError = ""
                            },
                        )
                    }
                }
            }
        }
    } else {
        // Orders Section
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            GroupSectionHeader("我的商店订单", terminalTag = "ORDERS")
            StudioTextButton(if (loading) "刷新中…" else "刷新") { reloadShop() }
        }
        if (bundle.ordersStatus != 200 && bundle.ordersStatus != 0) {
            StatusBanner(text = bundle.ordersError.ifBlank { "读取订单失败。" }, isError = true)
        } else if (bundle.orders.isEmpty()) {
            Text("还没有商店订单。", color = colors.subText, style = PortaType.caption)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                bundle.orders.forEach { o ->
                    val overdue = isOverdue(o)
                    val link = payLinks[o.id].orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(PortaSpacing.shapeM)
                            .background(colors.panel)
                            .border(PortaSpacing.hairline, colors.hairline, PortaSpacing.shapeM)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(o.title, color = colors.text, style = PortaType.label, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("[${shopOrderStateLabel(o.state)}]", color = if (o.state == "paid") colors.accent else colors.subText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            "${formatFen(o.priceMinor)}" +
                                (o.listPriceMinor?.takeIf { it > 0 && it != o.priceMinor }?.let { "（原价 ${formatFen(it)}）" } ?: "") +
                                " · ${o.createdAt.take(16).replace('T', ' ')}",
                            color = colors.subText,
                            fontSize = 11.sp,
                            style = PortaType.monoMicro.tnum(),
                        )
                        Text(if (overdue) "已过付款截止时间，刷新后将过期，请勿再付款。" else shopOrderStateHint(o.state), color = colors.subText, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (o.state == "pending" && !overdue && link.isNotEmpty()) {
                                StudioPillButton("去付款", primary = true) { openSafePaymentUrl(link) }
                            }
                            if (o.state == "pending") {
                                StudioTextButton(if (busyOrderId == o.id) "处理中…" else "取消订单") {
                                    if (busyOrderId.isEmpty()) cancelTarget = o
                                }
                            }
                            if (o.state == "paid") {
                                StudioPillButton(if (busyOrderId == o.id) "领取中…" else "领取兑换码", primary = true, enabled = busyOrderId.isEmpty()) {
                                    busyOrderId = o.id
                                    errorText = ""
                                    controller.commerce().claimShopDelivery(o.id) { res ->
                                        busyOrderId = ""
                                        if (res.ok) {
                                            val codes = parseShopDeliveryCodes(res.json)
                                            if (codes.isNotEmpty()) claimedCodes = codes
                                            else errorText = "暂未查到可领取的兑换码，请稍后再试。"
                                        } else {
                                            errorText = if (res.status == 409) "订单当前不能领取（可能正在退款或核对），请刷新查看状态。" else res.error.ifBlank { "领取失败。" }
                                            if (res.status == 409) reloadShop()
                                        }
                                    }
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
            Text("确认下单", color = colors.text, style = PortaType.title)
            Spacer(Modifier.height(6.dp))
            Text(p.title, color = colors.text, style = PortaType.label, fontWeight = FontWeight.SemiBold)
            Text("商品价 ${formatFen(p.priceMinor)} · ${shopKindLabel(p.kind)}", color = colors.subText, style = PortaType.caption.tnum())
            Spacer(Modifier.height(12.dp))
            StudioTextField(
                value = couponInput,
                onValueChange = { couponInput = it.take(120) },
                placeholder = "优惠码（可选，仅本次内存发送）",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(6.dp))
            Text("优惠码不落盘、不写入日志；无效或不适用将直接拒绝。实付金额以服务端返回为准。", color = colors.subText, fontSize = 11.sp)
            if (checkoutError.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(checkoutError, color = colors.error, style = PortaType.caption)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton("取消", primary = false, enabled = !checkoutBusy, modifier = Modifier.weight(1f)) { buyingProduct = null }
                StudioPillButton(
                    text = if (checkoutBusy) "下单中…" else "确认下单",
                    enabled = !checkoutBusy,
                    modifier = Modifier.weight(1.3f),
                ) { submitOrder(p, couponInput) }
            }
        }
    }

    // Cancel Order Confirm Dialog
    cancelTarget?.let { target ->
        StudioDialog(onDismiss = { cancelTarget = null }) {
            Text("取消订单", color = colors.text, style = PortaType.title)
            Spacer(Modifier.height(8.dp))
            Text("确定取消「${target.title}」？预留库存和优惠码次数会释放。", color = colors.subText, style = PortaType.caption)
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioPillButton("关闭", primary = false, modifier = Modifier.weight(1f)) { cancelTarget = null }
                StudioPillButton("确认取消", primary = true, modifier = Modifier.weight(1.2f)) {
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
                }
            }
        }
    }

    // Claimed Delivery Codes Dialog (strictly in-memory; wiped on dismiss)
    if (claimedCodes.isNotEmpty()) {
        StudioDialog(onDismiss = { claimedCodes = emptyList() }) {
            Text("领取兑换码", color = colors.text, style = PortaType.title)
            Spacer(Modifier.height(6.dp))
            Text("请立即复制保存或前往兑换。关闭弹窗后本机不保留明文。", color = colors.subText, style = PortaType.caption)
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                claimedCodes.forEach { c ->
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(PortaSpacing.shapeM).background(colors.panelHi).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("${shopKindLabel(c.kind)} · ${shopKindUsage(c.kind)}", color = colors.subText, fontSize = 11.sp)
                        Text(c.code, color = colors.text, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioTextButton("复制") {
                                copyPlainText(context, c.code)
                                PortaHaptics.confirm(view)
                                controller.toast("已复制兑换码")
                            }
                            if (c.kind == "card" || OfficialCommerceOps.isCardCode(c.code)) {
                                StudioTextButton("去订阅卡兑换") {
                                    val code = c.code
                                    claimedCodes = emptyList()
                                    onRedeemCardCode(code)
                                }
                            } else if (c.kind in listOf("balance", "subscription", "membership")) {
                                StudioTextButton("去兑换") {
                                    val code = c.code
                                    claimedCodes = emptyList()
                                    onRedeemStandardCode(code)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            StudioPillButton("我已保存", primary = true, modifier = Modifier.fillMaxWidth()) { claimedCodes = emptyList() }
        }
    }
}
