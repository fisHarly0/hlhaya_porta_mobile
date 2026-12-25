package com.hlhaya.porta

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.hlhaya.porta.ui.MainActivity
import com.hlhaya.porta.ui.PortaTags
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test

/**
 * End-to-end Compose UI verification + 20-screen visual audit capture across
 * Warm Studio Light, Graphite Studio Dark, and Optional Terminal Night.
 */
class PortaUiAudit {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun controller(): PortaController {
        val f = MainActivity::class.java.getDeclaredField("controller").apply { isAccessible = true }
        return f.get(ui.activity) as PortaController
    }

    private fun snap(name: String, settleMs: Long = 360L) {
        if (ui.mainClock.autoAdvance) ui.waitForIdle() else ui.mainClock.advanceTimeByFrame()
        SystemClock.sleep(settleMs)
        val dir = ui.activity.getExternalFilesDir("audit") ?: return
        if (!dir.exists()) dir.mkdirs()
        val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        FileOutputStream(File(dir, "$name.png")).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
    }

    private fun waitReady(c: PortaController) {
        ui.waitUntil(15000) { ui.runOnIdle { c.state().ready } }
        ui.runOnIdle { c.newChat() }
        ui.waitUntil(12000) { runCatching { ui.onNodeWithTag(PortaTags.HOME).fetchSemanticsNode() }.isSuccess }
        ui.waitForIdle()
    }

    private fun hideKeyboard() {
        ui.runOnIdle {
            val imm = ui.activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            val token = ui.activity.window.decorView.windowToken
            imm?.hideSoftInputFromWindow(token, 0)
            ui.activity.currentFocus?.clearFocus()
        }
        SystemClock.sleep(320L)
        ui.waitForIdle()
    }

    private fun seedRichWorkspace(c: PortaController) {
        ui.runOnIdle {
            // Reset workspace cleanly using unique audit credential so repeated runs never duplicate data
            c.configure("https://porta.invalid/v1", "fixture-audit-" + System.currentTimeMillis(), "claude-sonnet-4-6", true)
            c.appearance(1, 1.0, 1.0, true, false, true, true)
            c.profile("claude-sonnet-4-6", "ANTHROPIC", 65536, 4096, "")
            c.profile("gpt-5.4", "RESPONSES", 98304, 8192, "medium")
            c.price("claude-sonnet-4-6", 3.0, 15.0)
            c.price("gpt-5.4", 2.5, 10.0)
            c.budgets(5.0, 45.0)

            c.createProject("Porta 设计工作室")
            val projId = JSONObject(c.state().json).getJSONArray("projects").getJSONObject(0).getString("id")
            c.configureProject(
                projId,
                "Porta 设计工作室",
                "保持编辑感与克制的中文排版，代码附带清晰注释。",
                "Android Jetpack Compose + Haze 1.5.3 毛玻璃浮岛项目",
                "claude-sonnet-4-6",
            )
            c.addMemory("global", "PREFERENCE", "界面审美", "偏好无框卡片、暖纸浅色默认、深石墨暗色，避免纯黑高饱和刺眼描边。")
            c.addMemory("global", "CONSTRAINT", "开源协议", "移动端仓采用 MIT 协议，所有 Compose 代码保持洁净室原创实现。")

            // Inject rich conversation turns + multi-version + thinking + 365-day activity in memory
            val spacesF = PortaController::class.java.getDeclaredField("spaces").apply { isAccessible = true }
            val bookF = PortaController::class.java.getDeclaredField("book").apply { isAccessible = true }
            val indexF = PortaController::class.java.getDeclaredField("index").apply { isAccessible = true }
            val actF = PortaController::class.java.getDeclaredField("activity").apply { isAccessible = true }
            val pubM = PortaController::class.java.getDeclaredMethod("publish").apply { isAccessible = true }

            val spaces = spacesF.get(c) as Spaces
            val book = bookF.get(c) as ChatBook
            val s = spaces.active

            val richTurns = JSONArray()
                .put(JSONObject().put("role", "user").put("content", "帮我设计一套无框毛玻璃卡片的物理弹簧参数，并用 Kotlin Compose 写出核心代码和阻尼公式。"))
                .put(
                    JSONObject()
                        .put("role", "assistant")
                        .put("reasoning_summary", "权衡 120Hz OLED 阻尼手感与零边界卡片的视觉分层，确定 Spring.DampingRatioNoBouncy + 18dp/4dp 联体圆角方案。")
                        .put("reasoning_content", "1. 高刷屏如果使用过高阻尼比会导致滑行发粘；\n2. 选用 0.82 轻弹回弹 + 620f 刚度兼顾利落与韧性；\n3. 联体卡片外圆角 18dp、内缝 4dp + 3dp 留白能完全替代 1dp 硬描边。")
                        .put(
                            "content",
                            "## 无框毛玻璃与液态弹簧方案\n\n" +
                                "这套方案通过**背景色阶差**与 **3dp 精细留白** 建立清晰层级，在 120Hz 屏幕上提供克制而温润的按压韧性：\n\n" +
                                "- **外层圆角 `18dp` / 内缝圆角 `4dp`**：相邻设置项自然成组\n" +
                                "- **实时毛玻璃 `24dp`**：顶栏与输入浮岛随对话滚动柔和折射\n\n" +
                                "```kotlin\n" +
                                "@Composable\n" +
                                "fun Modifier.portaPressScale(source: InteractionSource): Modifier {\n" +
                                "    val pressed by source.collectIsPressedAsState()\n" +
                                "    val scale by animateFloatAsState(\n" +
                                "        targetValue = if (pressed) 0.965f else 1f,\n" +
                                "        animationSpec = spring(dampingRatio = 0.82f, stiffness = 620f)\n" +
                                "    )\n" +
                                "    return graphicsLayer { scaleX = scale; scaleY = scale }\n" +
                                "}\n" +
                                "```\n\n" +
                                "临界阻尼与实际阻尼比关系如下：\n\n" +
                                "$$\n\\zeta = \\frac{c}{2\\sqrt{m \\cdot k}} \\approx 0.82\n$$\n\n" +
                                "| 档位 | 刚度 k | 阻尼比 ζ | 适用场景 |\n" +
                                "| --- | --- | --- | --- |\n" +
                                "| 标准 | 520 | 0.84 | 日常页面转场与滑块 |\n" +
                                "| 敏捷 | 860 | 0.90 | 高频按键与抽屉切换 |\n" +
                                "| 减弱 | 静态 | 无回弹 | 遵循系统减弱动效 |"
                        )
                        .put("answerIndex", 1)
                        .put(
                            "otherAnswers",
                            JSONArray()
                                .put(JSONObject().put("content", "第一版简略草案：使用默认 Material 3 卡片与基础缓动。"))
                                .put(JSONObject().put("content", "第三版激进方案：高弹性 0.65 阻尼比与更深模糊。"))
                        )
                )
                .put(JSONObject().put("role", "user").put("content", "如果用户在多行长文输入时希望像 QQ 一样平滑切到全屏写作面，应该注意哪些细节？"))
                .put(
                    JSONObject()
                        .put("role", "assistant")
                        .put(
                            "content",
                            "### 多行输入与全屏工作台无缝衔接\n\n" +
                                "1. **1 行默认极简**：不提前展示展开按钮，保证首屏呼吸感。\n" +
                                "2. **智能显形**：达到 2 行、包含换行或超过 36 字时，右上角浮现 `⤢` 图标，底栏同步出现等宽数字的 `行 · 字 · 全屏` 胶囊。\n" +
                                "3. **草稿零丢失**：进入与收起共享同一份 `localDraft`，软键盘顶部直接贴合导入文档、听写与发送栏。"
                        )
                )

            val detail0 = JSONObject()
                .put("name", "无框毛玻璃与弹簧物理设计")
                .put("project", projId)
                .put("updated", System.currentTimeMillis())
                .put("extract", true)
                .put("pins", JSONObject().put("0", "PIN"))

            val secondTurns = JSONArray()
                .put(JSONObject().put("role", "user").put("content", "整理 Android 0.15.0 发布前安全与验签核对清单"))
                .put(JSONObject().put("role", "assistant").put("content", "已汇总 v2/v3 签名、DEX 测试符号隔离、PORTA3 加密快照与 OAuth PKCE 边界核对项。"))
            val detail1 = JSONObject()
                .put("name", "Android 0.15.0 发布核对清单")
                .put("pin", true)
                .put("updated", System.currentTimeMillis() - 3600_000L)

            book.chats.put(richTurns)
            book.details.put(detail0)
            book.chats.put(secondTurns)
            book.details.put(detail1)
            // Create two realistic child branches off turn 1 and turn 2 so BranchGraphSheet shows a rich curved DAG
            val b1 = book.branch(0, 2)
            if (b1 >= 0) {
                book.rename(b1, "探索 · 更轻盈的毛玻璃参数")
                book.complete(b1, "如果改成极简半透明卡片不做高斯模糊，视觉层次如何保持？", "可以通过 3dp 物理缝隙与 5% 背景色阶差替代模糊，同时降低 GPU 采样开销。")
            }
            val b2 = book.branch(0, 2)
            if (b2 >= 0) {
                book.rename(b2, "对比 · 120Hz 阻尼手感实验")
                book.draft(b2, "把临界阻尼比调到 0.90 后，在连续快速点击下的响应体感怎样？")
            }
            indexF.setInt(c, 0)

            // Seed 70 days of realistic 365-day activity for PersonalScreen heatmap & model share bars
            val today = Spaces.today()
            val year = JSONObject()
            val modelNames = arrayOf("claude-sonnet-4-6", "gpt-5.4", "deepseek-r1")
            for (d in 0 until 75) {
                val dateStr = today.minusDays(d.toLong()).toString()
                val pattern = (d * 7 + 3) % 11
                if (pattern == 0 || pattern == 4) continue
                val dayObj = JSONObject()
                val primaryCalls = (pattern % 5) + 1L
                dayObj.put(
                    modelNames[0],
                    JSONObject()
                        .put("attempts", primaryCalls)
                        .put("completed", primaryCalls)
                        .put("sent", primaryCalls)
                        .put("input", primaryCalls * 1850L)
                        .put("output", primaryCalls * 920L)
                        .put("cache", primaryCalls * 640L)
                        .put("withInput", primaryCalls)
                        .put("withOutput", primaryCalls)
                        .put("withCache", primaryCalls)
                        .put("eligibleInput", primaryCalls * 1850L)
                        .put("eligibleCache", primaryCalls * 640L)
                        .put("firstCount", primaryCalls)
                        .put("firstMs", primaryCalls * 520L)
                        .put("durationMs", primaryCalls * 2400L)
                        .put("priced", primaryCalls)
                        .put("estimatedNanoUSD", primaryCalls * 19_350_000L)
                )
                if (d % 3 == 0) {
                    val m2 = modelNames[1 + (d % 2)]
                    dayObj.put(
                        m2,
                        JSONObject()
                            .put("attempts", 2L)
                            .put("completed", 2L)
                            .put("sent", 2L)
                            .put("input", 2400L)
                            .put("output", 1100L)
                            .put("withInput", 2L)
                            .put("withOutput", 2L)
                            .put("firstCount", 2L)
                            .put("firstMs", 960L)
                            .put("durationMs", 4100L)
                            .put("priced", 2L)
                            .put("estimatedNanoUSD", 34_000_000L)
                    )
                }
                year.put(dateStr, dayObj)
            }
            s.put("activityYear", year)
            actF.set(c, null)
            pubM.invoke(c)
            c.addMemory("project", "DECISION", "浮岛毛玻璃", "顶栏与底栏在 Android 12+ 使用 24dp 实时 RenderEffect 高斯模糊。")
            c.clearEvent()
        }
        ui.waitForIdle()
    }

    @Test
    fun fullUiWalkthroughAndAudit() {
        val c = controller()
        waitReady(c)

        // 1. Clean Warm Studio Light Empty Home (natural Claude-style static greeting)
        ui.runOnIdle { c.appearance(1, 1.0, 1.0, true, false, true, true) }
        ui.onNodeWithTag(PortaTags.HOME).assertIsDisplayed()
        ui.onNodeWithTag(PortaTags.INPUT).assertIsDisplayed()
        ui.onNodeWithTag(PortaTags.SEND).assertIsDisplayed()
        snap("01-home-light")
        ui.onNodeWithContentDescription("新建对话").performClick()
        ui.waitForIdle()
        snap("01a-home-newchat-light", settleMs = 260L)

        // 2. Multi-line composer expand trigger, Home IME-open resilience, & QQ-style Fullscreen Writing Studio
        val multiDraft = "请结合 Porta Studio 设计规范：\n1. 评审顶栏与底栏实时毛玻璃层次\n2. 对比联体卡片在浅色与深石墨主题下的可读性\n3. 给出 120Hz 弹簧回弹的微调建议"
        ui.onNodeWithTag(PortaTags.INPUT).performClick()
        ui.waitForIdle()
        snap("01b-home-ime-open-light", settleMs = 450L)
        ui.onNodeWithTag(PortaTags.INPUT).performTextInput(multiDraft)
        ui.waitForIdle()
        ui.onNodeWithContentDescription("展开全屏输入").assertIsDisplayed()
        snap("02-composer-multiline-light")

        ui.onNodeWithContentDescription("展开全屏输入").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("收起").assertIsDisplayed()
        snap("03-composer-fullscreen-light")

        ui.onNodeWithText("收起").performClick()
        ui.waitForIdle()
        ui.runOnIdle { c.draft("") }
        hideKeyboard()

        // 3. Seed rich workspace (project + pinned turn + thinking + code + math + table + 365-day activity)
        seedRichWorkspace(c)
        ui.waitUntil(5000) { runCatching { ui.onNodeWithText("无框毛玻璃与液态弹簧方案", substring = true).fetchSemanticsNode() }.isSuccess }
        ui.onNodeWithText("无框毛玻璃与液态弹簧方案", substring = true).assertIsDisplayed()
        snap("04a-chat-rich-top-light", settleMs = 750L)
        // Scroll mid-thread so content slides right underneath both frosted Haze top & bottom islands
        ui.onRoot().performTouchInput { swipeUp(startY = centerY * 1.15f, endY = centerY * 0.35f, durationMillis = 360) }
        snap("04b-chat-rich-scrolled-haze-light", settleMs = 500L)
        // Scroll slightly back to ensure code card "全屏" button is cleanly visible
        ui.onRoot().performTouchInput { swipeDown(startY = centerY * 0.45f, endY = centerY * 0.95f, durationMillis = 320) }
        ui.waitForIdle()

        // 3b. Interactive Bezier Branch Graph Sheet (Light)
        ui.onNodeWithContentDescription("分支图谱").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("分支图谱").assertIsDisplayed()
        snap("04c-branch-graph-light", settleMs = 360L)
        ui.onNodeWithContentDescription("关闭分支图谱").performClick()
        ui.waitForIdle()

        // 4. Full-screen immersive code viewer
        ui.onNodeWithContentDescription("全屏查看代码").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("隐行号").assertIsDisplayed()
        snap("05-code-viewer-dark")
        ui.onNodeWithContentDescription("关闭代码阅读器").performClick()
        ui.waitForIdle()

        // 5. Context range dialog via '+' tools sheet
        ui.onNodeWithContentDescription("工具与附件").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("上下文范围").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("上下文发送范围").assertIsDisplayed()
        snap("06-context-dialog-light")
        ui.onNodeWithContentDescription("关闭").performClick()
        ui.waitForIdle()

        // 6. Workspace Drawer (Inline Projects + Time-Grouped Chats)
        ui.onNodeWithContentDescription("打开侧栏").performClick()
        ui.waitForIdle()
        ui.onNodeWithTag(PortaTags.DRAWER).assertIsDisplayed()
        ui.onNodeWithText("Porta 设计工作室").assertIsDisplayed()
        snap("07-drawer-chats-light")

        // 7. Distilled 2-level Settings Hub + Appearance Live Preview + About Sub-Pages (Light)
        ui.onNodeWithContentDescription("设置").performClick()
        ui.waitForIdle()
        ui.onNodeWithTag(PortaTags.SETTINGS).assertIsDisplayed()
        snap("09-settings-hub-light")

        ui.onNodeWithText("外观与动效").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("主题模式").assertIsDisplayed()
        ui.onNodeWithText("自定义").assertIsDisplayed()
        snap("09b-settings-appearance-light")
        ui.onNodeWithContentDescription("返回").performClick()
        ui.waitForIdle()

        ui.onNodeWithText("关于 Porta").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("开源代码仓库").assertIsDisplayed()
        snap("09c-settings-about-light")
        ui.onNodeWithText("第三方开源致谢").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("AndroidX Jetpack Compose").assertIsDisplayed()
        snap("09d-settings-credits-light")
        ui.onNodeWithContentDescription("关闭").performClick()
        ui.waitForIdle()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.waitForIdle()

        // 8. Model & Service Sub-Page -> Protocol & Pricing Sheet
        ui.onNodeWithText("模型与服务").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("协议方言与单价").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("协议方言与本机单价").assertIsDisplayed()
        snap("10-protocol-sheet-light")
        ui.onNodeWithContentDescription("关闭").performClick()
        ui.waitForIdle()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.waitForIdle()

        // 9. Explicit 3-tier Memory Sheet
        ui.onNodeWithText("显式记忆").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("全局").assertIsDisplayed()
        ui.onNodeWithText("全局").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("界面审美", substring = true).assertIsDisplayed()
        snap("11-memory-sheet-light")
        ui.onNodeWithContentDescription("关闭").performClick()
        ui.waitForIdle()

        // 10. Native In-App hlhaya Login & Official Model Plaza Sheet
        ui.onNodeWithText("官方账号与通道").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithTag(PortaTags.PLAZA).assertIsDisplayed()
        ui.onNodeWithText("登录 hlhaya").assertIsDisplayed()
        ui.onNodeWithText("账号登录").assertIsDisplayed()
        snap("12-plaza-light")
        ui.onNodeWithText("注册").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("注册 hlhaya").assertIsDisplayed()
        snap("12b-plaza-register-light", settleMs = 260L)
        // Seed in-memory signed-in official state to visually inspect the redesigned post-login Model Picker, Wallet & Personal Center Charts
        ui.runOnIdle { seedSignedInOfficialAuditState(c) }
        ui.waitForIdle()
        snap("12c-plaza-models-light", settleMs = 360L)
        ui.onNodeWithText("账号与通道").performClick()
        ui.waitForIdle()
        snap("12d-plaza-account-light", settleMs = 360L)
        ui.onNodeWithContentDescription("关闭").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("个人中心与记录").performScrollTo().performClick()
        ui.waitForIdle()
        snap("13c-personal-center-signedin-light", settleMs = 450L)
        ui.runOnIdle { c.logout(); c.openChat(0) }
        ui.waitForIdle()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.waitForIdle()
        ui.onNodeWithContentDescription("打开侧栏").performClick()
        ui.waitForIdle()
        ui.onNodeWithContentDescription("设置").performClick()
        ui.waitForIdle()

        // 11. Personal 365-day Dashboard (Studio Light: 90-day + 365-day toggle)
        ui.onNodeWithText("个人中心与记录").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithTag(PortaTags.PERSONAL).assertIsDisplayed()
        snap("13a-personal-90d-light", settleMs = 500L)
        ui.onNodeWithText("365 天").performClick()
        ui.waitForIdle()
        snap("13b-personal-365d-light", settleMs = 400L)
        ui.onNodeWithText("90 天").performClick()
        ui.waitForIdle()
        ui.onNodeWithContentDescription("返回").performClick()
        ui.waitForIdle()

        // 12. Studio Dark (#0E0F10) Full Sweep
        ui.runOnIdle { c.appearance(2, 1.0, 1.0, true, false, true, true) }
        snap("14-chat-rich-graphite-dark", settleMs = 500L)

        ui.onNodeWithContentDescription("分支图谱").performClick()
        ui.waitForIdle()
        snap("14b-branch-graph-graphite-dark", settleMs = 360L)
        ui.onNodeWithContentDescription("关闭分支图谱").performClick()
        ui.waitForIdle()

        ui.runOnIdle { c.newChat() }
        ui.onNodeWithTag(PortaTags.HOME).assertIsDisplayed()
        snap("15-home-graphite-dark")

        ui.onNodeWithContentDescription("打开侧栏").performClick()
        ui.waitForIdle()
        ui.onNodeWithContentDescription("设置").performClick()
        ui.waitForIdle()
        snap("16-settings-hub-graphite-dark")

        ui.onNodeWithText("关于 Porta").performScrollTo().performClick()
        ui.waitForIdle()
        snap("16b-settings-about-graphite-dark")
        ui.onNodeWithContentDescription("返回").performClick()
        ui.waitForIdle()

        ui.onNodeWithText("个人中心与记录").performScrollTo().performClick()
        ui.waitForIdle()
        snap("17-personal-graphite-dark", settleMs = 500L)
        ui.onNodeWithContentDescription("返回").performClick()
        ui.waitForIdle()

        // 13. Terminal Night (#000000 OLED) & Terminal Day (#F5F2E9) Sweep
        ui.runOnIdle { c.appearance(2, 1.0, 1.0, true, true, true, true) }
        ui.onNodeWithTag(PortaTags.HOME).assertIsDisplayed()
        snap("18-home-terminal-night")

        ui.runOnIdle { c.openChat(0) }
        ui.waitForIdle()
        snap("19-chat-terminal-night", settleMs = 500L)

        ui.runOnIdle { c.appearance(1, 1.0, 1.0, true, true, true, true) }
        ui.waitForIdle()
        snap("19b-chat-terminal-day", settleMs = 500L)

        // 14. Opening Replay Verification (t=760ms <H>, t=1780ms PORTA lock) + Double-Tap Accelerate to Lite
        ui.runOnIdle { c.newChat(); c.appearance(1, 1.0, 1.0, true, false, true, true) }
        ui.onNodeWithContentDescription("打开侧栏").performClick()
        ui.waitForIdle()
        ui.onNodeWithContentDescription("设置").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("关于 Porta").performScrollTo().performClick()
        ui.waitForIdle()
        ui.onNodeWithText("重播开场动画").performScrollTo()
        ui.mainClock.autoAdvance = false
        ui.onNodeWithText("重播开场动画").performClick()
        ui.mainClock.advanceTimeBy(780L)
        snap("20a-opening-typed-H-light", settleMs = 150L)
        ui.mainClock.advanceTimeBy(1020L)
        snap("20b-opening-locked-PORTA-light", settleMs = 150L)
        ui.onNodeWithTag(PortaTags.OPENING).assertIsDisplayed()
        // Double-tap accelerates Full -> Lite; letting Lite clock finish smoothly lands on Home
        ui.onNodeWithTag(PortaTags.OPENING).performClick()
        ui.onNodeWithTag(PortaTags.OPENING).performClick()
        ui.mainClock.autoAdvance = true
        ui.waitUntil(5000) { runCatching { ui.onNodeWithTag(PortaTags.OPENING).fetchSemanticsNode() }.isFailure }
        ui.waitForIdle()
        ui.onNodeWithTag(PortaTags.HOME).assertIsDisplayed()
    }
}
