package pl.dlaflow.mobile.feature.orders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.core.designsystem.DlaFlowCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowDimensions
import pl.dlaflow.mobile.core.designsystem.DlaFlowHeaderIconButton

@Composable
internal fun OrderRelatedDialog(
    colors: DlaFlowComposeColors,
    order: OrderDetailContent,
    section: OrderRelatedSection,
    documentLoader: OrderDocumentLoader?,
    onOpenMessages: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedDocument by remember(order.orderNumber, section) { mutableStateOf<OrderDocument?>(null) }
    val document = selectedDocument
    if (document != null && documentLoader != null) {
        OrderDocumentPreview(colors, order.orderNumber, document, documentLoader) { selectedDocument = null }
        return
    }
    val title = stringResource(when (section) {
        OrderRelatedSection.DOCUMENTS -> R.string.orders_section_documents
        OrderRelatedSection.MESSAGES -> R.string.orders_section_messages
        OrderRelatedSection.SHIPMENTS -> R.string.orders_section_shipments
    })
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
    ) {
        DlaFlowCard(colors) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = colors.textStrong, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                DlaFlowHeaderIconButton(
                    colors = colors,
                    icon = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.orders_related_close),
                    onClick = onDismiss,
                )
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag("orders_related_dialog")) {
                when (section) {
                    OrderRelatedSection.DOCUMENTS -> {
                        if (order.documents.isEmpty()) OrderRelatedEmpty(colors)
                        order.documents.forEach { entry ->
                            OrderDocumentRow(colors, entry, documentLoader != null) { selectedDocument = entry }
                        }
                    }
                    OrderRelatedSection.MESSAGES -> {
                        if (order.messages.isEmpty()) OrderRelatedEmpty(colors)
                        OrderMessageRows(colors, order.messages.sortedByDescending { it.messageAt }, onOpenMessages)
                    }
                    OrderRelatedSection.SHIPMENTS -> {
                        if (order.shipments.isEmpty()) OrderRelatedEmpty(colors)
                        OrderShipmentRows(colors, order)
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderRelatedEmpty(colors: DlaFlowComposeColors) {
    Text(stringResource(R.string.orders_related_empty), color = colors.textMuted, fontSize = 13.sp)
}

@Composable
internal fun orderDocumentTitle(document: OrderDocument): String = stringResource(when {
    document.documentKind.equals("correction", ignoreCase = true) || document.type.contains("correction", ignoreCase = true) ->
        R.string.orders_document_correction
    document.type.equals("receipt", ignoreCase = true) -> R.string.orders_document_receipt
    document.type.equals("invoice", ignoreCase = true) -> R.string.orders_document_invoice
    else -> R.string.orders_document_other
})

@Composable
private fun OrderDocumentRow(
    colors: DlaFlowComposeColors,
    document: OrderDocument,
    canLoad: Boolean,
    onOpen: () -> Unit,
) {
    val available = canLoad && document.id.isNotBlank() && document.hasPdf != false
    val click = if (available) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = DlaFlowDimensions.minimumTouchTarget)
            .then(click).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(orderDocumentTitle(document), color = colors.textStrong, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (document.number.isNotBlank()) Text(document.number, color = colors.textMuted, fontSize = 12.sp)
        }
        Text(
            stringResource(if (available) R.string.orders_document_pdf_open else R.string.orders_document_pdf_unavailable),
            color = if (available) colors.primary else colors.textMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
internal fun OrderShipmentRows(colors: DlaFlowComposeColors, order: OrderDetailContent) {
    order.shipments.forEach { shipment ->
        val timing = ordersShipmentTimingPresentation(
            shipmentStage = shipment.stage,
            shippedAt = shipment.shippedAt,
            deliveredAt = shipment.deliveredAt,
            shippingDeadlineAt = order.shippingDeadlineAt,
            orderStatus = order.status,
        )
        val value = timing?.let {
            val label = when (it.kind) {
                OrdersShipmentTimingKind.SHIPPED -> stringResource(R.string.orders_label_shipped_at)
                OrdersShipmentTimingKind.DELIVERED -> stringResource(R.string.orders_label_delivered_at)
                OrdersShipmentTimingKind.DEADLINE -> if (shipment.labelReady) stringResource(R.string.orders_value_label_ready) else shipment.status
            }
            listOf(label, ordersShipmentTimingValue(it)).filter(String::isNotBlank).joinToString(" · ")
        }.orEmpty()
        OrderDetailListRow(
            colors,
            shipment.carrier.ifBlank { stringResource(R.string.orders_value_shipment) },
            shipment.status,
            value,
        )
        SelectionContainer {
            Text(
                shipment.trackingNumber.ifBlank { stringResource(R.string.orders_value_tracking_missing) },
                color = colors.textMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }
}

@Composable
internal fun OrderMessageRows(colors: DlaFlowComposeColors, messages: List<OrderMessage>, onOpenMessages: (String) -> Unit) {
    messages.forEach { message ->
        val click = if (message.threadId.isNotBlank()) {
            Modifier.heightIn(min = DlaFlowDimensions.minimumTouchTarget)
                .clickable(role = Role.Button) { onOpenMessages(message.threadId) }
        } else Modifier
        Row(Modifier.fillMaxWidth().then(click), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                OrderDetailListRow(
                    colors,
                    message.author.ifBlank { stringResource(R.string.orders_value_customer) },
                    message.body,
                    orderRelativeTime(message.messageAt),
                )
            }
            if (message.threadId.isNotBlank()) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.orders_messages_view_conversation),
                    tint = colors.primary,
                )
            }
        }
    }
}
