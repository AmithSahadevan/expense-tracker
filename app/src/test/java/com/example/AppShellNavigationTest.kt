package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w420dp-h900dp")
class AppShellNavigationTest {
    @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun swipesStayWithinDockTabs() {
        val home = composeTestRule.onNodeWithTag("home_screen_content")
        val transactions = composeTestRule.onNodeWithTag("transactions_screen")
        val budgets = composeTestRule.onNodeWithTag("budgets_screen")

        home.performTouchInput { swipeLeft() }
        transactions.assertIsDisplayed().performTouchInput { swipeLeft() }
        budgets.assertIsDisplayed().performTouchInput { swipeLeft() }
        budgets.assertIsDisplayed().performTouchInput { swipeRight() }
        transactions.assertIsDisplayed().performTouchInput { swipeRight() }
        home.assertIsDisplayed()
    }

    @Test
    fun budgetDockTabOpensBudgetsAndItsAddForm() {
        composeTestRule.onNodeWithTag("nav_item_wishlist").assertDoesNotExist()
        composeTestRule.onNodeWithTag("nav_item_budgets").performClick()
        composeTestRule.onNodeWithTag("budgets_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dock_add_flow_button").performClick()

        composeTestRule.onNodeWithTag("budget_form_sheet").assertIsDisplayed()
    }

    @Test
    fun wishlistOpensFromDrawerWithoutJoiningSwipeTabs() {
        composeTestRule.onNodeWithContentDescription("Open Drawer").performClick()
        composeTestRule.onNodeWithTag("drawer_item_wishlist").performClick()

        val wishlist = composeTestRule.onNodeWithTag("wishlist_screen").assertIsDisplayed()
        wishlist.performTouchInput { swipeLeft() }
        wishlist.assertIsDisplayed().performTouchInput { swipeRight() }
        wishlist.assertIsDisplayed()
    }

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
