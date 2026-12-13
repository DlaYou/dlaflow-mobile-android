package pl.dlaflow.mobile.feature.dashboard

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.app.navigation.MobileKpiDestination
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
        composeRule.onNodeWithText("PRZYCHÓD").assertIsDisplayed()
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
        composeRule.onNodeWithText("Skanuj kod").assertDoesNotExist()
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
        composeRule.onNodeWithText("PRZYCHÓD").assertDoesNotExist()
        composeRule.onNodeWithText("Ponów").assertDoesNotExist()
    }

    @Test
    fun initialLoadingKeepsGreetingAndUsesNameSkeleton() {
        setDashboard(
            state = DashboardUiState(),
            actions = mutableListOf(),
        )

        composeRule.onNodeWithText("Cześć,").assertIsDisplayed()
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

        val openAll = composeRule.onNode(hasText("Wszystkie (1)") and hasClickAction())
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
        composeRule.onNode(hasText("Wszystkie") and hasClickAction()).assertExists()
    }

    @Test
    fun compactDashboardAt412DpKeepsKpisAndActionsTogether() {
        verifyDashboardLayout(width = 412, fontScale = 1f, dark = false)
    }

    @Test
    fun largeTextDashboardAt360DpKeepsEveryActionAccessible() {
        verifyDashboardLayout(width = 360, fontScale = 1.3f, dark = false)
    }

    @Test
    fun wideDarkDashboardAt600DpKeepsTheSameKpiDestinations() {
        verifyDashboardLayout(width = 600, fontScale = 1.3f, dark = true)
    }

    @Test
    fun revenueRangeUsesServerTrendAndSurvivesRefresh() {
        val content = dashboardContent().copy(trend = listOf(
            DashboardTrendPoint("2026-12-12", 2, 30.0),
            DashboardTrendPoint("2026-12-13", 3, 120.0),
        ))
        val state = mutableStateOf(DashboardUiState(contentState = DlaFlowUiState.Content(content)))
        setDashboard(state.value, mutableListOf(), stateProvider = { state.value })
        composeRule.onNodeWithText("7 dni").performClick().assertIsSelected()
        composeRule.onNodeWithText("150,00", substring = true).assertIsDisplayed()
        composeRule.runOnIdle { state.value = state.value.copy(isRefreshing = true) }
        composeRule.onNodeWithTag("dashboard_revenue_panel").assertDoesNotExist()
        composeRule.runOnIdle { state.value = state.value.copy(isRefreshing = false) }
        composeRule.onNodeWithText("7 dni").assertIsSelected()
        composeRule.onNodeWithText("150,00", substring = true).assertIsDisplayed()
    }

    @Test
    fun reportShowsServerTotalsAndBackAction() {
        val closed = mutableListOf<Boolean>()
        composeRule.setContent {
            DlaFlowTheme(dark = false) { colors ->
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DashboardReportsScreen(colors, DashboardUiState(contentState = DlaFlowUiState.Content(
                        dashboardContent().copy(trend = listOf(
                            DashboardTrendPoint("2026-12-12", 2, 30.0),
                            DashboardTrendPoint("2026-12-13", 3, 120.0),
                        )),
                    ))) { closed.add(true) }
                }
            }
        }
        composeRule.onNodeWithText("Ostatnie 7 dni").assertIsDisplayed()
        composeRule.onNodeWithText("150,00", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Wróć do pulpitu").performClick()
        composeRule.runOnIdle { assertEquals(listOf(true), closed) }
    }

    private fun verifyDashboardLayout(width: Int, fontScale: Float, dark: Boolean) {
        val actions = mutableListOf<DashboardAction>()
        setDashboard(
            state = DashboardUiState(contentState = DlaFlowUiState.Content(dashboardContent().copy(
                userName = "Maciek",
                kpis = DashboardKpis(7, 0, 9, 0),
                trend = listOf(DashboardTrendPoint("2026-12-12", 2, 30.0), DashboardTrendPoint("2026-12-13", 3, 120.0)),
                notifications = listOf(
                    dashboardNotification("Import zamówień: błąd połączenia"),
                    dashboardNotification("Operacje sprzedażowe: zmiany"),
                ),
                notificationSummary = DashboardNotificationSummary(2, 2),
                generatedAt = "2026-12-13T10:00:00Z",
            ))),
            actions = actions,
            dark = dark,
            screenWidthDp = width,
            fontScale = fontScale,
        )
        val labels = listOf("Nowe zamówienia", "Do wysyłki", "Po terminie", "Wiadomości")
        val nodes = labels.map { label -> composeRule.onNode(
            hasText(label) and hasClickAction() and hasAnyAncestor(hasTestTag("dashboard_kpi_grid")),
        ).assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp) }
        val bounds = nodes.map { it.getUnclippedBoundsInRoot() }
        assertEquals(bounds[0].top.value, bounds[1].top.value, 1f)
        assertEquals(bounds[2].top.value, bounds[3].top.value, 1f)
        assertTrue(bounds[2].top > bounds[0].bottom - 1.dp)
        assertEquals(bounds[0].left.value, bounds[2].left.value, 1f)
        // The badge belongs to the clickable KPI's merged accessibility node.
        composeRule.onNodeWithTag("dashboard_kpi_urgent", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_revenue_sparkline").assertExists()
        composeRule.waitForIdle()
        val outputDir = requireNotNull(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir"))
        File(outputDir).mkdirs()
        File(outputDir, "dashboard-${width}dp-font${(fontScale * 100).toInt()}-${if (dark) "dark" else "light"}.png")
            .outputStream().use { stream ->
                assertTrue(composeRule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, stream))
            }
        nodes.forEach { it.performScrollTo().performClick() }
        listOf("Skanuj kod", "Zdjęcia", "Raporty").forEach { label ->
            composeRule.onNode(hasText(label) and hasClickAction())
                .performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        }
        composeRule.onNodeWithText("Wszystkie (2)").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(
                DashboardAction.OpenOrdersFilter(MobileKpiDestination.NEW_ORDERS),
                DashboardAction.OpenOrdersFilter(MobileKpiDestination.TO_SHIP),
                DashboardAction.OpenOrdersFilter(MobileKpiDestination.OVERDUE),
                DashboardAction.OpenOrdersFilter(MobileKpiDestination.MESSAGES),
                DashboardAction.ScanPackage, DashboardAction.OpenProductWork, DashboardAction.OpenStatistics,
                DashboardAction.OpenNotifications,
            ), actions)
        }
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
        screenWidthDp: Int? = null,
        fontScale: Float = 1f,
        stateProvider: (() -> DashboardUiState)? = null,
    ) {
        composeRule.setContent {
            DlaFlowTheme(dark = dark) { colors ->
                BoxWithConstraints {
                    val density = LocalDensity.current
                    val scale = screenWidthDp?.let { (maxWidth.value / it).coerceAtMost(1f) } ?: 1f
                    val configuration = Configuration(LocalConfiguration.current).apply {
                        screenWidthDp?.let { this.screenWidthDp = it }
                    }
                    CompositionLocalProvider(
                        LocalDensity provides Density(density.density * scale, fontScale),
                        LocalConfiguration provides configuration,
                    ) {
                        Surface(color = colors.material.background) {
                            Column(
                                modifier = Modifier.then(screenWidthDp?.let { Modifier.width(it.dp) } ?: Modifier)
                                    .verticalScroll(rememberScrollState()).padding(16.dp),
                            ) {
                                DashboardFeatureScreen(
                                    colors = colors,
                                    sessionUserName = "Operator",
                                    state = stateProvider?.invoke() ?: state,
                                    fallbackPhotoTask = null,
                                    onAction = actions::add,
                                    onOpenNotification = onOpenNotification,
                                )
                            }
                        }
                    }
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
