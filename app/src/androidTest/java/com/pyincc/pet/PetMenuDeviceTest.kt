package com.pyincc.pet

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

/** Settings: icon gốc nổi trên phòng ở Home (22/12/2026); trang Cài đặt có nút về Home ở góc trái. */
class PetMenuDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun settingsIsReachableFromHomeAndBack() {
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("pet_nav_Settings").fetchSemanticsNodes().isNotEmpty() }
        // Vào Settings từ Home, về bằng nút Home ở góc trái.
        compose.onNodeWithTag("pet_nav_Settings").performClick()
        compose.onNodeWithTag("settings_list").assertIsDisplayed()
        compose.onNodeWithTag("pet_nav_back_home").performClick()
        compose.onNodeWithTag("home_root").assertIsDisplayed()
        compose.onAllNodesWithTag("pet_nav_Settings").assertCountEquals(1)
    }
}
