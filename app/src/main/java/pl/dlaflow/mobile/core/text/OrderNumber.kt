package pl.dlaflow.mobile.core.text

internal fun displayOrderNumber(value: String, preserveHash: Boolean = false): String {
    val trimmed = value.trim()
    val number = trimmed.removePrefix("#")
    val displayNumber = if (number.isNotEmpty() && number.all { it in '0'..'9' }) {
        number.trimStart('0').ifEmpty { "0" }
    } else {
        number
    }

    return if (preserveHash && trimmed.startsWith('#')) "#$displayNumber" else displayNumber
}
