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
import com.hlhaya.porta.ui.theme.PortaSnapshot
import com.hlhaya.porta.ui.theme.parseSnapshot
import kotlin.math.abs
import kotlin.math.hypot
import org.json.JSONArray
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

        // Radial 6-item ring geometry & screen-edge clamping (Apple AssistiveTouch-style ring)
        val ring = OverlayMath.radialRingPositions(128f, 126f, 80f, 6)
        check(ring.size == 6)
        // Top item (-90 deg) sits directly above center; bottom item (+90 deg) sits directly below center
        check(abs(ring[0].first - 128f) < 0.05f && abs(ring[0].second - 46f) < 0.05f)
        check(abs(ring[3].first - 128f) < 0.05f && abs(ring[3].second - 206f) < 0.05f)
        for (i in ring.indices) {
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            val dist = hypot((a.first - b.first).toDouble(), (a.second - b.second).toDouble())
            check(dist in 79.5..80.5) { "adjacent satellites must keep 80dp chord spacing, got $dist" }
        }
        val (rightClampX, rightClampY) = OverlayMath.clampRadialMenuOrigin(
            orbCenterX = 1050, orbCenterY = 90,
            menuWidth = 768, menuHeight = 864,
            ringCenterX = 384, ringCenterY = 378,
            screenWidth = 1080, screenHeight = 2400,
            marginX = 30, topInset = 132, bottomInset = 192,
        )
        check(rightClampX == 1080 - 768 - 30)
        check(rightClampY == 132)
    }

    @Test fun unifiedSingleAccountPlazaAndChannelConversationInheritance() {
        val root = JSONObject()
        val spaces = Spaces(root)
        val grant = JSONObject()
            .put("token_type", "Bearer")
            .put("scope", Plaza.SCOPE)
            .put("sub", "47")
            .put("access_token", "TEST-0123456789abcdefghijklmnopqrstuvwx")
            .put("expires_in", 600)
        val groups = JSONArray()
            .put(JSONObject().put("id", 1L).put("name", "广场组A").put("rate_multiplier", 1.0)
                .put("models", JSONArray().put(JSONObject().put("name", "deepseek-v4.1-flash")).put(JSONObject().put("name", "deepseek-r1"))))
            .put(JSONObject().put("id", 2L).put("name", "广场组B").put("rate_multiplier", 1.5)
                .put("models", JSONArray().put(JSONObject().put("name", "claude-sonnet-4"))))
        val catalog = JSONObject().put("sub", "47").put("groups", groups)
        val plaza = Plaza.adopt({ path, _, _ ->
            if (path == "/api/v1/porta/model-plaza") catalog else JSONObject()
        }, grant, System.nanoTime())

        // 1. Start conversation in Plaza on DeepSeek V4.1 Flash
        spaces.select(plaza, 1L, "deepseek-v4.1-flash")
        val initialSpace = spaces.active
        val book = ChatBook(initialSpace)
        book.completePhotos(0, "后颈抽筋怎么办", "建议先停止低头并温和热敷。", null, emptyList(), "deepseek-v4.1-flash")

        // 2. Switch to another Plaza group/model (Claude Sonnet 4) -> exact same active space & chat
        spaces.select(plaza, 2L, "claude-sonnet-4")
        check(spaces.active === initialSpace && ChatBook(spaces.active).messages(0).length() == 2)

        // 3. Switch from Plaza to an API Key channel of the SAME account (uid:47) -> exact same active space & chat!
        spaces.connect("sk-vision-key-47", arrayOf("gpt-4o", "claude-sonnet-4"), "uid:47", listOf("sk-vision-key-47"))
        check(spaces.active === initialSpace) { "Plaza -> Channel Key switch in same account must keep identical space" }
        check(spaces.plaza == null && spaces.key() == "sk-vision-key-47")
        book.completePhotos(0, "[图片] 帮我看下颈椎片", "从图像看生理曲度稍变直。", null, listOf("0011223344556677"), "gpt-4o")

        // 4. Switch right back from Channel Key to Plaza -> exact same active space & all 4 messages preserved!
        spaces.select(plaza, 1L, "deepseek-r1")
        check(spaces.active === initialSpace) { "Channel Key -> Plaza switch in same account must keep identical space" }
        check(spaces.plaza === plaza && ChatBook(spaces.active).messages(0).length() == 4)

        // 5. Verify per-turn model attribution is parsed for UI headers while NEVER leaking into upstream chat payloads
        val uiJson = JSONObject().put("messages", book.messages(0)).put("model", "deepseek-r1")
        val parsed: PortaSnapshot = parseSnapshot(PortaUiState(true, false, "OFFICIAL", uiJson.toString(), ""))
        check(parsed.messages[1].model == "deepseek-v4.1-flash")
        check(parsed.messages[3].model == "gpt-4o")

        val ctx = ChatContext.plan(book.messages(0), book.messages(0).length(), "接下来怎么康复训练？", false)
        val wire = Relay.payloadPhotos("deepseek-r1", book.messages(0), "接下来怎么康复训练？", true, emptyList(), ctx)
        val wireMsgs = wire.getJSONArray("messages")
        check(wireMsgs.length() == 5)
        for (i in 0 until wireMsgs.length()) {
            check(!wireMsgs.getJSONObject(i).has("model")) { "local model attribution must never leak into message items" }
        }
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
