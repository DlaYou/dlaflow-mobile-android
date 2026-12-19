package pl.dlaflow.mobile.feature.messages

import java.util.UUID
import java.util.concurrent.Executor
import pl.dlaflow.mobile.core.network.refreshLoadedPages

internal class MessagesCoordinator(
    private val stateHolder: MessagesStateHolder,
    private val gateway: MessagesGateway,
    private val executor: Executor,
    private val postToMain: (() -> Unit) -> Unit,
    private val onUnauthorized: (Throwable, MessagesOperation, Boolean, () -> Unit, () -> Unit) -> Unit,
    private val onStateChanged: () -> Unit = {},
    private val scheduleReadAllPoll: (() -> Unit) -> Unit = {},
    private val canPollReadAll: () -> Boolean = { true },
    private val isVisible: () -> Boolean = { true },
) {
    private var pendingReadAllRequest: MessagesMutationRequest? = null
    private var scheduledReadAllRequestId: Long? = null
    private var readAllPollCount = 0

    fun open(token: String, query: MessagesQuery = stateHolder.state.query, allowUnauthorizedRetry: Boolean = true): Boolean {
        val request = stateHolder.beginListReset(token, query)
        executeList(token, request, MessagesOperation.ListReset(query), allowUnauthorizedRetry)
        return true
    }

    fun refresh(token: String, allowUnauthorizedRetry: Boolean = true): Boolean {
        val request = stateHolder.beginListRefresh(token)
        executeList(token, request, MessagesOperation.ListRefresh, allowUnauthorizedRetry)
        return true
    }

    fun syncVisible(token: String): Boolean {
        if (!isVisible()) return false
        val pending = pendingReadAllRequest
        if (pending != null && pending.sessionKey == token && stateHolder.isCurrentReadAll(pending)) {
            scheduleStatus(token, pending)
            return true
        }
        if (stateHolder.state.route is MessagesRoute.Detail) {
            val request = stateHolder.beginSilentDetailSync(token) ?: return false
            executeDetail(token, request, MessagesOperation.Detail(request.threadId, request.mode), false)
        } else {
            val request = stateHolder.beginSilentListSync(token) ?: return false
            executeList(token, request, MessagesOperation.ListRefresh, false)
        }
        return true
    }

    fun refreshOnForeground(token: String) {
        val pending = pendingReadAllRequest
        if (pending != null && pending.sessionKey == token && stateHolder.isCurrentReadAll(pending)) {
            scheduleStatus(token, pending)
            return
        }
        val list = stateHolder.beginForegroundListRefresh(token)
        val detail = stateHolder.beginSilentDetailSync(token, onForegroundReturn = true)
        if (list != null) executeList(token, list, MessagesOperation.ListRefresh, allowUnauthorizedRetry = false)
        if (detail != null) executeDetail(token, detail, MessagesOperation.Detail(detail.threadId, detail.mode), allowUnauthorizedRetry = false)
    }

    fun markAllRead(token: String, allowUnauthorizedRetry: Boolean = true, requestId: String = UUID.randomUUID().toString()): Boolean {
        stateHolder.state.readAllOperationId?.takeIf { !stateHolder.state.isMarkingAllRead }?.let {
            return retry(token, MessagesOperation.ReadAllStatus(it))
        }
        val retryId = (stateHolder.state.retryOperation as? MessagesOperation.Mutation)
            ?.takeIf { it.kind == MessagesMutationKind.MARK_ALL_READ }?.requestId
        val retainedRequestId = retryId ?: requestId
        val request = stateHolder.beginMarkAllRead(token, retainedRequestId) ?: return false
        readAllPollCount = 0
        executeMutation(token, request, MessagesOperation.Mutation(request.kind, request.threadId, requestId = retainedRequestId), allowUnauthorizedRetry)
        return true
    }

    fun loadMore(token: String, allowUnauthorizedRetry: Boolean = true): Boolean {
        val request = stateHolder.beginLoadMore(token) ?: return false
        executeList(token, request, MessagesOperation.LoadMore, allowUnauthorizedRetry)
        return true
    }

    fun openThread(token: String, threadId: String, allowUnauthorizedRetry: Boolean = true): Boolean {
        val request = stateHolder.beginDetailLoad(token, threadId)
        executeDetail(token, request, MessagesOperation.Detail(threadId, MessagesDetailLoadMode.INITIAL), allowUnauthorizedRetry)
        return true
    }

    fun loadDetail(token: String, threadId: String, allowUnauthorizedRetry: Boolean = true): Boolean =
        openThread(token, threadId, allowUnauthorizedRetry)

    fun loadMoreDetail(token: String, allowUnauthorizedRetry: Boolean = true): Boolean {
        val request = stateHolder.beginDetailLoadMore(token) ?: return false
        executeDetail(token, request, MessagesOperation.Detail(request.threadId, MessagesDetailLoadMode.LOAD_MORE), allowUnauthorizedRetry)
        return true
    }

    fun markThreadRead(token: String, allowUnauthorizedRetry: Boolean = true): Boolean {
        val request = stateHolder.beginMarkThreadRead(token) ?: return false
        executeMutation(token, request, MessagesOperation.Mutation(request.kind, request.threadId), allowUnauthorizedRetry)
        return true
    }

    fun refreshThread(token: String, allowUnauthorizedRetry: Boolean = true): Boolean {
        val request = stateHolder.beginRefreshThread(token) ?: return false
        executeMutation(token, request, MessagesOperation.Mutation(request.kind, request.threadId), allowUnauthorizedRetry)
        return true
    }

    fun reply(token: String, threadId: String, body: String, requestId: String, allowUnauthorizedRetry: Boolean = true): Boolean {
        val current = stateHolder.state.detailContentOrNull()
        if (current == null || current.id != threadId) return false
        val request = stateHolder.beginReply(token, body, requestId) ?: return false
        executeMutation(
            token,
            request,
            MessagesOperation.Mutation(request.kind, request.threadId, body = body.trim(), requestId = requestId.trim()),
            allowUnauthorizedRetry,
        )
        return true
    }

    fun closeDetail() {
        stateHolder.closeDetail()
        onStateChanged()
    }

    fun retry(token: String, operation: MessagesOperation): Boolean = when (operation) {
        is MessagesOperation.ReadAllStatus -> {
            val request = stateHolder.beginReadAllResume(token, operation.operationId) ?: return false
            pendingReadAllRequest = request
            readAllPollCount = 0
            executeReadAllStatus(token, request)
            true
        }
        is MessagesOperation.ListReset -> open(token, operation.query, allowUnauthorizedRetry = false)
        MessagesOperation.ListRefresh -> refresh(token, allowUnauthorizedRetry = false)
        MessagesOperation.LoadMore -> loadMore(token, allowUnauthorizedRetry = false)
        is MessagesOperation.Detail -> when (operation.mode) {
            MessagesDetailLoadMode.INITIAL,
            MessagesDetailLoadMode.REFRESH,
            MessagesDetailLoadMode.SYNC,
            -> openThread(token, operation.threadId, allowUnauthorizedRetry = false)
            MessagesDetailLoadMode.LOAD_MORE -> loadMoreDetail(token, allowUnauthorizedRetry = false)
        }
        is MessagesOperation.Mutation -> when (operation.kind) {
            MessagesMutationKind.MARK_ALL_READ -> markAllRead(token, allowUnauthorizedRetry = false, requestId = operation.requestId ?: UUID.randomUUID().toString())
            MessagesMutationKind.MARK_READ -> markThreadRead(token, allowUnauthorizedRetry = false)
            MessagesMutationKind.REFRESH_THREAD -> refreshThread(token, allowUnauthorizedRetry = false)
            MessagesMutationKind.REPLY -> {
                val body = operation.body ?: return false
                val requestId = operation.requestId ?: return false
                reply(token, operation.threadId, body, requestId, allowUnauthorizedRetry = false)
            }
        }
    }

    fun reset() {
        pendingReadAllRequest = null
        scheduledReadAllRequestId = null
        readAllPollCount = 0
        stateHolder.reset()
        onStateChanged()
    }

    private fun executeList(token: String, request: MessagesListRequest, operation: MessagesOperation, allowUnauthorizedRetry: Boolean) {
        executor.execute {
            runCatching {
                val first = gateway.loadPage(token, request.query, request.cursor, request.knownThreadIds)
                val count = request.retainedItemCount ?: return@runCatching first
                refreshLoadedPages(first, count, MessagesContent::items, MessagesContent::nextCursor,
                    { it.id }, { gateway.loadPage(token, request.query, it, emptyList()) },
                    { page, items, next -> page.copy(items = items, nextCursor = next) })
            }
                .onSuccess { content -> postToMain { if (stateHolder.acceptListSuccess(request, content)) onStateChanged() } }
                .onFailure { error -> postToMain { handleListFailure(token, request, operation, error, allowUnauthorizedRetry) } }
        }
    }

    private fun executeDetail(token: String, request: MessagesDetailRequest, operation: MessagesOperation, allowUnauthorizedRetry: Boolean) {
        val knownIds = stateHolder.state.detailContentOrNull()?.messages.orEmpty().map { it.id }.toSet()
        executor.execute {
            runCatching {
                if (request.mode == MessagesDetailLoadMode.SYNC) loadLatestDetail(token, request.threadId, knownIds)
                else gateway.loadDetail(token, request.threadId, request.cursor)
            }
                .onSuccess { content ->
                    postToMain {
                        if (stateHolder.acceptDetailSuccess(request, content)) {
                            if (content.readAt == null && isVisible()) {
                                markThreadRead(token, allowUnauthorizedRetry = allowUnauthorizedRetry)
                            }
                            onStateChanged()
                        }
                    }
                }
                .onFailure { error -> postToMain { handleDetailFailure(token, request, operation, error, allowUnauthorizedRetry) } }
        }
    }

    private fun loadLatestDetail(token: String, threadId: String, knownIds: Set<String>): MessageThreadDetail {
        val latest = gateway.loadDetail(token, threadId, null)
        var messages = latest.messages
        var cursor = latest.nextCursor
        val consumed = mutableSetOf<String>()
        var pages = 1
        while (knownIds.isNotEmpty() && messages.none { it.id in knownIds } && cursor != null && pages < 5 && consumed.add(cursor)) {
            val older = gateway.loadDetail(token, threadId, cursor)
            messages = (older.messages + messages).distinctBy(MessageBubble::id)
            cursor = older.nextCursor
            pages++
        }
        val hasGap = knownIds.isNotEmpty() && messages.none { it.id in knownIds } && cursor != null
        return latest.copy(messages = messages, syncGapCursor = cursor.takeIf { hasGap })
    }

    private fun executeMutation(token: String, request: MessagesMutationRequest, operation: MessagesOperation, allowUnauthorizedRetry: Boolean) {
        if (request.kind == MessagesMutationKind.MARK_ALL_READ) {
            executor.execute {
                runCatching { gateway.markAllRead(token, request.requestIdempotencyKey.orEmpty()) }
                    .onSuccess { result -> postToMain { acceptReadAllOperation(token, request, result) } }
                    .onFailure { error -> postToMain { handleMutationFailure(token, request, operation, error, allowUnauthorizedRetry) } }
            }
            return
        }
        executor.execute {
            runCatching {
                when (request.kind) {
                    MessagesMutationKind.MARK_ALL_READ -> error("Handled by read-all operation")
                    MessagesMutationKind.MARK_READ -> gateway.markRead(token, request.threadId)
                    MessagesMutationKind.REFRESH_THREAD -> gateway.refreshThread(token, request.threadId)
                    MessagesMutationKind.REPLY -> gateway.reply(
                        token,
                        request.threadId,
                        (operation as? MessagesOperation.Mutation)?.body.orEmpty(),
                        request.requestIdempotencyKey.orEmpty(),
                    )
                }
            }.onSuccess { result ->
                postToMain {
                    if (stateHolder.acceptMutationSuccess(request, result)) {
                        onStateChanged()
                        if (request.kind == MessagesMutationKind.REFRESH_THREAD) {
                            openThread(token, request.threadId, allowUnauthorizedRetry = false)
                        }
                    }
                }
            }
                .onFailure { error -> postToMain { handleMutationFailure(token, request, operation, error, allowUnauthorizedRetry) } }
        }
    }

    private fun acceptReadAllOperation(token: String, request: MessagesMutationRequest, operation: MessageReadAllOperation) {
        if (!stateHolder.isCurrentReadAll(request)) return
        when (operation.status) {
            "queued", "running" -> {
                stateHolder.acceptReadAllQueued(request, operation)
                pendingReadAllRequest = request
                scheduleStatus(token, request)
            }
            "completed" -> {
                val result = operation.result
                if (result == null) {
                    stateHolder.acceptReadAllFailure(request, messagesSessionUnconfirmedMessage())
                } else if (stateHolder.acceptMutationSuccess(request, MessageOperation(operation.operationId, null, false, false, "accepted", result.readAt, result.failedCount))) {
                    pendingReadAllRequest = null
                    val listRequest = stateHolder.beginListRefresh(token, preserveMessage = true)
                    executeList(token, listRequest, MessagesOperation.ListRefresh, false)
                }
            }
            else -> {
                pendingReadAllRequest = null
                stateHolder.acceptMutationFailure(request.copy(requestIdempotencyKey = null), messagesSessionUnconfirmedMessage())
            }
        }
        onStateChanged()
    }

    private fun scheduleStatus(token: String, request: MessagesMutationRequest) {
        if (scheduledReadAllRequestId == request.requestId || !stateHolder.isCurrentReadAll(request)) return
        scheduledReadAllRequestId = request.requestId
        scheduleReadAllPoll {
            if (scheduledReadAllRequestId == request.requestId) scheduledReadAllRequestId = null
            if (canPollReadAll() && stateHolder.isCurrentReadAll(request)) executeReadAllStatus(token, request)
        }
    }

    private fun executeReadAllStatus(token: String, request: MessagesMutationRequest) {
        val operationId = stateHolder.state.readAllOperationId ?: return
        if (++readAllPollCount > 120) {
            stateHolder.acceptReadAllFailure(request, messagesSessionUnconfirmedMessage())
            onStateChanged()
            return
        }
        executor.execute {
            runCatching { gateway.readAllStatus(token, operationId) }
                .onSuccess { result -> postToMain { acceptReadAllOperation(token, request, result) } }
                .onFailure { error -> postToMain {
                    if (mapMessagesFailure(error) == MessagesFailure.NoAccess) stateHolder.acceptMutationNoAccess(request)
                    else if (stateHolder.acceptReadAllFailure(request, mapReadAllFailure(error))) {
                        if (mapMessagesFailure(error) is MessagesFailure.Unauthorized) onUnauthorized(error, MessagesOperation.ReadAllStatus(operationId), false, {}, {})
                    }
                    onStateChanged()
                } }
        }
    }

    private fun mapReadAllFailure(error: Throwable) = when (val failure = mapMessagesFailure(error)) {
        is MessagesFailure.Unauthorized -> failure.message
        is MessagesFailure.Offline -> failure.message
        is MessagesFailure.Retryable -> failure.message
        MessagesFailure.NoAccess -> messagesSessionUnconfirmedMessage()
    }

    private fun handleListFailure(token: String, request: MessagesListRequest, operation: MessagesOperation, error: Throwable, allowUnauthorizedRetry: Boolean) {
        if (request.mode == MessagesListLoadMode.SYNC) {
            if (mapMessagesFailure(error) == MessagesFailure.NoAccess) {
                if (stateHolder.acceptListNoAccess(request)) onStateChanged()
            } else if (stateHolder.pauseSilentSync(request)) {
                if (mapMessagesFailure(error) is MessagesFailure.Unauthorized) onUnauthorized(error, operation, false, {}, {})
                onStateChanged()
            }
            return
        }
        when (val failure = mapMessagesFailure(error)) {
            is MessagesFailure.Unauthorized -> {
                val terminal = failure.message.takeIf { !allowUnauthorizedRetry }
                if (stateHolder.acceptListUnauthorized(request, terminal)) {
                    onUnauthorized(error, operation, allowUnauthorizedRetry,
                        { stateHolder.beginListUnauthorizedRetry(request)?.let { executeList(token, it, operation, false) } },
                        { stateHolder.acceptListSessionUnconfirmed(request, messagesSessionUnconfirmedMessage()); onStateChanged() },
                    )
                }
            }
            MessagesFailure.NoAccess -> if (stateHolder.acceptListNoAccess(request)) onStateChanged()
            is MessagesFailure.Offline -> if (stateHolder.acceptListOffline(request, failure.message)) onStateChanged()
            is MessagesFailure.Retryable -> if (stateHolder.acceptListFailure(request, failure.message)) onStateChanged()
        }
    }

    private fun handleDetailFailure(token: String, request: MessagesDetailRequest, operation: MessagesOperation, error: Throwable, allowUnauthorizedRetry: Boolean) {
        if (request.mode == MessagesDetailLoadMode.SYNC) {
            if (mapMessagesFailure(error) == MessagesFailure.NoAccess) {
                if (stateHolder.acceptDetailNoAccess(request)) onStateChanged()
            } else if (stateHolder.pauseSilentSync(request)) {
                if (mapMessagesFailure(error) is MessagesFailure.Unauthorized) onUnauthorized(error, operation, false, {}, {})
                onStateChanged()
            }
            return
        }
        when (val failure = mapMessagesFailure(error)) {
            is MessagesFailure.Unauthorized -> {
                val terminal = failure.message.takeIf { !allowUnauthorizedRetry }
                if (stateHolder.acceptDetailUnauthorized(request, terminal)) {
                    onUnauthorized(error, operation, allowUnauthorizedRetry,
                        { stateHolder.beginDetailUnauthorizedRetry(request)?.let { executeDetail(token, it, operation, false) } },
                        { stateHolder.acceptDetailSessionUnconfirmed(request, messagesSessionUnconfirmedMessage()); onStateChanged() },
                    )
                }
            }
            MessagesFailure.NoAccess -> if (stateHolder.acceptDetailNoAccess(request)) onStateChanged()
            is MessagesFailure.Offline -> if (stateHolder.acceptDetailOffline(request, failure.message)) onStateChanged()
            is MessagesFailure.Retryable -> if (stateHolder.acceptDetailFailure(request, failure.message)) onStateChanged()
        }
    }

    private fun handleMutationFailure(token: String, request: MessagesMutationRequest, operation: MessagesOperation, error: Throwable, allowUnauthorizedRetry: Boolean) {
        when (val failure = mapMessagesFailure(error)) {
            is MessagesFailure.Unauthorized -> {
                val terminal = failure.message.takeIf { !allowUnauthorizedRetry }
                if (stateHolder.acceptMutationUnauthorized(request, terminal)) {
                    onUnauthorized(error, operation, allowUnauthorizedRetry,
                        { stateHolder.beginMutationUnauthorizedRetry(request)?.let { executeMutation(token, it, operation, false) } },
                        { stateHolder.acceptMutationSessionUnconfirmed(request, messagesSessionUnconfirmedMessage()); onStateChanged() },
                    )
                }
            }
            MessagesFailure.NoAccess -> if (stateHolder.acceptMutationNoAccess(request)) onStateChanged()
            is MessagesFailure.Offline -> if (stateHolder.acceptMutationOffline(request, failure.message)) onStateChanged()
            is MessagesFailure.Retryable -> if (stateHolder.acceptMutationFailure(request, failure.message)) onStateChanged()
        }
    }
}
