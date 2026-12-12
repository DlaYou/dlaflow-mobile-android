package pl.dlaflow.mobile

import java.net.URLEncoder
import java.util.Locale

enum class MobileOrderFilter(val queryValue: String, val label: String) {
    ALL("", "Wszystkie"),
    NEW("new", "Nowe"),
    TO_SHIP("to-ship", "Do wysyłki"),
    OVERDUE("overdue", "Po terminie"),
    PROBLEMS("problems", "Problemy"),
    MESSAGES("messages", "Wiadomości"),
    TRASH("trash", "Kosz"),
}

enum class MobileOrderUiTone {
    BRAND,
    INFO,
    SUCCESS,
    WARNING,
    NEUTRAL,
}

fun buildMobileOrdersQuery(search: String, filter: MobileOrderFilter, offset: Int = 0): String {
    val params = mutableListOf(
        "limit" to "20",
        "offset" to offset.coerceAtLeast(0).toString(),
    )
    val trimmedSearch = search.trim()
    if (trimmedSearch.isNotBlank()) {
        params.add("search" to trimmedSearch)
    }
    if (filter != MobileOrderFilter.ALL) {
        params.add("filter" to filter.queryValue)
    }

    return params.joinToString("&") { (key, value) -> "$key=${encodeMobileOrderQueryValue(value)}" }
}

fun normalizeMobileOrdersNextOffset(value: String?): Int? {
    val trimmed = value?.trim().orEmpty()
    if (trimmed.isBlank() || trimmed.equals("null", ignoreCase = true)) {
        return null
    }

    return trimmed.toIntOrNull()?.takeIf { it >= 0 }
}

fun mobileOrderStatusLabel(status: String): String {
    val trimmedStatus = status.trim()
    return trimmedStatus.ifBlank { "Bez statusu" }
}

fun mobileOrderUiTone(tone: String): MobileOrderUiTone {
    return when (tone.trim().lowercase(Locale.ROOT)) {
        "brand" -> MobileOrderUiTone.BRAND
        "info" -> MobileOrderUiTone.INFO
        "success" -> MobileOrderUiTone.SUCCESS
        "warning" -> MobileOrderUiTone.WARNING
        else -> MobileOrderUiTone.NEUTRAL
    }
}

private fun encodeMobileOrderQueryValue(value: String): String {
    return URLEncoder.encode(value, Charsets.UTF_8.name())
}
