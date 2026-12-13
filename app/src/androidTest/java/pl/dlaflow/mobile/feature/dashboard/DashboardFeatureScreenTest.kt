package pl.dlaflow.mobile.feature.dashboard

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.core.designsystem.DlaFlowTheme
import pl.dlaflow.mobile.core.state.DlaFlowUiMessage
import pl.dlaflow.mobile.core.state.DlaFlowUiState

@RunWith(AndroidJUnit4::class)
class DashboardFeatureScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val retryableMessage = DlaFlowUiMessage(
        titleRes = R.string.mobile_error_offline_title,
        descriptionRes = R.string.mobile_error_offline_description,
        retryable = true,
    )

    @Test
    fun errorRetryEmitsRefresh() {
        val actions = mutableListOf<DashboardAction>()
        setDashboard(
            state = DashboardUiState(contentState = DlaFlowUiState.Error(retryableMessage)),
            actions = actions,
        )

        composeRule.onNodeWithText("Ponów").assertIsDisplayed().performClick()

        composeRule.runOnIdle {
            assertEquals(listOf(DashboardAction.Refresh), actions)
        }
    }

    @Test
    fun offlineRetainsContentShowsNoticeAndRetry() {
        val actions = mutableListOf<DashboardAction>()
        setDashboard(
            state = DashboardUiState(
                contentState = DlaFlowUiState.Offline(dashboardContent()),
                transientMessage = retryableMessage,
            ),
            actions = actions,
        )

        composeRule.onNodeWithText("Brak połączenia").assertIsDisplayed()
        composeRule.onNodeWithText("Przychód dzisiaj").assertIsDisplayed()
        composeRule.onNodeWithText("Ponów").assertIsDisplayed().performClick()

        composeRule.runOnIdle {
            assertEquals(listOf(DashboardAction.Refresh), actions)
        }
    }

    @Test
    fun noAccessHidesQuickActionsAndRetry() {
        setDashboard(
            state = DashboardUiState(contentState = DlaFlowUiState.NoAccess),
            actions = mutableListOf(),
        )

        composeRule.onNodeWithText("Brak dostępu").assertIsDisplayed()
        composeRule.onNodeWithText("Ponów").assertDoesNotExist()
        composeRule.onNodeWithText("Skanuj paczkę").assertDoesNotExist()
    }

    @Test
    fun refreshingShowsSkeletonInsteadOfStaleContent() {
        setDashboard(
            state = DashboardUiState(
                contentState = DlaFlowUiState.Content(dashboardContent()),
                isRefreshing = true,
            ),
            actions = mutableListOf(),
        )

        composeRule.onNodeWithText("Odświeżamy dane").assertDoesNotExist()
        composeRule.onNodeWithText("Przychód dzisiaj").assertDoesNotExist()
        composeRule.onNodeWithText("Ponów").assertDoesNotExist()
    }

    @Test
    fun initialLoadingKeepsGreetingAndUsesNameSkeleton() {
        setDashboard(
            state = DashboardUiState(),
            actions = mutableListOf(),
        )

        composeRule.onNodeWithText("Dzień dobry,").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_greeting_loading_name").assertIsDisplayed()
        composeRule.onNodeWithText("Operator").assertDoesNotExist()
    }

    @Test
    fun notificationOpenAllIsAccessibleButtonAndEmitsAction() {
        val actions = mutableListOf<DashboardAction>()
        setDashboard(
            state = DashboardUiState(contentState = DlaFlowUiState.Content(dashboardContent())),
            actions = actions,
        )

        val openAll = composeRule.onNode(hasText("Zobacz wszystkie") and hasClickAction())
        openAll.performScrollTo()
        openAll.assertHeightIsAtLeast(48.dp)
        openAll.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        openAll.performClick()

        composeRule.runOnIdle {
            assertEquals(listOf(DashboardAction.OpenNotifications), actions)
        }
    }

    @Test
    fun notificationPreviewHidesReadItemsAndOpensAnUnreadItem() {
        val tapped = mutableListOf<DashboardNotification>()
        setDashboard(
            state = DashboardUiState(
                contentState = DlaFlowUiState.Content(
                    dashboardContent().copy(
                        notifications = listOf(
                            dashboardNotification("Przeczytana wiadomość", readAt = "2026-07-17T10:15:00Z"),
                            dashboardNotification("Nowa wiadomość"),
                        ),
                    ),
                ),
            ),
            actions = mutableListOf(),
            onOpenNotification = tapped::add,
        )

        composeRule.onNodeWithText("Przeczytana wiadomość").assertDoesNotExist()
        composeRule.onNodeWithText("Nowa wiadomość").performScrollTo().performClick()

        composeRule.runOnIdle {
            assertEquals("Nowa wiadomość", tapped.single().title)
        }
    }

    @Test
    fun notificationPreviewShowsEmptyStateWhenAllItemsWereRead() {
        setDashboard(
            state = DashboardUiState(
                contentState = DlaFlowUiState.Content(
                    dashboardContent().copy(
                        notifications = listOf(
                            dashboardNotification("Przeczytana wiadomość", readAt = "2026-07-17T10:15:00Z"),
                        ),
                        notificationSummary = DashboardNotificationSummary(unreadCount = 0, unreadAttentionCount = 0),
                    ),
                ),
            ),
            actions = mutableListOf(),
            dark = true,
        )

        composeRule.onNodeWithText("Brak nieprzeczytanych powiadomień").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Przeczytana wiadomość").assertDoesNotExist()
        composeRule.onNode(hasText("Zobacz wszystkie") and hasClickAction()).assertExists()
    }

    private fun dashboardNotification(title: String, readAt: String? = null) = DashboardNotification(
        id = title,
        title = title,
        description = "Klient napisał w sprawie zamówienia.",
        tone = "attention",
        source = "gmail",
        account = "",
        occurredAt = "2026-07-17T10:00:00Z",
        readAt = readAt,
        actionType = "OPEN_MESSAGES",
        actionLabel = "Otwórz wiadomości",
    )

    private fun setDashboard(
        state: DashboardUiState,
        actions: MutableList<DashboardAction>,
        onOpenNotification: (DashboardNotification) -> Unit = {},
        dark: Boolean = false,
    ) {
        composeRule.setContent {
            DlaFlowTheme(dark = dark) { colors ->
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DashboardFeatureScreen(
                        colors = colors,
                        sessionUserName = "Operator",
                        state = state,
                        fallbackPhotoTask = null,
                        onAction = actions::add,
                        onOpenNotification = onOpenNotification,
                    )
                }
            }
        }
    }

    private fun dashboardContent() = DashboardContent(
        userName = "Operator",
        tenantName = "DlaFlow",
        todayRevenue = 120.0,
        revenueChangePercent = 5.0,
        kpis = DashboardKpis(newOrders = 1, toShip = 2, overdueOrProblems = 0, messages = 3),
        notificationSummary = DashboardNotificationSummary(unreadCount = 1, unreadAttentionCount = 0),
        notifications = emptyList(),
        activePhotoTask = null,
        callerIdStatus = DashboardCallerIdStatus(enabled = true, label = "Aktywny"),
        trend = emptyList(),
        generatedAt = "2026-07-17T10:00:00Z",
    )
}
