package com.hlhaya.porta

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.hlhaya.porta.ui.MainActivity
import com.hlhaya.porta.ui.PortaTags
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
}
