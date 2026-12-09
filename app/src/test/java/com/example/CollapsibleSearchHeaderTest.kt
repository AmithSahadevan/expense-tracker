package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.example.data.local.entities.WishlistItemEntity
import com.example.data.model.ProductLookupFailure
import com.example.data.model.ProductLookupResult
import com.example.data.model.TransactionItem
import com.example.data.model.TransactionType
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.WishlistScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w420dp-h900dp")
class CollapsibleSearchHeaderTest {
    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun transactionsTitleCollapsesWhileSearchStaysPinned() {
        val transactions = List(30) { index ->
            TransactionItem(
                id = index.toLong(),
                userId = 1,
                title = "Expense $index",
                amount = 100.0,
                type = TransactionType.EXPENSE,
                category = "Food",
                date = 0L
            )
        }
        composeTestRule.setContent {
            MyApplicationTheme {
                TransactionsScreen(
                    currentUser = null,
                    transactions = transactions,
                    onDeleteTransaction = {},
                    onEditTransaction = {},
                    onOpenAddTransaction = {}
                )
            }
        }

        assertSearchHeaderCollapses("Transactions")
    }

    @Test
    fun wishlistGridTitleCollapsesWhileSearchStaysPinned() {
        val wishlist = List(30) { index ->
            WishlistItemEntity(
                id = index.toLong(),
                userId = 1,
                title = "Wishlist item $index",
                estimatedCost = 100.0
            )
        }
        composeTestRule.setContent {
            MyApplicationTheme {
                WishlistScreen(
                    currentUser = null,
                    wishlistItems = wishlist,
                    adultMoneyBalance = 0.0,
                    onAddWishlistItem = {},
                    onUpdateWishlistItem = { _, _ -> },
                    onDeleteWishlistItem = {},
                    onTogglePurchased = {},
                    onLookupProduct = { ProductLookupResult.Failed(ProductLookupFailure.NO_CONNECTION) }
                )
            }
        }

        assertSearchHeaderCollapses("Wishlist")
    }

    private fun assertSearchHeaderCollapses(titleText: String) {
        val title = composeTestRule.onNodeWithText(titleText).assertIsDisplayed()
        val search = composeTestRule.onNode(hasSetTextAction()).assertIsDisplayed()
        val expandedY = search.fetchSemanticsNode().boundsInRoot.top
        val page = composeTestRule.onRoot()

        page.performTouchInput {
            down(center)
            moveTo(center.copy(y = center.y - height * 0.045f), delayMillis = 120)
        }
        val partialY = search.fetchSemanticsNode().boundsInRoot.top
        assertTrue(partialY < expandedY)

        page.performTouchInput {
            moveTo(center.copy(y = center.y - height * 0.28f), delayMillis = 350)
            up()
        }
        title.assertIsNotDisplayed()
        val collapsedY = search.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        assertTrue(collapsedY < partialY)

        page.performTouchInput {
            swipeDown(startY = height * 0.35f, endY = height * 0.47f, durationMillis = 450)
        }
        title.assertIsNotDisplayed()
        assertEquals(collapsedY, search.fetchSemanticsNode().boundsInRoot.top, 0f)

        page.performTouchInput {
            swipeDown(startY = height * 0.25f, endY = height * 0.9f, durationMillis = 450)
        }
        title.assertIsDisplayed()
        assertEquals(expandedY, search.fetchSemanticsNode().boundsInRoot.top, 0f)
    }
}
