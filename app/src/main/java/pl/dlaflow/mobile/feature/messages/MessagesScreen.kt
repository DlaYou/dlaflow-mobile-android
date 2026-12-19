package pl.dlaflow.mobile.feature.messages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.wrapContentWidth
import java.time.OffsetDateTime
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.core.designsystem.DlaFlowBackHeader
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowDimensions
import pl.dlaflow.mobile.core.designsystem.DlaFlowFilterChip
import pl.dlaflow.mobile.core.designsystem.DlaFlowHeaderIconButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowInter
import pl.dlaflow.mobile.core.designsystem.DlaFlowLoadingIndicator
import pl.dlaflow.mobile.core.designsystem.DlaFlowScreenHeader
import pl.dlaflow.mobile.core.designsystem.DlaFlowPrimaryButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowSearchField
import pl.dlaflow.mobile.core.designsystem.DlaFlowSkeletonBlock
import pl.dlaflow.mobile.core.designsystem.DlaFlowStateCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowSecondaryButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowThumbnail
import pl.dlaflow.mobile.core.designsystem.DlaFlowThumbnailLoader
import pl.dlaflow.mobile.core.designsystem.dlaFlowHexColor
import pl.dlaflow.mobile.core.state.DlaFlowUiMessage
import pl.dlaflow.mobile.core.state.DlaFlowUiState
import pl.dlaflow.mobile.core.text.displayOrderNumber

internal fun messagesFilterLabel(filter: MessagesFilter): String = when (filter) {
    MessagesFilter.ALL -> "Wszystkie"
    MessagesFilter.UNREAD -> "Nieprzeczytane"
}

internal fun messageStatusBadgeLabel(isNew: Boolean, isUnread: Boolean): String? = when {
    isNew && isUnread -> "Nowe"
    isUnread -> "Nieprzeczytane"
    else -> null
}

internal fun messagesChannelLabel(channel: MessagesChannel): String = when (channel) {
    MessagesChannel.ALL -> "Wszystkie kanały"
    MessagesChannel.MARKETPLACE -> "Allegro"
    MessagesChannel.STORE -> "Sklepy"
    MessagesChannel.EMAIL -> "E-mail"
    MessagesChannel.SOCIAL -> "Social"
}

internal fun canSendMessageReply(body: String, sending: Boolean): Boolean =
    !sending && body.trim().length in 1..2000

internal fun messageTimestampLabel(
    value: String,
    zone: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
): String = runCatching {
    val timestamp = OffsetDateTime.parse(value).toInstant().atZone(zone)
    val today = now.atZone(zone).toLocalDate()
    val label = when (timestamp.toLocalDate()) {
        today -> "Dzisiaj"
        today.minusDays(1) -> "Wczoraj"
        else -> timestamp.format(DateTimeFormatter.ofPattern("dd.MM", Locale("pl", "PL")))
    }
    "$label, ${timestamp.format(DateTimeFormatter.ofPattern("HH:mm", Locale("pl", "PL")))}"
}.getOrDefault("")

@Composable
internal fun MessagesFeatureScreen(
    colors: DlaFlowComposeColors,
    state: MessagesUiState,
    thumbnailLoader: DlaFlowThumbnailLoader,
    onAction: (MessagesAction) -> Unit,
) {
    when (state.route) {
        MessagesRoute.List -> MessagesInboxScreen(colors, state, onAction)
        is MessagesRoute.Detail -> MessageThreadDetailScreen(colors, state, thumbnailLoader, onAction)
    }
}

@Composable
private fun MessagesInboxScreen(
    colors: DlaFlowComposeColors,
    state: MessagesUiState,
    onAction: (MessagesAction) -> Unit,
) {
    var filtersDialogOpen by rememberSaveable { mutableStateOf(false) }
    var actionsMenuOpen by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            DlaFlowScreenHeader(
                colors = colors,
                title = "Wiadomości",
                modifier = Modifier.weight(1f),
            )
            Box {
                DlaFlowHeaderIconButton(
                    colors = colors,
                    icon = Icons.Rounded.MoreHoriz,
                    contentDescription = stringResource(R.string.messages_more_actions),
                    onClick = { actionsMenuOpen = true },
                )
                DropdownMenu(
                    expanded = actionsMenuOpen,
                    onDismissRequest = { actionsMenuOpen = false },
                    containerColor = colors.surface,
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.messages_mark_all_read), color = colors.textStrong) },
                        leadingIcon = { androidx.compose.material3.Icon(Icons.Rounded.DoneAll, null, tint = colors.textMuted) },
                        modifier = Modifier.testTag("messages_mark_all_read"),
                        enabled = (state.listContentOrNull()?.unreadCount ?: 0) > 0 &&
                            !state.isMarkingAllRead && state.activeMutationRequestId == null,
                        onClick = {
                            actionsMenuOpen = false
                            onAction(MessagesAction.MarkAllRead)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.messages_refresh), color = colors.textStrong) },
                        leadingIcon = { Icon(Icons.Rounded.Refresh, null, tint = colors.textMuted) },
                        enabled = !state.isRefreshing && state.activeListRequestId == null &&
                            state.listState != DlaFlowUiState.Loading,
                        onClick = {
                            actionsMenuOpen = false
                            onAction(MessagesAction.Refresh)
                        },
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DlaFlowDimensions.inlineGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DlaFlowSearchField(
                colors = colors,
                value = state.query.search,
                placeholder = stringResource(R.string.messages_search),
                modifier = Modifier.weight(1f),
                placeholderFontSize = 14.sp,
                onValueChange = { onAction(MessagesAction.SearchChanged(it)) },
            )
            DlaFlowHeaderIconButton(
                colors = colors,
                icon = Icons.Rounded.Tune,
                contentDescription = stringResource(R.string.messages_channel_filter),
                outlined = true,
                onClick = { filtersDialogOpen = true },
            )
        }
        MessagesFilterRow(colors, state, state.query, onAction, onOpenChannels = { filtersDialogOpen = true })
        if (filtersDialogOpen) {
            MessagesChannelDialog(
                colors = colors,
                selectedChannel = state.query.channel,
                onSelect = { channel ->
                    filtersDialogOpen = false
                    onAction(MessagesAction.ChannelChanged(channel))
                },
                onDismiss = { filtersDialogOpen = false },
            )
        }
        when (val listState = state.listState) {
            DlaFlowUiState.Loading -> MessagesListSkeleton(colors)
            DlaFlowUiState.Empty -> MessagesStateCard(colors, MessagesStateKind.EMPTY)
            DlaFlowUiState.NoAccess -> MessagesStateCard(colors, MessagesStateKind.NO_ACCESS)
            is DlaFlowUiState.Error -> MessagesStateCard(
                colors = colors,
                kind = MessagesStateKind.ERROR,
                message = listState.message,
                onRetry = state.retryOperation?.let { { onAction(MessagesAction.Retry) } },
            )
            is DlaFlowUiState.Offline -> {
                if (listState.lastContent == null) {
                    MessagesStateCard(
                        colors = colors,
                        kind = MessagesStateKind.OFFLINE,
                        message = state.transientMessage,
                        onRetry = state.retryOperation?.let { { onAction(MessagesAction.Retry) } },
                    )
                } else {
                    MessagesTransientNotice(
                        colors = colors,
                        message = state.transientMessage,
                        onRetry = state.retryOperation?.let { { onAction(MessagesAction.Retry) } },
                    )
                    MessagesListContent(colors, state, onAction)
                }
            }
            is DlaFlowUiState.Content -> {
                MessagesTransientNotice(
                    colors = colors,
                    message = state.transientMessage,
                    onRetry = state.retryOperation?.let { { onAction(MessagesAction.Retry) } },
                )
                MessagesListContent(colors, state, onAction)
            }
        }
    }
}

@Composable
private fun MessagesFilterRow(
    colors: DlaFlowComposeColors,
    state: MessagesUiState,
    query: MessagesQuery,
    onAction: (MessagesAction) -> Unit,
    onOpenChannels: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("messages_categories")
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MessagesFilter.entries.forEach { filter ->
            DlaFlowFilterChip(
                colors = colors,
                label = messagesFilterLabel(filter),
                selected = query.filter == filter,
                modifier = Modifier.width(IntrinsicSize.Max),
                tabStyle = true,
                count = state.listContentOrNull()?.countFor(filter),
                onClick = { onAction(MessagesAction.FilterChanged(filter)) },
            )
        }
        if (query.channel != MessagesChannel.ALL) {
            DlaFlowFilterChip(
                colors = colors,
                label = messagesChannelLabel(query.channel),
                selected = true,
                modifier = Modifier.width(IntrinsicSize.Max),
                tabStyle = true,
                onClick = onOpenChannels,
            )
        }
    }
}

@Composable
private fun MessagesChannelDialog(
    colors: DlaFlowComposeColors,
    selectedChannel: MessagesChannel,
    onSelect: (MessagesChannel) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.widthIn(max = 360.dp),
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(8.dp),
        tonalElevation = AlertDialogDefaults.TonalElevation,
        titleContentColor = colors.textStrong,
        textContentColor = colors.text,
        title = {
            androidx.compose.material3.Text(
                "Filtry wiadomości",
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                MessagesChannel.entries.forEach { channel ->
                    DlaFlowFilterChip(
                        colors = colors,
                        label = messagesChannelLabel(channel),
                        selected = selectedChannel == channel,
                        tabStyle = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelect(channel) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                androidx.compose.material3.Text("Gotowe", color = colors.primary, fontWeight = FontWeight.Bold)
            }
        },
    )
}

@Composable
private fun MessagesListContent(
    colors: DlaFlowComposeColors,
    state: MessagesUiState,
    onAction: (MessagesAction) -> Unit,
) {
    val items = state.visibleItems()
    if (items.isEmpty()) {
        MessagesStateCard(colors, MessagesStateKind.EMPTY_FILTER)
        return
    }
    MessageInboxSurface(colors) {
        items.forEachIndexed { index, item ->
            MessageThreadRow(colors, item, onAction)
            if (index < items.lastIndex) {
                HorizontalDivider(modifier = Modifier.padding(start = 62.dp), color = colors.borderSubtle)
            }
        }
        val hasMore = state.listContentOrNull()?.nextCursor != null
        if (state.isLoadingMore) {
            Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                DlaFlowLoadingIndicator(colors, stringResource(R.string.messages_loading_more))
            }
        } else if (hasMore) {
            DlaFlowPrimaryButton(
                colors = colors,
                icon = Icons.Rounded.Refresh,
                text = stringResource(R.string.mobile_load_more),
                modifier = Modifier.fillMaxWidth().padding(DlaFlowDimensions.inlineGap),
                onClick = { onAction(MessagesAction.LoadMore) },
            )
        }
    }
}

@Composable
private fun MessageThreadRow(
    colors: DlaFlowComposeColors,
    item: MessageListItem,
    onAction: (MessagesAction) -> Unit,
) {
    val status = messageStatusBadgeLabel(item.isNew, item.isUnread)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 76.dp)
            .background(if (item.isUnread) colors.primarySoft else colors.surface)
            .clickable(role = Role.Button) { onAction(MessagesAction.OpenThread(item.id)) }
            .semantics {
                contentDescription = listOfNotNull(
                    "Rozmowa ${item.customerName}, ${item.subject}",
                    status,
                ).joinToString(", ")
            }
            .padding(horizontal = DlaFlowDimensions.cardPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(DlaFlowDimensions.controlRadius))
                .background(colors.surfaceSubtle)
                .testTag("message_source_slot"),
            contentAlignment = Alignment.Center,
        ) {
            MessageSourceMarkVisual(colors, item.providerId, item.providerLabel)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = item.customerName,
                    color = colors.textStrong,
                    fontSize = 14.sp,
                    fontWeight = if (item.isUnread) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.isUnread) {
                    Box(Modifier.size(6.dp).clip(RoundedCornerShape(DlaFlowDimensions.pillRadius)).background(colors.primary))
                }
                Text(
                    text = messageTimestampLabel(item.lastMessageAt).removePrefix("Dzisiaj, "),
                    color = colors.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 108.dp),
                )
            }
            Text(
                text = item.subject,
                color = colors.textStrong,
                fontSize = 13.sp,
                fontWeight = if (item.isUnread) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            item.preview?.body?.takeIf(String::isNotBlank)?.let { preview ->
                Text(
                    text = preview,
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private enum class MessagesStateKind { EMPTY, EMPTY_FILTER, NO_ACCESS, OFFLINE, ERROR }

@Composable
private fun MessagesTransientNotice(
    colors: DlaFlowComposeColors,
    message: DlaFlowUiMessage?,
    onRetry: (() -> Unit)? = null,
) {
    message ?: return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        DlaFlowStateCard(
            colors = colors,
            icon = Icons.Rounded.WarningAmber,
            iconColor = colors.warning,
            title = stringResource(message.titleRes),
            description = stringResource(message.descriptionRes),
        )
        if (message.retryable && onRetry != null) {
            MessagesRetryButton(colors, onRetry)
        }
    }
}

@Composable
private fun MessagesStateCard(
    colors: DlaFlowComposeColors,
    kind: MessagesStateKind,
    message: DlaFlowUiMessage? = null,
    onRetry: (() -> Unit)? = null,
) {
    val values = when (kind) {
        MessagesStateKind.EMPTY -> Triple(Icons.Rounded.ChatBubbleOutline, "Brak wiadomości", "Gdy klient napisze, rozmowa pojawi się tutaj.")
        MessagesStateKind.EMPTY_FILTER -> Triple(Icons.Rounded.Search, "Brak wyników", "Zmień filtr lub wyszukiwanie.")
        MessagesStateKind.NO_ACCESS -> Triple(Icons.Rounded.WarningAmber, "Brak dostępu", "To konto nie ma dostępu do wiadomości.")
        MessagesStateKind.OFFLINE -> Triple(Icons.Rounded.ErrorOutline, "Brak połączenia", "Sprawdź internet i spróbuj ponownie.")
        MessagesStateKind.ERROR -> Triple(Icons.Rounded.ErrorOutline, "Nie udało się pobrać wiadomości", "Spróbuj ponownie za chwilę.")
    }
    DlaFlowStateCard(
        colors = colors,
        icon = values.first,
        iconColor = if (kind == MessagesStateKind.NO_ACCESS) colors.warning else colors.primary,
        title = message?.let { stringResource(it.titleRes) } ?: values.second,
        description = message?.let { stringResource(it.descriptionRes) } ?: values.third,
    )
    if (message?.retryable == true && onRetry != null) {
        MessagesRetryButton(colors, onRetry)
    }
}

@Composable
private fun MessagesRetryButton(colors: DlaFlowComposeColors, onRetry: () -> Unit) {
    DlaFlowSecondaryButton(
        colors = colors,
        icon = Icons.Rounded.Refresh,
        text = stringResource(R.string.messages_retry),
        modifier = Modifier.fillMaxWidth(),
        onClick = onRetry,
    )
}

@Composable
private fun MessageInboxSurface(
    colors: DlaFlowComposeColors,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(DlaFlowDimensions.panelRadius)
    Column(
        modifier = modifier.fillMaxWidth().clip(shape).background(colors.surface)
            .border(DlaFlowDimensions.borderWidth, colors.borderSubtle, shape),
    ) {
        content()
    }
}

@Composable
private fun MessagesListSkeleton(colors: DlaFlowComposeColors) {
    MessageInboxSurface(colors, Modifier.testTag("messages_list_skeleton")) {
        repeat(5) { index ->
            if (index > 0) {
                HorizontalDivider(modifier = Modifier.padding(start = 62.dp), color = colors.borderSubtle)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = DlaFlowDimensions.cardPadding, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DlaFlowSkeletonBlock(colors, Modifier.size(38.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.51f).height(14.dp), radius = 4.dp)
                    DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.68f).height(12.dp), radius = 4.dp)
                    DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.83f).height(10.dp), radius = 4.dp)
                }
            }
        }
    }
}

@Composable
private fun MessageThreadDetailScreen(
    colors: DlaFlowComposeColors,
    state: MessagesUiState,
    thumbnailLoader: DlaFlowThumbnailLoader,
    onAction: (MessagesAction) -> Unit,
) {
    val detail = state.detailContentOrNull()
    when (val detailState = state.detailState) {
        null, DlaFlowUiState.Loading -> MessageDetailLoadingSkeleton(colors) {
            onAction(MessagesAction.CloseDetail)
        }
        DlaFlowUiState.Empty, DlaFlowUiState.NoAccess, is DlaFlowUiState.Error -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                MessageDetailHero(colors, detail, onBack = { onAction(MessagesAction.CloseDetail) })
                when (detailState) {
                    DlaFlowUiState.Empty -> MessagesStateCard(colors, MessagesStateKind.EMPTY)
                    DlaFlowUiState.NoAccess -> MessagesStateCard(colors, MessagesStateKind.NO_ACCESS)
                    is DlaFlowUiState.Error -> MessagesStateCard(
                        colors = colors,
                        kind = MessagesStateKind.ERROR,
                        message = detailState.message,
                        onRetry = state.retryOperation?.let { { onAction(MessagesAction.Retry) } },
                    )
                    else -> Unit
                }
            }
        }
        is DlaFlowUiState.Offline -> MessageDetailContent(
            colors = colors,
            state = state,
            detail = detailState.lastContent,
            thumbnailLoader = thumbnailLoader,
            onAction = onAction,
            offline = true,
        )
        is DlaFlowUiState.Content -> MessageDetailContent(
            colors = colors,
            state = state,
            detail = detailState.data,
            thumbnailLoader = thumbnailLoader,
            onAction = onAction,
            offline = false,
        )
    }
}

@Composable
private fun MessageDetailContent(
    colors: DlaFlowComposeColors,
    state: MessagesUiState,
    detail: MessageThreadDetail?,
    thumbnailLoader: DlaFlowThumbnailLoader,
    onAction: (MessagesAction) -> Unit,
    offline: Boolean,
) {
    val retryAction: (() -> Unit)? = state.retryOperation?.let { { onAction(MessagesAction.Retry) } }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        MessageDetailHero(colors, detail, onBack = { onAction(MessagesAction.CloseDetail) })
        if (offline && detail == null) {
            MessagesStateCard(
                colors = colors,
                kind = MessagesStateKind.OFFLINE,
                message = state.transientMessage,
                onRetry = retryAction,
            )
        } else {
            detail?.let {
                val relatedOrder = it.relatedOrder
                val orderNumber = relatedOrder?.orderNumber?.takeIf(String::isNotBlank)
                    ?: it.orderNumber?.takeIf(String::isNotBlank)
                val orderReference = orderNumber ?: relatedOrder?.id?.takeIf(String::isNotBlank)
                    ?: it.orderId?.takeIf(String::isNotBlank)
                if (orderReference != null) {
                    MessageRelatedOrderCard(colors, orderNumber, relatedOrder, thumbnailLoader) {
                        onAction(MessagesAction.OpenRelatedOrder(orderReference))
                    }
                }
            }
            MessagesTransientNotice(colors, state.transientMessage, retryAction)
            if (state.isLoadingMore) {
                MessageDetailLoadMoreSkeleton(colors)
            }
            MessageBubbles(colors, detail?.messages.orEmpty())
            detail?.relatedOffer?.let { relatedOffer ->
                MessageRelatedOfferCard(colors, relatedOffer, thumbnailLoader)
            }
        }
    }
}

@Composable
private fun MessageDetailHero(colors: DlaFlowComposeColors, detail: MessageThreadDetail?, onBack: () -> Unit) {
    val title = detail?.customerName?.takeIf(String::isNotBlank)
        ?: detail?.customerLogin?.takeIf(String::isNotBlank)
        ?: stringResource(R.string.messages_thread_title)
    val context = listOfNotNull(
        detail?.providerLabel?.takeIf(String::isNotBlank),
        detail?.subject?.takeIf(String::isNotBlank),
    ).joinToString(" • ")
    DlaFlowBackHeader(
        colors = colors,
        title = title,
        subtitle = context,
        backContentDescription = stringResource(R.string.messages_thread_back),
        onBack = onBack,
    )
}

@Composable
private fun MessageRelatedOrderCard(
    colors: DlaFlowComposeColors,
    orderNumber: String?,
    order: MessageRelatedOrder?,
    thumbnailLoader: DlaFlowThumbnailLoader,
    onOpenOrder: () -> Unit,
) {
    val item = order?.items?.firstOrNull()
    val shape = RoundedCornerShape(DlaFlowDimensions.panelRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .clip(shape)
            .background(colors.surface)
            .border(DlaFlowDimensions.borderWidth, colors.borderSubtle, shape)
            .clickable(role = Role.Button, onClick = onOpenOrder)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(DlaFlowDimensions.controlRadius))
                .background(colors.primarySoft),
            contentAlignment = Alignment.Center,
        ) {
            if (!item?.image.isNullOrBlank()) {
                DlaFlowThumbnail(colors, item?.image.orEmpty(), thumbnailLoader, Modifier.fillMaxWidth().aspectRatio(1f))
            } else {
                Icon(Icons.Rounded.ShoppingBag, null, tint = colors.primary, modifier = Modifier.size(19.dp))
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (orderNumber == null) stringResource(R.string.messages_related_order)
                    else stringResource(R.string.messages_related_order_number, displayOrderNumber(orderNumber)),
                color = colors.textStrong,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            order?.status?.takeIf(String::isNotBlank)?.let { status ->
                Text(
                    text = status,
                    color = messageOrderStatusColor(colors, order.statusTone, order.statusColor),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = colors.textMuted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun MessageRelatedOfferCard(
    colors: DlaFlowComposeColors,
    offer: MessageRelatedOffer,
    thumbnailLoader: DlaFlowThumbnailLoader,
) {
    val referenceLabel = offer.sku.takeIf(String::isNotBlank)?.let { "SKU: $it" }
        ?: "Oferta #${offer.offerId}".takeIf { offer.title != "Oferta Allegro #${offer.offerId}" }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(colors.primarySoft.copy(alpha = 0.45f))
            .border(1.dp, colors.primarySoftBorder, RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Powiązany przedmiot", color = colors.textStrong, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.size(52.dp).clip(RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
                DlaFlowThumbnail(
                    colors = colors,
                    url = offer.image,
                    loader = thumbnailLoader,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    contentDescription = offer.title,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = offer.title,
                    color = colors.textStrong,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                referenceLabel?.let { label ->
                    Text(
                        text = label,
                        color = colors.textMuted,
                        fontSize = 9.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun messageOrderStatusColor(colors: DlaFlowComposeColors, tone: String, customColor: String): Color {
    return dlaFlowHexColor(customColor) ?: when (tone.trim().lowercase(Locale.ROOT)) {
        "success" -> colors.success
        "info" -> colors.info
        "warning" -> colors.orange
        "danger" -> colors.danger
        "brand" -> colors.primary
        else -> colors.textMuted
    }
}

@Composable
private fun MessageBubbles(colors: DlaFlowComposeColors, messages: List<MessageBubble>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        messages.forEach { message ->
            val outbound = message.direction == MessageDirection.OUTBOUND
            val shape = messageBubbleShape(outbound)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (outbound) Arrangement.End else Arrangement.Start,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth(0.86f)
                        .clip(shape)
                        .background(if (outbound) colors.primarySoft else colors.surface)
                        .border(DlaFlowDimensions.borderWidth, if (outbound) colors.primarySoftBorder else colors.borderSubtle, shape)
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = if (outbound) stringResource(R.string.messages_reply_author) else message.author,
                        color = if (outbound) colors.primary else colors.textStrong,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (message.body.isNotBlank()) {
                        Text(message.body, color = colors.textStrong, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                    message.attachments.forEach { attachment ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Rounded.AttachFile, null, tint = colors.primary, modifier = Modifier.size(15.dp))
                            Text(attachment.filename, color = colors.text, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    val timestamp = messageTimestampLabel(message.messageAt)
                    val footer = if (message.status.equals("queued", ignoreCase = true)) {
                        stringResource(R.string.messages_sending)
                    } else {
                        timestamp
                    }
                    if (footer.isNotEmpty()) {
                        Text(
                            footer,
                            color = colors.textMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.align(Alignment.End),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MessageReplyComposer(
    colors: DlaFlowComposeColors,
    state: MessagesUiState,
    onAction: (MessagesAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var body by rememberSaveable(state.route) { mutableStateOf("") }
    val enabled = canSendMessageReply(
        body,
        state.isSendingReply || state.activeMutationRequestId != null || state.isLoadingMore || state.isRefreshingThread,
    )
    val shape = RoundedCornerShape(DlaFlowDimensions.panelRadius)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(colors.surface)
            .border(DlaFlowDimensions.borderWidth, colors.border, shape)
            .padding(start = 14.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = body,
            onValueChange = { body = it.take(2000) },
            enabled = !state.isSendingReply,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = KeyboardType.Text),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 40.dp, max = 120.dp)
                .semantics { contentDescription = "Treść odpowiedzi do klienta" }
                .padding(vertical = 0.dp),
            cursorBrush = SolidColor(colors.primary),
            textStyle = TextStyle(color = colors.textStrong, fontFamily = DlaFlowInter, fontSize = 14.sp, lineHeight = 20.sp),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (body.isBlank()) {
                        Text(stringResource(R.string.messages_reply_placeholder), color = colors.textMuted, fontSize = 14.sp)
                    }
                    inner()
                }
            },
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(DlaFlowDimensions.minimumTouchTarget)
                .clip(RoundedCornerShape(12.dp))
                .background(if (enabled) colors.primaryDeep else colors.surfaceSubtle)
                .clickable(enabled = enabled, role = Role.Button) {
                    val requestId = UUID.randomUUID().toString()
                    onAction(MessagesAction.SendReply(body, requestId))
                    body = ""
                },
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                imageVector = if (state.isSendingReply) Icons.Rounded.Refresh else Icons.AutoMirrored.Rounded.Send,
                contentDescription = stringResource(R.string.messages_reply_send),
                tint = if (enabled) Color.White else colors.textMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun MessageDetailSkeleton(colors: DlaFlowComposeColors) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().testTag("message_detail_skeleton")) {
        repeat(4) { index ->
            val outbound = index % 2 != 0
            val shape = messageBubbleShape(outbound)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (outbound) Arrangement.End else Arrangement.Start) {
                Column(
                    modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(if (outbound) 0.70f else 0.86f)
                        .clip(shape).background(if (outbound) colors.primarySoft else colors.surface)
                        .border(DlaFlowDimensions.borderWidth, if (outbound) colors.primarySoftBorder else colors.borderSubtle, shape)
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.32f).height(11.dp), radius = 4.dp)
                    DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.83f).height(14.dp), radius = 4.dp)
                    DlaFlowSkeletonBlock(colors, Modifier.align(Alignment.End).width(40.dp).height(8.dp), radius = 4.dp)
                }
            }
        }
    }
}

private fun messageBubbleShape(outbound: Boolean) =
    if (outbound) RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
    else RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)

@Composable
private fun MessageDetailLoadingSkeleton(colors: DlaFlowComposeColors, onBack: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("message_detail_loading_skeleton"),
    ) {
        MessageDetailHero(colors, detail = null, onBack = onBack)
        MessageDetailSkeleton(colors)
    }
}

@Composable
private fun MessageDetailLoadMoreSkeleton(colors: DlaFlowComposeColors) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("message_detail_load_more_skeleton"),
        horizontalArrangement = Arrangement.Center,
    ) {
        DlaFlowLoadingIndicator(colors, stringResource(R.string.messages_loading_older))
    }
}
