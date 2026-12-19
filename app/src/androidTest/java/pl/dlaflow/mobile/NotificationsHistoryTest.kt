package pl.dlaflow.mobile

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.dlaflow.mobile.core.designsystem.DlaFlowTheme
import pl.dlaflow.mobile.feature.dashboard.DashboardNotification

@RunWith(AndroidJUnit4::class)
class NotificationsHistoryTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun olderNotificationsAreAppendedBelowTheExistingRows() {
        val items = mutableStateOf(listOf(notification("new", "Nowsze powiadomienie")))
        val hasMore = mutableStateOf(true)
        composeRule.setContent {
            DlaFlowTheme(dark = true) { colors ->
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    NotificationsScreen(
                        colors = colors,
                        visible = items.value,
                        loading = false,
                        canLoadMore = hasMore.value,
                        loadingMore = false,
                        historyMessage = null,
                        selectedFilter = MobileNotificationFilter.ALL,
                        onFilterChange = {},
                        onBack = {},
                        onMarkRead = {},
                        onLoadMore = {
                            items.value += notification("older", "Starsze powiadomienie")
                            hasMore.value = false
                        },
                        onOpenNotification = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Załaduj starsze").performScrollTo().performClick()
        composeRule.onNodeWithText("Starsze powiadomienie").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Nowsze powiadomienie").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Załaduj starsze").assertDoesNotExist()
    }

    private fun notification(id: String, title: String) = DashboardNotification(
        id = id,
        title = title,
        description = "Test historii",
        tone = "info",
        source = "Panel",
        account = "",
        occurredAt = "2026-12-01T10:00:00Z",
        readAt = "2026-12-01T11:00:00Z",
        actionType = "",
        actionLabel = "",
    )
}
