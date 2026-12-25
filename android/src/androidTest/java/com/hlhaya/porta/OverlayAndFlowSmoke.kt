package com.hlhaya.porta

import android.graphics.Color
import com.hlhaya.porta.overlay.OverlayMath
import com.hlhaya.porta.overlay.OverlayPrefs
import com.hlhaya.porta.ui.personal.CardPeriodItem
import com.hlhaya.porta.ui.personal.CardPlanItem
import com.hlhaya.porta.ui.personal.CheckInFilmCell
import com.hlhaya.porta.ui.personal.buildCheckInFilmCells
import com.hlhaya.porta.ui.personal.chunkLotteryRows
import com.hlhaya.porta.ui.personal.formatCheckInReceipt
import com.hlhaya.porta.ui.personal.formatLotteryButtonCost
import com.hlhaya.porta.ui.personal.isLotteryDrawButtonEnabled
import com.hlhaya.porta.ui.personal.nextUnclaimedCheckInIndex
import com.hlhaya.porta.ui.personal.parseCardClaim
import com.hlhaya.porta.ui.personal.parseLotteryBundle
import com.hlhaya.porta.ui.personal.resolveCheckInModalCards
import com.hlhaya.porta.ui.personal.summarizePoolTopOdds
import kotlin.math.abs
import org.json.JSONObject
import org.junit.Test

/** Pure contract checks for queued messages, interrupted partial replies, scrubber, and overlay math. */
class OverlayAndFlowSmoke {
    @Test fun turnQueueAndStopPauseContract() {
        val extras = PortaTurnExtras()
        check(extras.enqueue("first"))
        check(extras.enqueue("second"))
        check(!extras.enqueue("   "))
        check(extras.queuedSnapshot() == listOf("first", "second"))

        // Stop pauses the queue and MUST never auto-send.
        extras.pauseQueue()
        check(extras.isQueuePaused)
        check(extras.pollIfActive() == null)

        // Manual resume delivers FIFO.
        extras.resumeQueue()
        check(!extras.isQueuePaused)
        check(extras.pollIfActive() == "first")
        check(extras.takeAt(0) == "second")
        check(extras.queuedSnapshot().isEmpty())
    }

    @Test fun interruptedPartialAndContinuePrompt() {
        val extras = PortaTurnExtras()
        extras.markTurnStart()
        extras.saveInterrupted("解释微积分", "第一步是理解极限定义", "先想直观意义", 4200L)
        val p = extras.interrupted()!!
        check(p.text.contains("极限定义") && p.elapsedMs == 4200L)
        check(PortaTurnExtras.continuePrompt(p).contains("极限定义"))
        extras.clearChatTransient()
        check(extras.interrupted() == null && extras.queuedSnapshot().isEmpty())
    }

    @Test fun diagnosticsScrubberRedactsSecrets() {
        val dirty = "Authorization: Bearer abcdef123456789 key=sk-1234567890abcdef mail=test.user@example.com jwt=eyJhbGciOi.eyJzdWIiOi.SflKxwRJSMe"
        val clean = PortaTurnExtras.scrubSensitive(dirty)
        check(!clean.contains("sk-1234567890abcdef"))
        check(!clean.contains("abcdef123456789"))
        check(!clean.contains("test.user@example.com"))
        check(!clean.contains("eyJhbGciOi"))
        check(clean.contains("[REDACTED_KEY]"))
        check(clean.contains("[REDACTED_EMAIL]"))
        check(clean.contains("[REDACTED_JWT]"))
    }

    @Test fun overlayMathAndBlackFrameDetection() {
        val (leftX, isRightL) = OverlayMath.snapEdgeX(100, 1080, 120, 24)
        check(leftX == 24 && !isRightL)
        val (rightX, isRightR) = OverlayMath.snapEdgeX(700, 1080, 120, 24)
        check(rightX == 1080 - 120 - 24 && isRightR)
        check(OverlayMath.clampY(-50, 2400, 120, 100, 150) == 100)
        check(OverlayMath.clampY(3000, 2400, 120, 100, 150) == 2400 - 120 - 150)

        val clamped = OverlayMath.clampCropRect(-0.2f, 0.5f, 0.52f, 1.3f, 0.1f)
        check(clamped[0] >= 0f && clamped[3] <= 1f && clamped[2] - clamped[0] >= 0.099f)

        val black = IntArray(400) { Color.rgb(0, 0, 0) }
        val normal = IntArray(400) { if (it % 2 == 0) Color.WHITE else Color.rgb(40, 120, 80) }
        check(OverlayMath.isLikelyBlackFrame(black))
        check(!OverlayMath.isLikelyBlackFrame(normal))
    }

    @Test fun cropRectPersistenceAndQuickAnswerContract() {
        check(OverlayPrefs.QUICK_ANSWER_PROMPT.isNotBlank() && OverlayPrefs.QUICK_ANSWER_PROMPT.contains("答案"))
        val sample = floatArrayOf(0.1234f, 0.2500f, 0.8800f, 0.7125f)
        val encoded = OverlayMath.encodeCropRect(sample)
        val decoded = OverlayMath.decodeCropRect(encoded)!!
        for (i in 0..3) check(abs(decoded[i] - sample[i]) < 0.001f)

        val clamped = OverlayMath.decodeCropRect(OverlayMath.encodeCropRect(floatArrayOf(-0.3f, 0.4f, 0.42f, 1.5f)))!!
        check(clamped[0] >= 0f && clamped[3] <= 1f && clamped[2] - clamped[0] >= 0.079f)

        check(OverlayMath.decodeCropRect(null) == null)
        check(OverlayMath.decodeCropRect("") == null)
        check(OverlayMath.decodeCropRect("bad,1,2,3") == null)
        check(OverlayMath.decodeCropRect("NaN,0,1,1") == null)

        check(OverlayMath.isFullScreenRect(floatArrayOf(0f, 0f, 1f, 1f)))
        check(!OverlayMath.isFullScreenRect(OverlayPrefs.DEFAULT_CROP_RECT))
    }

    @Test fun loginEmailSanitizationAndValidationErrorContract() {
        // Fullwidth '@'/'.', IME auto-spaces, and uppercase characters must normalize cleanly before hitting Gin email validator.
        check(OfficialHttp.sanitizeEmail("  User.Name ＠ HLHAYA。CN \n") == "user.name@hlhaya.cn")
        check(OfficialHttp.sanitizeEmail("\u200Badmin＠example．com\u00A0") == "admin@example.com")
        val badEmailErr = OfficialHttp.mapError(
            400, "", "Invalid request: Key: 'LoginRequest.Email' Error:Field validation for 'Email' failed", "", "/api/v1/auth/login"
        )
        check(badEmailErr.message?.contains("邮箱格式不正确") == true) {
            "expected localized Chinese email format message, got: ${badEmailErr.message}"
        }
        val q = AnswerActions.Queue({ it.run() }, { it.run() })
        check(!q.busy() && q.idleMs() == 0L)
    }

    @Test fun lotteryBag5x2AndTearCalendarCheckInContracts() {
        check(chunkLotteryRows(10, perRow = 5) == listOf(listOf(0, 1, 2, 3, 4), listOf(5, 6, 7, 8, 9)))
        check(chunkLotteryRows(1, perRow = 5) == listOf(listOf(0)))

        val lot = parseLotteryBundle(
            """
            {
              "poolsStatus": 200,
              "pools": {
                "revision": 8,
                "items": [{
                  "id": "standard", "name": "进阶福利池", "state": "open", "ready": true, "price_minor": 10,
                  "daily_limit": {"kind": "unlimited", "value": 0},
                  "payment": {"use_general_default": true, "allow_mix": true, "order": ["pool_ticket", "general_ticket", "balance"]},
                  "prizes": [
                    {"key": "e", "name": "资格", "kind": "none", "amount_minor": 0, "quantity": 1, "weight_bp": 50, "visual_tier": "epic"},
                    {"key": "r", "name": "通券", "kind": "none", "amount_minor": 0, "quantity": 1, "weight_bp": 500, "visual_tier": "rare"},
                    {"key": "u", "name": "额度", "kind": "none", "amount_minor": 0, "quantity": 1, "weight_bp": 2200, "visual_tier": "uncommon"},
                    {"key": "i", "name": "谢谢", "kind": "none", "amount_minor": 0, "quantity": 1, "weight_bp": 7250, "visual_tier": "inferior"}
                  ]
                }]
              },
              "walletStatus": 200,
              "wallet": {
                "balance_cny": "8.00", "temp_balance_cny": "0.35",
                "tickets": [
                  {"id": 1, "remaining": 2, "spec": {"pool_ids": ["standard"]}, "available_at": "2026-12-23T00:00:00Z"},
                  {"id": 2, "remaining": 3, "spec": {"pool_ids": []}, "available_at": "2026-12-23T00:00:00Z"}
                ]
              }
            }
            """.trimIndent()
        )
        val pool = lot.pools!!.items.single()
        val wallet = lot.wallet!!
        val nowMs = java.time.Instant.parse("2026-12-25T00:00:00Z").toEpochMilli()
        check(summarizePoolTopOdds(pool) == listOf("史诗" to "0.5%", "稀有" to "5%", "优良" to "22%"))
        check(formatLotteryButtonCost(pool, wallet, 1, useGeneral = true, freeOnly = false, nowMs = nowMs) == "1 张券")
        check(formatLotteryButtonCost(pool, wallet, 10, useGeneral = true, freeOnly = false, nowMs = nowMs) == "5 张券 + ¥0.50")
        check(formatLotteryButtonCost(pool, wallet, 10, useGeneral = false, freeOnly = false, nowMs = nowMs) == "2 张券 + ¥0.80")
        check(formatLotteryButtonCost(pool, wallet, 10, useGeneral = true, freeOnly = true, nowMs = nowMs) == "免费券差 5 张")
        check(!isLotteryDrawButtonEnabled(pool, wallet, 200, 200, 10, useGeneral = true, freeOnly = true, nowMs = nowMs))
        check(isLotteryDrawButtonEnabled(pool, wallet, 200, 200, 10, useGeneral = true, freeOnly = false, nowMs = nowMs))

        val cellsOpen = buildCheckInFilmCells("2026-12-23", "2026-12-27", "2026-12-25", claimedToday = false)
        check(cellsOpen == listOf(CheckInFilmCell.PAST, CheckInFilmCell.PAST, CheckInFilmCell.TODAY, CheckInFilmCell.FUTURE, CheckInFilmCell.FUTURE))
        val cellsDone = buildCheckInFilmCells("2026-12-23", "2026-12-27", "2026-12-25", claimedToday = true)
        check(cellsDone[2] == CheckInFilmCell.DONE)

        fun mkCard(id: Long, canCheckIn: Boolean, target: String) = CardPeriodItem(
            contractId = id, periodId = id,
            plan = CardPlanItem(id, 1L, "卡$id", "checkin", 7, null, true, null, 50L, 0L, 3, true, true, payoutTarget = target),
            startsAt = "2026-12-21", expiresAt = "2026-12-27", revokedAt = null, status = "active",
            todayClaim = null, remainingClaims = 1, canCheckIn = canCheckIn, checkInReason = if (canCheckIn) "active" else "already_claimed",
        )
        val c1 = mkCard(10L, canCheckIn = false, target = "credit")
        val c2 = mkCard(11L, canCheckIn = true, target = "wallet")
        check(resolveCheckInModalCards(listOf(c1)).isEmpty())
        val modal = resolveCheckInModalCards(listOf(c1, c2))
        check(modal.size == 2 && nextUnclaimedCheckInIndex(modal, emptySet()) == 1)
        check(nextUnclaimedCheckInIndex(modal, setOf(11L)) == -1)

        val walletClaim = parseCardClaim(JSONObject("""{"id":9,"contract_id":11,"period_id":11,"day":"2026-12-25","amount_minor":30,"payout_target":"wallet","full_attendance_bonus":{"wallet_bonus_minor":100,"draw_ticket_count":2}}"""))!!
        val (mainRec, bonusRec) = formatCheckInReceipt(c2, walletClaim)
        check(mainRec == "已到账 ¥0.30 至永久充值余额")
        check(bonusRec == "全勤奖励已发放：+¥1.00 · 2 张抽奖免费券")
    }
}
