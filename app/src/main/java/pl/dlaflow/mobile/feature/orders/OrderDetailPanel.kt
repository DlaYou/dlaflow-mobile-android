package pl.dlaflow.mobile.feature.orders

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Duration
import java.time.OffsetDateTime
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.core.designsystem.DlaFlowCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowBackHeader
import pl.dlaflow.mobile.core.designsystem.DlaFlowConfirmationDialog
import pl.dlaflow.mobile.core.designsystem.DlaFlowDimensions
import pl.dlaflow.mobile.core.designsystem.DlaFlowKeyValue
import pl.dlaflow.mobile.core.designsystem.DlaFlowSecondaryButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowSkeletonBlock
import pl.dlaflow.mobile.core.designsystem.DlaFlowStateCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowThumbnail
import pl.dlaflow.mobile.core.designsystem.DlaFlowThumbnailLoader
import pl.dlaflow.mobile.core.designsystem.dlaFlowHexColor
import pl.dlaflow.mobile.core.state.DlaFlowUiMessage
import pl.dlaflow.mobile.core.state.DlaFlowUiState
import pl.dlaflow.mobile.core.text.displayOrderNumber

internal fun orderMessagesPreview(messages: List<OrderMessage>): List<OrderMessage> =
    messages.sortedByDescending { it.messageAt }.take(3)

@Composable
internal fun OrderDetailPanel(
    colors: DlaFlowComposeColors,
    orderNumber: String,
    state: DlaFlowUiState<OrderDetailContent>?,
    thumbnailLoader: DlaFlowThumbnailLoader,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onOpenMessages: (String) -> Unit = {},
    onChangeFolder: (String, Boolean) -> Unit = { _, _ -> },
    isChangingFolder: Boolean = false,
    folderChangeMessage: DlaFlowUiMessage? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DlaFlowBackHeader(
            colors = colors,
            title = displayOrderNumber(orderNumber).takeIf { it.isNotBlank() }
                ?.let { stringResource(R.string.orders_number, it) }
                ?: stringResource(R.string.orders_detail_title),
            subtitle = "",
            backContentDescription = stringResource(R.string.orders_detail_back),
            onBack = onClose,
        )
        folderChangeMessage?.let { message ->
            DlaFlowStateCard(
                colors = colors,
                icon = Icons.Rounded.Warning,
                iconColor = colors.orange,
                title = stringResource(message.titleRes),
                description = stringResource(message.descriptionRes),
            )
        }
        when (state) {
            null, DlaFlowUiState.Loading -> OrderDetailSkeleton(colors)
            is DlaFlowUiState.Content -> {
                if (state.data.inTrash && state.data.canChangeFolder && state.data.folderOrderId.isNotBlank()) {
                    OrderRestoreAction(colors, state.data, isChangingFolder, onChangeFolder)
                }
                OrderDetailContentBody(colors, state.data, thumbnailLoader, onOpenMessages)
            }
            is DlaFlowUiState.Offline -> state.lastContent?.let { OrderDetailContentBody(colors, it, thumbnailLoader, onOpenMessages) }
                ?: OrderDetailFailure(colors, state = state, onRetry = onRetry)
            is DlaFlowUiState.Error -> OrderDetailFailure(colors, state = state, onRetry = onRetry)
            DlaFlowUiState.Empty -> Text(stringResource(R.string.orders_detail_load_failed), color = colors.textMuted, fontSize = 12.sp)
            DlaFlowUiState.NoAccess -> Unit
        }
    }
}

@Composable
private fun OrderDetailSkeleton(colors: DlaFlowComposeColors) {
    DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth().height(146.dp))
    repeat(2) {
        DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth().height(92.dp))
    }
}

@Composable
private fun OrderDetailFailure(
    colors: DlaFlowComposeColors,
    state: DlaFlowUiState<OrderDetailContent>,
    onRetry: () -> Unit,
) {
    val message = (state as? DlaFlowUiState.Error)?.message
    DlaFlowStateCard(
        colors = colors,
        icon = Icons.Rounded.Warning,
        iconColor = colors.orange,
        title = message?.let { stringResource(it.titleRes) } ?: stringResource(R.string.mobile_error_offline_title),
        description = message?.let { stringResource(it.descriptionRes) } ?: stringResource(R.string.mobile_error_offline_description),
    )
    if (message?.retryable != false) {
        DlaFlowSecondaryButton(
            colors = colors,
            icon = Icons.Rounded.Refresh,
            text = stringResource(R.string.orders_retry),
            onClick = onRetry,
        )
    }
}

@Composable
private fun OrderRestoreAction(
    colors: DlaFlowComposeColors,
    order: OrderDetailContent,
    isChangingFolder: Boolean,
    onChangeFolder: (String, Boolean) -> Unit,
) {
    var showConfirmation by remember(order.folderOrderId, order.inTrash) { mutableStateOf(false) }
    val actionLabel = stringResource(R.string.orders_folder_restore)
    DlaFlowSecondaryButton(
        colors = colors,
        icon = Icons.Rounded.Refresh,
        text = stringResource(R.string.orders_folder_changing).takeIf { isChangingFolder } ?: actionLabel,
        enabled = !isChangingFolder,
        onClick = { showConfirmation = true },
    )
    if (showConfirmation) {
        DlaFlowConfirmationDialog(
            colors = colors,
            title = actionLabel,
            description = stringResource(R.string.orders_folder_confirm_restore_description),
            confirmLabel = stringResource(R.string.orders_folder_confirm),
            dismissLabel = stringResource(R.string.orders_folder_cancel),
            destructive = false,
            onConfirm = {
                showConfirmation = false
                onChangeFolder(order.folderOrderId, false)
            },
            onDismiss = { showConfirmation = false },
        )
    }
}

@Composable
private fun OrderDetailContentBody(
    colors: DlaFlowComposeColors,
    order: OrderDetailContent,
    thumbnailLoader: DlaFlowThumbnailLoader,
    onOpenMessages: (String) -> Unit,
) {
    OrderDetailSummary(colors, order)
    if (order.internalNotes.isNotEmpty()) {
        OrderDetailSection(colors, stringResource(R.string.orders_section_internal_notes)) {
            order.internalNotes.forEach { note ->
                OrderDetailListRow(
                    colors = colors,
                    title = note.author.ifBlank { stringResource(R.string.orders_value_panel) },
                    subtitle = note.body,
                    value = orderRelativeTime(note.messageAt),
                )
            }
        }
    }
    OrderDetailSection(colors, stringResource(R.string.orders_section_products)) {
        OrderDetailProductRows(colors, order, thumbnailLoader)
    }
    OrderDetailSection(colors, stringResource(R.string.orders_section_delivery)) {
        OrderDetailDeliveryCard(colors, order)
    }
    if (order.shipments.isNotEmpty()) {
        OrderDetailSection(colors, stringResource(R.string.orders_section_shipments)) {
            order.shipments.forEach { shipment ->
                val timing = ordersShipmentTimingPresentation(
                    shipmentStage = shipment.stage,
                    shippedAt = shipment.shippedAt,
                    deliveredAt = shipment.deliveredAt,
                    shippingDeadlineAt = order.shippingDeadlineAt,
                    orderStatus = order.status,
                )
                val value = timing?.let {
                    val timingLabel = when (it.kind) {
                        OrdersShipmentTimingKind.SHIPPED -> stringResource(R.string.orders_label_shipped_at)
                        OrdersShipmentTimingKind.DELIVERED -> stringResource(R.string.orders_label_delivered_at)
                        OrdersShipmentTimingKind.DEADLINE -> if (shipment.labelReady) stringResource(R.string.orders_value_label_ready) else shipment.status
                    }
                    "$timingLabel: ${ordersShipmentTimingValue(it)}"
                }.orEmpty()
                OrderDetailListRow(
                    colors,
                    shipment.carrier.ifBlank { stringResource(R.string.orders_value_shipment) },
                    shipment.status,
                    value,
                )
            }
        }
    }
    if (order.messages.isNotEmpty()) {
        OrderDetailSection(colors, stringResource(R.string.orders_section_messages)) {
            val recentMessages = orderMessagesPreview(order.messages)
            recentMessages.forEach { message ->
                OrderDetailListRow(
                    colors,
                    message.author.ifBlank { stringResource(R.string.orders_value_customer) },
                    message.body,
                    orderRelativeTime(message.messageAt),
                )
            }
            val threadId = recentMessages.firstNotNullOfOrNull { it.threadId.takeIf(String::isNotBlank) }
            if (threadId != null) Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = DlaFlowDimensions.minimumTouchTarget)
                    .clickable(role = Role.Button) { onOpenMessages(threadId) }
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = stringResource(R.string.orders_messages_view_conversation),
                    color = colors.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
    OrderDetailSecondaryInfo(colors, order)
}

@Composable
private fun OrderDetailSummary(colors: DlaFlowComposeColors, order: OrderDetailContent) {
    val shipment = order.shipments.firstOrNull()
    val timing = ordersShipmentTimingPresentation(
        shipmentStage = shipment?.stage.orEmpty(),
        shippedAt = shipment?.shippedAt.orEmpty(),
        deliveredAt = shipment?.deliveredAt.orEmpty(),
        shippingDeadlineAt = order.shippingDeadlineAt,
        orderStatus = order.status,
    )
    val statusColor = dlaFlowHexColor(order.statusColor) ?: ordersToneColor(colors, order.statusTone)
    DlaFlowCard(colors, accent = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(stringResource(R.string.orders_metric_value), color = colors.textMuted, fontSize = 12.sp)
                Text(
                    text = formatOrdersMoney(order.amount, order.currency),
                    color = colors.textStrong,
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.orders_status_fulfillment_label), color = colors.textMuted, fontSize = 12.sp)
                Text(
                    text = ordersStatusValue(order.status, stringResource(R.string.orders_status_check)),
                    color = statusColor,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = colors.borderSubtle)
        DlaFlowKeyValue(
            colors,
            stringResource(R.string.orders_section_payment),
            ordersStatusValue(order.payment.status, stringResource(R.string.orders_value_check)),
        )
        if (timing != null) {
            val label = when (timing.kind) {
                OrdersShipmentTimingKind.SHIPPED -> R.string.orders_label_shipped_at
                OrdersShipmentTimingKind.DELIVERED -> R.string.orders_label_delivered_at
                OrdersShipmentTimingKind.DEADLINE -> R.string.orders_label_shipping_deadline
            }
            val value = if (shipment == null) {
                ordersShippingDeadlineLabel(timing.shippingDeadlineAt)
            } else {
                ordersShipmentTimingValue(timing)
            }
            val overdue = timing.kind == OrdersShipmentTimingKind.DEADLINE &&
                ordersDeadlinePresentation(timing.shippingDeadlineAt).kind == OrdersDeadlineKind.OVERDUE
            OrderDetailColoredValue(
                colors = colors,
                label = stringResource(label),
                value = value,
                color = if (overdue) colors.danger else colors.textStrong,
            )
            if (timing.kind != OrdersShipmentTimingKind.DEADLINE) {
                val originalDeadline = ordersDisplayTimestamp(order.shippingDeadlineAt)
                if (originalDeadline.isNotEmpty()) {
                    OrderDetailColoredValue(
                        colors = colors,
                        label = stringResource(R.string.orders_label_original_shipping_deadline),
                        value = originalDeadline,
                        color = colors.textStrong,
                    )
                }
            }
        }
        DlaFlowKeyValue(
            colors,
            stringResource(R.string.orders_label_ordered_at),
            ordersDisplayTimestamp(order.createdAt).ifBlank { stringResource(R.string.orders_value_missing) },
        )
    }
}

@Composable
private fun OrderDetailSecondaryInfo(colors: DlaFlowComposeColors, order: OrderDetailContent) {
    val missing = stringResource(R.string.orders_value_missing)
    DlaFlowCard(colors) {
        OrderDetailDisclosure(colors, order.id, stringResource(R.string.orders_section_customer)) {
            DlaFlowKeyValue(colors, stringResource(R.string.orders_label_customer_name), order.customer.name.ifBlank { missing }, adaptive = true)
            DlaFlowKeyValue(colors, stringResource(R.string.orders_label_phone), order.customer.phone.ifBlank { missing }, adaptive = true)
            DlaFlowKeyValue(colors, stringResource(R.string.orders_label_email), order.customer.email.ifBlank { missing }, adaptive = true)
            DlaFlowKeyValue(colors, stringResource(R.string.orders_label_login), order.customer.nick.ifBlank { missing }, adaptive = true)
        }
        HorizontalDivider(color = colors.borderSubtle)
        OrderDetailDisclosure(colors, order.id, stringResource(R.string.orders_section_payment_details)) {
            DlaFlowKeyValue(colors, stringResource(R.string.orders_label_payment_method), order.payment.method.ifBlank { missing }, adaptive = true)
            DlaFlowKeyValue(
                colors,
                stringResource(R.string.orders_label_paid),
                formatOrdersMoney(order.payment.paidAmount, order.payment.currency.ifBlank { order.currency }),
            )
        }
    }
}

@Composable
private fun OrderDetailDisclosure(
    colors: DlaFlowComposeColors,
    orderId: String,
    title: String,
    content: @Composable () -> Unit,
) {
    var expanded by rememberSaveable(orderId) { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = DlaFlowDimensions.minimumTouchTarget)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(if (expanded) R.string.orders_detail_collapse else R.string.orders_detail_expand),
                onClick = { expanded = !expanded },
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = colors.textStrong,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(20.dp),
        )
    }
    if (expanded) {
        content()
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun OrderDetailProductRows(
    colors: DlaFlowComposeColors,
    order: OrderDetailContent,
    thumbnailLoader: DlaFlowThumbnailLoader,
) {
    val items = order.items.ifEmpty {
        listOf(
            OrderItem(
                id = "",
                name = order.productSummary.ifBlank { stringResource(R.string.orders_value_product) },
                sku = "",
                quantity = order.itemCount,
                lineTotal = order.amount,
                unitPrice = order.amount,
            ),
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("orders_detail_product_card")
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(color = colors.borderSubtle)
            OrderDetailProductRow(colors, item, order.currency, thumbnailLoader)
        }
    }
}

@Composable
private fun OrderDetailProductRow(
    colors: DlaFlowComposeColors,
    item: OrderItem,
    currency: String,
    thumbnailLoader: DlaFlowThumbnailLoader,
) {
    var showPhoto by rememberSaveable(item.id, item.image) { mutableStateOf(false) }
    val photoActionLabel = stringResource(R.string.orders_open_product_photo, item.name)
    val photoAction = if (item.image.isBlank()) Modifier else Modifier
        .clickable(role = Role.Button) { showPhoto = true }
        .semantics { contentDescription = photoActionLabel }
    val total = item.lineTotal.takeIf { it > 0.0 } ?: item.unitPrice * item.quantity.coerceAtLeast(1)
    val identifiers = listOfNotNull(
        item.sku.takeIf { it.isNotBlank() }?.let { stringResource(R.string.orders_value_sku, it) },
        item.variantId.takeIf { it.isNotBlank() }?.let { stringResource(R.string.orders_value_variant, it) },
    ).joinToString(" · ")
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DlaFlowThumbnail(
            colors = colors,
            url = item.image,
            loader = thumbnailLoader,
            modifier = Modifier
                .size(if (item.image.isBlank()) 48.dp else 112.dp)
                .testTag("orders_detail_product_photo")
                .then(photoAction),
            contentScale = ContentScale.Fit,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = item.name,
                color = colors.textStrong,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
            )
            if (identifiers.isNotBlank()) {
                Text(identifiers, color = colors.textMuted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Text(
                text = stringResource(R.string.orders_value_quantity, item.quantity) + " · " +
                    formatOrdersMoney(total, currency),
                color = colors.textStrong,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
    if (showPhoto && item.image.isNotBlank()) {
        OrderProductPhotoPreview(
            colors = colors,
            item = item,
            loader = thumbnailLoader,
            onDismiss = { showPhoto = false },
        )
    }
}

@Composable
private fun OrderDetailColoredValue(
    colors: DlaFlowComposeColors,
    label: String,
    value: String,
    color: Color,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = DlaFlowDimensions.rowVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(label, color = colors.textMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun OrderDetailDeliveryCard(colors: DlaFlowComposeColors, order: OrderDetailContent) {
    val shipment = order.shipments.firstOrNull()
    val carrier = shipment?.carrier.orEmpty().ifBlank { order.delivery.method }
    val logo = ordersCarrierLogoResource(carrier, colors.dark)
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface)
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (logo != null) {
                androidx.compose.foundation.Image(
                    painter = painterResource(logo),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().padding(5.dp).testTag("orders_detail_carrier_logo"),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.LocalShipping,
                    contentDescription = stringResource(R.string.orders_value_delivery),
                    tint = colors.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                order.delivery.method.ifBlank { carrier.ifBlank { stringResource(R.string.orders_value_delivery) } },
                color = colors.textStrong,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(orderAddressLabel(order.delivery.address), color = colors.textMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
    Spacer(Modifier.height(12.dp))
    HorizontalDivider(color = colors.borderSubtle)
    Spacer(Modifier.height(9.dp))
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.orders_label_tracking), color = colors.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(3.dp))
        Text(
            shipment?.trackingNumber?.ifBlank { stringResource(R.string.orders_value_tracking_missing) }
                ?: stringResource(R.string.orders_value_tracking_missing),
            color = colors.textStrong,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 17.sp,
        )
    }
    OrdersRelatedCounts(
        colors = colors,
        messages = order.messages.size,
        shipments = order.shipments.size,
        documents = order.documentsCount,
    )
}

@Composable
private fun OrderDetailSection(
    colors: DlaFlowComposeColors,
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    DlaFlowCard(colors) {
        Text(title, color = colors.textStrong, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 20.sp)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun OrderDetailListRow(
    colors: DlaFlowComposeColors,
    title: String,
    subtitle: String,
    value: String,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textStrong, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = colors.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
            }
        }
        if (value.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(value, color = colors.textStrong, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun orderAddressLabel(address: OrderAddress): String {
    val label = listOf(
        address.name,
        address.company,
        address.pointName,
        address.street,
        listOf(address.postalCode, address.city).filter { it.isNotBlank() }.joinToString(" "),
        address.country,
    ).filter { it.isNotBlank() }.joinToString("\n")
    return label.ifBlank { stringResource(R.string.orders_value_no_address) }
}

@Composable
private fun orderRelativeTime(value: String): String {
    val minutes = runCatching {
        Duration.between(OffsetDateTime.parse(value), OffsetDateTime.now()).toMinutes().coerceAtLeast(0)
    }.getOrNull() ?: return ""
    return when {
        minutes < 1 -> stringResource(R.string.orders_time_now)
        minutes < 60 -> stringResource(R.string.orders_time_minutes_ago, minutes)
        minutes < 24 * 60 -> stringResource(R.string.orders_time_hours, minutes / 60)
        else -> stringResource(R.string.orders_time_days, minutes / (24 * 60))
    }
}
