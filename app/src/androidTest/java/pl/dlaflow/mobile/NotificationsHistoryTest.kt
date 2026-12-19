package pl.dlaflow.mobile

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.dlaflow.mobile.core.designsystem.DlaFlowTheme
import pl.dlaflow.mobile.core.state.DlaFlowUiMessage
import pl.dlaflow.mobile.feature.dashboard.DashboardNotification

@RunWith(AndroidJUnit4::class)
class NotificationsHistoryTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun scrollingToTheEndLoadsOlderNotificationsAndStopsAtTheLastPage() {
        val items = mutableStateOf(List(12) { notification("new-$it", "Powiadomienie $it") })
        val hasMore = mutableStateOf(true)
        val loadingMore = mutableStateOf(false)
        val historyMessage = mutableStateOf<DlaFlowUiMessage?>(null)
        var loadRequests = 0
        composeRule.setContent {
            DlaFlowTheme(dark = true) { colors ->
                Column(Modifier.height(440.dp).testTag("notification_history").verticalScroll(rememberScrollState())) {
                    NotificationsScreen(
                        colors = colors,
                        visible = items.value,
                        loading = false,
                        nextOffset = 12.takeIf { hasMore.value },
                        paginationBusy = loadingMore.value,
                        loadingMore = loadingMore.value,
                        historyMessage = historyMessage.value,
                        selectedFilter = MobileNotificationFilter.ALL,
                        onFilterChange = {},
                        onBack = {},
                        onMarkRead = {},
                        onLoadMore = {
                            loadRequests++
                            historyMessage.value = null
                            loadingMore.value = true
                        },
                        onOpenNotification = {},
                    )
                }
            }
        }

        composeRule.runOnIdle { assertEquals(0, loadRequests) }
        composeRule.onNodeWithText("Załaduj starsze").assertDoesNotExist()
        composeRule.onNodeWithText("Powiadomienie 11").performScrollTo()
        composeRule.onNodeWithTag("notification_history").performTouchInput { swipeUp() }
        composeRule.onNodeWithText("Wczytywanie starszych powiadomień…").assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(1, loadRequests)
            loadingMore.value = false
            historyMessage.value = DlaFlowUiMessage(R.string.notifications_empty, R.string.notifications_empty_subtitle, true)
        }
        composeRule.runOnIdle { assertEquals(1, loadRequests) }
        composeRule.onNodeWithText("Spróbuj ponownie").performScrollTo().performClick()
        composeRule.onNodeWithText("Wczytywanie starszych powiadomień…").assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(2, loadRequests)
            items.value += notification("older", "Starsze powiadomienie")
            hasMore.value = false
            loadingMore.value = false
        }

        composeRule.onNodeWithText("Starsze powiadomienie").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Powiadomienie 0").performScrollTo().assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(2, loadRequests) }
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
