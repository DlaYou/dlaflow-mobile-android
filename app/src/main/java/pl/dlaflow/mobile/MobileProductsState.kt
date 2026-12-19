package pl.dlaflow.mobile

import java.net.URLEncoder
import java.util.Locale

const val MOBILE_PRODUCT_QUICK_EDIT_MAX_PRICE = 10_000_000.0
const val MOBILE_PRODUCT_QUICK_EDIT_MAX_STOCK = 10_000_000

private const val MOBILE_PRODUCTS_PAGE_SIZE = 20

enum class MobileProductSort(val orderBy: String, val direction: String, val label: String) {
    DEFAULT("id", "asc", "Domyślnie"),
    NAME_ASC("name", "asc", "Nazwa A–Z"),
    NAME_DESC("name", "desc", "Nazwa Z–A"),
    PRICE_ASC("price", "asc", "Cena od najniższej"),
    PRICE_DESC("price", "desc", "Cena od najwyższej"),
    STOCK_ASC("stock", "asc", "Stan od najniższego"),
    STOCK_DESC("stock", "desc", "Stan od najwyższego");

    val usesIdCursor get() = orderBy == "id"
    val canChangeAfterQuickEdit get() = orderBy == "price" || orderBy == "stock"
}

fun buildMobileProductsQuery(
    search: String,
    filter: MobileProductFilter,
    cursor: String? = null,
    sort: MobileProductSort = MobileProductSort.DEFAULT,
): String {
    val params = mutableListOf(
        "limit" to MOBILE_PRODUCTS_PAGE_SIZE.toString(),
        "countMode" to if (sort.usesIdCursor) "window" else "exact",
        "sort" to sort.orderBy,
        "direction" to sort.direction,
    )
    val trimmedSearch = search.trim()
    if (trimmedSearch.isNotBlank()) {
        params.add("search" to trimmedSearch)
    }
    when (filter) {
        MobileProductFilter.ALL -> Unit
        MobileProductFilter.LOW_STOCK -> params.add("stockState" to filter.queryValue)
        MobileProductFilter.NO_IMAGE -> params.add("noImage" to "true")
        MobileProductFilter.HAS_VARIANTS -> params.add("hasVariants" to "true")
    }
    if (sort.usesIdCursor) {
        cursor?.trim()?.takeIf { it.isNotBlank() }?.let { params.add("cursor" to it) }
    } else {
        val offset = mobileProductsOffset(cursor)
        if (offset > 0) params.add("offset" to offset.toString())
    }

    return params.joinToString("&") { (key, value) -> "$key=${encodeQueryValue(value)}" }
}

internal fun nextMobileProductsPage(
    sort: MobileProductSort,
    currentPage: String?,
    itemCount: Int,
    total: Int,
    serverCursor: String?,
): String? {
    if (sort.usesIdCursor) return normalizeMobileProductsCursor(serverCursor)

    val offset = mobileProductsOffset(currentPage)
    return if (itemCount > 0 && itemCount < total - offset) (offset + itemCount).toString() else null
}

private fun mobileProductsOffset(page: String?): Int =
    page?.toIntOrNull()?.coerceAtLeast(0) ?: 0

data class MobileProductEditDecision(
    val allowed: Boolean,
    val reason: String,
)

fun canQuickEditProduct(product: MobileProduct, field: MobileProductQuickEditField): MobileProductEditDecision {
    if (product.variantCount > 0) {
        return MobileProductEditDecision(
            allowed = false,
            reason = "Wariantowy produkt edytuj na poziomie wariantu.",
        )
    }

    val fieldEditable = when (field) {
        MobileProductQuickEditField.GROSS_PRICE -> product.editableFields.grossPrice
        MobileProductQuickEditField.STOCK -> product.editableFields.stock
    }
    if (!fieldEditable) {
        return MobileProductEditDecision(
            allowed = false,
            reason = "Brak uprawnienia do edycji tego pola.",
        )
    }

    return MobileProductEditDecision(allowed = true, reason = "")
}

fun replaceMobileProduct(products: List<MobileProduct>, updated: MobileProduct): List<MobileProduct> {
    return products.map { product ->
        if (product.id == updated.id) updated else product
    }
}

fun replaceMobileVariant(
    variants: Map<String, List<MobileProductVariant>>,
    updated: MobileProductVariant,
): Map<String, List<MobileProductVariant>> {
    return variants.mapValues { (productId, productVariants) ->
        if (productId != updated.productId) {
            productVariants
        } else {
            productVariants.map { variant ->
                if (variant.id == updated.id) updated else variant
            }
        }
    }
}

fun quickEditValueAsBodyNumber(fieldIsStock: Boolean, value: Double): Any {
    if (fieldIsStock) {
        if (!value.isFinite() || value < 0.0 || value > MOBILE_PRODUCT_QUICK_EDIT_MAX_STOCK.toDouble() || value % 1.0 != 0.0) {
            throw IllegalArgumentException("Stock value must be a non-negative integer.")
        }

        return value.toInt()
    }

    if (!value.isFinite() || value < 0.0 || value > MOBILE_PRODUCT_QUICK_EDIT_MAX_PRICE) {
        throw IllegalArgumentException("Price value must be a finite non-negative number.")
    }

    return value
}

fun normalizeMobileProductsCursor(value: String?): String? {
    val trimmed = value?.trim().orEmpty()
    return trimmed.takeUnless { it.isBlank() || it.equals("null", ignoreCase = true) }
}

fun mobileProductStatusLabel(status: String, lowStock: Boolean): String? {
    val trimmedStatus = status.trim()
    val normalized = trimmedStatus.lowercase(Locale.ROOT)
    if (normalized.isBlank()) {
        return if (lowStock) "Niski stan" else null
    }

    return when (normalized) {
        "brak stanu", "out_of_stock", "out-of-stock" -> "Brak stanu"
        "niski stan", "low_stock", "low-stock" -> "Niski stan"
        "active", "published", "aktywny" -> "Aktywny"
        "draft", "roboczy" -> "Roboczy"
        "inactive", "disabled", "archived", "nieaktywny" -> "Nieaktywny"
        else -> trimmedStatus.replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
}

fun mobileVariantThumbnailUrl(variant: MobileProductVariant, product: MobileProduct): String {
    return variant.thumbnailUrl
        .ifBlank { variant.image }
        .ifBlank { product.thumbnailUrl }
        .ifBlank { product.image }
}

private fun encodeQueryValue(value: String): String {
    return URLEncoder.encode(value, Charsets.UTF_8.name())
}
