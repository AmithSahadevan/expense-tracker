package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun dockStripShiftsAfterBudgetsAndReverses() {
        val home = composeTestRule.onNodeWithTag("home_screen_content")
        val transactions = composeTestRule.onNodeWithTag("transactions_screen")
        val budgets = composeTestRule.onNodeWithTag("budgets_screen")
        val wishlist = composeTestRule.onNodeWithTag("wishlist_screen")
        val addButton = composeTestRule.onNodeWithTag("dock_add_flow_button")
        val profileButton = composeTestRule.onNodeWithTag("dock_profile_button")

        home.performTouchInput { swipeLeft() }
        transactions.assertIsDisplayed().performTouchInput { swipeLeft() }
        budgets.assertIsDisplayed()
        dockItem("home").assertIsDisplayed()
        dockItem("wishlist").assertIsNotDisplayed()
        val addBounds = addButton.fetchSemanticsNode().boundsInRoot
        val profileBounds = profileButton.fetchSemanticsNode().boundsInRoot
        val transactionsTab = dockItem("transactions")
        val initialTabX = transactionsTab.fetchSemanticsNode().boundsInRoot.left
        val gestureSurface = composeTestRule.onRoot()

        gestureSurface.performTouchInput {
            down(center)
            moveTo(center.copy(x = center.x - width * 0.38f), delayMillis = 100)
        }
        val forwardTabX = transactionsTab.fetchSemanticsNode().boundsInRoot.left
        assertTrue(forwardTabX < initialTabX)
        dockItem("budgets").assertIsSelected()

        gestureSurface.performTouchInput {
            moveTo(center.copy(x = center.x - width * 0.18f), delayMillis = 100)
        }
        assertTrue(transactionsTab.fetchSemanticsNode().boundsInRoot.left > forwardTabX)
        assertEquals(addBounds, addButton.fetchSemanticsNode().boundsInRoot)
        assertEquals(profileBounds, profileButton.fetchSemanticsNode().boundsInRoot)
        gestureSurface.performTouchInput { cancel() }

        budgets.performTouchInput { swipeLeft() }

        wishlist.assertIsDisplayed()
        dockItem("home").assertIsNotDisplayed()
        dockItem("transactions").assertIsDisplayed()
        dockItem("budgets").assertIsDisplayed()
        dockItem("wishlist").assertIsDisplayed().assertIsSelected()
        assertEquals(addBounds, addButton.fetchSemanticsNode().boundsInRoot)
        assertEquals(profileBounds, profileButton.fetchSemanticsNode().boundsInRoot)

        wishlist.performTouchInput { swipeRight() }

        dockItem("home").assertIsDisplayed()
        dockItem("budgets").assertIsSelected()
        dockItem("wishlist").assertIsNotDisplayed()
        budgets.assertIsDisplayed().performTouchInput { swipeRight() }
        transactions.assertIsDisplayed().performTouchInput { swipeRight() }
        home.assertIsDisplayed()
    }

    @Test
    fun budgetDockTabOpensBudgetsAndItsAddForm() {
        dockItem("wishlist").assertIsNotDisplayed()
        dockItem("budgets").performClick()
        composeTestRule.onNodeWithTag("budgets_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dock_add_flow_button").performClick()

        composeTestRule.onNodeWithTag("budget_form_sheet").assertIsDisplayed()
    }

    @Test
    fun drawerNavigationUpdatesDockAndDockTapReturnsToBudgets() {
        composeTestRule.onNodeWithContentDescription("Open Drawer").performClick()
        composeTestRule.onNodeWithTag("drawer_item_wishlist").performClick()

        composeTestRule.onNodeWithTag("wishlist_screen").assertIsDisplayed()
        dockItem("wishlist").assertIsDisplayed().assertIsSelected()
        dockItem("budgets").performClick()
        composeTestRule.onNodeWithTag("budgets_screen").assertIsDisplayed()
        dockItem("home").assertIsDisplayed()
        dockItem("budgets").assertIsSelected()
    }

    @Test
    fun pagerStopsAtExportAndBackReturnsHome() {
        val pages = listOf(
            "home" to "home_screen_content",
            "transactions" to "transactions_screen",
            "budgets" to "budgets_screen",
            "wishlist" to "wishlist_screen",
            "savings" to "savings_screen",
            "money_flow" to "money_flow_screen",
            "profile" to "profile_screen",
            "settings" to "settings_screen",
            "notifications" to "notifications_screen",
            "export" to "export_excel_screen"
        )
        pages.forEach { (route, screenTag) ->
            dockItem(route).assertIsDisplayed().assertIsSelected()
            composeTestRule.onNodeWithTag(screenTag).assertIsDisplayed().performTouchInput { swipeLeft() }
        }
        dockItem("export").assertIsSelected()
        composeTestRule.onNodeWithTag("export_excel_screen").assertIsDisplayed()

        pressBack()

        dockItem("home").assertIsSelected()
        composeTestRule.onNodeWithTag("home_screen_content").assertIsDisplayed()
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

    private fun dockItem(route: String) = composeTestRule.onNodeWithTag("nav_item_$route")

    private fun pressBack() {
        composeTestRule.runOnIdle {
            composeTestRule.activity.onBackPressedDispatcher.onBackPressed()
        }
    }
}
