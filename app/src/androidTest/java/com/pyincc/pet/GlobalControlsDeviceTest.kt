package com.pyincc.pet

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import org.junit.Rule
import org.junit.Test

/** APK/device gate: one Mic on Home; Settings owns Voice. */
class GlobalControlsDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun finishInitialSetupIfShown() {
        if (compose.onAllNodesWithTag("initial_mic_later").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithTag("initial_mic_later").performClick()
        }
    }

    /** Một state Mic: Home có nút Mic; Settings không có. */
    @Test fun micButtonsOnlyWhereTheyAreUsed() {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("pet_nav_Settings").fetchSemanticsNodes().isNotEmpty() }
        finishInitialSetupIfShown()
        // App mở ở Home.
        compose.onAllNodesWithTag("home_mic").assertCountEquals(1)
        compose.onNodeWithTag("pet_nav_Settings").performClick()
        compose.onAllNodesWithTag("home_mic").assertCountEquals(0)
        for (tag in listOf("settings_voice_toggle")) {
            compose.onNodeWithTag("settings_list").performScrollToNode(hasTestTag(tag))
            compose.onNodeWithTag(tag).assertIsDisplayed()
        }
        // Store ẩn trong V1 (FeatureFlags.STORE_VISIBLE = false).
        compose.onAllNodesWithTag("settings_open_store").assertCountEquals(0)
    }

    /** Mic là một cài đặt chung: tắt ở Settings thì nút Mic ở Home báo đang tắt. */
    @Test fun micSettingIsSharedWithHome() {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("pet_nav_Settings").fetchSemanticsNodes().isNotEmpty() }
        finishInitialSetupIfShown()
        compose.onNodeWithTag("pet_nav_Settings").performClick()
        compose.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_mic_toggle"))
        val wasOn = runCatching { compose.onNodeWithTag("settings_mic_toggle").assertIsOn() }.isSuccess
        if (wasOn) compose.onNodeWithTag("settings_mic_toggle").performClick()
        compose.onNodeWithTag("settings_mic_toggle").assertIsOff()
        compose.onNodeWithTag("pet_nav_back_home").performClick()
        compose.onNodeWithTag("home_mic").assertContentDescriptionContains("Mic đang tắt")
    }
}
