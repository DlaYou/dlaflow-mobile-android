package pl.dlaflow.mobile.feature.dashboard

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardSourceBoundaryTest {
    @Test
    fun `shared kpi tile supports an accessible click action`() {
        val source = File("src/main/java/pl/dlaflow/mobile/core/designsystem/DlaFlowComponents.kt").readText()

        assertTrue(source.contains("onClick: (() -> Unit)? = null"))
        assertTrue(source.contains("clickable(role = Role.Button, onClick = onClick)"))
    }

    @Test
    fun `dashboard kpi grid forwards all destinations`() {
        val dashboard = File("src/main/java/pl/dlaflow/mobile/feature/dashboard/DashboardScreen.kt").readText()

        listOf("NEW_ORDERS", "TO_SHIP", "OVERDUE", "MESSAGES").forEach { destination ->
            assertTrue(dashboard.contains("MobileKpiDestination.$destination"))
        }
    }

    @Test
    fun `host routes messages destination to the messages tab`() {
        val host = File("src/main/java/pl/dlaflow/mobile/MainActivity.kt").readText()

        assertTrue(host.contains("if (destination == MobileKpiDestination.MESSAGES)"))
        assertTrue(host.contains("selectedTab = MobileAssistantTab.MESSAGES"))
    }
}
