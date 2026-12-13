package pl.dlaflow.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.dlaflow.mobile.feature.dashboard.DashboardFeedback
import pl.dlaflow.mobile.feature.orders.OrdersFeedback
import pl.dlaflow.mobile.feature.products.ProductsFeedback

class MobileAssistantFeedbackTest {
    @Test
    fun `dashboard refresh clears the status instead of announcing loading or success`() {
        listOf(DashboardFeedback.REFRESHING, DashboardFeedback.REFRESHED).forEach {
            assertEquals(it.name, "", it.toAssistantStatusMessage())
        }
    }

    @Test
    fun `orders loading empty results and navigation do not create a global banner`() {
        OrdersFeedback.entries.filterNot { it == OrdersFeedback.LOAD_FAILED }.forEach {
            assertEquals(it.name, "", it.toAssistantStatusMessage())
        }
    }

    @Test
    fun `products and variants load silently while edits keep their feedback`() {
        ProductsFeedback.entries.filterNot {
            it in setOf(ProductsFeedback.LOAD_FAILED, ProductsFeedback.QUICK_EDIT_SAVING, ProductsFeedback.QUICK_EDIT_SAVED)
        }.forEach {
            assertEquals(it.name, "", it.toAssistantStatusMessage())
        }
        assertEquals("Zapisuję zmianę...", ProductsFeedback.QUICK_EDIT_SAVING.toAssistantStatusMessage())
        assertEquals("Produkt zaktualizowany.", ProductsFeedback.QUICK_EDIT_SAVED.toAssistantStatusMessage())
    }

    @Test
    fun `load failures retain actionable messages on every screen`() {
        listOf(
            DashboardFeedback.LOAD_FAILED.toAssistantStatusMessage(),
            OrdersFeedback.LOAD_FAILED.toAssistantStatusMessage(),
            ProductsFeedback.LOAD_FAILED.toAssistantStatusMessage(),
        ).forEach { assertTrue(it.startsWith("Nie udało się")) }
    }
}
