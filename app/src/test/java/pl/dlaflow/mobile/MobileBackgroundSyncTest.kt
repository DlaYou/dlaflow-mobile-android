package pl.dlaflow.mobile

import android.content.Intent
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MobileBackgroundSyncTest {
    @Test
    fun `background sync restarts only for boot and app update events`() {
        assertTrue(shouldScheduleBackgroundSyncForAction(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(shouldScheduleBackgroundSyncForAction(Intent.ACTION_MY_PACKAGE_REPLACED))
        assertFalse(shouldScheduleBackgroundSyncForAction(Intent.ACTION_AIRPLANE_MODE_CHANGED))
        assertFalse(shouldScheduleBackgroundSyncForAction(null))
    }

    @Test
    fun `caller id notification text stays business focused`() {
        val order = MobileCallerIdOrder(
            amount = 129.0,
            currency = "zł",
            delivery = "InPost Paczkomat",
            lastEventAt = "Dziś 14:20",
            orderNumber = "#00000124",
            paymentStatus = "Opłacone",
            productSummary = "Bluza Classic",
            sourceCreatedAt = "2026-07-01T12:00:00Z",
            status = "Do wysyłki",
        )

        assertEquals("#124 · Do wysyłki · 129.0 zł", callerIdNotificationText(order))
        assertEquals("0 · Do wysyłki · 129.0 zł", callerIdNotificationText(order.copy(orderNumber = "0000")))
        assertEquals("ORD-001 · Do wysyłki · 129.0 zł", callerIdNotificationText(order.copy(orderNumber = "ORD-001")))
        assertEquals("Dotknij, aby zobaczyć kartę DlaFlow.", callerIdNotificationText(null))
    }

    @Test
    fun `background dispatch network constraint has required manifest permission`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val dispatchJobService = File("src/main/java/pl/dlaflow/mobile/DlaFlowDispatchJobService.kt").readText()

        assertTrue(dispatchJobService.contains("setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)"))
        assertTrue(manifest.contains("android.permission.ACCESS_NETWORK_STATE"))
    }

    @Test
    fun `panel alert channel exists for urgent notifications`() {
        val notifications = File("src/main/java/pl/dlaflow/mobile/DlaFlowNotifications.kt").readText()

        assertTrue(notifications.contains("panel-alerts"))
        assertTrue(notifications.contains("showPanelAlertNotification"))
    }

    @Test
    fun `background notification shows unread panel count and dedicated small icon`() {
        assertEquals("Sprawdzam nowe sprawy w panelu.", backgroundServiceNotificationText(null))
        assertEquals("Brak nowych spraw w panelu.", backgroundServiceNotificationText(0))
        assertEquals("1 nieprzeczytana sprawa w panelu.", backgroundServiceNotificationText(1))
        assertEquals("3 nieprzeczytane sprawy w panelu.", backgroundServiceNotificationText(3))
        assertEquals("12 nieprzeczytanych spraw w panelu.", backgroundServiceNotificationText(12))
        assertEquals("99 nieprzeczytanych spraw w panelu.", backgroundServiceNotificationText(99))

        val notifications = File("src/main/java/pl/dlaflow/mobile/DlaFlowNotifications.kt").readText()
        assertTrue(notifications.contains("setSmallIcon(R.drawable.ic_notification_dlaflow)"))
        assertTrue(notifications.contains("setLargeIcon(BitmapFactory.decodeResource(context.resources, R.drawable.dlaflow_app_icon))"))

        val smallIcon = File("src/main/res/drawable-nodpi/ic_notification_dlaflow.png").readBytes()
        assertTrue(smallIcon.size > 25)
        assertEquals(6, smallIcon[25].toInt())
    }
}
