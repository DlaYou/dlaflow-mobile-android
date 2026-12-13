package pl.dlaflow.mobile.feature.orders

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.core.designsystem.DlaFlowCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowFilterChip
import pl.dlaflow.mobile.core.designsystem.DlaFlowInter
import pl.dlaflow.mobile.core.designsystem.DlaFlowHeaderIconButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowSearchField
import pl.dlaflow.mobile.core.designsystem.DlaFlowSecondaryButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowSkeletonBlock
import pl.dlaflow.mobile.core.designsystem.DlaFlowStateCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowStatusField
import pl.dlaflow.mobile.core.designsystem.dlaFlowHexColor
import pl.dlaflow.mobile.core.designsystem.DlaFlowStatusTone
import pl.dlaflow.mobile.core.designsystem.DlaFlowThumbnail
import pl.dlaflow.mobile.core.designsystem.DlaFlowThumbnailLoader
import pl.dlaflow.mobile.core.state.DlaFlowUiState

@Composable
internal fun OrdersFeatureScreen(
    colors: DlaFlowComposeColors,
    modifier: Modifier = Modifier,
    state: OrdersUiState,
    thumbnailLoader: DlaFlowThumbnailLoader,
    leadContent: @Composable () -> Unit,
    leadLoadingContent: @Composable () -> Unit = {},
    onAction: (OrdersAction) -> Unit,
    onOpenMessages: (String) -> Unit = {},
) {
    val content = state.listContentOrNull()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("orders_feature_root"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val detailRoute = state.route as? OrdersRoute.Detail
        if (detailRoute != null) {
            OrderDetailPanel(
                colors = colors,
                orderNumber = detailRoute.orderNumber,
                state = state.detailState,
                thumbnailLoader = thumbnailLoader,
                onClose = { onAction(OrdersAction.CloseDetail) },
                onRetry = { onAction(OrdersAction.Retry) },
                onOpenMessages = onOpenMessages,
                onChangeFolder = { id, inTrash -> onAction(OrdersAction.ChangeFolder(id, inTrash)) },
                isChangingFolder = state.isChangingFolder,
                folderChangeMessage = state.folderChangeMessage,
            )
            return@Column
        }

        val isTrash = state.query.filter == OrdersFilter.TRASH
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isTrash) {
                DlaFlowHeaderIconButton(
                    colors = colors,
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.orders_back_to_active),
                    onClick = { onAction(OrdersAction.FilterChanged(OrdersFilter.ALL)) },
                )
            }
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(if (isTrash) R.string.orders_filter_trash else R.string.orders_title),
                    color = colors.textStrong,
                    fontSize = 16.5.sp,
                    fontFamily = DlaFlowInter,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            DlaFlowHeaderIconButton(
                colors = colors,
                icon = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.orders_refresh),
                enabled = !state.isRefreshing && state.activeListRequestId == null,
                onClick = { onAction(OrdersAction.Refresh) },
            )
            if (state.supportsTrash && !isTrash && state.listState != DlaFlowUiState.NoAccess) {
                DlaFlowHeaderIconButton(
                    colors = colors,
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.orders_open_trash),
                    onClick = { onAction(OrdersAction.FilterChanged(OrdersFilter.TRASH)) },
                )
            }
        }
        DlaFlowSearchField(
            colors = colors,
            value = state.query.search,
            placeholder = stringResource(R.string.orders_search_placeholder),
            placeholderFontSize = 11.sp,
            onValueChange = { onAction(OrdersAction.SearchChanged(it)) },
        )
        if (!isTrash) {
            OrdersFilterChips(
                colors = colors,
                selected = state.query.filter,
                counts = state.filterCounts,
                onFilterChange = { onAction(OrdersAction.FilterChanged(it)) },
            )
        }

        if (state.listState == DlaFlowUiState.NoAccess) {
            DlaFlowStateCard(
                colors = colors,
                icon = Icons.Rounded.Warning,
                iconColor = colors.danger,
                title = stringResource(R.string.orders_no_access_title),
                description = stringResource(R.string.orders_no_access_description),
            )
            return@Column
        }

        state.folderChangeMessage?.let { message ->
            val succeeded = message.titleRes == message.descriptionRes
            DlaFlowStateCard(
                colors = colors,
                icon = if (succeeded) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                iconColor = if (succeeded) colors.success else colors.orange,
                title = stringResource(message.titleRes),
                description = if (succeeded) "" else stringResource(message.descriptionRes),
            )
        }
        if (state.isRefreshing) {
            if (!isTrash) leadLoadingContent()
            OrdersListSkeleton(colors)
        } else {
            if (!isTrash) leadContent()
            when (val listState = state.listState) {
                DlaFlowUiState.Loading -> OrdersListSkeleton(colors)
                DlaFlowUiState.Empty -> OrdersEmptyState(colors, isTrash)
                is DlaFlowUiState.Content -> OrdersList(
                    colors = colors,
                    content = listState.data,
                    thumbnailLoader = thumbnailLoader,
                    onOpenOrder = { onAction(OrdersAction.OpenOrder(it)) },
                )
                is DlaFlowUiState.Offline -> listState.lastContent?.let { retained ->
                    OrdersList(
                        colors = colors,
                        content = retained,
                        thumbnailLoader = thumbnailLoader,
                        onOpenOrder = { onAction(OrdersAction.OpenOrder(it)) },
                    )
                    OrdersFailureState(colors, state, onAction)
                } ?: OrdersFailureState(colors, state, onAction)

                is DlaFlowUiState.Error -> OrdersFailureState(colors, state, onAction)
                DlaFlowUiState.NoAccess -> Unit
            }
        }
        if (!state.isRefreshing && content?.nextOffset != null && content.items.isNotEmpty()) {
            DlaFlowSecondaryButton(
                colors = colors,
                icon = Icons.Rounded.Refresh,
                text = stringResource(if (state.isLoadingMore) R.string.orders_loading_more else R.string.orders_load_more),
                enabled = !state.isLoadingMore,
                onClick = { onAction(OrdersAction.LoadMore) },
            )
        }
    }
}

@Composable
private fun OrdersFilterChips(
    colors: DlaFlowComposeColors,
    selected: OrdersFilter,
    counts: OrdersFilterCounts?,
    onFilterChange: (OrdersFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("orders_categories")
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        visibleOrdersFilters.forEach { filter ->
            DlaFlowFilterChip(
                colors = colors,
                label = ordersFilterLabel(filter),
                count = counts?.countFor(filter),
                tabStyle = true,
                selected = filter == selected,
                modifier = Modifier.width(IntrinsicSize.Max),
                onClick = { onFilterChange(filter) },
            )
        }
    }
}

@Composable
private fun ordersUsesCompactLayout(): Boolean =
    LocalConfiguration.current.screenWidthDp < 480 && LocalDensity.current.fontScale >= 1.2f

@Composable
private fun OrdersListSkeleton(colors: DlaFlowComposeColors) {
    Column(
        modifier = Modifier.testTag("orders_list_skeleton"),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        repeat(3) {
            DlaFlowCard(colors) {
                Column {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f)) {
                            DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.54f).height(15.dp))
                            Spacer(Modifier.height(5.dp))
                            DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.38f).height(10.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        DlaFlowSkeletonBlock(colors, Modifier.width(68.dp).height(15.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        repeat(2) {
                            Column(modifier = Modifier.weight(1f)) {
                                DlaFlowSkeletonBlock(
                                    colors,
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(ordersProductImageAspectRatio(2)),
                                    radius = 8.dp,
                                )
                                Spacer(Modifier.height(6.dp))
                                DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.82f).height(11.dp))
                                Spacer(Modifier.height(4.dp))
                                DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.56f).height(9.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        repeat(2) {
                            DlaFlowSkeletonBlock(
                                colors,
                                Modifier.weight(1f).height(42.dp),
                                radius = 8.dp,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        repeat(2) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.42f).height(9.dp))
                                DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.76f).height(12.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.46f).height(9.dp))
                        Spacer(Modifier.weight(1f))
                        DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.23f).height(9.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun OrdersEmptyState(colors: DlaFlowComposeColors, trash: Boolean = false) {
    DlaFlowStateCard(
        colors = colors,
        icon = Icons.Rounded.Search,
        iconColor = colors.textMuted,
        title = stringResource(if (trash) R.string.orders_trash_empty_title else R.string.orders_empty_title),
        description = stringResource(if (trash) R.string.orders_trash_empty_description else R.string.orders_empty_description),
    )
}

@Composable
private fun OrdersFailureState(
    colors: DlaFlowComposeColors,
    state: OrdersUiState,
    onAction: (OrdersAction) -> Unit,
) {
    val message = when (val current = state.listState) {
        is DlaFlowUiState.Error -> current.message
        else -> state.transientMessage
    }
    DlaFlowStateCard(
        colors = colors,
        icon = Icons.Rounded.Warning,
        iconColor = colors.orange,
        title = message?.let { stringResource(it.titleRes) } ?: stringResource(R.string.mobile_error_unknown_title),
        description = message?.let { stringResource(it.descriptionRes) } ?: stringResource(R.string.mobile_error_unknown_description),
    )
    if (message?.retryable != false) {
        DlaFlowSecondaryButton(
            colors = colors,
            icon = Icons.Rounded.Refresh,
            text = stringResource(R.string.orders_retry),
            onClick = { onAction(OrdersAction.Retry) },
        )
    }
}

@Composable
private fun OrdersList(
    colors: DlaFlowComposeColors,
    content: OrdersListContent,
    thumbnailLoader: DlaFlowThumbnailLoader,
    onOpenOrder: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        content.items.forEach { order ->
            OrdersListCard(colors, order, thumbnailLoader) { onOpenOrder(order.orderNumber) }
        }
    }
}

@Composable
private fun OrdersListCard(
    colors: DlaFlowComposeColors,
    order: OrdersListItem,
    thumbnailLoader: DlaFlowThumbnailLoader,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        DlaFlowCard(colors, accent = order.statusTone.equals("warning", ignoreCase = true)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(order.customer, color = colors.textStrong, fontSize = 14.5.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                stringResource(R.string.orders_number_channel, order.orderNumber, order.channel.ifBlank { stringResource(R.string.orders_value_panel) }),
                                color = colors.textMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            formatOrdersMoney(order.amount),
                            color = colors.textStrong,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OrdersProductStrip(colors, order, thumbnailLoader)
                    Spacer(Modifier.height(12.dp))
                    OrderStatusFields(colors, order)
                    Spacer(Modifier.height(10.dp))
                    OrderTimingLine(colors, order)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ordersQuickInfo(order), color = colors.textMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(ordersBadgeSummary(order), color = colors.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun OrdersProductStrip(
    colors: DlaFlowComposeColors,
    order: OrdersListItem,
    thumbnailLoader: DlaFlowThumbnailLoader,
) {
    val products = ordersDisplayProducts(order, stringResource(R.string.orders_value_product))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        products.take(2).forEachIndexed { index, product ->
            Column(
                modifier = if (products.size == 1) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier.weight(1f)
                },
            ) {
                DlaFlowThumbnail(
                    colors = colors,
                    url = product.image.ifBlank { if (index == 0) order.thumbnailUrl else "" },
                    loader = thumbnailLoader,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ordersProductImageAspectRatio(products.size)),
                    contentDescription = product.name,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = product.name,
                    color = colors.textStrong,
                    fontSize = 10.8.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 13.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                ordersProductMeta(product)?.let { meta ->
                    Text(
                        text = meta,
                        color = colors.textMuted,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        repeat((2 - products.size.coerceAtMost(2)).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
    if (products.size > 2) {
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.orders_products_more, products.size - 2),
            color = colors.primary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

internal fun ordersProductImageAspectRatio(productCount: Int): Float =
    if (productCount == 1) 1.7f else 1.45f

private fun ordersDisplayProducts(order: OrdersListItem, fallbackName: String): List<OrdersListProduct> {
    if (order.products.isNotEmpty()) return order.products
    val names = order.productNames.map(String::trim).filter(String::isNotBlank).distinct()
    if (names.isNotEmpty()) {
        return names.mapIndexed { index, name ->
            OrdersListProduct(
                image = if (index == 0) order.thumbnailUrl else "",
                name = name,
                quantity = 0,
                sku = "",
            )
        }
    }
    return listOf(
        OrdersListProduct(
            image = order.thumbnailUrl,
            name = order.productSummary.ifBlank { fallbackName },
            quantity = order.itemCount,
            sku = "",
        ),
    )
}

private fun ordersProductMeta(product: OrdersListProduct): String? {
    val parts = buildList {
        if (product.quantity > 0) add("${product.quantity} szt.")
        if (product.sku.isNotBlank()) add("SKU ${product.sku}")
    }
    return parts.takeIf(List<String>::isNotEmpty)?.joinToString(" · ")
}

@Composable
private fun OrderStatusFields(colors: DlaFlowComposeColors, order: OrdersListItem) {
    val fallback = stringResource(R.string.orders_status_check)
    val fulfillment = ordersStatusValue(order.status, fallback)
    val payment = ordersStatusValue(order.paymentStatus, fallback)
    val fulfillmentColor = ordersFulfillmentStatusColor(colors, order)
    if (ordersUsesStackedStatusLayout()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DlaFlowStatusField(
                colors = colors,
                label = stringResource(R.string.orders_status_fulfillment_label),
                value = fulfillment,
                tone = ordersStatusTone(order.statusTone),
                accentColor = fulfillmentColor,
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
            DlaFlowStatusField(
                colors = colors,
                label = stringResource(R.string.orders_status_payment_label),
                value = payment,
                tone = ordersStatusTone(order.paymentTone),
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DlaFlowStatusField(
                colors = colors,
                label = stringResource(R.string.orders_status_fulfillment_label),
                value = fulfillment,
                tone = ordersStatusTone(order.statusTone),
                accentColor = fulfillmentColor,
                compact = true,
                modifier = Modifier.weight(1f),
            )
            DlaFlowStatusField(
                colors = colors,
                label = stringResource(R.string.orders_status_payment_label),
                value = payment,
                tone = ordersStatusTone(order.paymentTone),
                compact = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ordersUsesStackedStatusLayout(): Boolean {
    val widthDp = LocalConfiguration.current.screenWidthDp
    val fontScale = LocalDensity.current.fontScale
    return widthDp <= 360 || (widthDp < 480 && fontScale >= 1.2f)
}

@Composable
private fun ordersFilterLabel(filter: OrdersFilter): String = stringResource(
    when (filter) {
        OrdersFilter.ALL -> R.string.orders_filter_all
        OrdersFilter.NEW -> R.string.orders_filter_new
        OrdersFilter.TO_SHIP -> R.string.orders_filter_to_ship
        OrdersFilter.OVERDUE -> R.string.orders_filter_overdue
        OrdersFilter.PROBLEMS -> R.string.orders_filter_problems
        OrdersFilter.MESSAGES -> R.string.orders_filter_messages
        OrdersFilter.TRASH -> R.string.orders_filter_trash
    },
)

internal fun ordersStatusValue(value: String, fallback: String): String = value.trim().ifBlank { fallback }

internal fun ordersStatusTone(value: String): DlaFlowStatusTone = when (value.trim().lowercase(Locale.ROOT)) {
    "brand" -> DlaFlowStatusTone.BRAND
    "info" -> DlaFlowStatusTone.INFO
    "success" -> DlaFlowStatusTone.SUCCESS
    "warning" -> DlaFlowStatusTone.WARNING
    "danger" -> DlaFlowStatusTone.DANGER
    else -> DlaFlowStatusTone.NEUTRAL
}

internal fun ordersToneColor(colors: DlaFlowComposeColors, tone: String): Color = when (tone.trim().lowercase(Locale.ROOT)) {
    "brand" -> colors.primary
    "info" -> colors.info
    "success" -> colors.success
    "warning" -> colors.orange
    "danger" -> colors.danger
    else -> colors.textMuted
}

internal fun ordersFulfillmentStatusColor(colors: DlaFlowComposeColors, order: OrdersListItem): Color =
    dlaFlowHexColor(order.statusColor) ?: ordersToneColor(colors, order.statusTone)

@Composable
private fun ordersQuickInfo(order: OrdersListItem): String {
    return order.shippingMethod.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.orders_value_products_short, order.itemCount.coerceAtLeast(1))
}

@Composable
private fun ordersBadgeSummary(order: OrdersListItem): String {
    val parts = mutableListOf<String>()
    if (order.badges.messages > 0) parts += stringResource(R.string.orders_value_messages_short, order.badges.messages)
    if (order.badges.shipments > 0) parts += stringResource(R.string.orders_value_shipments_short, order.badges.shipments)
    if (order.badges.documents > 0) parts += stringResource(R.string.orders_value_documents_short, order.badges.documents)
    if (parts.isEmpty()) {
        parts += ordersShortTime(order.createdAt).ifBlank { stringResource(R.string.orders_value_details) }
    }
    return parts.joinToString(" · ")
}

internal fun formatOrdersMoney(value: Double): String = NumberFormat.getCurrencyInstance(Locale("pl", "PL")).format(value)

private fun ordersShortTime(value: String, zone: ZoneId = ZoneId.systemDefault()): String = runCatching {
    OffsetDateTime.parse(value)
        .toInstant()
        .atZone(zone)
        .format(DateTimeFormatter.ofPattern("HH:mm", Locale("pl", "PL")))
}.getOrDefault("")

internal enum class OrdersDeadlineKind {
    UNAVAILABLE,
    OVERDUE,
    MINUTES,
    HOURS,
    DAYS,
}

internal data class OrdersDeadlinePresentation(
    val kind: OrdersDeadlineKind,
    val amount: Long?,
    val exact: String,
)

internal fun ordersDeadlinePresentation(
    value: String,
    now: Instant = Instant.now(),
    zone: ZoneId = ZoneId.systemDefault(),
): OrdersDeadlinePresentation {
    val deadline = runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
        ?: return OrdersDeadlinePresentation(OrdersDeadlineKind.UNAVAILABLE, null, "")
    val remainingMinutes = Duration.between(now, deadline).toMinutes()
    val exact = deadline
        .atZone(zone)
        .format(DateTimeFormatter.ofPattern("dd.MM, HH:mm", Locale("pl", "PL")))
    return when {
        remainingMinutes < 0 -> OrdersDeadlinePresentation(OrdersDeadlineKind.OVERDUE, null, exact)
        remainingMinutes < 60 -> OrdersDeadlinePresentation(OrdersDeadlineKind.MINUTES, remainingMinutes, exact)
        remainingMinutes < 24 * 60 -> OrdersDeadlinePresentation(OrdersDeadlineKind.HOURS, remainingMinutes / 60, exact)
        else -> OrdersDeadlinePresentation(OrdersDeadlineKind.DAYS, remainingMinutes / (24 * 60), exact)
    }
}

@Composable
internal fun ordersShippingDeadlineLabel(value: String): String {
    val presentation = ordersDeadlinePresentation(value)
    return when (presentation.kind) {
        OrdersDeadlineKind.UNAVAILABLE -> stringResource(R.string.orders_deadline_unavailable)
        OrdersDeadlineKind.OVERDUE -> stringResource(R.string.orders_deadline_overdue, presentation.exact)
        OrdersDeadlineKind.MINUTES -> stringResource(
            R.string.orders_deadline_minutes,
            presentation.amount?.coerceAtLeast(0) ?: 0,
            presentation.exact,
        )
        OrdersDeadlineKind.HOURS -> stringResource(R.string.orders_deadline_hours, presentation.amount ?: 0, presentation.exact)
        OrdersDeadlineKind.DAYS -> stringResource(R.string.orders_deadline_days, presentation.amount ?: 0, presentation.exact)
    }
}

internal fun ordersDisplayTimestamp(value: String, zone: ZoneId = ZoneId.systemDefault()): String = runCatching {
    OffsetDateTime.parse(value)
        .toInstant()
        .atZone(zone)
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm", Locale("pl", "PL")))
}.getOrDefault("")

@Composable
internal fun ordersShipmentTimingValue(presentation: OrdersShipmentTimingPresentation): String = when (presentation.kind) {
    OrdersShipmentTimingKind.DEADLINE -> presentation.shippingDeadlineAt
        .takeIf { ordersDisplayTimestamp(it).isNotBlank() }
        ?.let { ordersShippingDeadlineLabel(it) }
        ?: stringResource(R.string.orders_shipment_date_missing)
    OrdersShipmentTimingKind.SHIPPED, OrdersShipmentTimingKind.DELIVERED ->
        ordersDisplayTimestamp(presentation.timestamp).ifBlank { stringResource(R.string.orders_shipment_date_missing) }
}

@Composable
private fun OrderTimingLine(colors: DlaFlowComposeColors, order: OrdersListItem) {
    val orderedAt = ordersDisplayTimestamp(order.createdAt)
    val shipmentTiming = ordersShipmentTimingPresentation(
        shipmentStage = order.shipmentStage,
        shippedAt = order.shippedAt,
        deliveredAt = order.deliveredAt,
        shippingDeadlineAt = order.shippingDeadlineAt,
        orderStatus = order.status,
    )
    val compact = ordersUsesCompactTimingLayout()
    if (shipmentTiming == null) {
        OrderTimelineEntry(
            colors = colors,
            label = stringResource(R.string.orders_label_ordered_at),
            value = orderedAt.ifBlank { stringResource(R.string.orders_value_missing) },
            tone = colors.textMuted,
            showConnector = false,
            showMarker = !compact,
        )
        return
    }
    val shipmentLabel = when (shipmentTiming.kind) {
        OrdersShipmentTimingKind.DEADLINE -> stringResource(R.string.orders_label_shipping_deadline)
        OrdersShipmentTimingKind.SHIPPED -> stringResource(R.string.orders_label_shipped_at)
        OrdersShipmentTimingKind.DELIVERED -> stringResource(R.string.orders_label_delivered_at)
    }
    val shipmentValue = ordersShipmentTimingValue(shipmentTiming)
    val shipmentColor = when (shipmentTiming.kind) {
        OrdersShipmentTimingKind.DEADLINE -> ordersShippingDeadlineColor(colors, order.shippingDeadlineAt)
        OrdersShipmentTimingKind.SHIPPED, OrdersShipmentTimingKind.DELIVERED -> ordersFulfillmentStatusColor(colors, order)
    }
    if (compact) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            OrderTimelineEntry(
                colors = colors,
                label = stringResource(R.string.orders_label_ordered_at),
                value = orderedAt.ifBlank { stringResource(R.string.orders_value_missing) },
                tone = colors.textMuted,
                showConnector = false,
                showMarker = false,
                modifier = Modifier.weight(1f),
            )
            OrderTimelineEntry(
                colors = colors,
                label = shipmentLabel,
                value = shipmentValue,
                tone = shipmentColor,
                showConnector = false,
                showMarker = false,
                modifier = Modifier.weight(1f),
            )
        }
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            OrderTimelineEntry(
                colors = colors,
                label = stringResource(R.string.orders_label_ordered_at),
                value = orderedAt.ifBlank { stringResource(R.string.orders_value_missing) },
                tone = colors.textMuted,
                showConnector = true,
            )
            OrderTimelineEntry(
                colors = colors,
                label = shipmentLabel,
                value = shipmentValue,
                tone = shipmentColor,
                showConnector = false,
            )
        }
    }
}

@Composable
private fun OrderTimelineEntry(
    colors: DlaFlowComposeColors,
    label: String,
    value: String,
    tone: Color,
    showConnector: Boolean,
    showMarker: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth()) {
        if (showMarker) {
            Column(
                modifier = Modifier.width(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 5.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(tone),
                )
                if (showConnector) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(colors.border),
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (showConnector) 5.dp else 0.dp),
        ) {
            Text(
                text = label,
                color = colors.textMuted,
                fontFamily = DlaFlowInter,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.sp,
            )
            Text(
                text = value,
                color = tone,
                fontFamily = DlaFlowInter,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.sp,
                lineHeight = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ordersUsesCompactTimingLayout(): Boolean {
    val configuration = LocalConfiguration.current
    val fontScale = LocalDensity.current.fontScale
    return configuration.screenWidthDp > 360 &&
        !(configuration.screenWidthDp < 480 && fontScale >= 1.2f)
}

private fun ordersShippingDeadlineColor(colors: DlaFlowComposeColors, value: String): Color {
    return when (ordersDeadlinePresentation(value).kind) {
        OrdersDeadlineKind.OVERDUE -> colors.heroNegative
        OrdersDeadlineKind.MINUTES,
        OrdersDeadlineKind.HOURS,
        -> colors.orange
        OrdersDeadlineKind.UNAVAILABLE,
        OrdersDeadlineKind.DAYS,
        -> colors.textMuted
    }
}
