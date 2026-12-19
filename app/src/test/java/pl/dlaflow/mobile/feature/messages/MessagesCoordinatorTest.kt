package pl.dlaflow.mobile.feature.messages

import java.net.UnknownHostException
import java.util.ArrayDeque
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.dlaflow.mobile.core.network.MobileApiException
import pl.dlaflow.mobile.core.state.DlaFlowUiState

class MessagesCoordinatorTest {
    @Test
    fun `returning refreshes the hidden inbox and thread without marking it read`() {
        val harness = Harness().apply { visible = false }
        val query = MessagesQuery(search = "Temat")
        harness.gateway.pages += page(item("thread-1")).copy(nextCursor = "old-page")
        harness.gateway.pages += page(item("thread-2"))
        harness.gateway.details += detail(messages = listOf(bubble("original")), nextCursor = null)
        harness.coordinator.open("session-a", query)
        harness.runAll()
        harness.coordinator.loadMore("session-a")
        harness.runAll()
        harness.coordinator.openThread("session-a", "thread-1")
        harness.runAll()

        harness.gateway.pages += page(item("thread-1").copy(subject = "Nowy temat")).copy(nextCursor = "new-page")
        harness.gateway.pages += page(item("thread-2"))
        harness.gateway.details += detail(messages = listOf(bubble("original"), bubble("new")), nextCursor = null)
        harness.coordinator.refreshOnForeground("session-a")
        assertFalse(harness.holder.state.isRefreshing)
        assertEquals(listOf("original"), harness.holder.state.detailContentOrNull()?.messages?.map { it.id })
        harness.runAll()

        assertEquals(query, harness.holder.state.query)
        assertEquals(listOf("thread-1", "thread-2"), harness.holder.state.listContentOrNull()?.items?.map { it.id })
        assertEquals("Nowy temat", harness.holder.state.listContentOrNull()?.items?.first()?.subject)
        assertEquals(MessagesRoute.Detail("thread-1"), harness.holder.state.route)
        assertEquals(listOf("original", "new"), harness.holder.state.detailContentOrNull()?.messages?.map { it.id })
        assertTrue(harness.gateway.readThreads.isEmpty())
    }

    @Test
    fun `opening an unread thread marks it read after detail has loaded`() {
        val harness = Harness()
        harness.gateway.details += detail()

        assertTrue(harness.coordinator.openThread("session-a", "thread-1"))
        harness.runAll()

        assertEquals(listOf("thread-1"), harness.gateway.readThreads)
        assertEquals("read", harness.holder.state.detailContentOrNull()!!.status)
        assertTrue(harness.holder.state.detailContentOrNull()!!.readAt != null)
    }

    @Test
    fun `list, open detail, read, refresh and reply call gateway`() {
        val harness = Harness()
        harness.gateway.pages += page(item("thread-1"))
        assertTrue(harness.coordinator.open("session-a"))
        harness.runAll()
        assertEquals(1, harness.gateway.listCalls)

        harness.gateway.details += detail()
        assertTrue(harness.coordinator.openThread("session-a", "thread-1"))
        harness.runAll()
        assertEquals(1, harness.gateway.detailCalls)

        harness.gateway.details += detail(messages = listOf(bubble("older")), nextCursor = null)
        assertTrue(harness.coordinator.loadMoreDetail("session-a"))
        harness.runAll()
        assertEquals(2, harness.gateway.detailCalls)
        assertEquals("thread-1", harness.gateway.detailThreadIds.last())
        assertEquals("older-cursor", harness.gateway.detailCursors.last())

        assertFalse(harness.coordinator.markThreadRead("session-a"))
        harness.runAll()
        assertEquals(listOf("thread-1"), harness.gateway.readThreads)

        harness.gateway.details += detail()
        assertTrue(harness.coordinator.refreshThread("session-a"))
        harness.runAll()
        assertEquals(listOf("thread-1"), harness.gateway.refreshThreads)
        assertEquals(3, harness.gateway.detailCalls)

        assertTrue(harness.coordinator.reply("session-a", "thread-1", "Dziękuję", "reply-1"))
        harness.runAll()
        assertEquals(listOf("reply-1"), harness.gateway.replyRequestIds)
    }

    @Test
    fun `stale session callback cannot mutate state`() {
        val harness = Harness()
        harness.gateway.pages += page(item("old"))
        harness.coordinator.open("session-a")
        harness.coordinator.reset()
        harness.runAll()
        assertEquals(DlaFlowUiState.Loading, harness.holder.state.listState)
    }

    @Test
    fun `401 invokes confirmation and retries only after session validation`() {
        val harness = Harness(sessionValid = true)
        harness.gateway.listFailures += MobileApiException(401, "AUTH", "unauthorized")
        harness.gateway.pages += page(item("after"))
        harness.coordinator.open("session-a")
        harness.runAll()

        assertEquals(listOf(true), harness.unauthorizedFlags)
        assertEquals(2, harness.gateway.listCalls)
        assertEquals("after", harness.holder.state.listContentOrNull()!!.items.single().id)
    }

    @Test
    fun `unconfirmed 401 does not clear existing content or retry`() {
        val harness = Harness(sessionValid = false)
        harness.gateway.pages += page(item("existing"))
        harness.coordinator.open("session-a")
        harness.runAll()
        harness.gateway.listFailures += MobileApiException(401, "AUTH", "unauthorized")
        harness.coordinator.refresh("session-a")
        harness.runAll()

        assertEquals(2, harness.gateway.listCalls)
        assertEquals("existing", harness.holder.state.listContentOrNull()!!.items.single().id)
    }

    @Test
    fun `offline and forbidden retain or remove state according to failure`() {
        val offline = Harness()
        offline.gateway.pages += page(item("existing"))
        offline.coordinator.open("session-a")
        offline.runAll()
        offline.gateway.listFailures += UnknownHostException()
        offline.coordinator.refresh("session-a")
        offline.runAll()
        assertTrue(offline.holder.state.listState is DlaFlowUiState.Offline<*>)

        val forbidden = Harness()
        forbidden.gateway.listFailures += MobileApiException(403, "FORBIDDEN", "forbidden")
        forbidden.coordinator.open("session-a")
        forbidden.runAll()
        assertEquals(DlaFlowUiState.NoAccess, forbidden.holder.state.listState)
    }

    @Test
    fun `retryable reply failure keeps the optimistic bubble as failed`() {
        val harness = Harness()
        harness.gateway.details += detail()
        assertTrue(harness.coordinator.openThread("session-a", "thread-1"))
        harness.runAll()
        harness.gateway.mutationFailures += IllegalStateException("temporary")

        assertTrue(harness.coordinator.reply("session-a", "thread-1", "Dziękuję", "reply-failed"))
        harness.runAll()

        val bubble = harness.holder.state.detailContentOrNull()!!.messages.single()
        assertEquals("reply-failed", bubble.requestId)
        assertEquals("failed", bubble.status)
        assertTrue(harness.holder.state.transientMessage?.retryable == true)
    }

    @Test
    fun `offline read failure preserves detail content and releases mutation`() {
        val harness = Harness()
        harness.gateway.details += detail()
        harness.gateway.mutationFailures += UnknownHostException()
        assertTrue(harness.coordinator.openThread("session-a", "thread-1"))
        harness.runAll()

        assertTrue(harness.holder.state.detailState is DlaFlowUiState.Offline<*>)
        assertEquals("thread-1", harness.holder.state.detailContentOrNull()!!.id)
        assertFalse(harness.holder.state.isMarkingRead)
    }

    @Test
    fun `retrying failed detail pagination requests the same older cursor`() {
        val harness = Harness()
        harness.gateway.details += detail(messages = listOf(bubble("newest")), nextCursor = "older-cursor")
        assertTrue(harness.coordinator.openThread("session-a", "thread-1"))
        harness.runAll()

        harness.gateway.detailFailures += IllegalStateException("temporary")
        assertTrue(harness.coordinator.loadMoreDetail("session-a"))
        harness.runAll()

        harness.gateway.details += detail(messages = listOf(bubble("oldest")), nextCursor = null)
        assertTrue(
            harness.coordinator.retry(
                "session-a",
                MessagesOperation.Detail("thread-1", MessagesDetailLoadMode.LOAD_MORE),
            ),
        )
        harness.runAll()

        assertEquals(listOf(null, "older-cursor", "older-cursor"), harness.gateway.detailCursors)
        assertEquals(listOf("oldest", "newest"), harness.holder.state.detailContentOrNull()!!.messages.map(MessageBubble::id))
    }

    @Test
    fun `bulk read uses one server operation and reloads canonical unread state`() {
        val h = Harness()
        h.gateway.pages += page(item("one"), item("two"))
        h.coordinator.open("session-a")
        h.runAll()
        h.gateway.pages += page(item("two"))
        assertTrue(h.coordinator.markAllRead("session-a"))
        assertFalse(h.coordinator.markAllRead("session-a"))
        h.runAll()
        assertEquals(1, h.gateway.readAllCalls)
        assertTrue(h.gateway.readThreads.isEmpty())
        assertEquals(listOf("two"), h.holder.state.listContentOrNull()!!.items.map { it.id })
        assertFalse(h.holder.state.isMarkingAllRead)
    }

    @Test
    fun `silent updates keep loaded pages and use GET without provider refresh`() {
        val h = Harness()
        h.gateway.pages += page(item("one"), item("older")).copy(nextCursor = "next")
        h.coordinator.open("session-a")
        h.runAll()
        h.gateway.pages += page(item("new"), item("one").copy(subject = "updated"))
        assertTrue(h.coordinator.syncVisible("session-a"))
        assertFalse(h.holder.state.isRefreshing)
        h.runAll()
        val content = h.holder.state.listContentOrNull()!!
        assertEquals(listOf("new", "one", "older"), content.items.map { it.id })
        assertEquals("updated", content.items[1].subject)
        assertEquals("next", content.nextCursor)
        assertTrue(h.gateway.refreshThreads.isEmpty())
    }

    @Test
    fun `silent failure keeps content and stops automatic retries until explicit refresh`() {
        val h = Harness()
        h.gateway.pages += page(item("one"))
        h.coordinator.open("session-a")
        h.runAll()
        h.gateway.listFailures += UnknownHostException()
        assertTrue(h.coordinator.syncVisible("session-a"))
        h.runAll()
        assertEquals("one", h.holder.state.listContentOrNull()!!.items.single().id)
        assertTrue(h.holder.state.transientMessage == null)
        assertFalse(h.coordinator.syncVisible("session-a"))
        h.gateway.pages += page(item("one"))
        h.coordinator.refresh("session-a")
        h.runAll()
        h.gateway.pages += page(item("one"))
        assertTrue(h.coordinator.syncVisible("session-a"))
        h.runAll()
    }

    @Test
    fun `silent detail updates preserve older messages and queued reply without reopening route`() {
        val h = Harness()
        h.gateway.details += detail(listOf(bubble("old"))).copy(readAt = "read", status = "read")
        h.coordinator.openThread("session-a", "thread-1")
        h.runAll()
        h.coordinator.reply("session-a", "thread-1", "draft sent", "reply-1")
        h.runAll()
        val route = h.holder.state.route
        h.gateway.details += detail(listOf(bubble("new")), nextCursor = null).copy(readAt = "read", status = "read")
        assertTrue(h.coordinator.syncVisible("session-a"))
        assertFalse(h.holder.state.isRefreshingThread)
        h.runAll()
        assertEquals(route, h.holder.state.route)
        assertEquals(setOf("old", "message-1", "new"), h.holder.state.detailContentOrNull()!!.messages.map { it.id }.toSet())
        assertEquals("older-cursor", h.holder.state.detailContentOrNull()!!.nextCursor)
        assertTrue(h.gateway.refreshThreads.isEmpty())
    }

    @Test
    fun `reply interrupts a pending silent GET and rejects its stale result`() {
        val h = Harness()
        h.gateway.details += detail(listOf(bubble("old"))).copy(readAt = "read", status = "read")
        h.coordinator.openThread("session-a", "thread-1")
        h.runAll()
        h.gateway.details += detail(listOf(bubble("new")), nextCursor = null).copy(readAt = "read", status = "read")
        assertTrue(h.coordinator.syncVisible("session-a"))
        assertTrue(h.coordinator.reply("session-a", "thread-1", "Odpowiedź", "reply-live"))
        h.runAll()
        assertTrue(h.holder.state.detailContentOrNull()!!.messages.any { it.requestId == "reply-live" })
        assertFalse(h.holder.state.detailContentOrNull()!!.messages.any { it.id == "new" })
    }

    @Test
    fun `authoritative empty unread sync removes read threads while keeping zero badge`() {
        val h = Harness()
        h.gateway.pages += page(item("one"))
        h.coordinator.open("session-a", MessagesQuery(filter = MessagesFilter.UNREAD))
        h.runAll()
        h.gateway.pages += page()
        assertTrue(h.coordinator.syncVisible("session-a"))
        h.runAll()
        assertTrue(h.holder.state.visibleItems().isEmpty())
        assertEquals(0, h.holder.state.listContentOrNull()!!.unreadCount)
    }

    @Test
    fun `queued bulk read polls status and never resubmits the operation`() {
        val h = Harness()
        h.gateway.pages += page(item("one"))
        h.coordinator.open("session-a")
        h.runAll()
        h.gateway.readAllOperations += MessageReadAllOperation("bulk", "queued")
        h.gateway.readAllOperations += MessageReadAllOperation("bulk", "running")
        h.gateway.readAllOperations += MessageReadAllOperation("bulk", "completed", MessageReadAllResult(0, 1, "read", 1))
        h.gateway.pages += page(item("one"))
        assertTrue(h.coordinator.markAllRead("session-a"))
        h.runAll()
        assertTrue(h.holder.state.isMarkingAllRead)
        h.delayed.removeFirst().invoke()
        h.runAll()
        h.delayed.removeFirst().invoke()
        h.runAll()
        assertEquals(1, h.gateway.readAllCalls)
        assertEquals(2, h.gateway.readAllStatusCalls)
        assertEquals(1, h.holder.state.listContentOrNull()!!.unreadCount)
        assertEquals(messagesBulkReadPartialMessage(), h.holder.state.transientMessage)
        assertFalse(h.holder.state.isMarkingAllRead)
    }

    @Test
    fun `known read states remove a remotely read thread outside the first page`() {
        val h = Harness()
        h.gateway.pages += page(item("one"), item("older")).copy(nextCursor = "next")
        h.coordinator.open("session-a", MessagesQuery(filter = MessagesFilter.UNREAD))
        h.runAll()
        h.gateway.pages += page(item("one")).copy(nextCursor = "other", knownThreads = listOf(
            MessageReadSnapshot("one", null, "unread"), MessageReadSnapshot("older", "read", "read"),
        ))
        h.coordinator.syncVisible("session-a")
        h.runAll()
        assertEquals(listOf("one"), h.holder.state.visibleItems().map { it.id })
    }

    @Test
    fun `silent detail bridges multiple new pages before merging without a gap`() {
        val h = Harness()
        h.gateway.details += detail(listOf(bubble("old")), nextCursor = "old-cursor").copy(readAt = "read")
        h.coordinator.openThread("session-a", "thread-1")
        h.runAll()
        h.gateway.details += detail(listOf(bubble("newest")), nextCursor = "gap-cursor").copy(readAt = "read")
        h.gateway.details += detail(listOf(bubble("old"), bubble("middle")), nextCursor = "old-cursor").copy(readAt = "read")
        assertTrue(h.coordinator.syncVisible("session-a"))
        h.runAll()
        assertEquals(listOf("old", "middle", "newest"), h.holder.state.detailContentOrNull()!!.messages.map { it.id })
        assertEquals("old-cursor", h.holder.state.detailContentOrNull()!!.nextCursor)
    }

    @Test
    fun `read all status retry resumes GET after offline and never repeats POST`() {
        val h = Harness()
        h.gateway.pages += page(item("one"))
        h.coordinator.open("session-a")
        h.runAll()
        h.gateway.readAllOperations += MessageReadAllOperation("bulk", "queued")
        h.coordinator.markAllRead("session-a")
        h.runAll()
        h.gateway.mutationFailures += UnknownHostException()
        h.delayed.removeFirst().invoke()
        h.runAll()
        assertEquals(MessagesOperation.ReadAllStatus("bulk"), h.holder.state.retryOperation)
        h.gateway.readAllOperations += MessageReadAllOperation("bulk", "completed", MessageReadAllResult(1, 0, "read", 0))
        h.gateway.pages += page()
        h.coordinator.retry("session-a", h.holder.state.retryOperation!!)
        h.runAll()
        assertEquals(1, h.gateway.readAllCalls)
        assertEquals(0, h.holder.state.listContentOrNull()!!.unreadCount)
    }

    @Test
    fun `background screen does not read or mark incoming detail messages`() {
        val h = Harness()
        h.gateway.details += detail(listOf(bubble("old"))).copy(readAt = "read")
        h.coordinator.openThread("session-a", "thread-1")
        h.runAll()
        h.visible = false
        assertFalse(h.coordinator.syncVisible("session-a"))
        assertEquals(1, h.gateway.detailCalls)
        assertTrue(h.gateway.readThreads.isEmpty())
    }

    @Test
    fun `silent list sync bridges new pages even after the old list was exhausted`() {
        for (oldCursor in listOf(null, "older-history")) {
            val h = Harness()
            h.gateway.pages += page(item("old"), item("oldest")).copy(nextCursor = oldCursor)
            h.coordinator.open("session-a")
            h.runAll()
            h.gateway.pages += page(*(1..20).map { item("new-$it") }.toTypedArray()).copy(nextCursor = "gap")
            h.coordinator.syncVisible("session-a")
            h.runAll()
            h.gateway.pages += page(*(21..25).map { item("new-$it") }.plus(item("old")).toTypedArray()).copy(nextCursor = "past-overlap")
            h.coordinator.syncVisible("session-a")
            h.runAll()
            assertEquals(listOf(null, null, "gap"), h.gateway.listCursors)
            assertEquals((1..25).map { "new-$it" } + listOf("old", "oldest"), h.holder.state.visibleItems().map { it.id })
            assertEquals(oldCursor, h.holder.state.listContentOrNull()!!.nextCursor)
        }
    }

    @Test
    fun `silent list success preserves ambiguous bulk POST retry identity`() {
        val h = Harness()
        h.gateway.pages += page(item("one"))
        h.coordinator.open("session-a")
        h.runAll()
        h.gateway.mutationFailures += UnknownHostException()
        h.coordinator.markAllRead("session-a", requestId = "original-bulk")
        h.runAll()
        val retry = h.holder.state.retryOperation
        val message = h.holder.state.transientMessage
        h.gateway.pages += page(item("one").copy(readAt = "read", status = "read"))
        h.coordinator.syncVisible("session-a")
        h.runAll()
        assertEquals(retry, h.holder.state.retryOperation)
        assertEquals(message, h.holder.state.transientMessage)
        h.gateway.pages += page()
        h.coordinator.markAllRead("session-a", requestId = "replacement-bulk")
        h.runAll()
        assertEquals(listOf("original-bulk", "original-bulk"), h.gateway.readAllRequestIds)
    }

    @Test
    fun `unresolved bulk key survives refresh pagination and filter changes`() {
        val operations: List<(Harness) -> Unit> = listOf(
            { it.coordinator.refresh("session-a") },
            { it.coordinator.loadMore("session-a") },
            { it.coordinator.open("session-a", MessagesQuery(filter = MessagesFilter.UNREAD)) },
        )
        for (operation in operations) {
            val h = Harness()
            h.gateway.pages += page(item("one")).copy(nextCursor = "older")
            h.coordinator.open("session-a")
            h.runAll()
            h.gateway.mutationFailures += UnknownHostException()
            h.coordinator.markAllRead("session-a", requestId = "original-bulk")
            h.runAll()
            h.gateway.pages += page(item("two"))
            operation(h)
            h.runAll()
            h.gateway.pages += page()
            assertTrue(h.coordinator.markAllRead("session-a", requestId = "replacement-bulk"))
            h.runAll()
            assertEquals(listOf("original-bulk", "original-bulk"), h.gateway.readAllRequestIds)
        }
    }

    @Test
    fun `accepted bulk operation and session reset release unresolved request key`() {
        val h = Harness()
        h.gateway.pages += page(item("one"))
        h.coordinator.open("session-a")
        h.runAll()
        h.gateway.pages += page(item("two"))
        h.coordinator.markAllRead("session-a", requestId = "accepted-bulk")
        h.runAll()
        h.gateway.mutationFailures += UnknownHostException()
        h.coordinator.markAllRead("session-a", requestId = "unresolved-bulk")
        h.runAll()
        h.coordinator.reset()
        h.gateway.pages += page(item("three"))
        h.coordinator.open("session-b")
        h.runAll()
        h.gateway.pages += page()
        h.coordinator.markAllRead("session-b", requestId = "new-session-bulk")
        h.runAll()
        assertEquals(listOf("accepted-bulk", "unresolved-bulk", "new-session-bulk"), h.gateway.readAllRequestIds)
    }

    private class Harness(private val sessionValid: Boolean = true) {
        var visible = true
        val holder = MessagesStateHolder()
        val gateway = FakeGateway()
        private val work = ArrayDeque<() -> Unit>()
        private val main = ArrayDeque<() -> Unit>()
        val delayed = ArrayDeque<() -> Unit>()
        val unauthorizedFlags = mutableListOf<Boolean>()
        val coordinator = MessagesCoordinator(
            stateHolder = holder,
            gateway = gateway,
            executor = Executor { command -> work.addLast { command.run() } },
            postToMain = { main.addLast(it) },
            scheduleReadAllPoll = { delayed.addLast(it) },
            isVisible = { visible },
            onUnauthorized = { _, _, allowRetry, onSessionValid, onSessionUnconfirmed ->
                unauthorizedFlags += allowRetry
                if (sessionValid) onSessionValid() else onSessionUnconfirmed()
            },
        )

        fun runAll() {
            while (work.isNotEmpty() || main.isNotEmpty()) {
                while (work.isNotEmpty()) work.removeFirst().invoke()
                while (main.isNotEmpty()) main.removeFirst().invoke()
            }
        }
    }

    private class FakeGateway : MessagesGateway {
        val pages = ArrayDeque<MessagesContent>()
        val details = ArrayDeque<MessageThreadDetail>()
        val listFailures = ArrayDeque<Throwable>()
        val detailFailures = ArrayDeque<Throwable>()
        val mutationFailures = ArrayDeque<Throwable>()
        val readThreads = mutableListOf<String>()
        val refreshThreads = mutableListOf<String>()
        val replyRequestIds = mutableListOf<String>()
        val detailThreadIds = mutableListOf<String>()
        val detailCursors = mutableListOf<String?>()
        val listCursors = mutableListOf<String?>()
        val readAllRequestIds = mutableListOf<String>()
        val readAllOperations = ArrayDeque<MessageReadAllOperation>()
        var readAllStatusCalls = 0
        var readAllCalls = 0
        var listCalls = 0
        var detailCalls = 0

        override fun loadPage(token: String, query: MessagesQuery, cursor: String?, knownThreadIds: List<String>): MessagesContent {
            listCalls += 1
            listCursors += cursor
            if (listFailures.isNotEmpty()) throw listFailures.removeFirst()
            return pages.removeFirst()
        }

        override fun loadDetail(token: String, threadId: String, cursor: String?): MessageThreadDetail {
            detailCalls += 1
            detailThreadIds += threadId
            detailCursors += cursor
            if (detailFailures.isNotEmpty()) throw detailFailures.removeFirst()
            return details.removeFirst()
        }

        override fun markAllRead(token: String, requestId: String): MessageReadAllOperation {
            readAllCalls += 1
            readAllRequestIds += requestId
            if (mutationFailures.isNotEmpty()) throw mutationFailures.removeFirst()
            return readAllOperations.pollFirst() ?: MessageReadAllOperation("all", "completed", MessageReadAllResult(1, 0, "read", 0))
        }

        override fun readAllStatus(token: String, operationId: String): MessageReadAllOperation {
            readAllStatusCalls += 1
            if (mutationFailures.isNotEmpty()) throw mutationFailures.removeFirst()
            return readAllOperations.removeFirst()
        }

        override fun markRead(token: String, threadId: String): MessageOperation {
            if (mutationFailures.isNotEmpty()) throw mutationFailures.removeFirst()
            readThreads += threadId
            return MessageOperation("op-read", null, queued = false, duplicate = false, status = "accepted", readAt = "2026-09-17T10:15:00Z")
        }

        override fun refreshThread(token: String, threadId: String): MessageOperation {
            if (mutationFailures.isNotEmpty()) throw mutationFailures.removeFirst()
            refreshThreads += threadId
            return MessageOperation("op-refresh", null, queued = true, duplicate = false, status = "queued")
        }

        override fun reply(token: String, threadId: String, body: String, requestId: String): MessageOperation {
            if (mutationFailures.isNotEmpty()) throw mutationFailures.removeFirst()
            replyRequestIds += requestId
            return MessageOperation("op-reply", "message-1", queued = true, duplicate = false, status = "queued")
        }
    }

    private fun page(vararg items: MessageListItem) = MessagesContent(items.toList(), items.size, null, items.count(MessageListItem::isUnread))

    private fun item(id: String) = MessageListItem(
        id = id, providerId = "allegro", integrationId = "integration", providerLabel = "Allegro",
        customerName = "Anna", customerLogin = "anna", subject = "Temat", preview = null, lastMessageAt = "",
        messageCount = 1, orderId = null, orderNumber = null, readAt = null, status = "unread", channel = MessagesChannel.ALL,
    )

    private fun detail(messages: List<MessageBubble> = emptyList(), nextCursor: String? = "older-cursor") = MessageThreadDetail(
        id = "thread-1", providerId = "allegro", integrationId = "integration", providerLabel = "Allegro",
        customerName = "Anna", customerLogin = "anna", customerEmail = null, subject = "Temat", lastMessageAt = "",
        readAt = null, status = "unread", orderId = null, orderNumber = null, messages = messages, nextCursor = nextCursor,
        customerContext = null,
    )

    private fun bubble(id: String) = MessageBubble(id, "Anna", MessageDirection.INBOUND, id, "", "received", emptyList())
}
