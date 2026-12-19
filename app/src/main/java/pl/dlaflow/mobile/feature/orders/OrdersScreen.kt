package pl.dlaflow.mobile.feature.orders

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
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
import java.util.Currency
import java.util.Locale
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.core.designsystem.DlaFlowCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowDimensions
import pl.dlaflow.mobile.core.designsystem.DlaFlowFilterChip
import pl.dlaflow.mobile.core.designsystem.DlaFlowHeaderIconButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowSearchField
import pl.dlaflow.mobile.core.designsystem.DlaFlowScreenHeader
import pl.dlaflow.mobile.core.designsystem.DlaFlowSecondaryButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowSkeletonBlock
import pl.dlaflow.mobile.core.designsystem.DlaFlowStateCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowStatusField
import pl.dlaflow.mobile.core.designsystem.dlaFlowHexColor
import pl.dlaflow.mobile.core.designsystem.DlaFlowStatusTone
import pl.dlaflow.mobile.core.designsystem.DlaFlowThumbnail
import pl.dlaflow.mobile.core.designsystem.DlaFlowThumbnailLoader
import pl.dlaflow.mobile.core.state.DlaFlowUiState
import pl.dlaflow.mobile.core.text.displayOrderNumber

@Composable
internal fun OrdersFeatureScreen(
    colors: DlaFlowComposeColors,
    modifier: Modifier = Modifier,
    state: OrdersUiState,
    thumbnailLoader: DlaFlowThumbnailLoader,
    documentLoader: OrderDocumentLoader? = null,
    leadContent: @Composable () -> Unit,
    leadLoadingContent: @Composable () -> Unit = {},
    onAction: (OrdersAction) -> Unit,
    onOpenMessages: (String) -> Unit = {},
) {
    val content = state.listContentOrNull()
    val detailRoute = state.route as? OrdersRoute.Detail
    var relatedOrder by rememberSaveable { mutableStateOf<String?>(null) }
    var relatedSection by rememberSaveable { mutableStateOf<OrderRelatedSection?>(null) }
    LaunchedEffect(detailRoute?.orderNumber) {
        if (detailRoute?.orderNumber != relatedOrder) {
            relatedOrder = null
            relatedSection = null
        }
    }
    val openOrder: (String, OrderRelatedSection?) -> Unit = { orderNumber, section ->
        relatedOrder = orderNumber
        relatedSection = section
        onAction(OrdersAction.OpenOrder(orderNumber))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("orders_feature_root"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {

        if (detailRoute != null) {
            OrderDetailPanel(
                colors = colors,
                orderNumber = detailRoute.orderNumber,
                state = state.detailState,
                thumbnailLoader = thumbnailLoader,
                onClose = { onAction(OrdersAction.CloseDetail) },
                onRetry = { onAction(OrdersAction.Retry) },
                onOpenMessages = onOpenMessages,
                documentLoader = documentLoader,
                relatedSection = relatedSection.takeIf { relatedOrder == detailRoute.orderNumber },
                onRelatedSectionChange = { section ->
                    relatedOrder = detailRoute.orderNumber
                    relatedSection = section
                },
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
            DlaFlowScreenHeader(
                colors = colors,
                title = stringResource(if (isTrash) R.string.orders_filter_trash else R.string.orders_title),
                modifier = Modifier.weight(1f),
            )
            DlaFlowHeaderIconButton(
                colors = colors,
                icon = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.orders_refresh),
                enabled = !state.isRefreshing && state.activeListRequestId == null,
                onClick = { onAction(OrdersAction.Refresh) },
            )
            if (state.supportsTrash && !isTrash && state.listState != DlaFlowUiState.NoAccess) {
                OrdersOverflowMenu(colors) { onAction(OrdersAction.FilterChanged(OrdersFilter.TRASH)) }
            }
        }
        DlaFlowSearchField(
            colors = colors,
            value = state.query.search,
            placeholder = stringResource(R.string.orders_search_placeholder),
            placeholderFontSize = 12.sp,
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
                    onOpenOrder = openOrder,
                )
                is DlaFlowUiState.Offline -> listState.lastContent?.let { retained ->
                    OrdersList(
                        colors = colors,
                        content = retained,
                        thumbnailLoader = thumbnailLoader,
                        onOpenOrder = openOrder,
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
private fun OrdersOverflowMenu(colors: DlaFlowComposeColors, onOpenTrash: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        DlaFlowHeaderIconButton(
            colors = colors,
            icon = Icons.Rounded.MoreHoriz,
            contentDescription = stringResource(R.string.orders_more_actions),
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.surface,
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.orders_filter_trash), color = colors.textStrong) },
                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = colors.textMuted) },
                onClick = {
                    expanded = false
                    onOpenTrash()
                },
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
private fun OrdersListSkeleton(colors: DlaFlowComposeColors) {
    Column(
        modifier = Modifier.testTag("orders_list_skeleton"),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        repeat(3) {
            DlaFlowCard(colors) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.58f).height(14.dp))
                        DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.75f).height(12.dp))
                        DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.46f).height(10.dp))
                    }
                    DlaFlowSkeletonBlock(colors, Modifier.width(70.dp).height(14.dp))
                }
                Spacer(Modifier.height(12.dp))
                DlaFlowSkeletonBlock(
                    colors,
                    Modifier.fillMaxWidth().aspectRatio(OrdersSingleProductPhotoAspectRatio),
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(2) {
                        DlaFlowSkeletonBlock(colors, Modifier.weight(1f).height(42.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.56f).height(13.dp))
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
    onOpenOrder: (String, OrderRelatedSection?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        content.items.forEach { order ->
            OrdersListCard(colors, order, thumbnailLoader) { section ->
                onOpenOrder(order.orderNumber, section)
            }
        }
    }
}

@Composable
private fun OrdersListCard(
    colors: DlaFlowComposeColors,
    order: OrdersListItem,
    thumbnailLoader: DlaFlowThumbnailLoader,
    onOpen: (OrderRelatedSection?) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button) { onOpen(null) },
    ) {
        DlaFlowCard(
            colors = colors,
            bottomPadding = ordersRelatedBottomPadding(
                order.badges.messages, order.badges.shipments, order.badges.documents,
            ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.orders_number, displayOrderNumber(order.orderNumber)),
                        color = colors.textStrong,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(order.customer, color = colors.textStrong, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(
                        stringResource(
                            R.string.orders_channel_quantity,
                            order.channel.ifBlank { stringResource(R.string.orders_value_panel) },
                            order.itemCount,
                        ),
                        color = colors.textMuted,
                        fontSize = 11.sp,
                    )
                }
                Text(
                    text = formatOrdersMoney(order.amount, order.currency),
                    color = colors.textStrong,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(10.dp))
            OrdersProductStrip(colors, order, thumbnailLoader)
            Spacer(Modifier.height(10.dp))
            OrderStatusFields(colors, order)
            Spacer(Modifier.height(6.dp))
            OrderTimingLine(colors, order)
            if (order.shippingMethod.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                OrdersDeliveryMethod(colors, order.shippingMethod)
            }
            OrdersRelatedCounts(
                colors = colors,
                messages = order.badges.messages,
                shipments = order.badges.shipments,
                documents = order.badges.documents,
                onOpen = onOpen,
            )
        }
    }
}

@Composable
private fun OrdersDeliveryMethod(colors: DlaFlowComposeColors, method: String) {
    val shape = RoundedCornerShape(10.dp)
    val logo = ordersCarrierLogoResource(method, colors.dark)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceSubtle)
            .border(1.dp, colors.borderSubtle, shape)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(46.dp, 32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceSubtle),
            contentAlignment = Alignment.Center,
        ) {
            if (logo != null) {
                Image(
                    painter = painterResource(logo),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 3.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.LocalShipping,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = stringResource(R.string.orders_label_carrier),
                color = colors.textMuted,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 12.sp,
            )
            Text(
                text = method,
                color = colors.textStrong,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun ordersCarrierLogoResource(method: String, dark: Boolean): Int? {
    val normalized = method.lowercase(Locale.ROOT)
    return when {
        "inpost" in normalized || "paczkomat" in normalized -> {
            if (dark) R.drawable.inpost_logo_dark else R.drawable.inpost_logo
        }
        "dpd" in normalized -> {
            if (dark) R.drawable.dpd_logo_dark else R.drawable.dpd_logo
        }
        "dhl" in normalized -> R.drawable.dhl_logo
        "orlen" in normalized -> R.drawable.orlen_logo
        else -> null
    }
}

@Composable
private fun OrdersProductStrip(
    colors: DlaFlowComposeColors,
    order: OrdersListItem,
    thumbnailLoader: DlaFlowThumbnailLoader,
) {
    val products = ordersDisplayProducts(order, stringResource(R.string.orders_value_product))
    val visibleProducts = products.take(2)
    val photos = visibleProducts.mapIndexed { index, product ->
        if (index == 0) product.image.ifBlank { order.thumbnailUrl } else product.image
    }
    val imageAspectRatio = if (visibleProducts.size == 1) OrdersSingleProductPhotoAspectRatio else 1.15f
    val hasPhotos = photos.any(String::isNotBlank)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        visibleProducts.forEachIndexed { index, product ->
            Column(
                modifier = if (products.size == 1) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier.weight(1f)
                },
            ) {
                if (hasPhotos) {
                    DlaFlowThumbnail(
                        colors = colors,
                        url = photos[index],
                        loader = thumbnailLoader,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(imageAspectRatio)
                            .testTag("orders_list_product_photo"),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    text = product.name,
                    color = colors.textStrong,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 16.sp,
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

private const val OrdersSingleProductPhotoAspectRatio = 1.45f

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

internal fun ordersRelatedBottomPadding(messages: Int, shipments: Int, documents: Int) =
    if (messages > 0 || shipments > 0 || documents > 0) 4.dp else DlaFlowDimensions.cardPadding

@Composable
internal fun OrdersRelatedCounts(
    colors: DlaFlowComposeColors,
    messages: Int,
    shipments: Int,
    documents: Int,
    onOpen: (OrderRelatedSection) -> Unit,
) {
    if (messages <= 0 && shipments <= 0 && documents <= 0) return

    Spacer(Modifier.height(4.dp))
    HorizontalDivider(color = colors.borderSubtle)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (messages > 0) {
            OrdersRelatedCount(
                colors, Icons.Rounded.ChatBubbleOutline,
                stringResource(R.string.orders_value_message_count, messages),
                onClick = { onOpen(OrderRelatedSection.MESSAGES) },
            )
        }
        if (shipments > 0) {
            OrdersRelatedCount(
                colors, Icons.Rounded.LocalShipping,
                stringResource(R.string.orders_value_shipment_count, shipments),
                onClick = { onOpen(OrderRelatedSection.SHIPMENTS) },
            )
        }
        if (documents > 0) {
            OrdersRelatedCount(
                colors, Icons.Rounded.Description,
                stringResource(R.string.orders_value_document_count, documents),
                onClick = { onOpen(OrderRelatedSection.DOCUMENTS) },
            )
        }
    }
}

@Composable
private fun OrdersRelatedCount(
    colors: DlaFlowComposeColors,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .heightIn(min = DlaFlowDimensions.minimumTouchTarget)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(colors.surface)
                .border(DlaFlowDimensions.borderWidth, colors.border, shape)
                .padding(horizontal = 7.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
            Text(label, color = colors.textStrong, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp)
        }
    }
}

internal fun formatOrdersMoney(value: Double, currency: String = "PLN"): String =
    NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pl-PL")).apply {
        runCatching { Currency.getInstance(currency.trim().uppercase(Locale.ROOT)) }.getOrNull()?.let { orderCurrency ->
            this.currency = orderCurrency
            if (orderCurrency.defaultFractionDigits >= 0) {
                minimumFractionDigits = orderCurrency.defaultFractionDigits
                maximumFractionDigits = orderCurrency.defaultFractionDigits
            }
        }
    }.format(value)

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
        deadline.isBefore(now) -> OrdersDeadlinePresentation(OrdersDeadlineKind.OVERDUE, null, exact)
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
    val orderedAt = ordersDisplayTimestamp(order.createdAt).ifBlank { stringResource(R.string.orders_value_missing) }
    val shipmentTiming = ordersShipmentTimingPresentation(
        shipmentStage = order.shipmentStage,
        shippedAt = order.shippedAt,
        deliveredAt = order.deliveredAt,
        shippingDeadlineAt = order.shippingDeadlineAt,
        orderStatus = order.status,
    )
    val ordered: @Composable (Modifier) -> Unit = { modifier ->
        DlaFlowStatusField(
            colors = colors,
            label = stringResource(R.string.orders_label_ordered_at),
            value = orderedAt,
            tone = DlaFlowStatusTone.NEUTRAL,
            compact = true,
            modifier = modifier,
        )
    }
    if (shipmentTiming == null) {
        ordered(Modifier.fillMaxWidth())
        return
    }
    val shipmentLabel = when (shipmentTiming.kind) {
        OrdersShipmentTimingKind.DEADLINE -> stringResource(R.string.orders_label_shipping_deadline)
        OrdersShipmentTimingKind.SHIPPED -> stringResource(R.string.orders_label_shipped_at)
        OrdersShipmentTimingKind.DELIVERED -> stringResource(R.string.orders_label_delivered_at)
    }
    val shipmentColor = if (shipmentTiming.kind == OrdersShipmentTimingKind.DEADLINE) {
        ordersShippingDeadlineColor(colors, order.shippingDeadlineAt)
    } else {
        colors.textStrong
    }
    val shipmentValue = ordersShipmentTimingValue(shipmentTiming)
    val shipment: @Composable (Modifier) -> Unit = { modifier ->
        DlaFlowStatusField(
            colors = colors,
            label = shipmentLabel,
            value = shipmentValue,
            tone = DlaFlowStatusTone.NEUTRAL,
            accentColor = shipmentColor,
            compact = true,
            modifier = modifier,
        )
    }
    if (ordersUsesStackedStatusLayout()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ordered(Modifier.fillMaxWidth())
            shipment(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ordered(Modifier.weight(1f).fillMaxHeight())
            shipment(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

internal fun ordersShippingDeadlineColor(colors: DlaFlowComposeColors, value: String): Color {
    return when (ordersDeadlinePresentation(value).kind) {
        OrdersDeadlineKind.OVERDUE -> colors.danger
        OrdersDeadlineKind.MINUTES,
        OrdersDeadlineKind.HOURS,
        -> colors.warning
        OrdersDeadlineKind.UNAVAILABLE,
        OrdersDeadlineKind.DAYS,
        -> colors.textMuted
    }
}
