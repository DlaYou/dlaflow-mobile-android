package pl.dlaflow.mobile

import android.annotation.SuppressLint
import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.Locale
import pl.dlaflow.mobile.core.text.displayOrderNumber
import pl.dlaflow.mobile.feature.notifications.NotificationDestination
import pl.dlaflow.mobile.feature.notifications.notificationDestinationFor

object DlaFlowDeepLinks {
    const val extraFocusPhotoTaskId = "pl.dlaflow.mobile.FOCUS_PHOTO_TASK_ID"
    const val extraOpenPhotoTasks = "pl.dlaflow.mobile.OPEN_PHOTO_TASKS"
    const val extraOpenOrders = "pl.dlaflow.mobile.OPEN_ORDERS"
    const val extraOpenOrderNumber = "pl.dlaflow.mobile.OPEN_ORDER_NUMBER"
    const val extraOrdersFilter = "pl.dlaflow.mobile.ORDERS_FILTER"
    const val extraOpenProducts = "pl.dlaflow.mobile.OPEN_PRODUCTS"
    const val extraOpenDashboard = "pl.dlaflow.mobile.OPEN_DASHBOARD"
    const val extraOpenSettings = "pl.dlaflow.mobile.OPEN_SETTINGS"
    const val extraOpenMessages = "pl.dlaflow.mobile.OPEN_MESSAGES"
    const val extraOpenAppUpdate = "pl.dlaflow.mobile.OPEN_APP_UPDATE"
    const val extraMessageThreadId = "pl.dlaflow.mobile.MESSAGE_THREAD_ID"
    const val extraSmokePackageCode = "pl.dlaflow.mobile.SMOKE_PACKAGE_CODE"

    fun photoTaskIntent(context: Context, taskId: String? = null): Intent {
        return Intent(context, MainActivity::class.java)
            .putExtra(extraOpenPhotoTasks, true)
            .apply { taskId?.let { putExtra(extraFocusPhotoTaskId, it) } }
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    fun ordersIntent(context: Context, orderNumber: String? = null, filter: String? = null): Intent {
        return Intent(context, MainActivity::class.java)
            .putExtra(extraOpenOrders, true)
            .apply {
                orderNumber?.trim()?.takeIf { it.isNotEmpty() }?.take(200)?.let {
                    putExtra(extraOpenOrderNumber, it)
                }
                filter?.trim()?.uppercase(Locale.ROOT)?.takeIf { it == "OVERDUE" }?.let {
                    putExtra(extraOrdersFilter, it)
                }
            }
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    fun productsIntent(context: Context): Intent {
        return Intent(context, MainActivity::class.java)
            .putExtra(extraOpenProducts, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    fun dashboardIntent(context: Context): Intent {
        return Intent(context, MainActivity::class.java)
            .putExtra(extraOpenDashboard, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    fun settingsIntent(context: Context): Intent {
        return Intent(context, MainActivity::class.java)
            .putExtra(extraOpenSettings, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    fun messagesIntent(context: Context, threadId: String? = null): Intent {
        return Intent(context, MainActivity::class.java)
            .putExtra(extraOpenMessages, true)
            .apply { threadId?.trim()?.takeIf { it.isNotBlank() }?.let { putExtra(extraMessageThreadId, it.take(200)) } }
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    fun appUpdateIntent(context: Context): Intent {
        return Intent(context, MainActivity::class.java)
            .putExtra(extraOpenAppUpdate, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}

object DlaFlowNotifications {
    const val backgroundServiceNotificationId = 2700
    const val photoTaskNotificationId = 2701
    const val callerIdNotificationId = 2702
    const val panelAlertNotificationId = 2703
    const val appUpdateNotificationId = 2704

    private const val photoTaskChannelId = "product-photo-tasks"
    private const val callerIdChannelId = "caller-id"
    private const val backgroundChannelId = "mobile-background-sync"
    private const val panelAlertChannelId = "panel-alerts"
    private const val appUpdateChannelId = "app-updates"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }

        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val photoTaskChannel = NotificationChannel(photoTaskChannelId, "Zdjęcia produktów", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Zadania zdjęciowe wysłane z panelu."
        }
        val callerIdChannel = NotificationChannel(callerIdChannelId, "Caller ID", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Karta klienta podczas połączenia przychodzącego."
        }
        val backgroundChannel = NotificationChannel(backgroundChannelId, "Synchronizacja DlaFlow", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Lekka synchronizacja zadań i powiadomień w tle."
            setShowBadge(false)
        }
        val panelAlertChannel = NotificationChannel(panelAlertChannelId, "Powiadomienia panelu", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Ważne sprawy z panelu DlaFlow."
        }
        val appUpdateChannel = NotificationChannel(appUpdateChannelId, "Aktualizacje aplikacji", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Informacja o nowej wersji aplikacji DlaFlow."
        }

        notificationManager.createNotificationChannel(photoTaskChannel)
        notificationManager.createNotificationChannel(callerIdChannel)
        notificationManager.createNotificationChannel(backgroundChannel)
        notificationManager.createNotificationChannel(panelAlertChannel)
        notificationManager.createNotificationChannel(appUpdateChannel)
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun backgroundServiceNotification(context: Context, unreadPanelCount: Int? = null): Notification {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        return NotificationCompat.Builder(context, backgroundChannelId)
            .setSmallIcon(R.drawable.ic_notification_dlaflow)
            .setLargeIcon(BitmapFactory.decodeResource(context.resources, R.drawable.dlaflow_app_icon))
            .setContentTitle("DlaFlow działa w tle")
            .setContentText(backgroundServiceNotificationText(unreadPanelCount))
            .setContentIntent(PendingIntent.getActivity(context, 2700, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    fun updateBackgroundServiceNotification(context: Context, unreadPanelCount: Int) {
        notifyIfAllowed(context, backgroundServiceNotificationId, backgroundServiceNotification(context, unreadPanelCount))
    }

    fun showPhotoTaskNotification(context: Context, task: MobilePhotoTask) {
        if (!canPostNotifications(context)) {
            return
        }

        val notification = NotificationCompat.Builder(context, photoTaskChannelId)
            .setSmallIcon(R.drawable.ic_notification_dlaflow)
            .setContentTitle("Zrób zdjęcia produktu")
            .setContentText(task.productName)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    task.id.hashCode(),
                    DlaFlowDeepLinks.photoTaskIntent(context, task.id),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()

        notifyIfAllowed(context, photoTaskNotificationId, notification)
    }

    fun showCallerIdNotification(context: Context, lookup: MobileCallerIdLookup) {
        if (!canPostNotifications(context)) {
            return
        }

        val order = lookup.primaryOrder
        val title = lookup.displayName.ifBlank { "Dzwoni klient" }
        val text = callerIdNotificationText(order)

        val notification = NotificationCompat.Builder(context, callerIdChannelId)
            .setSmallIcon(R.drawable.ic_notification_dlaflow)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    lookup.phone.hashCode(),
                    CallerIdActivity.createIntent(context, lookup),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .build()

        notifyIfAllowed(context, callerIdNotificationId, notification)
    }

    fun showPanelAlertNotification(
        context: Context,
        notification: MobileAssistantNotification,
        messageThreadId: String? = null,
    ): Boolean {
        if (!canPostNotifications(context)) {
            return false
        }

        val destination = notificationDestinationFor(
            actionType = notification.mobileAction.type,
            title = notification.title,
            description = notification.description,
            orderNumber = notification.mobileAction.orderNumber,
            filter = notification.mobileAction.filter,
        )
        val appIntent = when (destination) {
            NotificationDestination.Orders -> DlaFlowDeepLinks.ordersIntent(context)
            is NotificationDestination.Order -> DlaFlowDeepLinks.ordersIntent(context, orderNumber = destination.orderNumber)
            NotificationDestination.OverdueOrders -> DlaFlowDeepLinks.ordersIntent(context, filter = "OVERDUE")
            NotificationDestination.Products -> DlaFlowDeepLinks.productsIntent(context)
            NotificationDestination.PhotoTasks -> DlaFlowDeepLinks.photoTaskIntent(context)
            NotificationDestination.Messages -> DlaFlowDeepLinks.messagesIntent(context, messageThreadId)
            NotificationDestination.ContactAdmin -> DlaFlowDeepLinks.settingsIntent(context)
            NotificationDestination.LogsSummary,
            NotificationDestination.Unsupported,
            -> DlaFlowDeepLinks.dashboardIntent(context)
        }

        val notificationText = notification.description
            .lineSequence()
            .firstOrNull()
            .orEmpty()
            .ifBlank { "Masz nową sprawę w panelu." }

        val systemNotification = NotificationCompat.Builder(context, panelAlertChannelId)
            .setSmallIcon(R.drawable.ic_notification_dlaflow)
            .setContentTitle(notification.title.ifBlank { "DlaFlow" })
            .setContentText(notificationText)
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    notification.id.hashCode(),
                    appIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()

        return notifyIfAllowed(context, panelAlertNotificationId(notification.id), systemNotification)
    }

    fun showAppUpdateNotification(context: Context, update: MobileAppUpdate): Boolean {
        if (!canPostNotifications(context)) {
            return false
        }

        val versionName = update.latestVersionName.ifBlank { "nowsza wersja" }
        val systemNotification = NotificationCompat.Builder(context, appUpdateChannelId)
            .setSmallIcon(R.drawable.ic_notification_dlaflow)
            .setContentTitle("Dostępna aktualizacja DlaFlow")
            .setContentText("Wersja $versionName jest gotowa do pobrania.")
            .setContentIntent(
                PendingIntent.getActivity(
                    context,
                    appUpdateNotificationRequestCode(update.latestVersionCode),
                    DlaFlowDeepLinks.appUpdateIntent(context),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .build()

        return notifyIfAllowed(context, appUpdateNotificationId, systemNotification)
    }
}

internal fun isOrdersNotificationAction(actionType: String): Boolean =
    actionType.trim().uppercase(Locale.ROOT) in setOf("OPEN_ORDERS", "OPEN_ORDER", "ORDERS")

internal fun isMessagesNotificationAction(actionType: String): Boolean =
    actionType.trim().uppercase(Locale.ROOT) in setOf("OPEN_MESSAGES", "MESSAGES")

/** Keeps compatibility with older tests and callers that classify legacy rows directly. */
internal fun isLegacyMessagesNotification(actionType: String, title: String, description: String): Boolean =
    notificationDestinationFor(actionType, title, description) == NotificationDestination.Messages

internal fun panelAlertNotificationId(id: String): Int {
    if (id.isBlank()) {
        return DlaFlowNotifications.panelAlertNotificationId
    }

    return DlaFlowNotifications.panelAlertNotificationId + id.hashCode()
}

internal fun appUpdateNotificationRequestCode(versionCode: Int): Int =
    DlaFlowNotifications.appUpdateNotificationId + versionCode.coerceAtLeast(0)

@SuppressLint("MissingPermission")
private fun notifyIfAllowed(context: Context, notificationId: Int, notification: Notification): Boolean {
    if (!DlaFlowNotifications.canPostNotifications(context)) {
        return false
    }

    return runCatching {
        NotificationManagerCompat.from(context).notify(notificationId, notification)
        true
    }.getOrDefault(false)
}

internal fun callerIdNotificationText(order: MobileCallerIdOrder?): String {
    return listOfNotNull(
        order?.orderNumber?.let { displayOrderNumber(it, preserveHash = true) },
        order?.status,
        order?.let { "${it.amount} ${it.currency}" },
    ).joinToString(" · ").ifBlank { "Dotknij, aby zobaczyć kartę DlaFlow." }
}

internal fun backgroundServiceNotificationText(unreadPanelCount: Int?): String {
    if (unreadPanelCount == null) return "Sprawdzam nowe sprawy w panelu."
    val count = unreadPanelCount.coerceAtLeast(0)
    return when {
        count == 0 -> "Brak nowych spraw w panelu."
        count == 1 -> "1 nieprzeczytana sprawa w panelu."
        count % 10 in 2..4 && count % 100 !in 12..14 -> "$count nieprzeczytane sprawy w panelu."
        else -> "$count nieprzeczytanych spraw w panelu."
    }
}
