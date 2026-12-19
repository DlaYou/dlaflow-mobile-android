package pl.dlaflow.mobile

import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.net.URL
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.UUID
import pl.dlaflow.mobile.core.network.MobileApiException

private const val DEFAULT_MOBILE_MEDIA_MAX_BYTES = 8 * 1024 * 1024
internal const val MOBILE_PHOTO_UPLOAD_MAX_BYTES = 50L * 1024L * 1024L
internal const val MOBILE_PHOTO_UPLOAD_TIMEOUT_MS = 30_000
private const val MOBILE_MESSAGE_BODY_MAX_CHARS = 20_000
private const val MOBILE_MESSAGE_REPLY_BODY_MAX_CHARS = 2_000
private const val MOBILE_MESSAGE_SEARCH_MAX_CHARS = 120
private const val MOBILE_MESSAGE_REQUEST_ID_MAX_CHARS = 120
private const val MOBILE_MESSAGE_CURSOR_MAX_CHARS = 512
private const val MOBILE_MESSAGE_ID_MAX_CHARS = 200
private const val MOBILE_MESSAGE_OFFER_ID_MAX_CHARS = 128
private const val MOBILE_MESSAGE_OFFER_TITLE_MAX_CHARS = 500
private const val MOBILE_MESSAGE_OFFER_SKU_MAX_CHARS = 128
private const val MOBILE_MESSAGE_SUBJECT_MAX_CHARS = 240
private const val MOBILE_MESSAGE_TEXT_MAX_CHARS = 120
private const val MOBILE_MESSAGE_AUTHOR_MAX_CHARS = 120
private const val MOBILE_MESSAGE_FILENAME_MAX_CHARS = 240
private val mobileAvatarPath = Regex(
    "/api/mobile/me/avatar/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}\\.(?:webp|avif)",
)
private val MOBILE_MESSAGE_CHANNELS = setOf("all", "marketplace", "store", "email", "social")

private fun JSONObject.optNullableInt(key: String): Int? = if (has(key) && !isNull(key)) optInt(key) else null

private fun JSONObject.optNullableDouble(key: String): Double? = if (has(key) && !isNull(key)) optDouble(key) else null

internal class MobilePhotoUploadSource(
    val byteCount: Long,
    val openStream: () -> InputStream,
)

data class MobileSession(
    val deviceId: String,
    val deviceName: String,
    val tenantName: String,
    val token: String,
    val userEmail: String,
    val avatarUrl: String = "",
)

internal data class MobileMediaResponse(
    val bytes: ByteArray?,
    val etag: String?,
    val maxAgeMillis: Long?,
    val notModified: Boolean,
)

data class MobilePhotoTask(
    val id: String,
    val productName: String,
    val productSku: String,
    val status: String,
    val mediaCount: Int,
    val maxPhotos: Int,
    val expiresAt: String,
    val media: List<MobilePhotoTaskMedia> = emptyList(),
)

data class MobilePhotoTaskMedia(
    val id: String,
    val filename: String,
    val status: String,
    val progress: Int,
    val previewUrl: String?,
    val url: String?,
    val errorCode: String?,
)

data class MobilePhotoTaskDispatch(
    val pendingOpenTask: MobilePhotoTask?,
)

enum class MobileProductFilter(val queryValue: String, val label: String) {
    ALL("", "Wszystkie"),
    LOW_STOCK("low-stock", "Niski stan"),
    NO_IMAGE("noImage", "Bez zdjęć"),
    HAS_VARIANTS("hasVariants", "Warianty"),
}

data class MobileProductEditableFields(
    val grossPrice: Boolean,
    val stock: Boolean,
)

data class MobileProduct(
    val id: String,
    val name: String,
    val sku: String,
    val ean: String,
    val image: String,
    val thumbnailUrl: String,
    val media: List<String> = emptyList(),
    val grossPrice: Double,
    val stock: Int,
    val status: String,
    val currency: String,
    val variantCount: Int,
    val lowStock: Boolean,
    val editableFields: MobileProductEditableFields,
)

data class MobileProductVariantEditableFields(
    val price: Boolean,
    val stock: Boolean,
)

data class MobileProductVariant(
    val id: String,
    val productId: String,
    val name: String,
    val sku: String,
    val ean: String,
    val image: String,
    val thumbnailUrl: String,
    val media: List<String> = emptyList(),
    val price: Double,
    val stock: Int,
    val status: String,
    val editableFields: MobileProductVariantEditableFields,
)

data class MobileProductsPage(
    val data: List<MobileProduct>,
    val nextCursor: String?,
    val total: Int,
    val canEdit: Boolean,
)

data class MobileOrderBadges(
    val documents: Int,
    val messages: Int,
    val shipments: Int,
)

data class MobileOrderListProduct(
    val image: String,
    val name: String,
    val quantity: Int,
    val sku: String,
)

data class MobileOrderListItem(
    val amount: Double,
    val badges: MobileOrderBadges,
    val channel: String,
    val createdAt: String,
    val shippingDeadlineAt: String = "",
    val shipmentStatus: String = "",
    val shipmentStage: String = "",
    val shippedAt: String = "",
    val deliveredAt: String = "",
    val currency: String,
    val customer: String,
    val email: String,
    val externalId: String,
    val id: String,
    val itemCount: Int,
    val orderNumber: String,
    val paymentStatus: String,
    val paymentTone: String,
    val phone: String,
    val productSummary: String,
    val shippingMethod: String,
    val status: String,
    val statusTone: String,
    val statusColor: String = "",
    val thumbnailUrl: String,
    val updatedAt: String,
    val productNames: List<String> = emptyList(),
    val productItems: List<MobileOrderListProduct> = emptyList(),
)

data class MobileOrdersPage(
    val data: List<MobileOrderListItem>,
    val count: Int,
    val limit: Int,
    val nextOffset: Int?,
    val offset: Int,
    val total: Int,
    val supportsTrash: Boolean = false,
    val filterCounts: MobileOrderFilterCounts? = null,
)

data class MobileOrderFilterCounts(
    val all: Int,
    val new: Int,
    val toShip: Int,
    val overdue: Int,
)

data class MobileOrderCustomer(
    val email: String,
    val name: String,
    val nick: String,
    val phone: String,
)

data class MobileOrderAddress(
    val city: String,
    val company: String,
    val country: String,
    val name: String,
    val phone: String,
    val pointName: String,
    val postalCode: String,
    val street: String,
)

data class MobileOrderDelivery(
    val address: MobileOrderAddress,
    val method: String,
)

data class MobileOrderPayment(
    val currency: String,
    val dueAmount: Double,
    val method: String,
    val paidAmount: Double,
    val status: String,
    val tone: String,
    val totalAmount: Double,
)

data class MobileOrderItem(
    val currency: String,
    val ean: String,
    val id: String,
    val image: String,
    val lineTotal: Double,
    val name: String,
    val offerId: String,
    val productId: String,
    val quantity: Int,
    val sku: String,
    val unitPrice: Double,
    val variantId: String,
)

data class MobileOrderShipment(
    val carrier: String,
    val createdAt: String,
    val id: String,
    val labelReady: Boolean,
    val status: String,
    val trackingNumber: String,
    val trackingUrl: String,
    val shippedAt: String = "",
    val deliveredAt: String = "",
    val stage: String = "",
)

data class MobilePackageScanOrder(
    val amount: Double,
    val channel: String,
    val currency: String,
    val customer: String,
    val id: String,
    val orderNumber: String,
    val paymentStatus: String,
    val phone: String,
    val productSummary: String,
    val status: String,
)

data class MobilePackageScanShipment(
    val carrier: String,
    val id: String,
    val labelReady: Boolean,
    val status: String,
    val trackingNumber: String,
    val trackingUrl: String,
)

data class MobilePackageScanLookupResult(
    val matched: Boolean,
    val ambiguous: Boolean = false,
    val scannedCode: String,
    val matchType: String,
    val message: String,
    val order: MobilePackageScanOrder?,
    val shipment: MobilePackageScanShipment?,
)

data class MobileOrderDocument(
    val id: String,
    val issuedAt: String,
    val number: String,
    val status: String,
    val type: String,
    val documentKind: String = "",
    val hasPdf: Boolean? = null,
)

data class MobileOrderMessage(
    val author: String,
    val body: String,
    val direction: String,
    val id: String,
    val messageAt: String,
    val source: String,
    val status: String,
    val threadId: String = "",
)

data class MobileOrderStatusHistory(
    val changedAt: String,
    val source: String,
    val status: String,
)

data class MobileOrderDetail(
    val amount: Double,
    val billingAddress: MobileOrderAddress,
    val channel: String,
    val createdAt: String,
    val shippingDeadlineAt: String = "",
    val currency: String,
    val customer: MobileOrderCustomer,
    val delivery: MobileOrderDelivery,
    val documents: List<MobileOrderDocument>,
    val externalId: String,
    val id: String,
    val itemCount: Int,
    val items: List<MobileOrderItem>,
    val messages: List<MobileOrderMessage>,
    val internalNotes: List<MobileOrderMessage>,
    val orderNumber: String,
    val payment: MobileOrderPayment,
    val productSummary: String,
    val shipments: List<MobileOrderShipment>,
    val status: String,
    val statusHistory: List<MobileOrderStatusHistory>,
    val statusTone: String,
    val statusColor: String = "",
    val updatedAt: String,
    val inTrash: Boolean = false,
    val canChangeFolder: Boolean = false,
    val folderOrderId: String = "",
)

enum class MobileProductQuickEditField {
    GROSS_PRICE,
    STOCK,
}

enum class MobileVariantQuickEditField {
    PRICE,
    STOCK,
}

data class MobileAssistantKpis(
    val newOrders: Int,
    val toShip: Int,
    val overdueOrProblems: Int,
    val messages: Int,
)

data class MobileNotificationAction(
    val type: String,
    val label: String,
    val orderNumber: String? = null,
    val filter: String? = null,
)

data class MobileAssistantNotification(
    val id: String,
    val title: String,
    val description: String,
    val tone: String,
    val source: String,
    val account: String,
    val occurredAt: String,
    val readAt: String?,
    val mobileAction: MobileNotificationAction,
)

data class MobileNotificationSummary(
    val unreadCount: Int,
    val unreadAttentionCount: Int,
)

data class MobileNotificationsPage(
    val attentionCount: Int,
    val unreadAttentionCount: Int,
    val unreadCount: Int,
    val notifications: List<MobileAssistantNotification>,
    val nextOffset: Int? = null,
)

data class MobileAssistantTrendPoint(
    val date: String,
    val orders: Int,
    val revenue: Double,
)

data class MobileAssistantCallerIdStatus(
    val enabled: Boolean,
    val label: String,
)

data class MobileAssistantPhotoTask(
    val id: String,
    val productName: String,
    val productSku: String,
    val productImage: String,
    val status: String,
    val mediaCount: Int,
    val maxPhotos: Int,
    val expiresAt: String,
)

data class MobileAssistantDashboard(
    val userName: String,
    val tenantName: String,
    val todayRevenue: Double,
    val revenueChangePercent: Double,
    val kpis: MobileAssistantKpis,
    val notificationSummary: MobileNotificationSummary,
    val notifications: List<MobileAssistantNotification>,
    val activePhotoTask: MobileAssistantPhotoTask?,
    val callerIdStatus: MobileAssistantCallerIdStatus,
    val trend: List<MobileAssistantTrendPoint>,
    val generatedAt: String,
)

enum class NotificationBadgeState {
    NONE,
    NORMAL,
    ATTENTION,
}

fun notificationBadgeState(unreadCount: Int, unreadAttentionCount: Int): NotificationBadgeState = when {
    unreadAttentionCount > 0 -> NotificationBadgeState.ATTENTION
    unreadCount > 0 -> NotificationBadgeState.NORMAL
    else -> NotificationBadgeState.NONE
}

fun shouldShowNativePanelNotification(tone: String, actionType: String): Boolean {
    // Kept for source/backward compatibility with older callers. Eligibility is
    // decided by category preferences in MobileNotificationPreferences.
    return true
}

fun parseMobilePackageScanLookupResult(data: JSONObject): MobilePackageScanLookupResult {
    val order = data.optJSONObject("order")?.let {
        MobilePackageScanOrder(
            amount = it.optDouble("amount", 0.0),
            channel = it.optString("channel", ""),
            currency = it.optString("currency", "PLN"),
            customer = it.optString("customer", ""),
            id = it.optString("id", ""),
            orderNumber = it.optString("orderNumber", ""),
            paymentStatus = it.optString("paymentStatus", ""),
            phone = it.optString("phone", ""),
            productSummary = it.optString("productSummary", ""),
            status = it.optString("status", ""),
        )
    }
    val shipment = data.optJSONObject("shipment")?.let {
        MobilePackageScanShipment(
            carrier = it.optString("carrier", ""),
            id = it.optString("id", ""),
            labelReady = it.optBoolean("labelReady", false),
            status = it.optString("status", ""),
            trackingNumber = it.optString("trackingNumber", ""),
            trackingUrl = it.optString("trackingUrl", ""),
        )
    }

    return MobilePackageScanLookupResult(
        matched = data.optBoolean("matched", false),
        ambiguous = data.optBoolean("ambiguous", false),
        scannedCode = data.optString("scannedCode", ""),
        matchType = data.optString("matchType", ""),
        message = data.optString("message", ""),
        order = order,
        shipment = shipment,
    )
}

data class MobileCallerIdOrder(
    val amount: Double,
    val currency: String,
    val delivery: String,
    val lastEventAt: String,
    val orderNumber: String,
    val paymentStatus: String,
    val productSummary: String,
    val sourceCreatedAt: String,
    val status: String,
)

data class MobileCallerIdLookup(
    val displayName: String,
    val orderCount: Int,
    val phone: String,
    val primaryOrder: MobileCallerIdOrder?,
)

data class MobileMessageBuyer(
    val name: String,
    val login: String,
    val email: String = "",
)

data class MobileMessagePreview(
    val body: String,
    val direction: String,
    val messageAt: String,
)

data class MobileMessageOrderLink(
    val id: String,
    val orderId: String,
    val amount: Double? = null,
    val currency: String = "",
    val createdAt: String = "",
    val status: String = "",
)

data class MobileMessageRelatedOffer(
    val offerId: String,
    val title: String,
    val sku: String,
    val image: String?,
)

data class MobileMessageThread(
    val id: String,
    val providerId: String,
    val integrationId: String,
    val buyer: MobileMessageBuyer,
    val subject: String,
    val lastMessage: MobileMessagePreview?,
    val lastMessageAt: String,
    val messageCount: Int,
    val orderLink: MobileMessageOrderLink?,
    val readAt: String?,
    val status: String,
)

data class MobileMessagesPage(
    val items: List<MobileMessageThread>,
    val total: Int,
    val nextCursor: String?,
    val unreadCount: Int,
    val knownThreads: List<MobileMessageReadSnapshot>? = null,
)

data class MobileMessageReadSnapshot(val id: String, val readAt: String?, val status: String)

data class MobileMessageAttachment(
    val id: String,
    val filename: String,
    val contentType: String,
    val size: Long,
    val status: String,
    val url: String,
)

data class MobileMessage(
    val id: String,
    val author: String,
    val direction: String,
    val body: String,
    val messageAt: String,
    val status: String,
    val attachments: List<MobileMessageAttachment>,
)

data class MobileMessageCustomerContext(
    val activeConversationCount: Int,
    val customerSince: String,
    val currency: String,
    val orderCount: Int,
    val totalOrderAmount: Double,
)

data class MobileMessageThreadDetail(
    val id: String,
    val providerId: String,
    val integrationId: String,
    val buyer: MobileMessageBuyer,
    val subject: String,
    val lastMessageAt: String,
    val readAt: String?,
    val status: String,
    val orderLink: MobileMessageOrderLink?,
    val customerContext: MobileMessageCustomerContext?,
    val messages: List<MobileMessage>,
    val total: Int,
    val nextCursor: String?,
    val relatedOffer: MobileMessageRelatedOffer? = null,
)

data class MobileMessagesReadAllResult(val readCount: Int, val failedCount: Int, val readAt: String?, val unreadCount: Int)
data class MobileMessagesReadAllOperation(val operationId: String, val status: String, val result: MobileMessagesReadAllResult? = null)

data class MobileMessageOperation(
    val operationId: String,
    val messageId: String?,
    val queued: Boolean,
    val duplicate: Boolean,
    val status: String,
    val readAt: String? = null,
)

class MobileApiClient(
    private val baseUrl: String,
    private val requestSigner: MobileRequestSigner? = null,
    private val deviceIdProvider: () -> String = { "" },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val nonceFactory: () -> String = { UUID.randomUUID().toString() },
    private val appVersionCode: Int = BuildConfig.VERSION_CODE,
    private val appVersionName: String = BuildConfig.VERSION_NAME,
    private val mobileMediaMaxBytes: Int = DEFAULT_MOBILE_MEDIA_MAX_BYTES,
) {
    init {
        require(mobileMediaMaxBytes > 0) { "Mobile media byte limit must be positive." }
    }

    fun getMobileMedia(token: String, pathWithQuery: String): ByteArray? {
        return getMobileMediaResponse(token, pathWithQuery)?.bytes
    }

    internal fun getMobileMediaResponse(
        token: String,
        pathWithQuery: String,
        ifNoneMatch: String? = null,
    ): MobileMediaResponse? {
        val canonicalPath = resolveMobileMediaPath(baseUrl, pathWithQuery) ?: return null

        val connection = openConnection(canonicalPath)
        connection.instanceFollowRedirects = false
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "image/*")
        ifNoneMatch?.takeIf { it.isNotBlank() && '\r' !in it && '\n' !in it }?.let { etag ->
            connection.setRequestProperty("If-None-Match", etag)
        }
        applyAuthorizationAndSignature(
            connection = connection,
            method = "GET",
            path = canonicalPath,
            token = token,
            bodyBytes = ByteArray(0),
        )

        return try {
            val status = connection.responseCode
            val etag = connection.getHeaderField("ETag")?.takeIf { it.isNotBlank() }
            val maxAgeMillis = parseMobileMediaMaxAgeMillis(connection.getHeaderField("Cache-Control"))
            if (status == HttpURLConnection.HTTP_NOT_MODIFIED) {
                MobileMediaResponse(
                    bytes = null,
                    etag = etag,
                    maxAgeMillis = maxAgeMillis,
                    notModified = true,
                )
            } else if (status !in 200..299) {
                connection.errorStream?.use { Unit }
                null
            } else if (connection.contentLengthLong > mobileMediaMaxBytes.toLong()) {
                null
            } else {
                MobileMediaResponse(
                    bytes = connection.inputStream.use { input ->
                        readMobileMediaWithinLimit(input, mobileMediaMaxBytes)
                    },
                    etag = etag,
                    maxAgeMillis = maxAgeMillis,
                    notModified = false,
                )
            }
        } finally {
            connection.disconnect()
        }
    }

    internal fun getOrderDocumentPdf(token: String, orderNumber: String, documentId: String): ByteArray? {
        if (orderNumber.isBlank() || documentId.isBlank()) return null
        val path = "/api/mobile/orders/${encodePathSegment(orderNumber)}/documents/${encodePathSegment(documentId)}/pdf"
        val connection = openConnection(path)
        try {
            connection.instanceFollowRedirects = false
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/pdf")
            applyAuthorizationAndSignature(connection, "GET", path, token, ByteArray(0))
            val maxBytes = 16 * 1024 * 1024
            if (connection.responseCode != HttpURLConnection.HTTP_OK ||
                !connection.contentType.orEmpty().substringBefore(';').trim().equals("application/pdf", ignoreCase = true) ||
                connection.contentLengthLong > maxBytes
            ) return null
            return connection.inputStream.use { readMobileMediaWithinLimit(it, maxBytes) }
        } finally {
            connection.disconnect()
        }
    }

    fun completePairing(pairingCode: String, deviceName: String): MobileSession {
        val body = JSONObject()
            .put("deviceName", deviceName)
            .put("pairingCode", pairingCode)
            .put("platform", "ANDROID")
            .put("appVersionCode", appVersionCode)
            .put("appVersionName", appVersionName)
        requestSigner?.publicKeySpkiBase64()
            ?.takeIf { it.isNotBlank() }
            ?.let { publicKey -> body.put("requestSigningPublicKey", publicKey) }

        val response = postJson(
            path = "/api/mobile/devices/pair/complete",
            body = body,
            token = null,
        )
        val data = response.getJSONObject("data")
        val device = data.getJSONObject("device")
        val deviceId = device.getString("id")
        val token = data.getString("token")
        val me = getJson("/api/mobile/me", token, deviceIdOverride = deviceId).getJSONObject("data")
        val user = me.getJSONObject("user")

        return MobileSession(
            deviceId = deviceId,
            deviceName = device.optString("name", "Telefon"),
            tenantName = me.getJSONObject("tenant").optString("name", ""),
            token = token,
            userEmail = user.optString("email", ""),
            avatarUrl = user.optString("avatarUrl").takeIf(mobileAvatarPath::matches).orEmpty(),
        )
    }

    fun verifySession(token: String): MobileSession {
        val data = getJson("/api/mobile/me", token).getJSONObject("data")
        val device = data.getJSONObject("device")
        val user = data.getJSONObject("user")

        return MobileSession(
            deviceId = device.getString("id"),
            deviceName = device.optString("name", "Telefon"),
            tenantName = data.getJSONObject("tenant").optString("name", ""),
            token = token,
            userEmail = user.optString("email", ""),
            avatarUrl = user.optString("avatarUrl").takeIf(mobileAvatarPath::matches).orEmpty(),
        )
    }

    fun updatePushInstallation(token: String, deviceId: String, installationId: String) {
        putJson(
            path = "/api/mobile/devices/${encodeQueryValue(deviceId)}/push-installation",
            body = JSONObject()
                .put("installationId", installationId)
                .put("appVersionCode", appVersionCode)
                .put("appVersionName", appVersionName),
            token = token,
        )
    }

    fun renameCurrentDevice(token: String, deviceName: String): String =
        patchJson("/api/mobile/me/device", JSONObject().put("deviceName", deviceName), token)
            .getJSONObject("data")
            .getJSONObject("device")
            .getString("name")

    fun revokeCurrentDevice(token: String) {
        postEmptyJson("/api/mobile/me/revoke", token)
    }

    fun listActivePhotoTasks(token: String): List<MobilePhotoTask> {
        val data = getJson("/api/mobile/photo-tasks/active", token).getJSONArray("data")
        val tasks = mutableListOf<MobilePhotoTask>()

        for (index in 0 until data.length()) {
            tasks.add(parsePhotoTask(data.getJSONObject(index)))
        }

        return tasks
    }

    fun getPhotoTaskDispatch(token: String): MobilePhotoTaskDispatch {
        val data = getJson("/api/mobile/photo-tasks/dispatch", token).getJSONObject("data")
        val pendingTask = data.optJSONObject("pendingOpenTask")?.let { parsePhotoTask(it) }

        return MobilePhotoTaskDispatch(pendingOpenTask = pendingTask)
    }

    fun getPhotoTask(token: String, taskId: String): MobilePhotoTask {
        val safeTaskId = taskId.trim()
        require(safeTaskId.isNotBlank()) { "Photo task ID must not be blank." }
        val response = getJson(
            "/api/mobile/photo-tasks/${encodePathSegment(safeTaskId)}",
            token,
        )
        return parsePhotoTask(response.getJSONObject("data"))
    }

    fun getAssistantDashboard(token: String): MobileAssistantDashboard {
        val data = getJson("/api/mobile/assistant/dashboard", token).getJSONObject("data")

        return parseAssistantDashboard(data)
    }

    fun listNotifications(token: String, limit: Int = 20, offset: Int = 0): MobileNotificationsPage {
        val query = "limit=${limit.coerceIn(1, 20)}" + if (offset > 0) "&offset=$offset" else ""
        val response = getJson("/api/mobile/notifications?$query", token)

        return parseMobileNotificationsPage(response.getJSONObject("data"))
    }

    fun markNotificationsRead(token: String, notificationIds: List<String>) {
        val body = JSONObject().put("notificationIds", org.json.JSONArray(notificationIds))

        postJson("/api/mobile/notifications/read", body, token)
    }

    fun listMessages(
        token: String,
        search: String,
        channel: String,
        unreadOnly: Boolean,
        cursor: String?,
        limit: Int,
        knownThreadIds: List<String> = emptyList(),
    ): MobileMessagesPage {
        require(channel in MOBILE_MESSAGE_CHANNELS) { "Unsupported message channel." }
        require(knownThreadIds.size <= 100) { "Message read snapshot request exceeds its limit." }
        val safeKnownThreadIds = knownThreadIds.map(::requireMobileMessageSyncId).distinct()
        val params = mutableListOf("limit=${limit.coerceIn(1, 20)}")
        if (channel != "all") params += "channel=${encodeQueryValue(channel)}"
        search.trim().takeIf { it.isNotBlank() }?.let { params += "search=${encodeQueryValue(it.take(MOBILE_MESSAGE_SEARCH_MAX_CHARS))}" }
        cursor?.trim()?.takeIf { it.isNotBlank() }?.let { params += "cursor=${encodeQueryValue(it.take(MOBILE_MESSAGE_CURSOR_MAX_CHARS))}" }
        params += "unreadOnly=$unreadOnly"
        if (safeKnownThreadIds.isNotEmpty()) params += "knownThreadIds=${encodeQueryValue(safeKnownThreadIds.joinToString(","))}"

        val data = getJson("/api/mobile/messages?${params.joinToString("&")}", token).getJSONObject("data")
        val itemsJson = data.optJSONArray("items")
        val items = mutableListOf<MobileMessageThread>()
        if (itemsJson != null) {
            for (index in 0 until itemsJson.length()) {
                items += parseMobileMessageThread(itemsJson.optJSONObject(index) ?: continue)
            }
        }

        return MobileMessagesPage(
            items = items,
            total = data.optInt("total", items.size).coerceAtLeast(0),
            nextCursor = nullableBoundedString(data, "nextCursor", MOBILE_MESSAGE_CURSOR_MAX_CHARS),
            unreadCount = data.optInt("unreadCount", 0).coerceAtLeast(0),
            knownThreads = parseMobileMessageReadSnapshots(data, safeKnownThreadIds.toSet()),
        )
    }

    fun getMessageThread(token: String, threadId: String, cursor: String?, limit: Int): MobileMessageThreadDetail {
        val safeThreadId = requireMobileMessageId(threadId)
        val params = mutableListOf("limit=${limit.coerceIn(1, 100)}")
        cursor?.trim()?.takeIf { it.isNotBlank() }?.let { params += "cursor=${encodeQueryValue(it.take(MOBILE_MESSAGE_CURSOR_MAX_CHARS))}" }
        val response = getJson(
            "/api/mobile/messages/${encodePathSegment(safeThreadId)}?${params.joinToString("&")}",
            token,
        )
        val data = response.getJSONObject("data")
        val messagesJson = data.optJSONArray("messages")
        val messages = mutableListOf<MobileMessage>()
        if (messagesJson != null) {
            for (index in 0 until messagesJson.length()) {
                messages += parseMobileMessage(messagesJson.optJSONObject(index) ?: continue)
            }
        }
        val meta = response.optJSONObject("meta") ?: JSONObject()
        val total = if (data.has("total")) data.optInt("total", messages.size) else meta.optInt("total", messages.size)
        val nextCursor = nullableBoundedString(data, "nextCursor", MOBILE_MESSAGE_CURSOR_MAX_CHARS)
            ?: nullableBoundedString(meta, "nextCursor", MOBILE_MESSAGE_CURSOR_MAX_CHARS)

        return MobileMessageThreadDetail(
            id = boundedString(data.optString("id", safeThreadId), MOBILE_MESSAGE_ID_MAX_CHARS),
            providerId = boundedString(data.optString("providerId", ""), MOBILE_MESSAGE_ID_MAX_CHARS),
            integrationId = boundedString(data.optString("integrationId", ""), MOBILE_MESSAGE_ID_MAX_CHARS),
            buyer = parseMobileMessageBuyer(data.optJSONObject("buyer")),
            subject = boundedString(data.optString("subject", ""), MOBILE_MESSAGE_SUBJECT_MAX_CHARS),
            lastMessageAt = boundedString(data.optString("lastMessageAt", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
            readAt = nullableBoundedString(data, "readAt", MOBILE_MESSAGE_TEXT_MAX_CHARS),
            status = boundedString(data.optString("status", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
            orderLink = parseMobileMessageOrderLink(data.optJSONObject("orderLink")),
            customerContext = parseMobileMessageCustomerContext(data.optJSONObject("customerContext")),
            messages = messages,
            total = total.coerceAtLeast(messages.size),
            nextCursor = nextCursor,
            relatedOffer = parseMobileMessageRelatedOffer(data.optJSONObject("relatedOffer")),
        )
    }

    fun markAllMessagesRead(token: String, requestId: String): MobileMessagesReadAllOperation {
        val safeRequestId = requestId.trim()
        require(safeRequestId.length <= MOBILE_MESSAGE_REQUEST_ID_MAX_CHARS &&
            runCatching { UUID.fromString(safeRequestId).toString().equals(safeRequestId, ignoreCase = true) }.getOrDefault(false)) {
            "Message read-all request ID must be a valid UUID."
        }
        val data = postJson("/api/mobile/messages/read-all", JSONObject().put("requestId", safeRequestId), token).optJSONObject("data")
            ?: invalidMobileMessageResponse()
        if (data.opt("queued") != true) invalidMobileMessageResponse()
        val operationId = strictMobileMessageString(data, "operationId", MOBILE_MESSAGE_ID_MAX_CHARS)
        if (!isValidMobileMessageSyncId(operationId)) invalidMobileMessageResponse()
        return MobileMessagesReadAllOperation(operationId, "queued")
    }

    fun getMessagesReadAllStatus(token: String, operationId: String): MobileMessagesReadAllOperation {
        val safeOperationId = requireMobileMessageSyncId(operationId)
        val data = getJson("/api/mobile/messages/read-all/${encodePathSegment(safeOperationId)}", token).optJSONObject("data")
            ?: invalidMobileMessageResponse()
        val status = strictMobileMessageString(data, "status", MOBILE_MESSAGE_TEXT_MAX_CHARS)
        if (status !in setOf("queued", "running", "completed", "failed") || !data.has("result")) invalidMobileMessageResponse()
        if (data.has("operationId") && data.opt("operationId") != safeOperationId) invalidMobileMessageResponse()
        val rawResult = data.opt("result")
        val result = if (rawResult == JSONObject.NULL) null else {
            val resultData = rawResult as? JSONObject ?: invalidMobileMessageResponse()
            MobileMessagesReadAllResult(
                readCount = strictMobileMessageCount(resultData, "readCount"),
                failedCount = strictMobileMessageCount(resultData, "failedCount"),
                readAt = strictMobileMessageReadAt(resultData),
                unreadCount = strictMobileMessageCount(resultData, "unreadCount"),
            )
        }
        if ((status == "completed" && result == null) || (status in setOf("queued", "running") && result != null)) invalidMobileMessageResponse()
        return MobileMessagesReadAllOperation(safeOperationId, status, result)
    }

    fun markMessageRead(token: String, threadId: String): MobileMessageOperation {
        return parseMobileMessageOperation(postJson("/api/mobile/messages/${encodePathSegment(requireMobileMessageId(threadId))}/read", JSONObject(), token))
    }

    fun refreshMessageThread(token: String, threadId: String): MobileMessageOperation {
        return parseMobileMessageOperation(postJson("/api/mobile/messages/${encodePathSegment(requireMobileMessageId(threadId))}/refresh", JSONObject(), token))
    }

    fun replyToMessageThread(token: String, threadId: String, body: String, requestId: String): MobileMessageOperation {
        val safeBody = body.trim()
        require(safeBody.length in 1..MOBILE_MESSAGE_REPLY_BODY_MAX_CHARS) {
            "Message reply must contain between 1 and $MOBILE_MESSAGE_REPLY_BODY_MAX_CHARS characters."
        }
        val safeRequestId = requestId.trim()
        require(safeRequestId.isNotBlank() && safeRequestId.length <= MOBILE_MESSAGE_REQUEST_ID_MAX_CHARS) {
            "Message request ID must be non-blank and bounded."
        }
        val payload = JSONObject()
            .put("body", safeBody)
            .put("requestId", safeRequestId)
        return parseMobileMessageOperation(
            postJson("/api/mobile/messages/${encodePathSegment(requireMobileMessageId(threadId))}/reply", payload, token),
        )
    }

    fun checkAppUpdate(token: String, currentVersionCode: Int, currentVersionName: String): MobileAppUpdate? {
        val response = getJson(
            "/api/mobile/app-release/check?versionCode=$currentVersionCode&versionName=${encodeQueryValue(currentVersionName)}",
            token,
        )
        val data = response.getJSONObject("data")
        if (!data.optBoolean("available", false)) {
            return null
        }

        return parseAppUpdate(data)
    }

    fun listOrders(token: String, search: String, filter: MobileOrderFilter, offset: Int = 0): MobileOrdersPage {
        val path = "/api/mobile/orders?${buildMobileOrdersQuery(search, filter, offset)}"
        val response = if (offset == 0) {
            try {
                getJson("$path&includeCounts=true", token)
            } catch (error: MobileApiException) {
                if (error.statusCode != 400) throw error
                getJson(path, token)
            }
        } else {
            getJson(path, token)
        }
        val data = response.getJSONArray("data")
        val orders = mutableListOf<MobileOrderListItem>()
        for (index in 0 until data.length()) {
            orders.add(parseMobileOrderListItem(data.getJSONObject(index)))
        }
        val meta = response.optJSONObject("meta") ?: JSONObject()

        return MobileOrdersPage(
            data = orders,
            count = meta.optInt("count", orders.size),
            limit = meta.optInt("limit", 20),
            nextOffset = normalizeMobileOrdersNextOffset(if (meta.has("nextOffset") && !meta.isNull("nextOffset")) meta.optString("nextOffset") else null),
            offset = meta.optInt("offset", offset.coerceAtLeast(0)),
            total = meta.optInt("total", orders.size),
            supportsTrash = meta.optBoolean("supportsTrash", false),
            filterCounts = meta.optJSONObject("filterCounts")?.let { counts ->
                MobileOrderFilterCounts(
                    all = counts.getInt("all").coerceAtLeast(0),
                    new = counts.getInt("new").coerceAtLeast(0),
                    toShip = counts.getInt("toShip").coerceAtLeast(0),
                    overdue = counts.getInt("overdue").coerceAtLeast(0),
                )
            },
        )
    }

    fun scanPackage(token: String, code: String, format: String = ""): MobilePackageScanLookupResult {
        val body = JSONObject()
            .put("code", code)
            .put("format", format)
        val response = postJson("/api/mobile/shipments/scan", body, token)

        return parseMobilePackageScanLookupResult(response.getJSONObject("data"))
    }

    fun getOrder(token: String, orderId: String): MobileOrderDetail {
        val response = getJson("/api/mobile/orders/${encodePathSegment(orderId)}", token)

        return parseMobileOrderDetail(response.getJSONObject("data"))
    }

    fun changeOrderFolder(token: String, orderId: String, inTrash: Boolean) {
        val body = JSONObject().put("target", if (inTrash) "trash" else "active")
        val data = patchJson("/api/mobile/orders/${encodePathSegment(orderId)}/folder", body, token)
            .getJSONObject("data")
        check(data.getBoolean("inTrash") == inTrash)
    }

    fun listProducts(
        token: String,
        search: String,
        filter: MobileProductFilter,
        cursor: String? = null,
        sort: MobileProductSort = MobileProductSort.DEFAULT,
    ): MobileProductsPage {
        val response = getJson("/api/mobile/products?${buildMobileProductsQuery(search, filter, cursor, sort)}", token)
        val data = response.getJSONArray("data")
        val products = mutableListOf<MobileProduct>()
        for (index in 0 until data.length()) {
            products.add(parseMobileProduct(data.getJSONObject(index)))
        }
        val meta = response.optJSONObject("meta") ?: JSONObject()

        val total = meta.optInt("total", products.size)
        return MobileProductsPage(
            data = products,
            nextCursor = nextMobileProductsPage(sort, cursor, products.size, total, meta.optString("nextCursor", "")),
            total = total,
            canEdit = meta.optBoolean("canEdit", false),
        )
    }

    fun listProductVariants(token: String, productId: String): List<MobileProductVariant> {
        val data = getJson("/api/mobile/products/${encodePathSegment(productId)}/variants", token).getJSONArray("data")
        val variants = mutableListOf<MobileProductVariant>()
        for (index in 0 until data.length()) {
            variants.add(parseMobileProductVariant(data.getJSONObject(index)))
        }

        return variants
    }

    fun quickEditProduct(token: String, productId: String, field: MobileProductQuickEditField, value: Double): MobileProduct {
        val body = JSONObject()
        when (field) {
            MobileProductQuickEditField.GROSS_PRICE -> body.put("grossPrice", quickEditValueAsBodyNumber(fieldIsStock = false, value = value))
            MobileProductQuickEditField.STOCK -> body.put("stock", quickEditValueAsBodyNumber(fieldIsStock = true, value = value))
        }
        val response = patchJson("/api/mobile/products/${encodePathSegment(productId)}/quick-edit", body, token)

        return parseMobileProduct(response.getJSONObject("data"))
    }

    fun quickEditProductVariant(token: String, productId: String, variantId: String, field: MobileVariantQuickEditField, value: Double): MobileProductVariant {
        val body = JSONObject()
        when (field) {
            MobileVariantQuickEditField.PRICE -> body.put("price", quickEditValueAsBodyNumber(fieldIsStock = false, value = value))
            MobileVariantQuickEditField.STOCK -> body.put("stock", quickEditValueAsBodyNumber(fieldIsStock = true, value = value))
        }
        val response = patchJson(
            path = "/api/mobile/products/${encodePathSegment(productId)}/variants/${encodePathSegment(variantId)}/quick-edit",
            body = body,
            token = token,
        )

        return parseMobileProductVariant(response.getJSONObject("data"))
    }

    internal fun uploadPhotoTaskMedia(
        token: String,
        taskId: String,
        source: MobilePhotoUploadSource,
        fileName: String,
        mimeType: String,
    ): MobilePhotoTask {
        require(source.byteCount in 1..MOBILE_PHOTO_UPLOAD_MAX_BYTES) {
            "Photo upload must contain between 1 byte and $MOBILE_PHOTO_UPLOAD_MAX_BYTES bytes."
        }
        val response = postMultipart(
            path = "/api/mobile/photo-tasks/${encodePathSegment(taskId)}/media",
            token = token,
            source = source,
            fileName = fileName,
            mimeType = mimeType,
        )
        val data = response.getJSONObject("data")

        val task = parsePhotoTask(data.getJSONObject("task"))
        val uploadedMedia = data.optJSONObject("media")?.let(::parsePhotoTaskMedia)
            ?: task.media.lastOrNull()
        throwIfFailedPhotoMedia(uploadedMedia)
        if (uploadedMedia == null) return task
        return if (uploadedMedia.id.isNotBlank() && task.media.none { it.id == uploadedMedia.id }) {
            task.copy(media = task.media + uploadedMedia)
        } else task
    }

    private fun throwIfFailedPhotoMedia(media: MobilePhotoTaskMedia?) {
        if (media?.status != "FAILED") return
        val code = media.errorCode.takeIf {
            it == "MOBILE_PHOTO_IMAGE_INVALID" || it == "MOBILE_PHOTO_PROCESSING_FAILED" || it == "MOBILE_PHOTO_PROCESSING_UNAVAILABLE"
        } ?: "MOBILE_PHOTO_PROCESSING_FAILED"
        throw MobileApiException(422, code, "Nie udało się przetworzyć zdjęcia. Wybierz zdjęcie ponownie.")
    }

    fun completePhotoTask(token: String, taskId: String): MobilePhotoTask {
        val response = postJson(
            path = "/api/mobile/photo-tasks/${encodePathSegment(taskId)}/complete",
            body = JSONObject(),
            token = token,
        )

        return parsePhotoTask(response.getJSONObject("data"))
    }

    fun lookupCallerId(token: String, phone: String): MobileCallerIdLookup {
        val response = postJson(
            path = "/api/mobile/caller-id/lookup",
            body = JSONObject().put("phone", phone),
            token = token,
        )

        return parseCallerIdLookup(response.getJSONObject("data"))
    }

    private fun getJson(path: String, token: String, deviceIdOverride: String? = null): JSONObject {
        val connection = openConnection(path)
        connection.requestMethod = "GET"
        applyAuthorizationAndSignature(
            connection = connection,
            method = "GET",
            path = path,
            token = token,
            bodyBytes = ByteArray(0),
            deviceIdOverride = deviceIdOverride,
        )

        return readJsonResponse(connection)
    }

    private fun postJson(path: String, body: JSONObject, token: String?): JSONObject {
        val bodyBytes = body.toString().toByteArray(Charsets.UTF_8)
        val connection = openConnection(path)
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        applyAuthorizationAndSignature(
            connection = connection,
            method = "POST",
            path = path,
            token = token,
            bodyBytes = bodyBytes,
        )
        connection.outputStream.use { stream ->
            stream.write(bodyBytes)
        }

        return readJsonResponse(connection)
    }

    private fun postEmptyJson(path: String, token: String) {
        val bodyBytes = "{}".toByteArray(Charsets.UTF_8)
        val connection = openConnection(path)
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        applyAuthorizationAndSignature(
            connection = connection,
            method = "POST",
            path = path,
            token = token,
            bodyBytes = bodyBytes,
        )
        connection.outputStream.use { stream ->
            stream.write(bodyBytes)
        }

        readEmptyResponse(connection)
    }

    private fun putJson(path: String, body: JSONObject, token: String): JSONObject {
        val bodyBytes = body.toString().toByteArray(Charsets.UTF_8)
        val connection = openConnection(path)
        connection.requestMethod = "PUT"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        applyAuthorizationAndSignature(
            connection = connection,
            method = "PUT",
            path = path,
            token = token,
            bodyBytes = bodyBytes,
        )
        connection.outputStream.use { stream ->
            stream.write(bodyBytes)
        }

        return readJsonResponse(connection)
    }

    private fun patchJson(path: String, body: JSONObject, token: String): JSONObject {
        val bodyBytes = body.toString().toByteArray(Charsets.UTF_8)
        val connection = openConnection(path)
        connection.requestMethod = "PATCH"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        applyAuthorizationAndSignature(
            connection = connection,
            method = "PATCH",
            path = path,
            token = token,
            bodyBytes = bodyBytes,
        )
        connection.outputStream.use { stream ->
            stream.write(bodyBytes)
        }

        return readJsonResponse(connection)
    }

    private fun postMultipart(
        path: String,
        token: String,
        source: MobilePhotoUploadSource,
        fileName: String,
        mimeType: String,
    ): JSONObject {
        val boundary = "dlaflow-mobile-${UUID.randomUUID()}"
        val safeFileName = sanitizeMobilePhotoUploadFileName(fileName)
        val safeMimeType = sanitizeMobilePhotoUploadMimeType(mimeType)
        val fileSha256 = mobilePhotoUploadSha256(source)
        val head = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Disposition: form-data; name=\"file\"; filename=\"").append(safeFileName).append("\"\r\n")
            append("Content-Type: ").append(safeMimeType).append("\r\n\r\n")
        }.toByteArray(Charsets.UTF_8)
        val footer = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
        val contentLength = head.size.toLong() + source.byteCount + footer.size.toLong()
        val connection = openConnection(path)
        connection.readTimeout = MOBILE_PHOTO_UPLOAD_TIMEOUT_MS
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setFixedLengthStreamingMode(contentLength)
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        connection.setRequestProperty("X-DlaFlow-File-SHA256", fileSha256)
        applyAuthorizationAndSignature(
            connection = connection,
            method = "POST",
            path = path,
            token = token,
            bodyBytes = ByteArray(0),
            bodySha256Override = fileSha256,
        )

        connection.outputStream.use { stream ->
            stream.write(head)
            source.openStream().use { input ->
                copyMobilePhotoUpload(input, stream, source.byteCount)
            }
            stream.write(footer)
        }

        return readJsonResponse(connection)
    }

    private fun applyAuthorizationAndSignature(
        connection: HttpURLConnection,
        method: String,
        path: String,
        token: String?,
        bodyBytes: ByteArray,
        bodySha256Override: String? = null,
        deviceIdOverride: String? = null,
    ) {
        token?.let { connection.setRequestProperty("Authorization", "Bearer $it") }
        if (token.isNullOrBlank() || requestSigner == null) {
            return
        }

        val deviceId = deviceIdOverride?.takeIf { it.isNotBlank() } ?: deviceIdProvider()
        if (deviceId.isBlank()) {
            return
        }

        val bodySha256 = bodySha256Override ?: mobileRequestBodySha256(bodyBytes)
        val timestamp = (nowMillis() / 1000L).toString()
        val nonce = nonceFactory()
        val canonical = mobileRequestCanonicalString(
            method = method,
            pathWithQuery = path,
            bodySha256 = bodySha256,
            timestamp = timestamp,
            nonce = nonce,
            deviceId = deviceId,
        )

        connection.setRequestProperty("X-DlaFlow-Signature-Version", "v1")
        connection.setRequestProperty("X-DlaFlow-Device-Id", deviceId)
        connection.setRequestProperty("X-DlaFlow-Timestamp", timestamp)
        connection.setRequestProperty("X-DlaFlow-Nonce", nonce)
        connection.setRequestProperty("X-DlaFlow-Body-SHA256", bodySha256)
        connection.setRequestProperty("X-DlaFlow-Signature", requestSigner.sign(canonical))
    }

    private fun openConnection(path: String): HttpURLConnection {
        val normalizedBaseUrl = baseUrl.trim().removeSuffix("/")
        val url = URL("$normalizedBaseUrl$path")

        return (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
        }
    }

    private fun readJsonResponse(connection: HttpURLConnection): JSONObject {
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val text = stream.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        }

        if (status !in 200..299) {
            val error = runCatching {
                JSONObject(text).optJSONObject("error")
            }.getOrNull()
            val code = error?.optString("code", "") ?: ""
            val message = runCatching {
                error?.optString("message")
            }.getOrNull().orEmpty()

            throw MobileApiException(status, code, message.ifBlank { "API zwróciło błąd $status." })
        }

        return JSONObject(text)
    }

    private fun readEmptyResponse(connection: HttpURLConnection) {
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val text = stream.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        }

        if (status !in 200..299) {
            val error = runCatching {
                JSONObject(text).optJSONObject("error")
            }.getOrNull()
            val code = error?.optString("code", "") ?: ""
            val message = runCatching {
                error?.optString("message")
            }.getOrNull().orEmpty()

            throw MobileApiException(status, code, message.ifBlank { "API zwróciło błąd $status." })
        }
    }

    private fun parsePhotoTask(task: JSONObject): MobilePhotoTask {
        val product = task.optJSONObject("product")
        val media = buildList {
            val mediaJson = task.optJSONArray("media") ?: return@buildList
            for (index in 0 until mediaJson.length()) {
                mediaJson.optJSONObject(index)?.let(::parsePhotoTaskMedia)?.let(::add)
            }
        }

        return MobilePhotoTask(
            id = task.getString("id"),
            productName = product?.optString("name", "Produkt")?.ifBlank { "Produkt" } ?: "Produkt",
            productSku = product?.optString("sku", "") ?: "",
            status = task.optString("status", ""),
            mediaCount = task.optInt("mediaCount", 0),
            maxPhotos = task.optInt("maxPhotos", 0),
            expiresAt = task.optString("expiresAt", ""),
            media = media,
        )
    }

    private fun parsePhotoTaskMedia(media: JSONObject): MobilePhotoTaskMedia {
        return MobilePhotoTaskMedia(
            id = media.optString("id", ""),
            filename = media.optString("filename", ""),
            status = media.optString("status", "READY"),
            progress = media.optInt("progress", 0).coerceIn(0, 100),
            previewUrl = media.optString("previewUrl").takeIf { !media.isNull("previewUrl") && it.isNotBlank() },
            url = media.optString("url").takeIf { !media.isNull("url") && it.isNotBlank() },
            errorCode = media.optString("errorCode").takeIf { !media.isNull("errorCode") && it.isNotBlank() },
        )
    }

    private fun parseMobileMessageThread(item: JSONObject): MobileMessageThread {
        return MobileMessageThread(
            id = boundedString(item.optString("id", ""), MOBILE_MESSAGE_ID_MAX_CHARS),
            providerId = boundedString(item.optString("providerId", ""), MOBILE_MESSAGE_ID_MAX_CHARS),
            integrationId = boundedString(item.optString("integrationId", ""), MOBILE_MESSAGE_ID_MAX_CHARS),
            buyer = parseMobileMessageBuyer(item.optJSONObject("buyer")),
            subject = boundedString(item.optString("subject", ""), MOBILE_MESSAGE_SUBJECT_MAX_CHARS),
            lastMessage = item.optJSONObject("lastMessage")?.let { parseMobileMessagePreview(it) },
            lastMessageAt = boundedString(item.optString("lastMessageAt", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
            messageCount = item.optInt("messageCount", 0).coerceAtLeast(0),
            orderLink = parseMobileMessageOrderLink(item.optJSONObject("orderLink")),
            readAt = nullableBoundedString(item, "readAt", MOBILE_MESSAGE_TEXT_MAX_CHARS),
            status = boundedString(item.optString("status", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
        )
    }

    private fun parseMobileMessagePreview(item: JSONObject): MobileMessagePreview {
        return MobileMessagePreview(
            body = boundedString(item.optString("body", ""), MOBILE_MESSAGE_BODY_MAX_CHARS),
            direction = boundedString(item.optString("direction", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
            messageAt = boundedString(item.optString("messageAt", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
        )
    }

    private fun parseMobileMessageBuyer(item: JSONObject?): MobileMessageBuyer {
        val buyer = item ?: JSONObject()
        return MobileMessageBuyer(
            name = boundedString(buyer.optString("name", ""), MOBILE_MESSAGE_AUTHOR_MAX_CHARS),
            login = boundedString(buyer.optString("login", ""), MOBILE_MESSAGE_AUTHOR_MAX_CHARS),
            email = boundedString(buyer.optString("email", ""), MOBILE_MESSAGE_AUTHOR_MAX_CHARS),
        )
    }

    private fun parseMobileMessageOrderLink(item: JSONObject?): MobileMessageOrderLink? {
        if (item == null) return null
        val id = boundedString(item.optString("id", ""), MOBILE_MESSAGE_ID_MAX_CHARS)
        val orderId = boundedString(item.optString("orderId", ""), MOBILE_MESSAGE_ID_MAX_CHARS)
        val amount = item.optDouble("amount", Double.NaN).takeIf(Double::isFinite)
        val currency = boundedString(item.optString("currency", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS)
        val createdAt = boundedString(item.optString("createdAt", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS)
        val status = boundedString(item.optString("status", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS)
        return if (id.isBlank() && orderId.isBlank()) null else MobileMessageOrderLink(id, orderId, amount, currency, createdAt, status)
    }

    private fun parseMobileMessageRelatedOffer(item: JSONObject?): MobileMessageRelatedOffer? {
        val offer = item ?: return null
        val offerId = boundedString(offer.optString("offerId", "").trim(), MOBILE_MESSAGE_OFFER_ID_MAX_CHARS)
        if (offerId.isBlank()) return null

        return MobileMessageRelatedOffer(
            offerId = offerId,
            title = boundedString(offer.optString("title", ""), MOBILE_MESSAGE_OFFER_TITLE_MAX_CHARS),
            sku = boundedString(offer.optString("sku", ""), MOBILE_MESSAGE_OFFER_SKU_MAX_CHARS),
            image = safeMobileRelatedOfferImage(offer.optString("image", "")),
        )
    }

    private fun safeMobileRelatedOfferImage(value: String): String? {
        val normalized = value.trim()
        return normalized.takeIf {
            it.matches(Regex("/api/mobile/products/media/[A-Za-z0-9][A-Za-z0-9._-]*(?:\\?variant=thumb)?"))
        }
    }

    private fun parseMobileMessage(item: JSONObject): MobileMessage {
        val attachmentsJson = item.optJSONArray("attachments")
        val attachments = mutableListOf<MobileMessageAttachment>()
        if (attachmentsJson != null) {
            for (index in 0 until attachmentsJson.length()) {
                val attachment = attachmentsJson.optJSONObject(index) ?: continue
                attachments += MobileMessageAttachment(
                    id = boundedString(attachment.optString("id", ""), MOBILE_MESSAGE_ID_MAX_CHARS),
                    filename = boundedString(attachment.optString("filename", ""), MOBILE_MESSAGE_FILENAME_MAX_CHARS),
                    contentType = boundedString(attachment.optString("contentType", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
                    size = attachment.optLong("size", 0L).coerceAtLeast(0L),
                    status = boundedString(attachment.optString("status", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
                    url = safeMobileMessageAttachmentUrl(attachment.optString("url", "")),
                )
            }
        }
        return MobileMessage(
            id = boundedString(item.optString("id", ""), MOBILE_MESSAGE_ID_MAX_CHARS),
            author = boundedString(item.optString("author", ""), MOBILE_MESSAGE_AUTHOR_MAX_CHARS),
            direction = boundedString(item.optString("direction", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
            body = boundedString(item.optString("body", ""), MOBILE_MESSAGE_BODY_MAX_CHARS),
            messageAt = boundedString(item.optString("messageAt", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
            status = boundedString(item.optString("status", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
            attachments = attachments,
        )
    }

    private fun parseMobileMessageCustomerContext(item: JSONObject?): MobileMessageCustomerContext? {
        if (item == null) return null
        return MobileMessageCustomerContext(
            activeConversationCount = item.optNullableInt("activeConversationCount") ?: 0,
            customerSince = nullableBoundedString(item, "customerSince", MOBILE_MESSAGE_TEXT_MAX_CHARS).orEmpty(),
            currency = nullableBoundedString(item, "currency", MOBILE_MESSAGE_TEXT_MAX_CHARS).orEmpty(),
            orderCount = item.optNullableInt("orderCount") ?: 0,
            totalOrderAmount = item.optNullableDouble("totalOrderAmount") ?: 0.0,
        )
    }

    private fun parseMobileMessageReadSnapshots(data: JSONObject, requestedIds: Set<String>): List<MobileMessageReadSnapshot>? {
        if (!data.has("knownThreads")) return null
        val snapshots = data.optJSONArray("knownThreads") ?: invalidMobileMessageResponse()
        if (snapshots.length() > 100) invalidMobileMessageResponse()
        val seen = mutableSetOf<String>()
        return (0 until snapshots.length()).map { index ->
            val snapshot = snapshots.optJSONObject(index) ?: invalidMobileMessageResponse()
            val id = strictMobileMessageString(snapshot, "id", MOBILE_MESSAGE_ID_MAX_CHARS)
            if (!isValidMobileMessageSyncId(id) || id !in requestedIds || !seen.add(id)) invalidMobileMessageResponse()
            MobileMessageReadSnapshot(
                id = id,
                readAt = strictMobileMessageReadAt(snapshot),
                status = strictMobileMessageString(snapshot, "status", MOBILE_MESSAGE_TEXT_MAX_CHARS),
            )
        }
    }

    private fun requireMobileMessageSyncId(value: String): String {
        val normalized = value.trim()
        require(isValidMobileMessageSyncId(normalized)) { "Message operation ID must be valid and bounded." }
        return normalized
    }

    private fun isValidMobileMessageSyncId(value: String): Boolean =
        value.isNotEmpty() && value.length <= MOBILE_MESSAGE_ID_MAX_CHARS && value.none { it == ',' || it.isWhitespace() || it.isISOControl() }

    private fun strictMobileMessageString(data: JSONObject, key: String, maxChars: Int): String {
        val value = data.opt(key) as? String ?: invalidMobileMessageResponse()
        if (value.isBlank() || value != value.trim() || value.length > maxChars || value.any(Char::isISOControl)) invalidMobileMessageResponse()
        return value
    }

    private fun strictMobileMessageReadAt(data: JSONObject): String? {
        if (!data.has("readAt")) invalidMobileMessageResponse()
        if (data.isNull("readAt")) return null
        val value = strictMobileMessageString(data, "readAt", MOBILE_MESSAGE_TEXT_MAX_CHARS)
        if (runCatching { java.time.Instant.parse(value) }.isFailure) invalidMobileMessageResponse()
        return value
    }

    private fun strictMobileMessageCount(data: JSONObject, key: String): Int {
        val number = when (val value = data.opt(key)) {
            is Int -> value.toLong()
            is Long -> value
            else -> invalidMobileMessageResponse()
        }
        if (number !in 0L..Int.MAX_VALUE.toLong()) invalidMobileMessageResponse()
        return number.toInt()
    }

    private fun invalidMobileMessageResponse(): Nothing = throw IllegalStateException("Invalid mobile message response.")

    private fun parseMobileMessageOperation(response: JSONObject): MobileMessageOperation {
        val data = response.optJSONObject("data") ?: JSONObject()
        return MobileMessageOperation(
            operationId = boundedString(data.optString("operationId", data.optString("jobId", "")), MOBILE_MESSAGE_ID_MAX_CHARS),
            messageId = nullableBoundedString(data, "messageId", MOBILE_MESSAGE_ID_MAX_CHARS),
            queued = data.optBoolean("queued", false),
            duplicate = data.optBoolean("duplicate", false),
            status = boundedString(data.optString("status", ""), MOBILE_MESSAGE_TEXT_MAX_CHARS),
            readAt = nullableBoundedString(data, "readAt", MOBILE_MESSAGE_TEXT_MAX_CHARS),
        )
    }

    private fun requireMobileMessageId(value: String): String {
        val normalized = value.trim()
        require(normalized.isNotBlank() && normalized.length <= MOBILE_MESSAGE_ID_MAX_CHARS) {
            "Message thread ID must be non-blank and bounded."
        }
        return normalized
    }

    private fun boundedString(value: String, maxChars: Int): String = value.take(maxChars)

    private fun nullableBoundedString(item: JSONObject, key: String, maxChars: Int): String? {
        return if (item.has(key) && !item.isNull(key)) boundedString(item.optString(key, ""), maxChars) else null
    }

    private fun safeMobileMessageAttachmentUrl(value: String): String {
        val normalized = value.trim()
        return if (normalized.matches(Regex("/api/orders/messages/media/[A-Za-z0-9][A-Za-z0-9._-]*"))) normalized else ""
    }

    private fun parseMobileOrderListItem(item: JSONObject): MobileOrderListItem {
        val badges = item.optJSONObject("badges") ?: JSONObject()
        val productItems = parseMobileOrderListProducts(item.optJSONArray("items"))

        return MobileOrderListItem(
            amount = item.optDouble("amount", 0.0),
            badges = MobileOrderBadges(
                documents = badges.optInt("documents", 0),
                messages = badges.optInt("messages", 0),
                shipments = badges.optInt("shipments", 0),
            ),
            channel = item.optString("channel", ""),
            createdAt = item.optString("createdAt", ""),
            shippingDeadlineAt = item.optString("shippingDeadlineAt", ""),
            shipmentStatus = item.optString("shipmentStatus", ""),
            shipmentStage = item.optString("shipmentStage", ""),
            shippedAt = item.optString("shippedAt", ""),
            deliveredAt = item.optString("deliveredAt", ""),
            currency = item.optString("currency", "PLN"),
            customer = item.optString("customer", "Klient").ifBlank { "Klient" },
            email = item.optString("email", ""),
            externalId = item.optString("externalId", ""),
            id = item.optString("id", item.optString("orderNumber", "")),
            itemCount = item.optInt("itemCount", 0),
            orderNumber = item.optString("orderNumber", ""),
            paymentStatus = item.optString("paymentStatus", ""),
            paymentTone = item.optString("paymentTone", "neutral"),
            phone = item.optString("phone", ""),
            productSummary = item.optString("productSummary", ""),
            shippingMethod = item.optString("shippingMethod", ""),
            status = item.optString("status", ""),
            statusTone = item.optString("statusTone", "neutral"),
            statusColor = item.optString("statusColor", ""),
            thumbnailUrl = item.optString("thumbnailUrl", ""),
            updatedAt = item.optString("updatedAt", ""),
            productItems = productItems,
            productNames = productItems.map { it.name },
        )
    }

    private fun parseMobileOrderDetail(item: JSONObject): MobileOrderDetail {
        val customer = item.optJSONObject("customer") ?: JSONObject()
        val delivery = item.optJSONObject("delivery") ?: JSONObject()
        val payment = item.optJSONObject("payment") ?: JSONObject()

        return MobileOrderDetail(
            amount = item.optDouble("amount", 0.0),
            billingAddress = parseMobileOrderAddress(item.optJSONObject("billingAddress") ?: JSONObject()),
            channel = item.optString("channel", ""),
            createdAt = item.optString("createdAt", ""),
            shippingDeadlineAt = item.optString("shippingDeadlineAt", ""),
            currency = item.optString("currency", "PLN"),
            customer = MobileOrderCustomer(
                email = customer.optString("email", ""),
                name = customer.optString("name", "Klient").ifBlank { "Klient" },
                nick = customer.optString("nick", ""),
                phone = customer.optString("phone", ""),
            ),
            delivery = MobileOrderDelivery(
                address = parseMobileOrderAddress(delivery.optJSONObject("address") ?: JSONObject()),
                method = delivery.optString("method", ""),
            ),
            documents = parseMobileOrderDocuments(item.optJSONArray("documents")),
            externalId = item.optString("externalId", ""),
            id = item.optString("id", item.optString("orderNumber", "")),
            itemCount = item.optInt("itemCount", 0),
            items = parseMobileOrderItems(item.optJSONArray("items")),
            messages = parseMobileOrderMessages(item.optJSONArray("messages")),
            internalNotes = parseMobileOrderMessages(item.optJSONArray("internalNotes")),
            orderNumber = item.optString("orderNumber", ""),
            payment = MobileOrderPayment(
                currency = payment.optString("currency", item.optString("currency", "PLN")),
                dueAmount = payment.optDouble("dueAmount", 0.0),
                method = payment.optString("method", ""),
                paidAmount = payment.optDouble("paidAmount", 0.0),
                status = payment.optString("status", ""),
                tone = payment.optString("tone", "neutral"),
                totalAmount = payment.optDouble("totalAmount", item.optDouble("amount", 0.0)),
            ),
            productSummary = item.optString("productSummary", ""),
            shipments = parseMobileOrderShipments(item.optJSONArray("shipments")),
            status = item.optString("status", ""),
            statusHistory = parseMobileOrderStatusHistory(item.optJSONArray("statusHistory")),
            statusTone = item.optString("statusTone", "neutral"),
            statusColor = item.optString("statusColor", ""),
            updatedAt = item.optString("updatedAt", ""),
            inTrash = item.optBoolean("inTrash", false),
            canChangeFolder = item.optBoolean("canChangeFolder", false),
            folderOrderId = item.optString("folderOrderId", ""),
        )
    }

    private fun parseMobileOrderAddress(item: JSONObject): MobileOrderAddress {
        return MobileOrderAddress(
            city = item.optString("city", ""),
            company = item.optString("company", ""),
            country = item.optString("country", ""),
            name = item.optString("name", ""),
            phone = item.optString("phone", ""),
            pointName = item.optString("pointName", ""),
            postalCode = item.optString("postalCode", ""),
            street = item.optString("street", ""),
        )
    }

    private fun parseMobileOrderItems(itemsJson: org.json.JSONArray?): List<MobileOrderItem> {
        val items = mutableListOf<MobileOrderItem>()
        if (itemsJson == null) {
            return items
        }

        for (index in 0 until itemsJson.length()) {
            val item = itemsJson.getJSONObject(index)
            items.add(
                MobileOrderItem(
                    currency = item.optString("currency", "PLN"),
                    ean = item.optString("ean", ""),
                    id = item.optString("id", ""),
                    image = item.optString("image", ""),
                    lineTotal = item.optDouble("lineTotal", 0.0),
                    name = item.optString("name", "Produkt").ifBlank { "Produkt" },
                    offerId = item.optString("offerId", ""),
                    productId = item.optString("productId", ""),
                    quantity = item.optInt("quantity", 0),
                    sku = item.optString("sku", ""),
                    unitPrice = item.optDouble("unitPrice", 0.0),
                    variantId = item.optString("variantId", ""),
                ),
            )
        }

        return items
    }

    private fun parseMobileOrderListProducts(itemsJson: org.json.JSONArray?): List<MobileOrderListProduct> {
        if (itemsJson == null) return emptyList()

        val products = mutableListOf<MobileOrderListProduct>()
        for (index in 0 until itemsJson.length()) {
            val item = itemsJson.optJSONObject(index) ?: continue
            val name = item.optString("name", "").trim()
            if (name.isBlank()) continue
            products += MobileOrderListProduct(
                image = item.optString("image", "").trim(),
                name = name,
                quantity = item.optInt("quantity", 0),
                sku = item.optString("sku", "").trim(),
            )
        }
        return products
    }

    private fun parseMobileOrderShipments(shipmentsJson: org.json.JSONArray?): List<MobileOrderShipment> {
        val shipments = mutableListOf<MobileOrderShipment>()
        if (shipmentsJson == null) {
            return shipments
        }

        for (index in 0 until shipmentsJson.length()) {
            val item = shipmentsJson.getJSONObject(index)
            shipments.add(
                MobileOrderShipment(
                    carrier = item.optString("carrier", ""),
                    createdAt = item.optString("createdAt", ""),
                    id = item.optString("id", ""),
                    labelReady = item.optBoolean("labelReady", false),
                    stage = item.optString("stage", ""),
                    status = item.optString("status", ""),
                    trackingNumber = item.optString("trackingNumber", ""),
                    trackingUrl = item.optString("trackingUrl", ""),
                    shippedAt = item.optString("shippedAt", ""),
                    deliveredAt = item.optString("deliveredAt", ""),
                ),
            )
        }

        return shipments
    }

    private fun parseMobileOrderDocuments(documentsJson: org.json.JSONArray?): List<MobileOrderDocument> {
        val documents = mutableListOf<MobileOrderDocument>()
        if (documentsJson == null) {
            return documents
        }

        for (index in 0 until documentsJson.length()) {
            val item = documentsJson.getJSONObject(index)
            documents.add(
                MobileOrderDocument(
                    id = item.optString("id", ""),
                    issuedAt = item.optString("issuedAt", ""),
                    number = item.optString("number", ""),
                    status = item.optString("status", ""),
                    type = item.optString("type", ""),
                    documentKind = item.optString("documentKind", ""),
                    hasPdf = if (item.isNull("hasPdf")) null else item.optBoolean("hasPdf"),
                ),
            )
        }

        return documents
    }

    private fun parseMobileOrderMessages(messagesJson: org.json.JSONArray?): List<MobileOrderMessage> {
        val messages = mutableListOf<MobileOrderMessage>()
        if (messagesJson == null) {
            return messages
        }

        for (index in 0 until messagesJson.length()) {
            val item = messagesJson.getJSONObject(index)
            messages.add(
                MobileOrderMessage(
                    author = item.optString("author", ""),
                    body = item.optString("body", ""),
                    direction = item.optString("direction", ""),
                    id = item.optString("id", ""),
                    messageAt = item.optString("messageAt", ""),
                    source = item.optString("source", ""),
                    status = item.optString("status", ""),
                    threadId = boundedString(item.optString("threadId", ""), MOBILE_MESSAGE_ID_MAX_CHARS),
                ),
            )
        }

        return messages
    }

    private fun parseMobileOrderStatusHistory(historyJson: org.json.JSONArray?): List<MobileOrderStatusHistory> {
        val history = mutableListOf<MobileOrderStatusHistory>()
        if (historyJson == null) {
            return history
        }

        for (index in 0 until historyJson.length()) {
            val item = historyJson.getJSONObject(index)
            history.add(
                MobileOrderStatusHistory(
                    changedAt = item.optString("changedAt", ""),
                    source = item.optString("source", ""),
                    status = item.optString("status", ""),
                ),
            )
        }

        return history
    }

    private fun parseMobileProduct(item: JSONObject): MobileProduct {
        val editable = item.optJSONObject("editableFields") ?: JSONObject()

        return MobileProduct(
            id = item.getString("id"),
            name = item.optString("name", "Produkt").ifBlank { "Produkt" },
            sku = item.optString("sku", ""),
            ean = item.optString("ean", ""),
            image = item.optString("image", ""),
            thumbnailUrl = item.optString("thumbnailUrl", item.optString("image", "")),
            media = parseMobileStringArray(item.optJSONArray("media")),
            grossPrice = item.getDouble("grossPrice"),
            stock = item.getInt("stock"),
            status = item.optString("status", ""),
            currency = item.optString("currency", "PLN"),
            variantCount = item.optInt("variantCount", 0),
            lowStock = item.optBoolean("lowStock", false),
            editableFields = MobileProductEditableFields(
                grossPrice = editable.optBoolean("grossPrice", false),
                stock = editable.optBoolean("stock", false),
            ),
        )
    }

    private fun parseMobileProductVariant(item: JSONObject): MobileProductVariant {
        val editable = item.optJSONObject("editableFields") ?: JSONObject()

        return MobileProductVariant(
            id = item.getString("id"),
            productId = item.getString("productId"),
            name = item.optString("name", "Wariant").ifBlank { "Wariant" },
            sku = item.optString("sku", ""),
            ean = item.optString("ean", ""),
            image = item.optString("image", ""),
            thumbnailUrl = item.optString("thumbnailUrl", item.optString("image", "")),
            media = parseMobileStringArray(item.optJSONArray("media")),
            price = item.getDouble("price"),
            stock = item.getInt("stock"),
            status = item.optString("status", ""),
            editableFields = MobileProductVariantEditableFields(
                price = editable.optBoolean("price", false),
                stock = editable.optBoolean("stock", false),
            ),
        )
    }

    private fun parseMobileStringArray(itemsJson: org.json.JSONArray?): List<String> {
        if (itemsJson == null) return emptyList()

        val items = ArrayList<String>(itemsJson.length())
        for (index in 0 until itemsJson.length()) {
            val value = itemsJson.optString(index, "").trim()
            if (value.isNotBlank()) items += value
        }
        return items
    }

    private fun parseAssistantDashboard(data: JSONObject): MobileAssistantDashboard {
        val kpis = data.optJSONObject("kpis") ?: JSONObject()
        val callerIdStatus = data.optJSONObject("callerIdStatus") ?: JSONObject()
        val notificationSummary = data.optJSONObject("notificationSummary") ?: JSONObject()
        val notifications = parseMobileNotifications(data.optJSONArray("notifications"))

        val trendJson = data.optJSONArray("trend")
        val trend = mutableListOf<MobileAssistantTrendPoint>()
        if (trendJson != null) {
            for (index in 0 until trendJson.length()) {
                val item = trendJson.getJSONObject(index)
                trend.add(
                    MobileAssistantTrendPoint(
                        date = item.optString("date", ""),
                        orders = item.optInt("orders", 0),
                        revenue = item.optDouble("revenue", 0.0),
                    ),
                )
            }
        }

        return MobileAssistantDashboard(
            userName = data.optString("userName", ""),
            tenantName = data.optString("tenantName", ""),
            todayRevenue = data.optDouble("todayRevenue", 0.0),
            revenueChangePercent = data.optDouble("revenueChangePercent", 0.0),
            kpis = MobileAssistantKpis(
                newOrders = kpis.optInt("newOrders", 0),
                toShip = kpis.optInt("toShip", 0),
                overdueOrProblems = kpis.optInt("overdueOrProblems", 0),
                messages = kpis.optInt("messages", 0),
            ),
            notificationSummary = MobileNotificationSummary(
                unreadCount = notificationSummary.optInt("unreadCount", 0),
                unreadAttentionCount = notificationSummary.optInt("unreadAttentionCount", 0),
            ),
            notifications = notifications,
            activePhotoTask = data.optJSONObject("activePhotoTask")?.let { parseAssistantPhotoTask(it) },
            callerIdStatus = MobileAssistantCallerIdStatus(
                enabled = callerIdStatus.optBoolean("enabled", false),
                label = callerIdStatus.optString("label", ""),
            ),
            trend = trend,
            generatedAt = data.optString("generatedAt", ""),
        )
    }

    private fun parseMobileNotificationsPage(data: JSONObject): MobileNotificationsPage {
        return MobileNotificationsPage(
            attentionCount = data.optInt("attentionCount", 0),
            unreadAttentionCount = data.optInt("unreadAttentionCount", 0),
            unreadCount = data.optInt("unreadCount", 0),
            notifications = parseMobileNotifications(data.optJSONArray("notifications")),
            nextOffset = data.optInt("nextOffset", 0).takeIf { it > 0 },
        )
    }

    private fun parseMobileNotifications(itemsJson: org.json.JSONArray?): List<MobileAssistantNotification> {
        val notifications = mutableListOf<MobileAssistantNotification>()
        if (itemsJson == null) {
            return notifications
        }

        for (index in 0 until itemsJson.length()) {
            notifications.add(parseMobileNotification(itemsJson.getJSONObject(index)))
        }

        return notifications
    }

    private fun parseMobileNotification(item: JSONObject): MobileAssistantNotification {
        val action = item.optJSONObject("mobileAction") ?: JSONObject()

        return MobileAssistantNotification(
            id = item.optString("id", ""),
            title = item.optString("title", ""),
            description = item.optString("description", ""),
            tone = item.optString("tone", "info"),
            source = item.optString("source", ""),
            account = item.optString("account", ""),
            occurredAt = item.optString("occurredAt", ""),
            readAt = if (item.has("readAt") && !item.isNull("readAt")) item.optString("readAt", "") else null,
            mobileAction = MobileNotificationAction(
                type = action.optString("type", "OPEN_LOGS_SUMMARY"),
                label = action.optString("label", "Zobacz szczegóły"),
                orderNumber = action.optString("orderNumber", "").trim().takeIf { it.isNotEmpty() },
                filter = action.optString("filter", "").trim().takeIf { it.isNotEmpty() },
            ),
        )
    }

    private fun parseAssistantPhotoTask(task: JSONObject): MobileAssistantPhotoTask {
        val product = task.optJSONObject("product") ?: JSONObject()

        return MobileAssistantPhotoTask(
            id = task.optString("id", ""),
            productName = product.optString("name", "Produkt").ifBlank { "Produkt" },
            productSku = product.optString("sku", ""),
            productImage = product.optString("image", ""),
            status = task.optString("status", ""),
            mediaCount = task.optInt("mediaCount", 0),
            maxPhotos = task.optInt("maxPhotos", 0),
            expiresAt = task.optString("expiresAt", ""),
        )
    }

    private fun parseAppUpdate(data: JSONObject): MobileAppUpdate {
        val notesJson = data.optJSONArray("releaseNotes")
        val notes = mutableListOf<String>()
        if (notesJson != null) {
            for (index in 0 until notesJson.length()) {
                notes.add(notesJson.optString(index, "").trim())
            }
        }
        val download = data.optJSONObject("download") ?: JSONObject()

        return MobileAppUpdate(
            currentVersionCode = data.optInt("currentVersionCode", 0),
            currentVersionName = data.optString("currentVersionName", ""),
            downloadUrl = download.optString("url", ""),
            expiresAt = download.optString("expiresAt", ""),
            latestVersionCode = data.optInt("latestVersionCode", 0),
            latestVersionName = data.optString("latestVersionName", ""),
            minSupportedVersionCode = data.optInt("minSupportedVersionCode", 1),
            releaseNotes = notes.filter { it.isNotBlank() },
            releaseTitle = data.optString("releaseTitle", "Nowa wersja DlaFlow").ifBlank { "Nowa wersja DlaFlow" },
            required = data.optBoolean("required", false),
            sha256 = data.optString("sha256", ""),
            sizeBytes = data.optInt("sizeBytes", 0),
            status = MobileAppUpdateStatus.fromApi(data.optString("status", "")),
            updatePriority = data.optString("updatePriority", "normal").ifBlank { "normal" },
        )
    }

    private fun parseCallerIdLookup(data: JSONObject): MobileCallerIdLookup {
        val primaryOrder = data.optJSONObject("primaryOrder")?.let { order ->
            MobileCallerIdOrder(
                amount = order.optDouble("amount", 0.0),
                currency = order.optString("currency", "PLN"),
                delivery = order.optString("delivery", ""),
                lastEventAt = order.optString("lastEventAt", ""),
                orderNumber = order.optString("orderNumber", ""),
                paymentStatus = order.optString("paymentStatus", ""),
                productSummary = order.optString("productSummary", ""),
                sourceCreatedAt = order.optString("sourceCreatedAt", ""),
                status = order.optString("status", ""),
            )
        }

        return MobileCallerIdLookup(
            displayName = data.optString("displayName", ""),
            orderCount = data.optInt("orderCount", 0),
            phone = data.optString("phone", ""),
            primaryOrder = primaryOrder,
        )
    }

    private fun encodePathSegment(value: String): String {
        return URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
    }

    private fun encodeQueryValue(value: String): String {
        return URLEncoder.encode(value, Charsets.UTF_8.name())
    }
}

internal fun resolveMobileMediaPath(apiUrl: String, mediaUrl: String): String? {
    val base = runCatching { URI(apiUrl.trim().removeSuffix("/")) }.getOrNull() ?: return null
    val candidate = runCatching { URI(mediaUrl.trim()) }.getOrNull() ?: return null
    if (candidate.rawFragment != null) {
        return null
    }

    if (candidate.isAbsolute && !sameHttpOrigin(base, candidate)) {
        return null
    }
    if (!candidate.isAbsolute && candidate.rawAuthority != null) {
        return null
    }
    if (containsTraversalSegment(candidate.rawPath.orEmpty())) {
        return null
    }

    val pathWithQuery = buildString {
        append(candidate.rawPath.orEmpty())
        candidate.rawQuery?.let { query -> append('?').append(query) }
    }

    return pathWithQuery.takeIf(::isCanonicalMobileApiPath)
}

internal fun normalizeMobileOrderMediaUrl(value: String): String {
    val trimmed = value.trim()
    if (trimmed.isBlank()) return ""
    val uri = runCatching { URI(trimmed) }.getOrNull() ?: return ""
    val path = uri.rawPath.orEmpty()
    if (path.startsWith("/api/mobile/orders/media/") || path.startsWith("/api/mobile/products/media/")) return trimmed
    if (!path.startsWith("/api/products/media/")) return ""
    val filename = path.removePrefix("/api/products/media/").takeIf(String::isNotBlank) ?: return ""
    return "/api/mobile/orders/media/$filename?variant=thumb"
}

private fun containsTraversalSegment(rawPath: String): Boolean {
    var decodedPath = rawPath

    while (true) {
        if (decodedPath.replace('\\', '/').split('/').any { segment -> segment == "." || segment == ".." }) {
            return true
        }

        val nextDecodedPath = runCatching {
            URLDecoder.decode(decodedPath.replace("+", "%2B"), Charsets.UTF_8.name())
        }.getOrNull() ?: return true
        if (nextDecodedPath == decodedPath) {
            return false
        }
        decodedPath = nextDecodedPath
    }
}

private fun readMobileMediaWithinLimit(input: InputStream, maxBytes: Int): ByteArray? {
    val output = ByteArrayOutputStream(minOf(maxBytes, 8 * 1024))
    val buffer = ByteArray(8 * 1024)
    var totalBytes = 0L

    while (true) {
        val remainingBytes = maxBytes.toLong() - totalBytes
        val nextReadLimit = minOf(buffer.size.toLong(), remainingBytes + 1L).toInt()
        val read = input.read(buffer, 0, nextReadLimit)
        if (read < 0) {
            return output.toByteArray()
        }

        totalBytes += read.toLong()
        if (totalBytes > maxBytes.toLong()) {
            return null
        }
        output.write(buffer, 0, read)
    }
}

private fun parseMobileMediaMaxAgeMillis(cacheControl: String?): Long? {
    val seconds = cacheControl
        ?.split(',')
        ?.asSequence()
        ?.map { directive -> directive.trim() }
        ?.firstNotNullOfOrNull { directive ->
            val normalizedDirective = directive.replace(" ", "")
            val prefix = "max-age="
            if (!normalizedDirective.startsWith(prefix, ignoreCase = true)) {
                return@firstNotNullOfOrNull null
            }
            normalizedDirective.substring(prefix.length).trim('"').toLongOrNull()
        }
        ?: return null

    return seconds
        .coerceAtLeast(0L)
        .coerceAtMost(Long.MAX_VALUE / 1_000L)
        .times(1_000L)
}

private fun mobilePhotoUploadSha256(source: MobilePhotoUploadSource): String {
    val digest = MessageDigest.getInstance("SHA-256")
    var total = 0L
    source.openStream().use { input ->
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read == 0) continue
            total += read
            require(total <= source.byteCount) { "Photo upload source exceeded declared length." }
            digest.update(buffer, 0, read)
        }
    }
    require(total == source.byteCount) { "Photo upload source length did not match declared length." }
    return digest.digest().joinToString("") { byte -> "%02x".format(byte) }
}

private fun copyMobilePhotoUpload(input: InputStream, output: java.io.OutputStream, expectedBytes: Long) {
    var total = 0L
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        if (read == 0) continue
        total += read
        require(total <= expectedBytes) { "Photo upload source exceeded declared length." }
        output.write(buffer, 0, read)
    }
    require(total == expectedBytes) { "Photo upload source length did not match declared length." }
}

private fun sanitizeMobilePhotoUploadFileName(value: String): String {
    val sanitized = value
        .trim()
        .take(128)
        .replace(Regex("[\\r\\n\\\"\\\\/:;]"), "_")
        .filter { it.code in 32..126 }
        .trim()
    return sanitized.ifBlank { "zdjecie-z-telefonu.jpg" }
}

private fun sanitizeMobilePhotoUploadMimeType(value: String): String {
    val normalized = value.trim().lowercase()
    return normalized.takeIf { it.matches(Regex("image/[a-z0-9][a-z0-9.+-]{0,63}")) }
        ?: "application/octet-stream"
}

private fun isCanonicalMobileApiPath(pathWithQuery: String): Boolean {
    val candidate = runCatching { URI(pathWithQuery) }.getOrNull() ?: return false
    val mediaPathAllowed = candidate.rawPath.startsWith("/api/mobile/orders/media/") ||
        candidate.rawPath.startsWith("/api/mobile/products/media/") ||
        mobileAvatarPath.matches(pathWithQuery)

    return !candidate.isAbsolute &&
        candidate.rawAuthority == null &&
        candidate.rawFragment == null &&
        mediaPathAllowed
}

private fun sameHttpOrigin(base: URI, candidate: URI): Boolean {
    val baseScheme = base.scheme?.lowercase() ?: return false
    val candidateScheme = candidate.scheme?.lowercase() ?: return false
    if (baseScheme !in setOf("http", "https") || candidateScheme != baseScheme) {
        return false
    }

    val baseHost = base.host?.lowercase() ?: return false
    val candidateHost = candidate.host?.lowercase() ?: return false

    return baseHost == candidateHost && effectivePort(base) == effectivePort(candidate)
}

private fun effectivePort(uri: URI): Int {
    if (uri.port >= 0) {
        return uri.port
    }

    return if (uri.scheme.equals("https", ignoreCase = true)) 443 else 80
}
