package pl.dlaflow.mobile

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationLaunchIntentTest {
    @Test
    fun ordersNotificationIntentTargetsOrdersTab() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = DlaFlowDeepLinks.ordersIntent(context)

        assertTrue(intent.getBooleanExtra(DlaFlowDeepLinks.extraOpenOrders, false))
    }

    @Test
    fun customerMessageNotificationIntentTargetsMessagesTab() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = DlaFlowDeepLinks.messagesIntent(context, "thread/42")

        assertTrue(intent.getBooleanExtra(DlaFlowDeepLinks.extraOpenMessages, false))
        assertEquals("thread/42", intent.getStringExtra(DlaFlowDeepLinks.extraMessageThreadId))
    }

    @Test
    fun productNotificationIntentTargetsProductsTab() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = DlaFlowDeepLinks.productsIntent(context)

        assertTrue(intent.getBooleanExtra(DlaFlowDeepLinks.extraOpenProducts, false))
    }

    @Test
    fun photoTaskNotificationsTargetThePhotoScreen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        val listIntent = DlaFlowDeepLinks.photoTaskIntent(context)
        assertTrue(listIntent.getBooleanExtra(DlaFlowDeepLinks.extraOpenPhotoTasks, false))

        val taskIntent = DlaFlowDeepLinks.photoTaskIntent(context, "photo-task-42")
        assertTrue(taskIntent.getBooleanExtra(DlaFlowDeepLinks.extraOpenPhotoTasks, false))
        assertEquals("photo-task-42", taskIntent.getStringExtra(DlaFlowDeepLinks.extraFocusPhotoTaskId))
    }

    @Test
    fun genericNotificationIntentTargetsDashboard() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = DlaFlowDeepLinks.dashboardIntent(context)

        assertTrue(intent.getBooleanExtra(DlaFlowDeepLinks.extraOpenDashboard, false))
    }

    @Test
    fun adminNotificationIntentTargetsSettings() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = DlaFlowDeepLinks.settingsIntent(context)

        assertTrue(intent.getBooleanExtra(DlaFlowDeepLinks.extraOpenSettings, false))
    }

    @Test
    fun appUpdateNotificationIntentTargetsAppUpdateSection() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = DlaFlowDeepLinks.appUpdateIntent(context)

        assertTrue(intent.getBooleanExtra(DlaFlowDeepLinks.extraOpenAppUpdate, false))
    }
}
