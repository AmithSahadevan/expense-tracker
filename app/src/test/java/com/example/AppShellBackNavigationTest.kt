package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w420dp-h900dp")
class AppShellBackNavigationTest {
    @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun backFromTransactionsReturnsHome() {
        composeTestRule.onNodeWithTag("nav_item_transactions").performClick()
        composeTestRule.onNodeWithTag("transactions_screen").assertIsDisplayed()

        pressBack()

        composeTestRule.onNodeWithTag("home_screen_content").assertIsDisplayed()
    }

    @Test
    fun backFromMoneyFlowReturnsHome() {
        composeTestRule.onNodeWithContentDescription("Open Drawer").performClick()
        composeTestRule.onNodeWithTag("drawer_item_money_flow").performClick()
        composeTestRule.onNodeWithTag("money_flow_screen").assertIsDisplayed()

        pressBack()

        composeTestRule.onNodeWithTag("home_screen_content").assertIsDisplayed()
    }

    @Test
    fun backClosesDrawerOnHome() {
        composeTestRule.onNodeWithContentDescription("Open Drawer").performClick()
        composeTestRule.onNodeWithTag("app_hub_drawer").assertIsDisplayed()

        pressBack()

        composeTestRule.onNodeWithTag("app_hub_drawer").assertIsNotDisplayed()
        composeTestRule.onNodeWithTag("home_screen_content").assertIsDisplayed()
    }

    private fun pressBack() {
        composeTestRule.runOnIdle {
            composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        }
    }
}
