package com.hlhaya.porta.ui.personal

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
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
import com.hlhaya.porta.PortaController
import com.hlhaya.porta.ui.components.*
import com.hlhaya.porta.ui.theme.*
import java.util.UUID
import kotlinx.coroutines.*
import org.json.JSONObject

/**
 * Minimalist Bag-Pack + 5×2 Online-L1 Card Draw tab inside PersonalScreen.
 */
@Composable
fun LotteryTab(
    controller: PortaController,
    accountKey: String,
    onGoToSubscriptions: () -> Unit,
    onGoToShop: () -> Unit = {},
) {
    val colors = LocalPortaColors.current
    val motion = LocalPortaMotion.current
    val scope = rememberCoroutineScope()

    var tableMode by remember(accountKey) { mutableStateOf(false) }
    var openingBag by remember(accountKey) { mutableStateOf(false) }
    var activeSheet by remember(accountKey) { mutableStateOf(LotterySheetKind.NONE) }

    var loading by remember(accountKey) { mutableStateOf(true) }
    var busy by remember(accountKey) { mutableStateOf(false) }
    var bundle by remember(accountKey) { mutableStateOf(LotteryBundle()) }
    var errorText by remember(accountKey) { mutableStateOf("") }
    var prefErrorText by remember(accountKey) { mutableStateOf("") }

    var poolId by remember(accountKey) { mutableStateOf("") }
    var drawCount by remember(accountKey) { mutableIntStateOf(10) }
    var useGeneral by remember(accountKey) { mutableStateOf(true) }
    var freeOnly by remember(accountKey) { mutableStateOf(false) }
    var creditOnly by remember(accountKey) { mutableStateOf(false) }
    var fastFlip by remember(accountKey) { mutableStateOf(false) }
    var broadcastConsent by remember(accountKey) { mutableStateOf(false) }
    var prefsLoaded by remember(accountKey) { mutableStateOf(false) }
    var savingPrefs by remember(accountKey) { mutableStateOf<Set<String>>(emptySet()) }

    var currentBatch by remember(accountKey) { mutableStateOf<LotteryBatch?>(null) }
    var revealed by remember(accountKey) { mutableStateOf<Set<Int>>(emptySet()) }
    var revealJob by remember(accountKey) { mutableStateOf<Job?>(null) }
    var openBagJob by remember(accountKey) { mutableStateOf<Job?>(null) }

    var pendingOp by remember(accountKey) { mutableStateOf<LotteryDrawRequest?>(null) }
    var quoteOpen by remember(accountKey) { mutableStateOf(false) }
    var quoteLoading by remember(accountKey) { mutableStateOf(false) }
    var quoteError by remember(accountKey) { mutableStateOf("") }
    var quote by remember(accountKey) { mutableStateOf<LotteryQuote?>(null) }
    var quoteSeq by remember(accountKey) { mutableIntStateOf(0) }

    var fullHistory by remember(accountKey) { mutableStateOf(false) }
    var loadingMoreRecords by remember(accountKey) { mutableStateOf(false) }
    var nowMs by remember(accountKey) { mutableLongStateOf(System.currentTimeMillis()) }

    DisposableEffect(accountKey) {
        onDispose { revealJob?.cancel(); openBagJob?.cancel() }
    }

    val pools = bundle.pools?.items.orEmpty()
    val pool = pools.firstOrNull { it.id == poolId }
    val wallet = bundle.wallet
    val displayConfig = bundle.pools?.display ?: LotteryDisplayConfig()

    fun applyInitialPrefs(nextPools: LotteryPoolsState?, nextWallet: LotteryWallet?) {
        if (prefsLoaded || nextWallet == null || nextPools == null) return
        prefsLoaded = true
        val activePool = nextPools.items.firstOrNull { it.id == poolId }
            ?: nextPools.items.firstOrNull { it.ready }
            ?: nextPools.items.firstOrNull()
        val p = nextWallet.preferences
        useGeneral = p.useGeneral ?: activePool?.useGeneralDefault ?: true
        freeOnly = p.freeOnly ?: false
        creditOnly = p.creditOnly ?: !nextWallet.cashFallbackDefault
        fastFlip = p.fastFlip ?: nextPools.display.fastDefault
        broadcastConsent = p.broadcastConsent ?: false
    }

    fun reloadAll() {
        loading = true
        controller.commerce().loadLotteryBundle { res ->
            loading = false
            nowMs = System.currentTimeMillis()
            if (res.ok) {
                val parsed = parseLotteryBundle(res.json)
                bundle = parsed
                val items = parsed.pools?.items.orEmpty()
                if (items.none { it.id == poolId }) {
                    poolId = items.firstOrNull { it.ready }?.id ?: items.firstOrNull()?.id.orEmpty()
                }
                applyInitialPrefs(parsed.pools, parsed.wallet)
            } else if (res.error.isNotBlank()) {
                errorText = res.error
            }
        }
    }

    LaunchedEffect(accountKey) { reloadAll() }

    fun revealAllCards(targetBatch: LotteryBatch? = currentBatch) {
        val b = targetBatch ?: return
        revealJob?.cancel()
        val order = sortLotteryRevealOrder(b.items, revealed)
        if (order.isEmpty()) return
        if (!motion.enabled || fastFlip || displayConfig.reducedMotion) {
            revealed = (0 until b.items.size).toSet()
            return
        }
        revealJob = scope.launch {
            for (idx in order) {
                if (currentBatch?.batchId != b.batchId) return@launch
                revealed = revealed + idx
                delay(160L)
            }
        }
    }

    fun presentBatch(next: LotteryBatch, animateTear: Boolean) {
        revealJob?.cancel(); openBagJob?.cancel(); quote = null
        if (animateTear && !tableMode && !fastFlip && motion.enabled && !displayConfig.reducedMotion) {
            openingBag = true
            openBagJob = scope.launch {
                delay(860L)
                openingBag = false; currentBatch = next; revealed = emptySet(); tableMode = true
            }
        } else {
            openingBag = false; currentBatch = next; revealed = emptySet(); tableMode = true
            if (fastFlip) {
                openBagJob = scope.launch {
                    delay(460L)
                    if (currentBatch?.batchId == next.batchId) revealAllCards(next)
                }
            }
        }
    }

    fun setPrefValue(field: String, value: Boolean) {
        when (field) {
            "use_general" -> useGeneral = value
            "free_only" -> freeOnly = value
            "credit_only" -> creditOnly = value
            "fast_flip" -> fastFlip = value
            "broadcast_consent" -> broadcastConsent = value
        }
    }

    fun getPrefValue(field: String): Boolean = when (field) {
        "use_general" -> useGeneral
        "free_only" -> freeOnly
        "credit_only" -> creditOnly
        "fast_flip" -> fastFlip
        "broadcast_consent" -> broadcastConsent
        else -> false
    }

    fun togglePreference(field: String, nextVal: Boolean) {
        if (bundle.walletStatus != 200 || field in savingPrefs) return
        val prev = getPrefValue(field)
        setPrefValue(field, nextVal)
        savingPrefs = savingPrefs + field
        prefErrorText = ""
        controller.commerce().saveLotteryPreference(field, nextVal) { res ->
            if (res.ok) {
                savingPrefs = savingPrefs - field
            } else {
                controller.commerce().loadLotteryWallet { wRes ->
                    savingPrefs = savingPrefs - field
                    val stored = if (wRes.ok) parseLotteryWallet(runCatching { JSONObject(wRes.json) }.getOrNull()) else null
                    if (stored != null) {
                        bundle = bundle.copy(wallet = stored, walletStatus = 200)
                        val sp = stored.preferences
                        val serverVal = when (field) {
                            "use_general" -> sp.useGeneral ?: pool?.useGeneralDefault ?: true
                            "free_only" -> sp.freeOnly ?: false
                            "credit_only" -> sp.creditOnly ?: !stored.cashFallbackDefault
                            "fast_flip" -> sp.fastFlip ?: displayConfig.fastDefault
                            "broadcast_consent" -> sp.broadcastConsent ?: false
                            else -> prev
                        }
                        setPrefValue(field, serverVal)
                        if (serverVal != nextVal) prefErrorText = lotteryReasonText(res.error)
                    } else {
                        setPrefValue(field, prev)
                        prefErrorText = "设置结果暂时无法核对，刷新后可查看已保存的选项。"
                    }
                }
            }
        }
    }

    fun requestQuote(targetCount: Int = drawCount, overrideUseGeneral: Boolean = useGeneral) {
        val reqSeq = ++quoteSeq
        quote = null; quoteError = ""; quoteLoading = true
        controller.commerce().quoteLottery(poolId, targetCount, overrideUseGeneral, freeOnly) { res ->
            if (reqSeq != quoteSeq || !quoteOpen) return@quoteLottery
            quoteLoading = false
            if (res.ok) {
                val parsed = parseLotteryQuote(res.json)
                if (parsed != null) quote = parsed else quoteError = "报价格式异常，请重试。"
            } else {
                quoteError = lotteryReasonText(res.error.ifBlank { "获取报价失败，请重试。" })
            }
        }
    }

    fun openQuoteForCount(count: Int) {
        if (busy || openingBag || pendingOp != null) return
        drawCount = count; errorText = ""; quoteOpen = true
        requestQuote(targetCount = count)
    }

    fun setGeneralInQuoteAndRequote(nextUseGeneral: Boolean) {
        if (busy || quoteLoading || bundle.walletStatus != 200 || "use_general" in savingPrefs) return
        val prev = useGeneral
        ++quoteSeq
        quote = null; quoteError = ""; quoteLoading = true
        useGeneral = nextUseGeneral
        savingPrefs = savingPrefs + "use_general"
        prefErrorText = ""
        controller.commerce().saveLotteryPreference("use_general", nextUseGeneral) { res ->
            savingPrefs = savingPrefs - "use_general"
            if (!res.ok) {
                useGeneral = prev
                quoteLoading = false
                if (quoteOpen) quoteError = lotteryReasonText(res.error.ifBlank { "未能保存通用券偏好，请重试。" })
                return@saveLotteryPreference
            }
            if (!quoteOpen) { quoteLoading = false; return@saveLotteryPreference }
            requestQuote(overrideUseGeneral = nextUseGeneral)
        }
    }

    fun recoverPending(op: LotteryDrawRequest, animateTear: Boolean = false) {
        if (busy) return
        busy = true; errorText = ""
        controller.commerce().loadLotteryRecords("", op.operationId, false) { recRes ->
            if (!recRes.ok) {
                busy = false
                errorText = lotteryReasonText(recRes.error.ifBlank { "查询原交易失败，请保留编号后重试。" })
                return@loadLotteryRecords
            }
            val page = parseLotteryRecordsPage(runCatching { JSONObject(recRes.json) }.getOrNull())
            val found = page.items.firstOrNull { it.operationId == op.operationId }
            if (found != null) {
                busy = false; pendingOp = null
                presentBatch(found, animateTear); reloadAll()
                return@loadLotteryRecords
            }
            controller.commerce().drawLottery(op.poolId, op.count, op.useGeneral, op.freeTicketOnly, op.quoteId, op.operationId) { drawRes ->
                busy = false
                if (drawRes.ok) {
                    val batch = runCatching { parseLotteryBatch(JSONObject(drawRes.json)) }.getOrNull()
                    pendingOp = null
                    if (batch != null) presentBatch(batch, animateTear)
                    reloadAll(); controller.onAccountBalanceUpdated()
                } else {
                    errorText = lotteryReasonText(drawRes.error.ifBlank { "开奖结果暂未确认，请保留操作编号重试。" })
                    if (isLotteryDefinitive409(drawRes.status, drawRes.error)) { pendingOp = null; quote = null }
                }
            }
        }
    }

    fun reloadWalletOnly() {
        bundle = bundle.copy(walletStatus = 0)
        controller.commerce().loadLotteryWallet { res ->
            if (res.ok) {
                val w = parseLotteryWallet(runCatching { JSONObject(res.json) }.getOrNull())
                bundle = bundle.copy(wallet = w, walletStatus = 200, walletError = "")
                nowMs = System.currentTimeMillis()
                applyInitialPrefs(bundle.pools, w)
            } else {
                bundle = bundle.copy(walletStatus = res.status.takeIf { it != 0 } ?: -1, walletError = res.error)
            }
        }
    }

    fun loadRecords(before: String, all: Boolean, append: Boolean) {
        if (append) loadingMoreRecords = true else bundle = bundle.copy(recordsStatus = 0)
        controller.commerce().loadLotteryRecords(before, "", all) { res ->
            loadingMoreRecords = false
            if (res.ok) {
                val page = parseLotteryRecordsPage(runCatching { JSONObject(res.json) }.getOrNull())
                val merged = if (append) bundle.records + page.items.filter { n -> bundle.records.none { it.batchId == n.batchId } } else page.items
                bundle = bundle.copy(records = merged, nextBefore = page.nextBefore, recordsStatus = 200, recordsError = "")
            } else {
                bundle = bundle.copy(recordsStatus = res.status.takeIf { it != 0 } ?: -1, recordsError = res.error)
            }
        }
    }

    val pendingTicketsCount = wallet?.tickets?.count { it.remaining > 0 && it.availableAt == null } ?: 0

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                if (tableMode) {
                    Row(
                        modifier = Modifier.clickable(role = Role.Button) { tableMode = false }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回选池", tint = colors.text, modifier = Modifier.size(18.dp))
                        Text("开奖结果", color = colors.text, style = PortaType.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    GroupSectionHeader("福利抽卡", terminalTag = "LOTTERY")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StudioIconButton(Icons.Rounded.PieChartOutline, "奖品与概率", onClick = { activeSheet = LotterySheetKind.ODDS }, size = 36.dp, iconSize = 18.dp)
                    Box(contentAlignment = Alignment.TopEnd) {
                        StudioIconButton(Icons.Rounded.ConfirmationNumber, "免费券与额度", onClick = { activeSheet = LotterySheetKind.WALLET }, size = 36.dp, iconSize = 18.dp)
                        if (pendingTicketsCount > 0) {
                            Box(Modifier.padding(top = 6.dp, end = 6.dp).size(7.dp).clip(CircleShape).background(colors.warning))
                        }
                    }
                    StudioIconButton(Icons.Rounded.History, "抽卡记录", onClick = { activeSheet = LotterySheetKind.RECORDS }, size = 36.dp, iconSize = 18.dp)
                    StudioIconButton(Icons.Rounded.Refresh, if (loading) "刷新中" else "刷新", onClick = { if (!loading && !busy) reloadAll() }, size = 36.dp, iconSize = 18.dp)
                }
            }

            Spacer(Modifier.height(6.dp))
            LotteryAssetBar(poolId, wallet, bundle.walletStatus, nowMs) { activeSheet = LotterySheetKind.WALLET }
            Spacer(Modifier.height(10.dp))

            if (errorText.isNotBlank()) { StatusBanner(errorText, isError = true); Spacer(Modifier.height(8.dp)) }
            if (prefErrorText.isNotBlank()) { StatusBanner(prefErrorText, isError = true); Spacer(Modifier.height(8.dp)) }
            if (bundle.poolsStatus != 200 && bundle.poolsStatus != 0) {
                StatusBanner(bundle.poolsError.ifBlank { "奖池读取失败，请重试。" }, isError = true)
                Spacer(Modifier.height(8.dp))
                StudioPillButton("重新读取奖池", primary = false) { reloadAll() }
                Spacer(Modifier.height(8.dp))
            }
            if (bundle.walletStatus != 200 && bundle.walletStatus != 0) {
                StatusBanner(bundle.walletError.ifBlank { "抽卡资产读取失败。" }, isError = true)
                Spacer(Modifier.height(6.dp))
                StudioPillButton("重新读取抽卡资产", primary = false) { reloadWalletOnly() }
                Spacer(Modifier.height(8.dp))
            }

            pendingOp?.let { op ->
                val warnShape = if (colors.isTerminal) RoundedCornerShape(0.dp) else PortaSpacing.shapeS
                Column(
                    modifier = Modifier.fillMaxWidth().clip(warnShape).background(if (colors.isTerminal) Color.Black else colors.warningContainer).border(1.dp, colors.warning, warnShape).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("结果尚待确认，请保留编号 ${op.operationId}", color = colors.text, style = PortaType.bodySmall)
                    StudioPillButton("查询原交易", primary = false, enabled = !busy) { recoverPending(op) }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (tableMode && currentBatch != null) {
                LotteryL1Stage(
                    batch = currentBatch,
                    batchKey = currentBatch?.batchId ?: "empty",
                    placeholderCount = currentBatch?.items?.size ?: drawCount,
                    revealed = revealed,
                    fast = fastFlip,
                    displayConfig = displayConfig,
                    onReveal = { idx -> if (currentBatch != null) revealed = revealed + idx },
                    onRevealAll = { revealAllCards() },
                    onGoToSubscriptions = onGoToSubscriptions,
                    onGoToShop = onGoToShop,
                    onGoToWalletSubTab = { activeSheet = LotterySheetKind.WALLET },
                )
            } else if (pools.isNotEmpty()) {
                val peekPlan = remember(pool, wallet, useGeneral, freeOnly, nowMs) {
                    if (bundle.walletStatus == 200 && pool?.ready == true) estimateLotteryPlan(pool, wallet, 10, useGeneral, freeOnly, nowMs) else null
                }
                Spacer(Modifier.height(6.dp))
                LotteryBagCarousel(
                    pools = pools,
                    selectedPoolId = poolId,
                    enabled = pendingOp == null && !busy,
                    opening = openingBag,
                    peekPlan = peekPlan,
                    useGeneral = useGeneral,
                    onSelectPool = { poolId = it; quote = null },
                )
                if (pool != null && isTenDrawBlocked(pool, 10)) {
                    Spacer(Modifier.height(6.dp))
                    Text(tenDrawBlockMessage(pool), color = colors.textSecondary, fontSize = 11.5.sp)
                }
            } else if (bundle.poolsStatus == 200) {
                Text("暂无已开放或可展示的奖池。免费券与已获权益会保留。", color = colors.subText, style = PortaType.caption)
            }

            if (bundle.broadcast.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                LotteryBroadcastStrip(bundle.broadcast)
            }
            Spacer(Modifier.height(12.dp))
        }

        val lastCount = if ((currentBatch?.count ?: drawCount) >= 10) 10 else 1
        LotteryBottomBar(
            tableMode = tableMode && currentBatch != null,
            lastBatchCount = lastCount,
            oneCostText = formatLotteryButtonCost(pool, wallet, 1, useGeneral, freeOnly, nowMs),
            tenCostText = formatLotteryButtonCost(pool, wallet, 10, useGeneral, freeOnly, nowMs),
            againCostText = formatLotteryButtonCost(pool, wallet, lastCount, useGeneral, freeOnly, nowMs),
            oneEnabled = pendingOp == null && !openingBag && isLotteryDrawButtonEnabled(pool, wallet, bundle.poolsStatus, bundle.walletStatus, 1, useGeneral, freeOnly, nowMs),
            tenEnabled = pendingOp == null && !openingBag && isLotteryDrawButtonEnabled(pool, wallet, bundle.poolsStatus, bundle.walletStatus, 10, useGeneral, freeOnly, nowMs),
            againEnabled = pendingOp == null && !openingBag && isLotteryDrawButtonEnabled(pool, wallet, bundle.poolsStatus, bundle.walletStatus, lastCount, useGeneral, freeOnly, nowMs),
            busy = busy || openingBag,
            hasCustomPrefIndicator = !useGeneral || freeOnly,
            onOpenSettings = { activeSheet = LotterySheetKind.SETTINGS },
            onDrawOne = { openQuoteForCount(1) },
            onDrawTen = { openQuoteForCount(10) },
            onBackToPick = { tableMode = false },
            onDrawAgain = { openQuoteForCount(lastCount) },
        )
    }

    LotterySubSheetsHost(
        activeSheet = activeSheet, pools = pools, bundle = bundle, displayConfig = displayConfig,
        useGeneral = useGeneral, freeOnly = freeOnly, fastFlip = fastFlip,
        creditOnly = creditOnly, broadcastConsent = broadcastConsent, savingPrefs = savingPrefs,
        busy = busy, loadingMoreRecords = loadingMoreRecords,
        onTogglePref = ::togglePreference, onRetryWallet = ::reloadWalletOnly,
        onActivateTicket = { id ->
            if (!busy) {
                busy = true; errorText = ""
                controller.commerce().activateLotteryTicket(id, UUID.randomUUID().toString()) { res ->
                    busy = false
                    if (res.ok) reloadAll() else {
                        val msg = lotteryReasonText(res.error.ifBlank { "激活失败，请重试。" })
                        errorText = msg; controller.toast(msg)
                    }
                }
            }
        },
        onGoToSubscriptions = onGoToSubscriptions,
        onLoadAllRecords = { fullHistory = true; loadRecords("", true, false) },
        onLoadMoreRecords = { loadRecords(bundle.nextBefore, fullHistory, true) },
        onRetryRecords = { loadRecords("", fullHistory, false) },
        onViewBatch = { b ->
            activeSheet = LotterySheetKind.NONE
            presentBatch(b, animateTear = false)
            revealed = (0 until b.items.size).toSet()
        },
        onDismiss = { activeSheet = LotterySheetKind.NONE },
    )

    if (quoteOpen) {
        val availDed = if (wallet != null) countAvailableTickets(wallet.tickets, poolId, false, nowMs) else 0
        val availGen = if (wallet != null) countAvailableTickets(wallet.tickets, poolId, true, nowMs) else 0
        LotteryQuoteDialog(
            poolName = pool?.name.orEmpty(),
            count = drawCount,
            loading = quoteLoading,
            error = quoteError,
            quote = quote,
            busy = busy,
            useGeneral = useGeneral,
            availablePoolTickets = availDed,
            availableGeneralTickets = availGen,
            walletBalanceCny = wallet?.balanceCny ?: "0",
            keepGeneralDisabled = bundle.walletStatus != 200 || "use_general" in savingPrefs,
            onKeepGeneralRequote = { setGeneralInQuoteAndRequote(false) },
            onRestoreGeneralRequote = { setGeneralInQuoteAndRequote(true) },
            onRetryQuote = { requestQuote() },
            onConfirm = { approved ->
                val req = approved.request
                if (req.poolId != poolId || req.count != drawCount || req.useGeneral != useGeneral || req.freeTicketOnly != freeOnly) {
                    quote = null; quoteError = "抽取选项已变化，请重新获取报价。"
                    return@LotteryQuoteDialog
                }
                val op = req.copy(quoteId = approved.quoteId, operationId = UUID.randomUUID().toString())
                pendingOp = op; quoteOpen = false; quoteSeq++; quote = null
                recoverPending(op, animateTear = !tableMode)
            },
            onDismiss = { quoteOpen = false; quoteSeq++; quote = null; quoteError = "" },
        )
    }
}
