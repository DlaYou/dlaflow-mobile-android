package pl.dlaflow.mobile.feature.messages

import java.time.Instant
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import pl.dlaflow.mobile.core.state.DlaFlowUiMessage
import pl.dlaflow.mobile.core.state.DlaFlowUiState

internal class MessagesStateHolder {
    var state by mutableStateOf(MessagesUiState())
        private set

    private var listSyncGapCursor: String? = null
    private var listSyncAnchorIds = emptySet<String>()
    private var listSyncItems = emptyList<MessageListItem>()
    private var unresolvedBulkRequestKey: String? = null
    private var unresolvedBulkSessionKey: String? = null
    private var nextReadSnapshotOffset = 0
    private var nextListRequestId = 0L
    private var nextDetailRequestId = 0L
    private var nextMutationRequestId = 0L
    private var activeListSessionKey: String? = null
    private var activeDetailMode = MessagesDetailLoadMode.INITIAL
    private var activeDetailSessionKey: String? = null
    private var activeMutationSessionKey: String? = null
    private var pendingListUnauthorizedRequestId: Long? = null
    private var pendingDetailUnauthorizedRequestId: Long? = null
    private var pendingMutationUnauthorizedRequestId: Long? = null
    private val inFlightListCursors = mutableSetOf<String>()
    private val consumedListCursors = mutableSetOf<String>()
    private val inFlightDetailCursors = mutableSetOf<String>()
    private val consumedDetailCursors = mutableSetOf<String>()
    private val seenReplyRequestIds = mutableSetOf<String>()

    fun beginListReset(sessionKey: String, query: MessagesQuery): MessagesListRequest {
        val bulk = state.takeIf { it.isMarkingAllRead }
        invalidateDetail()
        if (bulk == null) invalidateMutation()
        inFlightListCursors.clear()
        consumedListCursors.clear()
        listSyncGapCursor = null
        listSyncAnchorIds = emptySet()
        listSyncItems = emptyList()
        nextReadSnapshotOffset = 0
        val normalizedQuery = query.copy(search = query.search.trim())
        val request = newListRequest(sessionKey, normalizedQuery, null, MessagesListLoadMode.RESET)
        state = MessagesUiState(
            query = normalizedQuery,
            listState = DlaFlowUiState.Loading,
            route = MessagesRoute.List,
            activeListRequestId = request.requestId,
            isMarkingAllRead = bulk != null,
            activeMutationRequestId = bulk?.activeMutationRequestId,
            readAllOperationId = bulk?.readAllOperationId,
        )
        return request
    }

    fun beginForegroundListRefresh(sessionKey: String): MessagesListRequest? {
        if (state.activeListRequestId != null || state.activeMutationRequestId != null ||
            pendingListUnauthorizedRequestId != null || pendingBulkRetry() != null
        ) return null
        return beginListRefresh(sessionKey, preserveMessage = true, preserveLoadedRange = true)
    }

    fun beginListRefresh(sessionKey: String, preserveMessage: Boolean = false, preserveLoadedRange: Boolean = false): MessagesListRequest {
        listSyncGapCursor = null
        listSyncItems = emptyList()
        val content = state.listContentOrNull()
        val request = newListRequest(sessionKey, state.query, null, MessagesListLoadMode.REFRESH)
            .copy(retainedItemCount = if (preserveLoadedRange) content?.items.orEmpty().size else null)
        state = state.copy(
            listState = content?.let { DlaFlowUiState.Content(it) } ?: DlaFlowUiState.Loading,
            autoSyncPaused = false,
            isRefreshing = content != null && !preserveLoadedRange,
            isLoadingMore = false,
            activeListRequestId = request.requestId,
            transientMessage = state.transientMessage.takeIf { preserveMessage },
            retryOperation = null,
        )
        return request
    }

    fun beginSilentListSync(sessionKey: String): MessagesListRequest? {
        if (state.autoSyncPaused || state.activeListRequestId != null || state.activeDetailRequestId != null || state.activeMutationRequestId != null) return null
        if (state.listContentOrNull() == null && state.listState != DlaFlowUiState.Empty) return null
        val ids = state.listContentOrNull()?.items.orEmpty().map { it.id }
        val offset = nextReadSnapshotOffset.coerceAtMost((ids.size - 1).coerceAtLeast(0))
        val knownIds = (ids.drop(offset) + ids.take(offset)).take(100)
        nextReadSnapshotOffset = if (ids.isEmpty()) 0 else (offset + knownIds.size) % ids.size
        if (listSyncGapCursor == null) {
            listSyncAnchorIds = ids.toSet()
            listSyncItems = emptyList()
        }
        val request = newListRequest(sessionKey, state.query, listSyncGapCursor, MessagesListLoadMode.SYNC).copy(knownThreadIds = knownIds)
        state = state.copy(activeListRequestId = request.requestId)
        return request
    }

    fun beginLoadMore(sessionKey: String): MessagesListRequest? {
        if (state.activeListRequestId != null || state.isLoadingMore) return null
        val content = state.listContentOrNull() ?: return null
        val cursor = content.nextCursor?.trim()?.takeIf(String::isNotBlank) ?: return null
        if (cursor in inFlightListCursors || cursor in consumedListCursors) return null
        inFlightListCursors += cursor
        val request = newListRequest(sessionKey, state.query, cursor, MessagesListLoadMode.LOAD_MORE)
        state = state.copy(
            listState = DlaFlowUiState.Content(content),
            isLoadingMore = true,
            isRefreshing = false,
            activeListRequestId = request.requestId,
            transientMessage = null,
            retryOperation = null,
        )
        return request
    }

    fun acceptListSuccess(request: MessagesListRequest, content: MessagesContent): Boolean {
        if (!matches(request)) return false
        var accepted = if (request.mode == MessagesListLoadMode.SYNC) {
            val current = state.listContentOrNull()
            val currentItems = current?.items.orEmpty().associateBy { it.id }
            val incomingItems = content.items.associateBy { it.id }
            listSyncItems = (listSyncItems.mapNotNull { incomingItems[it.id] ?: currentItems[it.id] } + content.items)
                .distinctBy(MessageListItem::id)
            val incomingIds = listSyncItems.map { it.id }.toSet()
            val hasGap = listSyncAnchorIds.isNotEmpty() && content.items.none { it.id in listSyncAnchorIds }
            listSyncGapCursor = content.nextCursor?.takeIf { hasGap && it != request.cursor }
            content.copy(
                items = listSyncItems + current?.items.orEmpty().filter {
                    it.id !in incomingIds && (state.query.filter != MessagesFilter.UNREAD || (content.nextCursor != null && content.unreadCount > content.items.size))
                },
                nextCursor = current?.nextCursor ?: content.nextCursor.takeIf { current == null },
            )
        } else if (request.mode == MessagesListLoadMode.LOAD_MORE) {
            mergeListPages(state.listContentOrNull(), content)
        } else {
            content.copy(items = content.items.distinctBy(MessageListItem::id))
        }
        if (request.mode == MessagesListLoadMode.SYNC && content.knownThreads != null) {
            val snapshots = content.knownThreads.associateBy { it.id }
            val checkedIds = request.knownThreadIds.toSet()
            accepted = accepted.copy(items = accepted.items.mapNotNull { item ->
                if (item.id !in checkedIds) item else snapshots[item.id]?.let { item.copy(readAt = it.readAt, status = it.status) }
            }.filter { state.query.filter != MessagesFilter.UNREAD || it.isUnread })
        }
        if (request.retainedItemCount != null) {
            consumedListCursors.clear()
            nextReadSnapshotOffset = 0
        }
        request.cursor?.takeIf { request.mode == MessagesListLoadMode.LOAD_MORE }?.let {
            inFlightListCursors -= it
            consumedListCursors += it
        }
        finishList(
            DlaFlowUiState.Content(accepted),
            transientMessage = state.transientMessage.takeIf {
                it == messagesBulkReadPartialMessage() || (request.mode == MessagesListLoadMode.SYNC && pendingBulkRetry() != null)
            },
            retryOperation = pendingBulkRetry().takeIf { request.mode == MessagesListLoadMode.SYNC },
        )
        return true
    }

    fun acceptListOffline(request: MessagesListRequest, message: DlaFlowUiMessage): Boolean {
        if (!matches(request)) return false
        releaseListCursor(request)
        finishList(
            listState = DlaFlowUiState.Offline(state.listContentOrNull()),
            transientMessage = message,
            retryOperation = request.toRetryOperation(),
        )
        return true
    }

    fun acceptListFailure(request: MessagesListRequest, message: DlaFlowUiMessage): Boolean {
        if (!matches(request)) return false
        releaseListCursor(request)
        val content = state.listContentOrNull()
        finishList(
            listState = content?.let { DlaFlowUiState.Content(it) } ?: DlaFlowUiState.Error(message),
            transientMessage = message.takeIf { content != null },
            retryOperation = request.toRetryOperation(),
        )
        return true
    }

    fun acceptListNoAccess(request: MessagesListRequest): Boolean {
        if (!matches(request)) return false
        releaseListCursor(request)
        setNoAccess()
        return true
    }

    fun acceptListUnauthorized(request: MessagesListRequest, terminalMessage: DlaFlowUiMessage? = null): Boolean {
        if (!matches(request)) return false
        val content = state.listContentOrNull()
        activeListSessionKey = null
        pendingListUnauthorizedRequestId = request.requestId.takeIf { terminalMessage == null }
        if (terminalMessage != null) releaseListCursor(request)
        state = state.copy(
            listState = when {
                content != null -> DlaFlowUiState.Content(content)
                terminalMessage != null -> DlaFlowUiState.Error(terminalMessage)
                else -> state.listState
            },
            isRefreshing = false,
            isLoadingMore = false,
            activeListRequestId = null,
            transientMessage = terminalMessage.takeIf { content != null },
            retryOperation = null,
        )
        return true
    }

    fun beginListUnauthorizedRetry(request: MessagesListRequest): MessagesListRequest? {
        if (pendingListUnauthorizedRequestId != request.requestId) return null
        pendingListUnauthorizedRequestId = null
        val retry = newListRequest(request.sessionKey, request.query, request.cursor, request.mode)
        request.cursor?.let { inFlightListCursors += it }
        state = state.copy(
            activeListRequestId = retry.requestId,
            isRefreshing = request.mode == MessagesListLoadMode.REFRESH && state.listContentOrNull() != null,
            isLoadingMore = request.mode == MessagesListLoadMode.LOAD_MORE,
            transientMessage = null,
            retryOperation = null,
        )
        return retry
    }

    fun acceptListSessionUnconfirmed(request: MessagesListRequest, message: DlaFlowUiMessage): Boolean {
        if (pendingListUnauthorizedRequestId != request.requestId) return false
        pendingListUnauthorizedRequestId = null
        releaseListCursor(request)
        val content = state.listContentOrNull()
        state = state.copy(
            listState = content?.let { DlaFlowUiState.Content(it) } ?: DlaFlowUiState.Error(message),
            isRefreshing = false,
            isLoadingMore = false,
            activeListRequestId = null,
            transientMessage = message.takeIf { content != null },
            retryOperation = null,
        )
        return true
    }

    fun beginDetailLoad(sessionKey: String, threadId: String): MessagesDetailRequest {
        return startDetail(sessionKey, threadId.trim(), cursor = null, mode = MessagesDetailLoadMode.INITIAL)
    }

    fun beginDetailRefresh(sessionKey: String): MessagesDetailRequest? {
        if (state.activeMutationRequestId != null) return null
        val current = state.detailContentOrNull() ?: return null
        return startDetail(sessionKey, current.id, null, MessagesDetailLoadMode.REFRESH)
    }

    fun beginSilentDetailSync(sessionKey: String, onForegroundReturn: Boolean = false): MessagesDetailRequest? {
        if ((!onForegroundReturn && (state.autoSyncPaused || state.activeListRequestId != null)) ||
            state.activeDetailRequestId != null || state.activeMutationRequestId != null || pendingDetailUnauthorizedRequestId != null
        ) return null
        val route = state.route as? MessagesRoute.Detail ?: return null
        if (!onForegroundReturn && state.detailContentOrNull() == null) return null
        return startDetail(sessionKey, route.threadId, null, MessagesDetailLoadMode.SYNC)
    }

    fun pauseSilentSync(request: MessagesListRequest): Boolean {
        if (!matches(request)) return false
        activeListSessionKey = null
        state = state.copy(activeListRequestId = null, autoSyncPaused = true)
        return true
    }

    fun pauseSilentSync(request: MessagesDetailRequest): Boolean {
        if (!matches(request)) return false
        activeDetailSessionKey = null
        state = state.copy(activeDetailRequestId = null, autoSyncPaused = true)
        return true
    }

    fun beginDetailLoadMore(sessionKey: String): MessagesDetailRequest? {
        if (state.activeDetailRequestId != null || state.activeMutationRequestId != null || state.detailState == null) return null
        val current = state.detailContentOrNull() ?: return null
        val cursor = (state.syncGapCursor ?: current.nextCursor)?.trim()?.takeIf(String::isNotBlank) ?: return null
        if (cursor in inFlightDetailCursors || cursor in consumedDetailCursors) return null
        inFlightDetailCursors += cursor
        return startDetail(sessionKey, current.id, cursor, MessagesDetailLoadMode.LOAD_MORE)
    }

    fun acceptDetailSuccess(request: MessagesDetailRequest, content: MessageThreadDetail): Boolean {
        if (!matches(request) || content.id != request.threadId) return false
        val accepted = if (request.mode == MessagesDetailLoadMode.SYNC) {
            val current = state.detailContentOrNull()
            val incoming = content.messages.associateBy { it.id }.toMutableMap()
            val incomingByRequest = content.messages.filter { it.requestId != null }.associateBy { it.requestId }
            val updated = current?.messages.orEmpty().map { old ->
                val replacement = incoming.remove(old.id) ?: old.requestId?.let { incomingByRequest[it] }
                if (replacement != null) incoming.remove(replacement.id)
                replacement ?: old
            }
            content.copy(
                messages = (updated + content.messages.filter { it.id in incoming }).distinctBy(MessageBubble::id),
                nextCursor = if (current == null) content.nextCursor else current.nextCursor,
            )
        } else if (request.mode == MessagesDetailLoadMode.LOAD_MORE) {
            mergeDetailPages(state.detailContentOrNull(), content)
        } else {
            content.copy(messages = content.messages.distinctBy(MessageBubble::id))
        }
        val fillsGap = request.mode == MessagesDetailLoadMode.LOAD_MORE && request.cursor == state.syncGapCursor
        val finalContent = if (fillsGap) {
            val current = state.detailContentOrNull()!!
            val incomingById = content.messages.associateBy { it.id }
            val oldIds = current.messages.map { it.id }.toSet()
            current.copy(messages = (current.messages.map { incomingById[it.id] ?: it } + content.messages.filter { it.id !in oldIds })
                .sortedWith(compareBy<MessageBubble> { it.messageAt.ifBlank { "9999" } }.thenBy { it.id }))
        } else accepted
        val gapCursor = when {
            request.mode == MessagesDetailLoadMode.SYNC -> content.syncGapCursor ?: state.syncGapCursor
            fillsGap -> content.nextCursor.takeUnless { cursor -> cursor == state.detailContentOrNull()?.nextCursor || content.messages.any { incoming -> state.detailContentOrNull()?.messages?.any { it.id == incoming.id } == true } }
            else -> state.syncGapCursor
        }
        request.cursor?.let {
            inFlightDetailCursors -= it
            consumedDetailCursors += it
        }
        state = state.copy(syncGapCursor = gapCursor)
        finishDetail(DlaFlowUiState.Content(finalContent))
        return true
    }

    fun acceptDetailOffline(request: MessagesDetailRequest, message: DlaFlowUiMessage): Boolean {
        if (!matches(request)) return false
        releaseDetailCursor(request)
        finishDetail(
            detailState = DlaFlowUiState.Offline(state.detailContentOrNull()),
            transientMessage = message,
            retryOperation = request.toRetryOperation(),
        )
        return true
    }

    fun acceptDetailFailure(request: MessagesDetailRequest, message: DlaFlowUiMessage): Boolean {
        if (!matches(request)) return false
        releaseDetailCursor(request)
        val content = state.detailContentOrNull()
        finishDetail(
            detailState = content?.let { DlaFlowUiState.Content(it) } ?: DlaFlowUiState.Error(message),
            transientMessage = message.takeIf { content != null },
            retryOperation = request.toRetryOperation(),
        )
        return true
    }

    fun acceptDetailNoAccess(request: MessagesDetailRequest): Boolean {
        if (!matches(request)) return false
        releaseDetailCursor(request)
        setNoAccess()
        return true
    }

    fun acceptDetailUnauthorized(request: MessagesDetailRequest, terminalMessage: DlaFlowUiMessage? = null): Boolean {
        if (!matches(request)) return false
        activeDetailSessionKey = null
        pendingDetailUnauthorizedRequestId = request.requestId.takeIf { terminalMessage == null }
        if (terminalMessage != null) releaseDetailCursor(request)
        val content = state.detailContentOrNull()
        state = state.copy(
            detailState = when {
                content != null -> DlaFlowUiState.Content(content)
                terminalMessage != null -> DlaFlowUiState.Error(terminalMessage)
                else -> state.detailState
            },
            activeDetailRequestId = null,
            isRefreshingThread = false,
            isLoadingMore = false,
            transientMessage = terminalMessage.takeIf { content != null },
            retryOperation = null,
        )
        return true
    }

    fun beginDetailUnauthorizedRetry(request: MessagesDetailRequest): MessagesDetailRequest? {
        if (pendingDetailUnauthorizedRequestId != request.requestId) return null
        pendingDetailUnauthorizedRequestId = null
        val retry = startDetail(request.sessionKey, request.threadId, request.cursor, request.mode)
        request.cursor?.let { inFlightDetailCursors += it }
        return retry
    }

    fun acceptDetailSessionUnconfirmed(request: MessagesDetailRequest, message: DlaFlowUiMessage): Boolean {
        if (pendingDetailUnauthorizedRequestId != request.requestId) return false
        pendingDetailUnauthorizedRequestId = null
        releaseDetailCursor(request)
        val content = state.detailContentOrNull()
        finishDetail(content?.let { DlaFlowUiState.Content(it) } ?: DlaFlowUiState.Error(message), message.takeIf { content != null })
        return true
    }

    fun beginMarkThreadRead(sessionKey: String): MessagesMutationRequest? {
        val detail = state.detailContentOrNull() ?: return null
        if (detail.readAt != null) return null
        val threadId = detail.id
        return beginMutation(sessionKey, threadId, MessagesMutationKind.MARK_READ, null)
    }

    fun beginMarkAllRead(sessionKey: String, requestId: String): MessagesMutationRequest? {
        if (state.route != MessagesRoute.List || state.activeListRequestId != null) return null
        val retainedKey = unresolvedBulkRequestKey.takeIf { unresolvedBulkSessionKey == sessionKey }
        if (state.listContentOrNull()?.unreadCount?.let { it > 0 } != true && retainedKey == null && pendingBulkRetry() == null) return null
        val request = beginMutation(sessionKey, "all", MessagesMutationKind.MARK_ALL_READ, retainedKey ?: requestId) ?: return null
        unresolvedBulkRequestKey = request.requestIdempotencyKey
        unresolvedBulkSessionKey = sessionKey
        return request
    }

    fun beginRefreshThread(sessionKey: String): MessagesMutationRequest? {
        val threadId = state.detailContentOrNull()?.id ?: return null
        return beginMutation(sessionKey, threadId, MessagesMutationKind.REFRESH_THREAD, null)
    }

    fun beginReply(sessionKey: String, body: String, requestId: String): MessagesMutationRequest? {
        val detail = state.detailContentOrNull() ?: return null
        val safeBody = body.trim()
        val safeRequestId = requestId.trim()
        if (safeBody.isBlank() || safeBody.length > 2_000 || safeRequestId.isBlank() || safeRequestId.length > 120) return null
        if (seenReplyRequestIds.contains(safeRequestId) || detail.messages.any { it.requestId == safeRequestId }) return null
        seenReplyRequestIds += safeRequestId
        val request = beginMutation(sessionKey, detail.id, MessagesMutationKind.REPLY, safeRequestId)
            ?: run {
                seenReplyRequestIds -= safeRequestId
                return null
            }
        val bubble = MessageBubble(
            id = "local:$safeRequestId",
            author = "Ty",
            direction = MessageDirection.OUTBOUND,
            body = safeBody,
            messageAt = "",
            status = "queued",
            attachments = emptyList(),
            requestId = safeRequestId,
        )
        state = state.copy(
            detailState = DlaFlowUiState.Content(detail.copy(messages = detail.messages + bubble)),
            isSendingReply = true,
        )
        return request
    }

    fun acceptReadAllQueued(request: MessagesMutationRequest, operation: MessageReadAllOperation): Boolean {
        if (!matches(request) || request.kind != MessagesMutationKind.MARK_ALL_READ) return false
        unresolvedBulkRequestKey = null
        unresolvedBulkSessionKey = null
        state = state.copy(readAllOperationId = operation.operationId, isMarkingAllRead = true)
        return true
    }

    fun beginReadAllResume(sessionKey: String, operationId: String): MessagesMutationRequest? {
        val request = beginMutation(sessionKey, "all", MessagesMutationKind.MARK_ALL_READ, null) ?: return null
        state = state.copy(readAllOperationId = operationId)
        return request
    }

    fun acceptReadAllFailure(request: MessagesMutationRequest, message: DlaFlowUiMessage): Boolean {
        if (!matches(request)) return false
        val operationId = state.readAllOperationId
        finishMutation()
        state = state.copy(
            readAllOperationId = operationId,
            transientMessage = message,
            retryOperation = operationId?.let { MessagesOperation.ReadAllStatus(it) },
        )
        return true
    }

    fun isCurrentReadAll(request: MessagesMutationRequest): Boolean = matches(request)

    fun acceptMutationSuccess(request: MessagesMutationRequest, operation: MessageOperation): Boolean {
        if (!matches(request)) return false
        val detail = state.detailContentOrNull()
        when (request.kind) {
            MessagesMutationKind.MARK_READ -> {
                activeListSessionKey = null
                inFlightListCursors.clear()
                state = state.copy(activeListRequestId = null, isRefreshing = false, isLoadingMore = false)
                updateReadState(request.threadId, operation.readAt)
            }
            MessagesMutationKind.MARK_ALL_READ -> {
                unresolvedBulkRequestKey = null
                unresolvedBulkSessionKey = null
                if (operation.failedCount > 0) state = state.copy(transientMessage = messagesBulkReadPartialMessage())
            }
            MessagesMutationKind.REFRESH_THREAD -> Unit
            MessagesMutationKind.REPLY -> if (detail != null && request.requestIdempotencyKey != null) {
                val key = request.requestIdempotencyKey
                val current = detail.messages.map { bubble ->
                    if (bubble.requestId == key) bubble.copy(
                        id = operation.messageId ?: bubble.id,
                        status = if (operation.queued) "queued" else operation.status.ifBlank { "sent" },
                    ) else bubble
                }
                state = state.copy(detailState = DlaFlowUiState.Content(detail.copy(messages = current)))
            }
        }
        finishMutation()
        return true
    }

    fun acceptMutationOffline(request: MessagesMutationRequest, message: DlaFlowUiMessage): Boolean =
        acceptMutationFailure(request, message, offline = true)

    fun acceptMutationFailure(request: MessagesMutationRequest, message: DlaFlowUiMessage): Boolean {
        return acceptMutationFailure(request, message, offline = false)
    }

    private fun acceptMutationFailure(request: MessagesMutationRequest, message: DlaFlowUiMessage, offline: Boolean): Boolean {
        if (!matches(request)) return false
        if (request.kind == MessagesMutationKind.REPLY) {
            val detail = state.detailContentOrNull()
            val key = request.requestIdempotencyKey
            if (detail != null && key != null) {
                state = state.copy(
                    detailState = DlaFlowUiState.Content(detail.copy(messages = detail.messages.map {
                        if (it.requestId == key) it.copy(status = "failed") else it
                    })),
                    transientMessage = message,
                )
            }
        } else {
            state = state.copy(
                detailState = DlaFlowUiState.Offline(state.detailContentOrNull()).takeIf { offline }
                    ?: state.detailContentOrNull()?.let { DlaFlowUiState.Content(it) },
                transientMessage = message,
                retryOperation = MessagesOperation.Mutation(request.kind, request.threadId, requestId = request.requestIdempotencyKey),
            )
        }
        finishMutation()
        return true
    }

    fun acceptMutationNoAccess(request: MessagesMutationRequest): Boolean {
        if (!matches(request)) return false
        setNoAccess()
        return true
    }

    fun acceptMutationUnauthorized(request: MessagesMutationRequest, terminalMessage: DlaFlowUiMessage? = null): Boolean {
        if (!matches(request)) return false
        activeMutationSessionKey = null
        pendingMutationUnauthorizedRequestId = request.requestId.takeIf { terminalMessage == null }
        state = state.copy(
            isMarkingRead = request.kind == MessagesMutationKind.MARK_READ && terminalMessage == null,
            isMarkingAllRead = request.kind == MessagesMutationKind.MARK_ALL_READ && terminalMessage == null,
            isRefreshingThread = request.kind == MessagesMutationKind.REFRESH_THREAD && terminalMessage == null,
            isSendingReply = request.kind == MessagesMutationKind.REPLY && terminalMessage == null,
            activeMutationRequestId = null,
            transientMessage = terminalMessage,
        )
        return true
    }

    fun beginMutationUnauthorizedRetry(request: MessagesMutationRequest): MessagesMutationRequest? {
        if (pendingMutationUnauthorizedRequestId != request.requestId) return null
        pendingMutationUnauthorizedRequestId = null
        return beginMutation(request.sessionKey, request.threadId, request.kind, request.requestIdempotencyKey)
    }

    fun acceptMutationSessionUnconfirmed(request: MessagesMutationRequest, message: DlaFlowUiMessage): Boolean {
        if (pendingMutationUnauthorizedRequestId != request.requestId) return false
        pendingMutationUnauthorizedRequestId = null
        state = state.copy(
            isMarkingRead = false,
            isMarkingAllRead = false,
            readAllOperationId = null,
            isRefreshingThread = false,
            isSendingReply = false,
            activeMutationRequestId = null,
            transientMessage = message,
            retryOperation = null,
        )
        return true
    }

    fun closeDetail() {
        invalidateDetail()
        if (!state.isMarkingAllRead) invalidateMutation()
        state = state.copy(
            route = MessagesRoute.List,
            detailState = null,
            activeDetailRequestId = null,
            isLoadingMore = false,
            transientMessage = null,
            retryOperation = null,
        )
    }

    fun reset() {
        unresolvedBulkRequestKey = null
        unresolvedBulkSessionKey = null
        activeListSessionKey = null
        activeDetailSessionKey = null
        activeMutationSessionKey = null
        pendingListUnauthorizedRequestId = null
        pendingDetailUnauthorizedRequestId = null
        pendingMutationUnauthorizedRequestId = null
        inFlightListCursors.clear()
        consumedListCursors.clear()
        inFlightDetailCursors.clear()
        consumedDetailCursors.clear()
        seenReplyRequestIds.clear()
        listSyncGapCursor = null
        listSyncAnchorIds = emptySet()
        listSyncItems = emptyList()
        state = MessagesUiState()
    }

    private fun beginMutation(
        sessionKey: String,
        threadId: String,
        kind: MessagesMutationKind,
        idempotencyKey: String?,
    ): MessagesMutationRequest? {
        if (state.activeMutationRequestId != null || threadId.isBlank()) return null
        if (state.activeDetailRequestId != null) {
            if (activeDetailMode != MessagesDetailLoadMode.SYNC) return null
            activeDetailSessionKey = null
            state = state.copy(activeDetailRequestId = null)
        }
        val request = MessagesMutationRequest(
            requestId = ++nextMutationRequestId,
            sessionKey = sessionKey,
            threadId = threadId,
            requestIdempotencyKey = idempotencyKey,
            kind = kind,
        )
        activeMutationSessionKey = sessionKey
        pendingMutationUnauthorizedRequestId = null
        state = state.copy(
            isMarkingRead = kind == MessagesMutationKind.MARK_READ,
            isMarkingAllRead = kind == MessagesMutationKind.MARK_ALL_READ,
            isRefreshingThread = kind == MessagesMutationKind.REFRESH_THREAD,
            isSendingReply = kind == MessagesMutationKind.REPLY,
            activeMutationRequestId = request.requestId,
            transientMessage = null,
            retryOperation = null,
        )
        return request
    }

    private fun startDetail(sessionKey: String, threadId: String, cursor: String?, mode: MessagesDetailLoadMode): MessagesDetailRequest {
        require(threadId.isNotBlank()) { "Thread id must be non-blank." }
        if (mode == MessagesDetailLoadMode.INITIAL || mode == MessagesDetailLoadMode.REFRESH) {
            inFlightDetailCursors.clear()
            consumedDetailCursors.clear()
        }
        if (!state.isMarkingAllRead) invalidateMutation()
        val request = MessagesDetailRequest(++nextDetailRequestId, sessionKey, threadId, cursor, mode)
        activeDetailSessionKey = sessionKey
        activeDetailMode = mode
        pendingDetailUnauthorizedRequestId = null
        val content = state.detailContentOrNull()
        state = state.copy(
            route = MessagesRoute.Detail(threadId),
            syncGapCursor = state.syncGapCursor.takeUnless { mode == MessagesDetailLoadMode.INITIAL },
            detailState = when (mode) {
                MessagesDetailLoadMode.LOAD_MORE,
                MessagesDetailLoadMode.SYNC,
                MessagesDetailLoadMode.REFRESH,
                -> content?.let { DlaFlowUiState.Content(it) } ?: DlaFlowUiState.Loading
                MessagesDetailLoadMode.INITIAL -> DlaFlowUiState.Loading
            },
            isRefreshingThread = mode == MessagesDetailLoadMode.REFRESH && content != null,
            isLoadingMore = mode == MessagesDetailLoadMode.LOAD_MORE,
            activeDetailRequestId = request.requestId,
            transientMessage = null,
            retryOperation = null,
            autoSyncPaused = if (mode == MessagesDetailLoadMode.SYNC) state.autoSyncPaused else false,
        )
        return request
    }

    private fun newListRequest(sessionKey: String, query: MessagesQuery, cursor: String?, mode: MessagesListLoadMode): MessagesListRequest {
        val request = MessagesListRequest(++nextListRequestId, sessionKey, query, cursor, mode)
        activeListSessionKey = sessionKey
        pendingListUnauthorizedRequestId = null
        return request
    }

    private fun matches(request: MessagesListRequest): Boolean =
        state.activeListRequestId == request.requestId && activeListSessionKey == request.sessionKey

    private fun matches(request: MessagesDetailRequest): Boolean =
        state.activeDetailRequestId == request.requestId && activeDetailSessionKey == request.sessionKey

    private fun matches(request: MessagesMutationRequest): Boolean =
        state.activeMutationRequestId == request.requestId && activeMutationSessionKey == request.sessionKey

    private fun pendingBulkRetry(): MessagesOperation? = state.retryOperation?.takeIf {
        it is MessagesOperation.ReadAllStatus || (it is MessagesOperation.Mutation && it.kind == MessagesMutationKind.MARK_ALL_READ)
    }

    private fun finishList(
        listState: DlaFlowUiState<MessagesContent>,
        transientMessage: DlaFlowUiMessage? = null,
        retryOperation: MessagesOperation? = null,
    ) {
        activeListSessionKey = null
        pendingListUnauthorizedRequestId = null
        state = state.copy(
            listState = listState,
            isRefreshing = false,
            isLoadingMore = false,
            activeListRequestId = null,
            transientMessage = transientMessage,
            retryOperation = retryOperation,
        )
    }

    private fun finishDetail(
        detailState: DlaFlowUiState<MessageThreadDetail>,
        transientMessage: DlaFlowUiMessage? = null,
        retryOperation: MessagesOperation? = null,
    ) {
        activeDetailSessionKey = null
        pendingDetailUnauthorizedRequestId = null
        state = state.copy(
            detailState = detailState,
            isRefreshingThread = false,
            isLoadingMore = false,
            activeDetailRequestId = null,
            transientMessage = transientMessage,
            retryOperation = retryOperation,
        )
    }

    private fun finishMutation() {
        activeMutationSessionKey = null
        pendingMutationUnauthorizedRequestId = null
        state = state.copy(
            isMarkingRead = false,
            isMarkingAllRead = false,
            readAllOperationId = null,
            isRefreshingThread = false,
            isSendingReply = false,
            activeMutationRequestId = null,
        )
    }

    private fun invalidateDetail() {
        activeDetailSessionKey = null
        pendingDetailUnauthorizedRequestId = null
        state = state.copy(
            detailState = null,
            activeDetailRequestId = null,
            isLoadingMore = false,
            retryOperation = null,
        )
    }

    private fun invalidateMutation() {
        activeMutationSessionKey = null
        pendingMutationUnauthorizedRequestId = null
        state = state.copy(
            isMarkingRead = false,
            isMarkingAllRead = false,
            readAllOperationId = null,
            isRefreshingThread = false,
            isSendingReply = false,
            activeMutationRequestId = null,
        )
    }

    private fun releaseListCursor(request: MessagesListRequest) { request.cursor?.let(inFlightListCursors::remove) }
    private fun releaseDetailCursor(request: MessagesDetailRequest) { request.cursor?.let(inFlightDetailCursors::remove) }

    private fun MessagesListRequest.toRetryOperation(): MessagesOperation = when (mode) {
        MessagesListLoadMode.RESET -> MessagesOperation.ListReset(query)
        MessagesListLoadMode.REFRESH -> MessagesOperation.ListRefresh
        MessagesListLoadMode.LOAD_MORE -> MessagesOperation.LoadMore
        MessagesListLoadMode.SYNC -> MessagesOperation.ListRefresh
    }

    private fun MessagesDetailRequest.toRetryOperation(): MessagesOperation =
        MessagesOperation.Detail(threadId, mode)

    private fun mergeListPages(current: MessagesContent?, incoming: MessagesContent): MessagesContent {
        val merged = current?.items.orEmpty().toMutableList()
        incoming.items.forEach { item ->
            val index = merged.indexOfFirst { it.id == item.id }
            if (index >= 0) merged[index] = item else merged += item
        }
        return incoming.copy(items = merged)
    }

    private fun mergeDetailPages(current: MessageThreadDetail?, incoming: MessageThreadDetail): MessageThreadDetail {
        if (current == null) return incoming
        return current.copy(
            messages = (incoming.messages + current.messages).distinctBy(MessageBubble::id),
            nextCursor = incoming.nextCursor,
            relatedOffer = incoming.relatedOffer ?: current.relatedOffer,
        )
    }

    private fun updateReadState(threadId: String, canonicalReadAt: String?) {
        val readAt = canonicalReadAt?.trim()?.takeIf(String::isNotBlank) ?: Instant.now().toString()
        val detail = state.detailContentOrNull()
        val updatedDetail = detail?.takeIf { it.id == threadId }?.let { current ->
            current.copy(readAt = current.readAt ?: readAt, status = "read")
        }
        val listContent = state.listContentOrNull()
        val wasUnread = listContent?.items?.firstOrNull { it.id == threadId }?.isUnread == true
        val updatedList = listContent?.copy(
            items = listContent.items.map { item ->
                if (item.id == threadId) item.copy(readAt = item.readAt ?: readAt, status = "read") else item
            },
            unreadCount = (listContent.unreadCount - if (wasUnread) 1 else 0).coerceAtLeast(0),
        )
        state = state.copy(
            detailState = updatedDetail?.let { DlaFlowUiState.Content(it) } ?: state.detailState,
            listState = updatedList?.let { DlaFlowUiState.Content(it) } ?: state.listState,
        )
    }

    private fun setNoAccess() {
        activeListSessionKey = null
        activeDetailSessionKey = null
        activeMutationSessionKey = null
        pendingListUnauthorizedRequestId = null
        pendingDetailUnauthorizedRequestId = null
        pendingMutationUnauthorizedRequestId = null
        state = state.copy(
            listState = DlaFlowUiState.NoAccess,
            route = MessagesRoute.List,
            detailState = null,
            isRefreshing = false,
            isLoadingMore = false,
            isMarkingRead = false,
            isMarkingAllRead = false,
            readAllOperationId = null,
            isRefreshingThread = false,
            isSendingReply = false,
            activeListRequestId = null,
            activeDetailRequestId = null,
            activeMutationRequestId = null,
            transientMessage = null,
            retryOperation = null,
        )
    }
}
