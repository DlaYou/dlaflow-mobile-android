package pl.dlaflow.mobile.feature.notifications

import pl.dlaflow.mobile.MobileApiClient

internal interface NotificationsGateway {
    fun load(token: String, offset: Int = 0): NotificationsContent
    fun markRead(token: String, notificationIds: List<String>)
}

internal class MobileApiNotificationsGateway(
    private val clientProvider: () -> MobileApiClient,
) : NotificationsGateway {
    override fun load(token: String, offset: Int): NotificationsContent =
        clientProvider().listNotifications(token, NOTIFICATIONS_PAGE_LIMIT, offset).toNotificationsContent()

    override fun markRead(token: String, notificationIds: List<String>) {
        require(notificationIds.isNotEmpty() && notificationIds.size <= NOTIFICATIONS_PAGE_LIMIT)
        clientProvider().markNotificationsRead(token, notificationIds.toList())
    }
}
