package com.hlhaya.porta

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.hlhaya.porta.ui.MainActivity
import com.hlhaya.porta.ui.PortaTags
import com.hlhaya.porta.ui.chat.HomeGreetings
import com.hlhaya.porta.ui.components.SwipeGuardRules
import com.hlhaya.porta.ui.plaza.ApiGroupCatalog
import com.hlhaya.porta.ui.plaza.ApiGroupFamily
import com.hlhaya.porta.ui.plaza.GroupChoiceItem
import com.hlhaya.porta.ui.plaza.ModelCatalog
import com.hlhaya.porta.ui.theme.OfficialAccountState
import com.hlhaya.porta.ui.theme.PortaSnapshot
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Rule
import org.junit.Test

class PortaSmoke {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    @Test fun home() {
        ui.waitUntil(15000) { runCatching { ui.onNodeWithTag(PortaTags.HOME).fetchSemanticsNode() }.isSuccess }
        ui.onNodeWithTag(PortaTags.HOME).assertIsDisplayed()
    }
    @Test fun core() = CoreChecks.main(emptyArray())
    @Test fun archive() = ArchiveChecks.run()
    @Test fun history() = HistoryChecks.run()
    @Test fun workspace() = WorkspaceChecks.run()
    @Test fun plaza() = PlazaChecks.run()
    @Test fun protocol() = ProtocolChecks.run()

    @Test fun accountBoundary() {
        val field = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }
        val controller = field.get(ui.activity) as PortaController
        ui.waitUntil(15000) { ui.runOnIdle { controller.state().ready } }
        ui.runOnIdle {
            controller.configure("https://porta.invalid/v1", "fixture-only", "fixture", true)
            controller.draft("old draft")
            controller.configure("https://porta.invalid/v1", "other-fixture", "fixture", false)
            check(org.json.JSONObject(controller.state().json).getString("draft") == "old draft")
            controller.configure("https://porta.invalid/v1", "other-fixture", "fixture", true)
            val fresh = org.json.JSONObject(controller.state().json)
            check(fresh.getString("draft").isEmpty() && fresh.getJSONArray("messages").length() == 0)
            check(!controller.state().json.contains("other-fixture"))
            controller.temporary(true)
            controller.draft("temporary")
            controller.temporary(false)
            check(!controller.state().json.contains("temporary"))
        }
    }

    @Test fun greetingsAll24Hours() {
        val zone = ZoneId.of("Asia/Shanghai")
        val lateNightTokens = listOf("夜深了", "凌晨了", "这么晚了", "还没睡吗", "深夜安静")
        for (hour in 0..23) {
            val now = ZonedDateTime.of(2026, 12, 16, hour, 30, 0, 0, zone)
            val seen = mutableSetOf<String>()
            var prev = ""
            repeat(24) {
                val g = HomeGreetings.next("今天想聊点什么？", displayName = "Harly", now = now)
                check(g.isNotBlank()) { "blank greeting at hour=$hour" }
                if (hour in 5..20) {
                    check(lateNightTokens.none { g.contains(it) }) { "late-night greeting '$g' shown at hour=$hour" }
                }
                check(g != prev) { "consecutive duplicate greeting '$g' at hour=$hour" }
                prev = g
                seen.add(g)
            }
            check(seen.size >= 5) { "expected rich greeting variety at hour=$hour, got ${seen.size}" }
        }
    }

    @Test fun officialAccountRedactsSecrets() {
        val acc = OfficialAccount()
        val entry = OfficialAccount.KeyEntry(7L, "Porta Mobile", "sk-super-secret-token-9876", 2L, "标准分组", 1.25, "active")
        val keysField = OfficialAccount::class.java.getDeclaredField("keys").apply { isAccessible = true }
        val tokenField = OfficialAccount::class.java.getDeclaredField("accessToken").apply { isAccessible = true }
        val refreshField = OfficialAccount::class.java.getDeclaredField("refreshToken").apply { isAccessible = true }
        val cookieField = OfficialAccount::class.java.getDeclaredField("agreementCookie").apply { isAccessible = true }
        keysField.set(acc, listOf(entry))
        tokenField.set(acc, "jwt-secret-access-token")
        refreshField.set(acc, "jwt-secret-refresh-token")
        cookieField.set(acc, "signed-agreement-proof-secret")
        val json = acc.snapshot().toString()
        check(!json.contains("sk-super-secret-token-9876")) { "raw API key leaked into snapshot" }
        check(!json.contains("jwt-secret-access-token")) { "JWT access token leaked into snapshot" }
        check(!json.contains("jwt-secret-refresh-token")) { "JWT refresh token leaked into snapshot" }
        check(!json.contains("signed-agreement-proof-secret")) { "agreement cookie leaked into snapshot" }
        check(json.contains("sk-s····9876")) { "masked preview missing" }
        val parsed = OfficialHttp.extractAgreementCookie(
            mapOf("Set-Cookie" to listOf("other=1; Path=/", "hlhaya_login_agreement=abc.def123; Path=/; HttpOnly; Secure"))
        )
        check(parsed == "abc.def123") { "unexpected extracted cookie=$parsed" }
    }

    @Test fun nativePortaAdoptRenewAndRevoke() {
        val t1 = "PORTA-NATIVE-1111111111111111111111111111111"
        val t2 = "PORTA-NATIVE-2222222222222222222222222222222"
        val revoked = mutableListOf<String>()
        val transport = Plaza.Transport { path, form, bearer ->
            when {
                path == "/api/v1/porta/model-plaza" && (bearer == t1 || bearer == t2) ->
                    org.json.JSONObject()
                        .put("sub", "47")
                        .put("report", org.json.JSONObject().put("mode", "unrestricted").put("unit", "CNY").put("balance", 0.75))
                        .put(
                            "groups",
                            org.json.JSONArray().put(
                                org.json.JSONObject()
                                    .put("id", 7)
                                    .put("name", "官方默认组")
                                    .put("rate_multiplier", 1.0)
                                    .put("user_rate_multiplier", 0.7)
                                    .put(
                                        "models",
                                        org.json.JSONArray().put(
                                            org.json.JSONObject()
                                                .put("name", "claude-sonnet-4-6")
                                                .put("display_name", "claude-sonnet-4-6")
                                                .put("provider", "Anthropic")
                                                .put("context_window", 200000)
                                                .put("input_price", 3e-6)
                                                .put("output_price", 15e-6)
                                                .put("fixed_sale_rate", 0.5)
                                                .put("private_secret", "must-drop")
                                        )
                                    )
                            )
                        )
                path == "/oauth/revoke" && form != null -> {
                    revoked.add(form)
                    org.json.JSONObject()
                }
                else -> throw AssertionError("unexpected $path bearer=$bearer")
            }
        }
        val grant1 = org.json.JSONObject()
            .put("access_token", t1)
            .put("token_type", "Bearer")
            .put("expires_in", 900)
            .put("scope", Plaza.SCOPE)
            .put("sub", "47")
        val plaza = Plaza.adopt(transport, grant1, System.nanoTime())
        check(plaza.token() == t1)
        check(!plaza.needsRenew())
        check(plaza.renewDelayMs() in 830_000L..840_000L) { "unexpected renewDelayMs=${plaza.renewDelayMs()}" }
        check(Spaces.balance(plaza.report).contains("0.7500 CNY")) { "unexpected balance=${Spaces.balance(plaza.report)}" }

        // Atomic renewal with matching sub succeeds
        val grant2 = org.json.JSONObject(grant1.toString()).put("access_token", t2)
        plaza.replaceGrant(grant2, System.nanoTime())
        check(plaza.token() == t2)
        plaza.refresh()
        check(plaza.list().length() == 1)
        val projected = plaza.list().getJSONObject(0).getJSONArray("models").getJSONObject(0)
        check(projected.optString("provider") == "Anthropic" && projected.optLong("context_window") == 200000L)
        check(!projected.has("private_secret"))

        // Mismatched sub is strictly rejected without corrupting live token
        val wrongSub = org.json.JSONObject(grant2.toString()).put("sub", "99")
        check(runCatching { plaza.replaceGrant(wrongSub, System.nanoTime()) }.isFailure)
        check(plaza.token() == t2)

        // Revoke uses latest token and blocks any post-revoke resurrection
        plaza.revoke()
        check(plaza.token().isEmpty())
        check(revoked.size == 1 && revoked[0].contains("client_id=porta-android") && revoked[0].contains(t2))
        check(runCatching { plaza.replaceGrant(grant2, System.nanoTime()) }.isFailure)
    }

    @Test fun sessionVaultKeystoreRoundTrip() {
        val vault = AccountSessionVault(ui.activity)
        vault.clear()
        check(vault.load() == null)
        vault.save(AccountSessionVault.Saved("rt-secret-test-value", 11L, 7L, "claude-sonnet-4-6", "u@hlhaya.cn", "Harly"))
        val restored = vault.load()
        check(restored != null && restored.refreshToken == "rt-secret-test-value" && restored.activeKeyId == 11L && restored.groupId == 7L && restored.model == "claude-sonnet-4-6")
        vault.clear()
        check(vault.load() == null)
    }

    @Test fun appUpdateEngineAndIntegrity() {
        // SemVer & build precedence
        check(AppUpdateModel.compareSemVer("0.16.0", "0.15.0") > 0)
        check(AppUpdateModel.compareSemVer("0.15.0", "0.15.0-dev.2") > 0)
        check(AppUpdateModel.compareSemVer("0.15.0-dev.3", "0.15.0-dev.2") > 0)
        check(AppUpdateModel.compareSemVer("android/v0.15.0-dev.2", "0.15.0-dev.2") == 0)

        // Strict HTTPS allowlist
        check(AppUpdateModel.isAllowedUpdateHost("https://api.hlhaya.cn/api/v1/porta/mobile/latest"))
        check(AppUpdateModel.isAllowedUpdateHost("https://dl.hlhaya.cn/porta/Porta-standard-release.apk"))
        check(AppUpdateModel.isAllowedUpdateHost("https://github.com/fisHarly0/hlhaya_porta_mobile/releases/download/v0.16.0/Porta-standard-release.apk"))
        check(AppUpdateModel.isAllowedUpdateHost("https://release-assets.githubusercontent.com/github-production-release-asset/123"))
        check(!AppUpdateModel.isAllowedUpdateHost("http://api.hlhaya.cn/a.apk"))
        check(!AppUpdateModel.isAllowedUpdateHost("https://127.0.0.1/a.apk"))
        check(!AppUpdateModel.isAllowedUpdateHost("https://api.hlhaya.cn.evil.com/a.apk"))
        check(!AppUpdateModel.isAllowedUpdateHost("https://user@api.hlhaya.cn/a.apk"))
        check(!AppUpdateModel.isAllowedUpdateHost("https://api.hlhaya.cn:8443/a.apk"))

        // Official harly-api envelope parsing & mandatory sha256 enforcement
        val goodSha = "270c5a2a8532b3d40128c9632ef099b3ed8b81da2038212eefbc511716528180"
        val officialEnvelope = """{"code":0,"message":"success","data":{"version":"0.16.0","build":14,"min_supported_build":14,"force":false,"notes":"新增自动更新","apk_url":"https://api.hlhaya.cn/porta/android/Porta-14.apk","sha256":"$goodSha","size_bytes":1625000}}"""
        val rel = AppUpdateModel.parseOfficialJson(officialEnvelope)
        check(rel != null && rel.version == "0.16.0" && rel.build == 14L && rel.sha256 == goodSha && rel.source == "official")
        check(AppUpdateModel.isNewer(rel, "0.15.0-dev.2", 13L))
        check(!AppUpdateModel.isNewer(rel, "0.16.0", 14L))
        check(AppUpdateModel.isMandatory(rel, 13L))
        check(!AppUpdateModel.isMandatory(rel, 14L))
        // Missing sha256 on official manifest must be rejected fail-closed
        val missingSha = """{"version":"0.16.0","build":14,"apk_url":"https://api.hlhaya.cn/porta/Porta.apk"}"""
        check(AppUpdateModel.parseOfficialJson(missingSha) == null)

        // GitHub Releases fallback parsing: ignores selftest/debug, extracts native digest
        val ghJson = """{"tag_name":"android/v0.16.1","body":"Build 15\n新增多模型上下文继承","html_url":"https://github.com/fisHarly0/hlhaya_porta_mobile/releases/tag/android%2Fv0.16.1","assets":[{"name":"Porta-selftest-debug.apk","browser_download_url":"https://github.com/fisHarly0/hlhaya_porta_mobile/releases/download/v0.16.1/Porta-selftest-debug.apk","size":19000000},{"name":"Porta-standard-release.apk","browser_download_url":"https://github.com/fisHarly0/hlhaya_porta_mobile/releases/download/v0.16.1/Porta-standard-release.apk","size":1650000,"digest":"sha256:$goodSha"}]}"""
        val ghRel = AppUpdateModel.parseGitHubReleaseJson(ghJson)
        check(ghRel != null && ghRel.version == "0.16.1" && ghRel.build == 15L && ghRel.sha256 == goodSha && ghRel.apkUrl.contains("standard-release"))

        // Streaming hash & cancellation integrity
        val payload = "porta-verified-apk-stream-payload-2026".toByteArray()
        val expectedHash = MessageDigest.getInstance("SHA-256").digest(payload).joinToString("") { "%02x".format(it) }
        val tmp = File(ui.activity.cacheDir, "updates/smoke-stream.part")
        var lastBytes = 0L
        val actualHash = AppUpdater.streamAndHash(
            ByteArrayInputStream(payload),
            tmp,
            payload.size.toLong(),
            AtomicBoolean(false),
            object : AppUpdater.ProgressListener {
                override fun onProgress(downloadedBytes: Long, totalBytes: Long) { lastBytes = downloadedBytes }
                override fun onVerifying() {}
            },
        )
        check(actualHash == expectedHash && lastBytes == payload.size.toLong() && tmp.exists())
        tmp.delete()
        val cancelled = runCatching {
            AppUpdater.streamAndHash(ByteArrayInputStream(payload), tmp, payload.size.toLong(), AtomicBoolean(true), null)
        }
        check(cancelled.isFailure && !tmp.exists())
    }

    @Test fun crossModelAndChannelContextContinuity() {
        val root = org.json.JSONObject()
        val spaces = Spaces(root)
        // Simulate legacy per-key chats created before account unification (DS on key1, GPT on key2)
        spaces.connect("sk-ds-key-1", arrayOf("deepseek-r1"))
        val dsBook = ChatBook(spaces.active)
        dsBook.complete(0, "用 DeepSeek 解释快速排序", "快速排序采用分治思想选择基准分区。")
        spaces.connect("sk-gpt-key-2", arrayOf("gpt-5.4"))
        val gptBook = ChatBook(spaces.active)
        gptBook.complete(0, "用 GPT 写一段单元测试", "以下是基于 JUnit 的测试示例。")

        // Connecting with unified hlhaya account merges both legacy key buckets and preserves chats across switches
        val hints = listOf("sk-ds-key-1", "sk-gpt-key-2")
        spaces.connect("sk-ds-key-1", arrayOf("deepseek-r1", "deepseek-chat"), "uid:47", hints)
        val unifiedSpace = spaces.active
        val mergedBook = ChatBook(unifiedSpace)
        check(mergedBook.size() == 2) { "expected both DS and GPT legacy chats merged, got ${mergedBook.size()}" }

        // Mid-conversation switch from DS channel to GPT channel keeps exact same space, messages, and context
        spaces.connect("sk-gpt-key-2", arrayOf("gpt-5.4", "gpt-4o-mini"), "uid:47", hints)
        check(spaces.active === unifiedSpace) { "channel switch within same account must keep unified space" }
        check(spaces.key() == "sk-gpt-key-2" && spaces.active.optString("model") == "gpt-5.4")
        check(ChatBook(spaces.active).size() == 2)

        // Switching to a different hlhaya account strictly isolates workspace
        spaces.connect("sk-other-user-key", arrayOf("gpt-5.4"), "uid:99", listOf("sk-other-user-key"))
        check(spaces.active !== unifiedSpace && ChatBook(spaces.active).size() == 0) { "different account leaked history" }
    }

    @Test fun coldStartFreshChatAndReasoningEffort() {
        val field = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }
        val controller = field.get(ui.activity) as PortaController
        val spacesF = PortaController::class.java.getDeclaredField("spaces").apply { isAccessible = true }
        val restoreM = PortaController::class.java.getDeclaredMethod("restore").apply { isAccessible = true }
        ui.waitUntil(15000) { ui.runOnIdle { controller.state().ready } }
        ui.runOnIdle {
            val spaces = spacesF.get(controller) as Spaces
            val b = ChatBook(spaces.active)
            b.complete(0, "旧对话问题", "旧对话回复")
            ChatBook.put(spaces.active, "active", 0)
            // Cold-start restore must land on an empty new chat while retaining history in ChatBook
            restoreM.invoke(controller)
            val snap = org.json.JSONObject(controller.state().json)
            check(snap.getJSONArray("messages").length() == 0) { "cold start must open empty new chat" }
            check(ChatBook(spaces.active).size() >= 1) { "history must remain intact in drawer" }

            // Reasoning effort allowlist & state publication
            controller.reasoningEffort("high")
            check(org.json.JSONObject(controller.state().json).getString("reasoningEffort") == "high")
            controller.reasoningEffort("xhigh")
            check(org.json.JSONObject(controller.state().json).getString("reasoningEffort") == "xhigh")
            controller.reasoningEffort("invalid-value")
            check(org.json.JSONObject(controller.state().json).getString("reasoningEffort").isEmpty())
            controller.reasoningEffort("none")
            check(org.json.JSONObject(controller.state().json).getString("reasoningEffort") == "none")
            controller.reasoningEffort("")
            check(org.json.JSONObject(controller.state().json).getString("reasoningEffort").isEmpty())
        }
    }

    @Test fun balanceRefreshPrecedenceAndConcurrentJwtGuard() {
        // Stale wallet report must yield to newer signed-in account wallet balance, while quota_limited stays intact.
        val walletSnap = PortaSnapshot(
            balance = "钱包余额  10.41 CNY",
            account = OfficialAccountState(signedIn = true, balanceText = "钱包余额  ¥110.41 CNY"),
        )
        check(ModelCatalog.resolveBalanceHeadline(walletSnap) == "钱包余额  ¥110.41 CNY") {
            "expected fresh account wallet balance to override stale wallet report"
        }
        val quotaSnap = PortaSnapshot(
            balance = "密钥剩余额度  5.00 USD",
            account = OfficialAccountState(signedIn = true, balanceText = "钱包余额  ¥110.41 CNY"),
        )
        check(ModelCatalog.resolveBalanceHeadline(quotaSnap) == "密钥剩余额度  5.00 USD") {
            "quota_limited key remaining balance must be preserved"
        }

        // Concurrent 401 refresh: if another thread already rotated accessToken, refreshJwtLocked returns true instead of forcing logout.
        val acc = OfficialAccount()
        OfficialAccount::class.java.getDeclaredField("accessToken").apply { isAccessible = true }.set(acc, "jwt-fresh-new")
        OfficialAccount::class.java.getDeclaredField("refreshToken").apply { isAccessible = true }.set(acc, "rt-valid")
        val refreshM = OfficialAccount::class.java.getDeclaredMethod("refreshJwtLocked", String::class.java).apply { isAccessible = true }
        check(refreshM.invoke(acc, "jwt-stale-old") == true) { "already-rotated JWT should allow retry" }
        OfficialAccount::class.java.getDeclaredField("accessToken").apply { isAccessible = true }.set(acc, "")
        check(refreshM.invoke(acc, "jwt-stale-old") == false) { "signed-out account must not retry" }

        // Redeem error mapping yields clear Chinese diagnostics instead of misleading generic expiry.
        val mapErr = OfficialHttp::class.java.getDeclaredMethod(
            "mapError", Int::class.javaPrimitiveType, String::class.java, String::class.java, String::class.java
        ).apply { isAccessible = true }
        val used = mapErr.invoke(null, 409, "REDEEM_CODE_USED", "redeem code already used", "") as Relay.Problem
        val expired = mapErr.invoke(null, 409, "REDEEM_CODE_EXPIRED", "redeem code expired", "") as Relay.Problem
        val missing = mapErr.invoke(null, 404, "REDEEM_CODE_NOT_FOUND", "redeem code not found", "") as Relay.Problem
        check(used.message?.contains("已被使用") == true)
        check(expired.message?.contains("已过期") == true)
        check(missing.message?.contains("不存在") == true)
    }

    @Test fun apiGroupFamilyClassificationAndBucketing() {
        check(ApiGroupCatalog.classify("GPT·经济反代", "openai") == ApiGroupFamily.GPT)
        check(ApiGroupCatalog.classify("GPT·标准B", "openai") == ApiGroupFamily.GPT)
        check(ApiGroupCatalog.classify("DeepSeek·满血", "deepseek") == ApiGroupFamily.CN)
        check(ApiGroupCatalog.classify("Kimi K2 长文", "kimi") == ApiGroupFamily.CN)
        check(ApiGroupCatalog.classify("智谱 GLM", "zhipu") == ApiGroupFamily.CN)
        check(ApiGroupCatalog.classify("国模聚合", "composite") == ApiGroupFamily.CN)
        check(ApiGroupCatalog.classify("Claude·CCMax20纯血", "anthropic") == ApiGroupFamily.CLAUDE)
        check(ApiGroupCatalog.classify("CC-标准池", "") == ApiGroupFamily.CLAUDE)
        check(ApiGroupCatalog.classify("官方主力分组", "anthropic") == ApiGroupFamily.CLAUDE)
        check(ApiGroupFamily.CLAUDE.label == "Claude")
        check(ApiGroupCatalog.classify("Gemini·2.5 Pro", "gemini") == ApiGroupFamily.GEMINI)
        check(ApiGroupCatalog.classify("Grok·Ultra", "openai") == ApiGroupFamily.GEMINI)
        check(ApiGroupCatalog.classify("Grok·反代", "openai") == ApiGroupFamily.GEMINI)
        check(ApiGroupCatalog.classify("xAI 极速", "grok") == ApiGroupFamily.GEMINI)
        check(ApiGroupFamily.GEMINI.label == "Gemini / Grok")
        // Word-boundary guard: "Access" contains "cc" substring but must NOT be classified as Claude.
        check(ApiGroupCatalog.classify("Access Pool", "composite") == ApiGroupFamily.OTHER)
        // Majority model fallback for unlabeled groups.
        check(ApiGroupCatalog.classify("混编通道", "", listOf("claude-sonnet-4-6", "claude-opus-4-1")) == ApiGroupFamily.CLAUDE)

        val items = listOf(
            GroupChoiceItem(4L, "Gemini·Flash", "gemini", "0.30x", 0.30, ApiGroupFamily.GEMINI),
            GroupChoiceItem(3L, "Claude·CCMax20纯血", "anthropic", "2.00x", 2.00, ApiGroupFamily.CLAUDE),
            GroupChoiceItem(1L, "GPT·经济反代", "openai", "0.16x", 0.16, ApiGroupFamily.GPT),
            GroupChoiceItem(2L, "GPT·标准B", "openai", "0.23x", 0.23, ApiGroupFamily.GPT),
            GroupChoiceItem(5L, "DeepSeek·R1", "deepseek", "0.50x", 0.50, ApiGroupFamily.CN),
        )
        val buckets = ApiGroupCatalog.bucketize(items)
        check(buckets.map { it.first } == listOf(ApiGroupFamily.GPT, ApiGroupFamily.CN, ApiGroupFamily.CLAUDE, ApiGroupFamily.GEMINI)) {
            "unexpected bucket order: ${buckets.map { it.first }}"
        }
        check(ApiGroupCatalog.rateSummary(buckets[0].second) == "0.16x 起")
        check(ApiGroupCatalog.rateSummary(buckets[2].second) == "2.00x")
    }

    @Test fun resumeStateDecouplingAndLoginErrorHardening() {
        val field = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }
        val controller = field.get(ui.activity) as PortaController
        val accountBusyF = PortaController::class.java.getDeclaredField("accountBusy").apply { isAccessible = true }
        val reportReqF = PortaController::class.java.getDeclaredField("reportRequest").apply { isAccessible = true }
        val pendingF = PortaController::class.java.getDeclaredField("pendingPrompt").apply { isAccessible = true }
        ui.waitUntil(15000) { ui.runOnIdle { controller.state().ready } }
        ui.runOnIdle {
            // Background report fetch must NEVER flip busy or generating (prevents false red Stop button on resume)
            reportReqF.set(controller, Relay())
            controller.publish()
            val withReport = com.hlhaya.porta.ui.theme.parseSnapshot(controller.state())
            check(!withReport.busy) { "background reportRequest must not mark snapshot busy" }
            check(!withReport.generating) { "background reportRequest must not mark chat generating" }
            reportReqF.set(controller, null)

            // Account operations set accountBusy/busy, NOT generating (so chat Stop button stays hidden)
            accountBusyF.set(controller, true)
            controller.publish()
            val withAccountBusy = com.hlhaya.porta.ui.theme.parseSnapshot(controller.state())
            check(withAccountBusy.accountBusy && withAccountBusy.busy) { "accountBusy must be reflected in snapshot" }
            check(!withAccountBusy.generating) { "accountBusy must not flip chat generating / red stop button" }
            accountBusyF.set(controller, false)

            // Pending user prompt is published immediately and cleared cleanly by stop() without false billing toast
            pendingF.set(controller, "请先弹出这条消息气泡")
            controller.publish()
            val withPending = com.hlhaya.porta.ui.theme.parseSnapshot(controller.state())
            check(withPending.pendingPrompt == "请先弹出这条消息气泡") { "pendingPrompt missing from snapshot" }
            controller.stop()
            val afterStop = com.hlhaya.porta.ui.theme.parseSnapshot(controller.state())
            check(afterStop.pendingPrompt.isEmpty()) { "stop() must clear pendingPrompt" }
            check(!afterStop.event.contains("计费")) { "stop() with no active chat must not show billing toast" }
        }

        // Login input sanitization & error mapping (code + reason + Chinese localized text + network errors)
        check(OfficialHttp.sanitizeInput(" \u200Buser@hlhaya.cn\u00A0 ") == "user@hlhaya.cn")
        val agByReason = OfficialHttp.mapError(403, "403", "terms required", "LOGIN_AGREEMENT_REQUIRED", "/api/v1/auth/login")
        check(agByReason is OfficialHttp.AgreementRequired) { "agreement reason must map to AgreementRequired" }
        val agChanged = OfficialHttp.mapError(409, "LOGIN_AGREEMENT_CHANGED", "changed", "", "/api/v1/auth/login")
        check(agChanged is OfficialHttp.AgreementRequired && agChanged.message?.contains("已更新") == true)
        val zhBadCred = OfficialHttp.mapError(401, "401", "邮箱或密码错误", "", "/api/v1/auth/login")
        check(zhBadCred.message?.contains("邮箱或密码不正确") == true)
        val loginCred = OfficialHttp.mapError(401, "INVALID_CREDENTIALS", "invalid credentials", "", "/api/v1/auth/login")
        check(loginCred !is Relay.Denied && loginCred.message?.contains("邮箱或密码不正确") == true)
        val profile401 = OfficialHttp.mapError(401, "INVALID_CREDENTIALS", "invalid credentials", "", "/api/v1/user/profile")
        check(profile401 is Relay.Denied) { "non-login 401 must remain Relay.Denied for JWT refresh" }
        check(OfficialHttp.describeNetworkError(java.net.SocketTimeoutException("timeout"), "fallback").contains("超时"))
        check(OfficialHttp.describeNetworkError(java.net.UnknownHostException("dns"), "fallback").contains("DNS"))

        // Review regression guards: renewingForSend stop cancellation, Chinese issue messages, vault epoch guard
        val renewF = PortaController::class.java.getDeclaredField("renewingForSend").apply { isAccessible = true }
        val renewTicketF = PortaController::class.java.getDeclaredField("sendRenewTicket").apply { isAccessible = true }
        ui.runOnIdle {
            val prevTicket = renewTicketF.getInt(controller)
            renewF.setBoolean(controller, true)
            pendingF.set(controller, "续期中待发送")
            controller.publish()
            val renewingSnap = com.hlhaya.porta.ui.theme.parseSnapshot(controller.state())
            check(renewingSnap.generating && renewingSnap.busy) { "renewingForSend must lock composer and show stop button" }
            controller.stop()
            val afterRenewStop = com.hlhaya.porta.ui.theme.parseSnapshot(controller.state())
            check(!renewF.getBoolean(controller) && !afterRenewStop.generating) { "stop() must clear renewingForSend" }
            check(afterRenewStop.pendingPrompt.isEmpty()) { "stop() must clear pendingPrompt during renew" }
            check(renewTicketF.getInt(controller) > prevTicket) { "stop() must invalidate sendRenewTicket" }
            check(afterRenewStop.event.contains("已取消发送") && !afterRenewStop.event.contains("计费"))
        }

        for (issue in AnswerVersions.Issue.values()) {
            val msg = AnswerActions.issueMessage(issue)
            check(msg.isNotBlank() && msg != issue.name) { "issue $issue must map to Chinese message, got: $msg" }
        }

        val vault = AccountSessionVault(ui.activity)
        try {
            val staleEpoch = vault.currentEpoch()
            vault.clearAndAdvanceEpoch()
            vault.saveAsync(AccountSessionVault.Saved("rt-stale-must-not-resurrect", 0L, 0L, "", "", ""), staleEpoch)
            Thread.sleep(150L)
            check(vault.load() == null) { "stale epoch saveAsync must not resurrect cleared session" }
        } finally {
            vault.close()
        }
    }

    @Test fun swipeGestureAntiMisfireRules() {
        // System edge-back zones (left & right 20dp) are strictly excluded
        check(SwipeGuardRules.isInSystemEdgeZone(10f, 1080f, 60f))
        check(SwipeGuardRules.isInSystemEdgeZone(1050f, 1080f, 60f))
        check(!SwipeGuardRules.isInSystemEdgeZone(240f, 1080f, 60f))

        // Vertical and diagonal scrolling must NOT lock horizontal swipe
        val slop = 24f
        check(!SwipeGuardRules.shouldLockHorizontal(dx = 40f, dy = 35f, slopPx = slop))
        check(SwipeGuardRules.shouldCancelToVertical(dx = 18f, dy = 30f, slopPx = slop))
        // Deliberate horizontal swipe locks only after 1.25x slop and before long-press timeout
        check(SwipeGuardRules.shouldLockHorizontal(dx = 48f, dy = 10f, slopPx = slop, elapsedMs = 80L))
        check(!SwipeGuardRules.shouldLockHorizontal(dx = 48f, dy = 10f, slopPx = slop, elapsedMs = 450L))
        check(!SwipeGuardRules.shouldLockHorizontal(dx = 26f, dy = 0f, slopPx = slop, elapsedMs = 50L))

        // Drawer open/close fraction & fling velocity commit rules
        check(SwipeGuardRules.shouldCommitDrawer(opening = true, progress = 0.30f, velocityXDpPerSec = 0f))
        check(!SwipeGuardRules.shouldCommitDrawer(opening = true, progress = 0.15f, velocityXDpPerSec = 100f))
        check(SwipeGuardRules.shouldCommitDrawer(opening = true, progress = 0.12f, velocityXDpPerSec = 700f))
        check(!SwipeGuardRules.shouldCommitDrawer(opening = false, progress = 0.65f, velocityXDpPerSec = 0f))
        check(SwipeGuardRules.shouldCommitDrawer(opening = false, progress = 0.85f, velocityXDpPerSec = -50f))

        // Rubber-band pull is monotonic and strictly bounded below maxOffsetPx
        val r1 = SwipeGuardRules.rubberBandPull(40f, 160f)
        val r2 = SwipeGuardRules.rubberBandPull(200f, 160f)
        val r3 = SwipeGuardRules.rubberBandPull(2000f, 160f)
        check(r1 > 0f && r2 > r1 && r3 >= r2 && r3 <= 160f)
    }
}
