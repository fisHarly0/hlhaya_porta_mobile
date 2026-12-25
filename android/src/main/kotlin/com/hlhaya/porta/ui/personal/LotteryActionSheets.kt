package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hlhaya.porta.ui.components.PortaBottomSheet
import com.hlhaya.porta.ui.components.StudioPillButton
import com.hlhaya.porta.ui.theme.LocalPortaColors
import com.hlhaya.porta.ui.theme.LocalPortaShapes
import com.hlhaya.porta.ui.theme.PortaType
import com.hlhaya.porta.ui.theme.tnum
import java.math.BigDecimal
import kotlinx.coroutines.delay

internal enum class LotterySheetKind { NONE, SETTINGS, ODDS, WALLET, RECORDS }

/** Bottom game-style action bar (`[⚙] [单抽] [十连]` in pick mode; `[返回选池] [再来十连]` in table mode). */
@Composable
internal fun LotteryBottomBar(
    tableMode: Boolean,
    lastBatchCount: Int,
    oneCostText: String,
    tenCostText: String,
    againCostText: String,
    oneEnabled: Boolean,
    tenEnabled: Boolean,
    againEnabled: Boolean,
    busy: Boolean,
    hasCustomPrefIndicator: Boolean,
    onOpenSettings: () -> Unit,
    onDrawOne: () -> Unit,
    onDrawTen: () -> Unit,
    onBackToPick: () -> Unit,
    onDrawAgain: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val btnShape = if (colors.isTerminal) RoundedCornerShape(0.dp) else shapes.m
    fun termWrap(label: String): String = if (colors.isTerminal) "[ $label ]" else label

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tableMode) {
            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .height(56.dp)
                    .clip(btnShape)
                    .background(colors.surface)
                    .border(1.dp, colors.outline, btnShape)
                    .clickable(enabled = !busy, role = Role.Button, onClick = onBackToPick),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(termWrap("返回选池"), color = colors.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("结果已到账", color = colors.textSecondary, fontSize = 11.sp)
            }
            val againLabel = if (lastBatchCount > 1) "再来十连" else "再抽一次"
            val canAgain = againEnabled && !busy
            Column(
                modifier = Modifier
                    .weight(1.3f)
                    .height(56.dp)
                    .clip(btnShape)
                    .background(colors.primaryFill.copy(alpha = if (canAgain) 1f else 0.42f))
                    .then(if (colors.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, colors.primaryFillBorder, btnShape) else Modifier)
                    .clickable(enabled = canAgain, role = Role.Button, onClick = onDrawAgain),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(termWrap(if (busy) "处理中…" else againLabel), color = colors.onPrimaryFill, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(againCostText, color = colors.onPrimaryFill.copy(alpha = 0.82f), fontSize = 11.sp, style = PortaType.bodySmall.tnum())
            }
        } else {
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .height(56.dp)
                    .clip(btnShape)
                    .background(colors.surface)
                    .border(1.dp, colors.outline, btnShape)
                    .clickable(role = Role.Button, onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = "抽卡设置", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                if (hasCustomPrefIndicator) {
                    Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp).size(6.dp).clip(CircleShape).background(colors.warning))
                }
            }
            val canOne = oneEnabled && !busy
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(btnShape)
                    .background(colors.surface.copy(alpha = if (canOne) 1f else 0.45f))
                    .border(1.dp, colors.outline, btnShape)
                    .clickable(enabled = canOne, role = Role.Button, onClick = onDrawOne),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(termWrap("单抽"), color = if (canOne) colors.text else colors.textTertiary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                Text(oneCostText, color = colors.textSecondary, fontSize = 11.sp, style = PortaType.bodySmall.tnum(), maxLines = 1)
            }
            val canTen = tenEnabled && !busy
            Column(
                modifier = Modifier
                    .weight(1.3f)
                    .height(56.dp)
                    .clip(btnShape)
                    .background(colors.primaryFill.copy(alpha = if (canTen) 1f else 0.42f))
                    .then(if (colors.primaryFillBorder != Color.Transparent) Modifier.border(1.dp, colors.primaryFillBorder, btnShape) else Modifier)
                    .clickable(enabled = canTen, role = Role.Button, onClick = onDrawTen),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(termWrap(if (busy) "处理中…" else "十连"), color = colors.onPrimaryFill, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                Text(tenCostText, color = colors.onPrimaryFill.copy(alpha = 0.82f), fontSize = 11.sp, style = PortaType.bodySmall.tnum(), maxLines = 1)
            }
        }
    }
}

@Composable
internal fun LotterySettingsSheet(
    useGeneral: Boolean,
    freeOnly: Boolean,
    fastFlip: Boolean,
    savingPrefs: Set<String>,
    walletReady: Boolean,
    busy: Boolean,
    onTogglePref: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    PortaBottomSheet(onDismiss = onDismiss, title = "抽卡设置") {
        SettingSwitchItem("使用通用免费券", "本池券不够时才会用到", useGeneral, walletReady && !busy && "use_general" !in savingPrefs) {
            onTogglePref("use_general", it)
        }
        HorizontalDivider(thickness = 1.dp, color = colors.outline.copy(alpha = 0.6f))
        SettingSwitchItem("只用免费券", "券不够时不扣余额", freeOnly, walletReady && !busy && "free_only" !in savingPrefs) {
            onTogglePref("free_only", it)
        }
        HorizontalDivider(thickness = 1.dp, color = colors.outline.copy(alpha = 0.6f))
        SettingSwitchItem("快速翻牌", "开包后直接全部翻开", fastFlip, walletReady && "fast_flip" !in savingPrefs) {
            onTogglePref("fast_flip", it)
        }
    }
}

@Composable
private fun SettingSwitchItem(title: String, subtitle: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalPortaColors.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = if (enabled) colors.text else colors.textSecondary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = colors.textSecondary, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
internal fun LotterySubSheetsHost(
    activeSheet: LotterySheetKind,
    pools: List<LotteryPool>,
    bundle: LotteryBundle,
    displayConfig: LotteryDisplayConfig,
    useGeneral: Boolean,
    freeOnly: Boolean,
    fastFlip: Boolean,
    creditOnly: Boolean,
    broadcastConsent: Boolean,
    savingPrefs: Set<String>,
    busy: Boolean,
    loadingMoreRecords: Boolean,
    onTogglePref: (String, Boolean) -> Unit,
    onRetryWallet: () -> Unit,
    onActivateTicket: (Long) -> Unit,
    onGoToSubscriptions: () -> Unit,
    onLoadAllRecords: () -> Unit,
    onLoadMoreRecords: () -> Unit,
    onRetryRecords: () -> Unit,
    onViewBatch: (LotteryBatch) -> Unit,
    onDismiss: () -> Unit,
) {
    when (activeSheet) {
        LotterySheetKind.SETTINGS -> LotterySettingsSheet(
            useGeneral = useGeneral,
            freeOnly = freeOnly,
            fastFlip = fastFlip,
            savingPrefs = savingPrefs,
            walletReady = bundle.walletStatus == 200,
            busy = busy,
            onTogglePref = onTogglePref,
            onDismiss = onDismiss,
        )
        LotterySheetKind.ODDS -> PortaBottomSheet(
            onDismiss = onDismiss,
            title = "奖品与概率",
            subtitle = "免费抽与付费抽概率相同，十连不额外保底",
        ) {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                LotteryPrizesSection(pools = pools)
            }
        }
        LotterySheetKind.WALLET -> PortaBottomSheet(onDismiss = onDismiss, title = "免费券与额度设置") {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                LotteryWalletSection(
                    wallet = bundle.wallet,
                    walletStatus = bundle.walletStatus,
                    walletError = bundle.walletError,
                    broadcastEnabled = displayConfig.broadcastEnabled,
                    creditOnly = creditOnly,
                    broadcastConsent = broadcastConsent,
                    savingPrefs = savingPrefs,
                    busy = busy,
                    onRetryWallet = onRetryWallet,
                    onTogglePref = onTogglePref,
                    onActivateTicket = onActivateTicket,
                    onGoToSubscriptions = { onDismiss(); onGoToSubscriptions() },
                )
            }
        }
        LotterySheetKind.RECORDS -> PortaBottomSheet(onDismiss = onDismiss, title = "抽卡记录") {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                LotteryRecordsSection(
                    records = bundle.records,
                    pools = pools,
                    recordsStatus = bundle.recordsStatus,
                    recordsError = bundle.recordsError,
                    nextBefore = bundle.nextBefore,
                    loadingMore = loadingMoreRecords,
                    onLoadAll = onLoadAllRecords,
                    onLoadMore = onLoadMoreRecords,
                    onRetry = onRetryRecords,
                    onViewBatch = onViewBatch,
                )
            }
        }
        LotterySheetKind.NONE -> Unit
    }
}

@Composable
internal fun LotteryQuoteDialog(
    poolName: String,
    count: Int,
    loading: Boolean,
    error: String,
    quote: LotteryQuote?,
    busy: Boolean,
    useGeneral: Boolean = true,
    availablePoolTickets: Int = 0,
    availableGeneralTickets: Int = 0,
    walletBalanceCny: String = "0",
    keepGeneralDisabled: Boolean = false,
    onKeepGeneralRequote: (() -> Unit)? = null,
    onRestoreGeneralRequote: (() -> Unit)? = null,
    onRetryQuote: () -> Unit,
    onConfirm: (LotteryQuote) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    var expired by remember(quote?.quoteId) { mutableStateOf(false) }

    LaunchedEffect(quote?.quoteId, quote?.expiresAt) {
        val expMs = parseIsoMillis(quote?.expiresAt) ?: return@LaunchedEffect
        val remain = expMs - System.currentTimeMillis()
        if (remain <= 0L) expired = true else { expired = false; delay(remain); expired = true }
    }

    val generalCount = quote?.tickets?.filter { it.general }?.sumOf { it.count } ?: 0
    val dedicatedCount = quote?.tickets?.filter { !it.general }?.sumOf { it.count } ?: 0
    val tempFeeDec = parseLotteryDecimal(quote?.tempFeeCny)
    val totalFeeDec = parseLotteryDecimal(quote?.feeCny)
    val permFeeDec = quote?.permanentFeeCny?.takeIf { it.isNotBlank() && it != "0" }
        ?.let(::parseLotteryDecimal) ?: totalFeeDec.subtract(tempFeeDec).max(BigDecimal.ZERO)

    PortaBottomSheet(
        onDismiss = onDismiss,
        title = "$poolName ${if (count == 10) "十连" else "单抽"}",
        subtitle = "按顺序抵扣，前一项够用就不会动后面的",
    ) {
        when {
            loading -> {
                Text("正在核对免费券和余额…", color = colors.subText, style = PortaType.caption)
                Spacer(Modifier.height(14.dp))
            }
            error.isNotBlank() -> {
                Text(error, color = colors.error, style = PortaType.caption)
                if (!useGeneral && availableGeneralTickets > 0 && onRestoreGeneralRequote != null) {
                    Spacer(Modifier.height(10.dp))
                    QuoteKeepNotice("已保留 $availableGeneralTickets 张通用券。", "改回使用", !busy && !loading && !keepGeneralDisabled, onRestoreGeneralRequote)
                }
                Spacer(Modifier.height(14.dp))
            }
            quote != null -> {
                val ledgerShape = if (colors.isTerminal) RoundedCornerShape(0.dp) else shapes.m
                Column(modifier = Modifier.fillMaxWidth().clip(ledgerShape).border(1.dp, colors.outline, ledgerShape)) {
                    QuoteLedgerRow("本池券", "剩 $availablePoolTickets 张", if (dedicatedCount > 0) "$dedicatedCount 张" else "不用", dedicatedCount > 0)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline.copy(alpha = 0.55f)))
                    QuoteLedgerRow(
                        label = "通用券",
                        sub = if (useGeneral) "剩 $availableGeneralTickets 张，各奖池通用" else "这次保留",
                        value = if (generalCount > 0) "$generalCount 张" else "不用",
                        used = generalCount > 0,
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline.copy(alpha = 0.55f)))
                    QuoteLedgerRow("限时余额", "签到赠送，优先抵扣", if (tempFeeDec > BigDecimal.ZERO) formatQuoteMoney(quote.tempFeeCny) else "不用", tempFeeDec > BigDecimal.ZERO)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline.copy(alpha = 0.55f)))
                    val permRaw = quote.permanentFeeCny.takeIf { parseLotteryDecimal(it) > BigDecimal.ZERO } ?: permFeeDec.toPlainString()
                    QuoteLedgerRow("永久钱包", "余额 ${formatLotteryMoney(walletBalanceCny)}", if (permFeeDec > BigDecimal.ZERO) formatQuoteMoney(permRaw) else "不用", permFeeDec > BigDecimal.ZERO)
                }

                if (generalCount > 0 && onKeepGeneralRequote != null && !expired) {
                    Spacer(Modifier.height(10.dp))
                    QuoteKeepNotice("会用掉 $generalCount 张通用券（各奖池通用，可用于更高阶池）。", "保留通用券", !busy && !loading && !keepGeneralDisabled, onKeepGeneralRequote)
                } else if (!useGeneral && availableGeneralTickets > 0 && onRestoreGeneralRequote != null && !expired) {
                    Spacer(Modifier.height(10.dp))
                    QuoteKeepNotice("已保留 $availableGeneralTickets 张通用券。", "改回使用", !busy && !loading && !keepGeneralDisabled, onRestoreGeneralRequote)
                }

                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                    Text("需支付", color = colors.subText, fontSize = 13.sp)
                    Text(
                        text = if (quote.paidCount > 0) formatQuoteMoney(quote.feeCny) else "免费",
                        color = colors.text,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = PortaType.headlineSmall.tnum(),
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        if (error.isNotBlank() || expired) {
            if (expired) {
                Text("报价已过期，请重新获取。", color = colors.error, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
            }
            StudioPillButton("重新获取报价", primary = true, modifier = Modifier.fillMaxWidth(), onClick = onRetryQuote)
        } else {
            val confirmLabel = when {
                quote == null -> "确认开包"
                quote.paidCount == 0 -> "用券开包"
                else -> "确认支付并开包"
            }
            StudioPillButton(confirmLabel, primary = true, enabled = quote != null && !loading && !busy, modifier = Modifier.fillMaxWidth()) {
                quote?.let(onConfirm)
            }
            Spacer(Modifier.height(8.dp))
            Text("开包后结果立即确定并到账，不能撤销", color = colors.textTertiary, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun QuoteLedgerRow(label: String, sub: String, value: String, used: Boolean) {
    val colors = LocalPortaColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(label, color = if (used) colors.text else colors.textTertiary, fontSize = 14.sp)
            Text(sub, color = colors.textTertiary, fontSize = 11.5.sp)
        }
        Text(value, color = if (used) colors.text else colors.textTertiary, fontSize = 14.sp, fontWeight = if (used) FontWeight.SemiBold else FontWeight.Normal, style = PortaType.labelLarge.tnum())
    }
}

@Composable
private fun QuoteKeepNotice(text: String, buttonLabel: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalPortaColors.current
    val shapes = LocalPortaShapes.current
    val boxShape = if (colors.isTerminal) RoundedCornerShape(0.dp) else shapes.m
    val pillShape = if (colors.isTerminal) RoundedCornerShape(0.dp) else shapes.full
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(boxShape)
            .background(if (colors.isTerminal) Color.Black else colors.warningContainer)
            .border(1.dp, colors.warning.copy(alpha = 0.45f), boxShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(text, color = colors.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(
            text = buttonLabel,
            color = colors.warning,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(pillShape).border(1.dp, colors.warning, pillShape).clickable(enabled = enabled, onClick = onClick).padding(horizontal = 11.dp, vertical = 6.dp),
        )
    }
}
