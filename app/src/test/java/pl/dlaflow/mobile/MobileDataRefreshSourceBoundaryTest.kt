package pl.dlaflow.mobile

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MobileDataRefreshSourceBoundaryTest {
    @Test
    fun `returning to the app does not start a foreground refresh loop`() {
        val source = File("src/main/java/pl/dlaflow/mobile/MainActivity.kt").readText()
        val onResume = source.substringAfter("override fun onResume()").substringBefore("override fun onPause()")

        assertFalse(onResume.contains("dataRefreshController.start()"))
        assertFalse(source.contains("dataRefreshIntervalMs"))
    }

    @Test
    fun `a stopped connected activity refreshes all feature data once on resume`() {
        val source = File("src/main/java/pl/dlaflow/mobile/MainActivity.kt").readText()
        val stop = source.substringAfter("override fun onStop()").substringBefore("override fun onActivityResult")
        val resume = source.substringAfter("override fun onResume()").substringBefore("override fun onPause()")
        val refresh = source.substringAfter("private fun refreshAfterReturningToApp").substringBefore("private fun refreshCurrentTab")

        assertTrue(stop.contains("refreshAfterBackground = !isChangingConfigurations"))
        assertTrue(resume.indexOf("refreshAfterBackground = false") in 0 until resume.indexOf("if (shouldRefresh)"))
        assertTrue(resume.contains("if (shouldRefresh) session?.let(::refreshAfterReturningToApp)"))
        listOf(
            "refreshDashboardIfIdle()",
            "ordersCoordinator.refreshOnForeground(token)",
            "productsCoordinator.refreshOnForeground(token)",
            "messagesCoordinator.refreshOnForeground(token)",
            "notificationsCoordinator.refresh(token",
            "photoTasksCoordinator.refresh(token)",
            "refreshConnectedAccount(activeSession)",
        ).forEach { assertTrue(it, refresh.contains(it)) }
    }

    @Test
    fun `tab changes keep cached data and leave refresh to explicit actions`() {
        val source = File("src/main/java/pl/dlaflow/mobile/MainActivity.kt").readText()

        assertTrue(source.contains("ensureOrdersLoaded(showFeedback = false, refreshExisting = false)"))
    }

    @Test
    fun `pull to refresh is owned by the shared scroll container`() {
        val screen = File("src/main/java/pl/dlaflow/mobile/MobileAssistantScreen.kt").readText()
        val activity = File("src/main/java/pl/dlaflow/mobile/MainActivity.kt").readText()

        assertTrue(screen.contains("PullToRefreshBox("))
        assertTrue(screen.contains("onRefresh = onRefreshCurrentTab"))
        assertTrue(screen.contains("val contentScrollState = rememberScrollState()"))
        assertTrue(screen.contains(".verticalScroll(if (mobileOverlayScreen == MobileAssistantOverlayScreen.NONE) contentScrollState else overlayScrollState)"))
        assertTrue(screen.contains("snapshotFlow { contentScrollState.value to contentScrollState.isScrollInProgress }"))
        assertTrue(screen.contains("val latestMessagesState = rememberUpdatedState(messagesState)"))
        assertTrue(screen.contains("latestMessagesState.value"))
        assertTrue(screen.contains("contentScrollState.isScrollInProgress"))
        assertTrue(activity.contains("onRefreshCurrentTab = ::refreshCurrentTab"))
        assertTrue(activity.contains("private fun refreshCurrentTab()"))
    }

    @Test
    fun `refresh hides retained lists behind shared skeleton surfaces`() {
        val screen = File("src/main/java/pl/dlaflow/mobile/MobileAssistantScreen.kt")
            .readText()
            .replace("\r\n", "\n")

        assertTrue(screen.contains("mobileProductsLoading -> ProductListSkeleton(colors)"))
        assertTrue(screen.contains("messagesState.isRefreshing"))
        assertTrue(screen.contains("if (loading) {\n            NotificationPreviewSkeleton(colors)"))
        assertTrue(screen.contains("NotificationPreviewSkeleton(colors)"))
    }
}
