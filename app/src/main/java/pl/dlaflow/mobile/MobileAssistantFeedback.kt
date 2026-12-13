package pl.dlaflow.mobile

import pl.dlaflow.mobile.feature.dashboard.DashboardFeedback
import pl.dlaflow.mobile.feature.orders.OrdersFeedback
import pl.dlaflow.mobile.feature.products.ProductsFeedback

internal fun DashboardFeedback.toAssistantStatusMessage(): String = when (this) {
    DashboardFeedback.REFRESHING,
    DashboardFeedback.REFRESHED,
    -> ""
    DashboardFeedback.LOAD_FAILED -> "Nie udało się pobrać pulpitu."
}

internal fun OrdersFeedback.toAssistantStatusMessage(): String = when (this) {
    OrdersFeedback.LIST_LOADING,
    OrdersFeedback.LIST_READY,
    OrdersFeedback.LIST_EMPTY,
    OrdersFeedback.DETAIL_LOADING,
    OrdersFeedback.DETAIL_READY,
    OrdersFeedback.DETAIL_CLOSED,
    -> ""
    OrdersFeedback.LOAD_FAILED -> "Nie udało się pobrać zamówień."
}

internal fun ProductsFeedback.toAssistantStatusMessage(): String = when (this) {
    ProductsFeedback.LIST_LOADING,
    ProductsFeedback.LIST_READY,
    ProductsFeedback.LIST_EMPTY,
    ProductsFeedback.VARIANTS_LOADING,
    ProductsFeedback.VARIANTS_READY,
    -> ""
    ProductsFeedback.QUICK_EDIT_SAVING -> "Zapisuję zmianę..."
    ProductsFeedback.QUICK_EDIT_SAVED -> "Produkt zaktualizowany."
    ProductsFeedback.LOAD_FAILED -> "Nie udało się wykonać operacji na produktach."
}
