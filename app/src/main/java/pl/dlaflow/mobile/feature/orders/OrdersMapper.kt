package pl.dlaflow.mobile.feature.orders

import pl.dlaflow.mobile.MobileOrderAddress
import pl.dlaflow.mobile.MobileOrderDetail
import pl.dlaflow.mobile.MobileOrderFilter
import pl.dlaflow.mobile.MobileOrderListItem
import pl.dlaflow.mobile.MobileOrdersPage
import pl.dlaflow.mobile.core.text.normalizeMessageBodyText
import pl.dlaflow.mobile.core.text.normalizeMessageText
import pl.dlaflow.mobile.normalizeMobileOrderMediaUrl

internal fun MobileOrdersPage.toOrdersListContent() = OrdersListContent(
    items = data.map(MobileOrderListItem::toOrdersListItem),
    total = total,
    nextOffset = nextOffset,
    supportsTrash = supportsTrash,
    filterCounts = filterCounts?.let { counts ->
        OrdersFilterCounts(counts.all, counts.new, counts.toShip, counts.overdue)
    },
)
internal fun MobileOrderListItem.toOrdersListItem() = OrdersListItem(
    id = id,
    orderNumber = orderNumber,
    amount = amount,
    currency = currency,
    customer = customer,
    channel = channel,
    createdAt = createdAt,
    shippingDeadlineAt = shippingDeadlineAt,
    shipmentStatus = shipmentStatus,
    shipmentStage = shipmentStage,
    shippedAt = shippedAt,
    deliveredAt = deliveredAt,
    itemCount = itemCount,
    productSummary = productSummary,
    paymentStatus = paymentStatus,
    paymentTone = paymentTone,
    phone = phone,
    shippingMethod = shippingMethod,
    status = status,
    statusTone = statusTone,
    statusColor = statusColor,
    thumbnailUrl = thumbnailUrl,
    badges = OrdersBadges(
        documents = badges.documents,
        messages = badges.messages,
        shipments = badges.shipments,
    ),
    productNames = productNames,
    products = productItems.map { product ->
        OrdersListProduct(
            image = product.image,
            name = product.name,
            quantity = product.quantity,
            sku = product.sku,
        )
    },
)

internal fun MobileOrderDetail.toOrderDetailContent() = OrderDetailContent(
    id = id,
    orderNumber = orderNumber,
    amount = amount,
    currency = currency,
    createdAt = createdAt,
    shippingDeadlineAt = shippingDeadlineAt,
    status = status,
    statusTone = statusTone,
    statusColor = statusColor,
    productSummary = productSummary,
    itemCount = itemCount,
    customer = OrderCustomer(
        name = customer.name,
        email = customer.email,
        nick = customer.nick,
        phone = customer.phone,
    ),
    delivery = OrderDelivery(
        address = delivery.address.toOrderAddress(),
        method = delivery.method,
    ),
    payment = OrderPayment(
        currency = payment.currency,
        method = payment.method,
        paidAmount = payment.paidAmount,
        status = payment.status,
        tone = payment.tone,
    ),
    items = items.map { item ->
        OrderItem(
            id = item.id,
            name = item.name,
            sku = item.sku,
            quantity = item.quantity,
            lineTotal = item.lineTotal,
            unitPrice = item.unitPrice,
                image = normalizeMobileOrderMediaUrl(item.image),
            variantId = item.variantId,
        )
    },
    shipments = shipments.map { shipment ->
        OrderShipment(
            id = shipment.id,
            carrier = shipment.carrier,
            labelReady = shipment.labelReady,
            stage = shipment.stage,
            status = shipment.status,
            trackingNumber = shipment.trackingNumber,
            shippedAt = shipment.shippedAt,
            deliveredAt = shipment.deliveredAt,
        )
    },
    messages = messages.map { message ->
        OrderMessage(
            id = message.id,
            author = normalizeMessageText(message.author),
            body = normalizeMessageBodyText(message.body),
            messageAt = message.messageAt,
            threadId = message.threadId,
        )
    },
    internalNotes = internalNotes.map { note ->
        OrderMessage(
            id = note.id,
            author = normalizeMessageText(note.author),
            body = normalizeMessageBodyText(note.body),
            messageAt = note.messageAt,
            threadId = note.threadId,
        )
    },
    documentsCount = documents.size,
    documents = documents.filter { it.id.isNotBlank() }.map {
        OrderDocument(it.id, it.type, it.number, it.status, it.documentKind, it.hasPdf)
    },
    internalNotesCount = internalNotes.size,
    statusHistoryCount = statusHistory.size,
    inTrash = inTrash,
    canChangeFolder = canChangeFolder,
    folderOrderId = folderOrderId,
)

internal fun OrdersFilter.toMobileOrderFilter(): MobileOrderFilter = when (this) {
    OrdersFilter.ALL -> MobileOrderFilter.ALL
    OrdersFilter.NEW -> MobileOrderFilter.NEW
    OrdersFilter.TO_SHIP -> MobileOrderFilter.TO_SHIP
    OrdersFilter.OVERDUE -> MobileOrderFilter.OVERDUE
    OrdersFilter.PROBLEMS -> MobileOrderFilter.PROBLEMS
    OrdersFilter.MESSAGES -> MobileOrderFilter.MESSAGES
    OrdersFilter.TRASH -> MobileOrderFilter.TRASH
}

private fun MobileOrderAddress.toOrderAddress() = OrderAddress(
    name = name,
    company = company,
    pointName = pointName,
    street = street,
    postalCode = postalCode,
    city = city,
    country = country,
    phone = phone,
)
