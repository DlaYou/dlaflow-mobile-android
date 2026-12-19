package pl.dlaflow.mobile.feature.messages

import android.graphics.Bitmap
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.core.designsystem.DlaFlowTheme
import pl.dlaflow.mobile.core.designsystem.DlaFlowThumbnailLoader
import pl.dlaflow.mobile.core.state.DlaFlowUiMessage
import pl.dlaflow.mobile.core.state.DlaFlowUiState

@RunWith(AndroidJUnit4::class)
class MessagesFeatureScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun listShowsServerCountsStatusBadgesAndReservedSourceSlots() {
        val actions = mutableListOf<MessagesAction>()
        composeRule.setContent {
            DlaFlowTheme(dark = false) { colors ->
                MessagesFeatureScreen(
                    colors = colors,
                    state = MessagesUiState(
                        listState = DlaFlowUiState.Content(
                            MessagesContent(
                                items = listOf(
                                    item("new", "new"),
                                    item("unread", "unread", providerId = "social", providerLabel = "Social")
                                        .copy(customerName = "Marta Nowak", subject = "Dostawa do paczkomatu"),
                                    item("read", "read").copy(customerName = "Tomasz Wrona", subject = "Potwierdzenie odbioru"),
                                ),
                                total = 23,
                                nextCursor = null,
                                unreadCount = 6,
                            ),
                        ),
                    ),
                    thumbnailLoader = DlaFlowThumbnailLoader { _, _ -> null },
                    onAction = actions::add,
                )
            }
        }

        composeRule.onNodeWithText("Wszystkie").assertIsDisplayed()
        composeRule.onNodeWithText("23").assertIsDisplayed()
        composeRule.onNodeWithText("Nieprzeczytane").assertIsDisplayed()
        composeRule.onNodeWithText("6").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Nowe", substring = true).assertIsDisplayed()
        composeRule.onAllNodesWithTag("message_source_slot", useUnmergedTree = true).assertCountEquals(3)
        composeRule.onAllNodes(hasContentDescription("Źródło: Allegro"), useUnmergedTree = true).assertCountEquals(2)
        composeRule.onNodeWithContentDescription("Źródło: Social", useUnmergedTree = true).assertIsDisplayed()
        captureSyntheticPreview("messages-controls-light")
        composeRule.onNodeWithText("Oznacz wszystkie jako przeczytane").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Więcej opcji wiadomości").performClick()
        composeRule.onNodeWithText("Odśwież wiadomości").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.runOnIdle { assertEquals(listOf(MessagesAction.Refresh), actions) }
        composeRule.onNodeWithContentDescription("Więcej opcji wiadomości").performClick()
        composeRule.onNodeWithText("Oznacz wszystkie jako przeczytane")
            .assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.runOnIdle { assertEquals(listOf(MessagesAction.Refresh, MessagesAction.MarkAllRead), actions) }
    }

    @Test
    fun narrowLargeTextInboxKeepsFiltersInOneScrollableRowAndDisablesRefreshWhileLoading() {
        val actions = mutableListOf<MessagesAction>()
        val state = mutableStateOf(MessagesUiState(listState = DlaFlowUiState.Content(
            MessagesContent(items = emptyList(), total = 123, nextCursor = null, unreadCount = 18),
        )))
        composeRule.setContent {
            DlaFlowTheme(dark = true) { colors ->
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                    Column(Modifier.width(360.dp).background(colors.appBg).verticalScroll(rememberScrollState())) {
                        MessagesFeatureScreen(
                            colors = colors,
                            state = state.value,
                            thumbnailLoader = DlaFlowThumbnailLoader { _, _ -> null },
                            onAction = actions::add,
                        )
                    }
                }
            }
        }

        val inCategories = hasAnyAncestor(hasTestTag("messages_categories"))
        val all = composeRule.onNode(hasText("Wszystkie") and inCategories)
        val unread = composeRule.onNode(hasText("Nieprzeczytane") and inCategories)
        all.assertIsSelected().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        assertEquals(all.getUnclippedBoundsInRoot().top.value, unread.getUnclippedBoundsInRoot().top.value, 1f)
        captureSyntheticPreview("messages-controls-360dp-font130-dark")
        composeRule.onNodeWithText("Oznacz wszystkie jako przeczytane").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Więcej opcji wiadomości").performClick()
        val markAll = composeRule.onNodeWithText("Oznacz wszystkie jako przeczytane")
        markAll.assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        unread.performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(MessagesAction.MarkAllRead, MessagesAction.FilterChanged(MessagesFilter.UNREAD)), actions)
            state.value = state.value.copy(isRefreshing = true, isMarkingAllRead = true)
        }
        composeRule.onNodeWithContentDescription("Więcej opcji wiadomości").performClick()
        composeRule.onNodeWithText("Odśwież wiadomości").assertIsNotEnabled()
        markAll.assertIsNotEnabled()
        composeRule.runOnIdle { state.value = state.value.copy(isMarkingAllRead = false, activeMutationRequestId = 31L) }
        markAll.assertIsNotEnabled()
        composeRule.runOnIdle {
            state.value = state.value.copy(
                activeMutationRequestId = null,
                listState = DlaFlowUiState.Content(state.value.listContentOrNull()!!.copy(unreadCount = 0)),
            )
        }
        markAll.assertIsNotEnabled()
    }

    @Test
    fun conversationStateUpdatePreservesReplyDraftAndScrollPosition() {
        val thread = detail().copy(messages = (1..20).map { index ->
            MessageBubble("m$index", "Anna", MessageDirection.INBOUND, "Archiwalna wiadomość $index", "2026-08-24T10:00:00Z", "read", emptyList())
        })
        val state = mutableStateOf(MessagesUiState(
            route = MessagesRoute.Detail(thread.id),
            detailState = DlaFlowUiState.Content(thread),
        ))
        lateinit var scrollState: ScrollState
        composeRule.setContent {
            DlaFlowTheme(dark = true) { colors ->
                scrollState = rememberScrollState()
                Column(Modifier.width(360.dp).height(520.dp).background(colors.appBg)) {
                    Column(Modifier.weight(1f).verticalScroll(scrollState).testTag("messages_test_scroll")) {
                        MessagesFeatureScreen(
                            colors = colors,
                            state = state.value,
                            thumbnailLoader = DlaFlowThumbnailLoader { _, _ -> null },
                            onAction = {},
                        )
                    }
                    MessageReplyComposer(colors = colors, state = state.value, onAction = {})
                }
            }
        }

        val draft = "Sprawdzę termin wysyłki i wrócę z odpowiedzią."
        composeRule.onNodeWithContentDescription("Treść odpowiedzi do klienta").performTextInput(draft)
        composeRule.onNodeWithText("Archiwalna wiadomość 12").performScrollTo().assertIsDisplayed()
        var previousScroll = 0
        composeRule.runOnIdle {
            previousScroll = scrollState.value
            assertTrue(previousScroll > 0)
            state.value = state.value.copy(detailState = DlaFlowUiState.Content(thread.copy(
                readAt = "2026-08-24T10:05:00Z",
                messages = thread.messages + MessageBubble("new", "Anna", MessageDirection.INBOUND, "Nowa wiadomość", "2026-08-24T10:05:00Z", "read", emptyList()),
            )))
        }

        composeRule.onNodeWithText(draft).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(previousScroll, scrollState.value) }
    }

    @Test
    fun chatShowsLinkedOrderAboveMessagesAndKeepsReplyAtBottom() {
        val actions = mutableListOf<MessagesAction>()
        val thread = detail().copy(
            subject = "Pytanie o wysyłkę",
            relatedOrder = MessageRelatedOrder("order-350", "350", 129.0, "PLN", "Wysłane", "success", "", emptyList()),
            messages = listOf(
                MessageBubble("m1", "Anna Kowalska", MessageDirection.INBOUND, "Czy paczka została już wysłana?", "", "read", emptyList()),
                MessageBubble("m2", "DlaFlow", MessageDirection.OUTBOUND, "Tak, kurier odebrał ją rano. Numer przesyłki jest w zamówieniu.", "", "sent", emptyList()),
            ),
        )
        val state = MessagesUiState(route = MessagesRoute.Detail(thread.id), detailState = DlaFlowUiState.Content(thread))
        composeRule.setContent {
            DlaFlowTheme(dark = false) { colors ->
                Column(Modifier.width(390.dp).height(600.dp).background(colors.appBg)) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        MessagesFeatureScreen(colors, state, DlaFlowThumbnailLoader { _, _ -> null }, actions::add)
                    }
                    MessageReplyComposer(colors, state, actions::add)
                }
            }
        }

        val order = composeRule.onNodeWithText("Zamówienie #350")
        val firstMessage = composeRule.onNodeWithText("Czy paczka została już wysłana?")
        val input = composeRule.onNodeWithContentDescription("Treść odpowiedzi do klienta")
        order.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        input.assertIsDisplayed()
        assertTrue(order.getUnclippedBoundsInRoot().top < firstMessage.getUnclippedBoundsInRoot().top)
        assertTrue(firstMessage.getUnclippedBoundsInRoot().bottom < input.getUnclippedBoundsInRoot().top)
        captureSyntheticPreview("messages-thread-light")
        order.performClick()
        composeRule.runOnIdle { assertEquals(listOf(MessagesAction.OpenRelatedOrder("350")), actions) }
    }

    @Test
    fun detailLoadingShowsFullSkeletonInsteadOfStaleConversationChrome() {
        composeRule.setContent {
            DlaFlowTheme(dark = false) { colors ->
                MessagesFeatureScreen(
                    colors = colors,
                    state = MessagesUiState(
                        route = MessagesRoute.Detail("thread-1"),
                        detailState = DlaFlowUiState.Loading,
                    ),
                    thumbnailLoader = DlaFlowThumbnailLoader { _, _ -> null },
                    onAction = {},
                )
            }
        }

        composeRule.onNodeWithTag("message_detail_loading_skeleton", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Wróć do wiadomości").assertIsDisplayed()
        composeRule.onAllNodesWithTag("message_detail_skeleton", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodesWithText("Napisz wiadomość…", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("Zamówienie", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun detailRefreshKeepsTheOpenConversationVisible() {
        composeRule.setContent {
            DlaFlowTheme(dark = false) { colors ->
                MessagesFeatureScreen(
                    colors = colors,
                    state = MessagesUiState(
                        route = MessagesRoute.Detail("thread-1"),
                        detailState = DlaFlowUiState.Content(detail()),
                        isRefreshingThread = true,
                    ),
                    thumbnailLoader = DlaFlowThumbnailLoader { _, _ -> null },
                    onAction = {},
                )
            }
        }

        composeRule.onAllNodesWithTag("message_detail_loading_skeleton", useUnmergedTree = true).assertCountEquals(0)
        composeRule.onNodeWithText("Stara wiadomość").assertIsDisplayed()
    }

    @Test
    fun detailPaginationFailureOffersRetryAction() {
        val actions = mutableListOf<MessagesAction>()
        composeRule.setContent {
            DlaFlowTheme(dark = false) { colors ->
                MessagesFeatureScreen(
                    colors = colors,
                    state = MessagesUiState(
                        route = MessagesRoute.Detail("thread-1"),
                        detailState = DlaFlowUiState.Content(detail()),
                        transientMessage = DlaFlowUiMessage(
                            titleRes = R.string.mobile_error_server_title,
                            descriptionRes = R.string.mobile_error_server_description,
                            retryable = true,
                        ),
                        retryOperation = MessagesOperation.Detail("thread-1", MessagesDetailLoadMode.LOAD_MORE),
                    ),
                    thumbnailLoader = DlaFlowThumbnailLoader { _, _ -> null },
                    onAction = actions::add,
                )
            }
        }

        composeRule.onNodeWithText("Spróbuj ponownie", useUnmergedTree = true).performClick()

        assertEquals(listOf(MessagesAction.Retry), actions)
    }

    private fun captureSyntheticPreview(name: String) {
        val outputDir = requireNotNull(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir"))
        File(outputDir).mkdirs()
        File(outputDir, "$name.png").outputStream().use { stream ->
            assertTrue(composeRule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, stream))
        }
    }

    @Test
    fun shortFilteredInboxLoadsAnotherPageAndShowsTheLoadingIndicator() {
        val content = MessagesContent(
            items = listOf(item("other", "read")),
            total = 2,
            nextCursor = "next-page",
            unreadCount = 1,
        )
        val state = mutableStateOf(
            MessagesUiState(
                query = MessagesQuery(channel = MessagesChannel.SOCIAL),
                listState = DlaFlowUiState.Content(content),
            ),
        )
        var loadRequests = 0
        composeRule.setContent {
            DlaFlowTheme(dark = false) { colors ->
                Column(Modifier.height(440.dp).verticalScroll(rememberScrollState())) {
                    MessagesFeatureScreen(
                        colors = colors,
                        state = state.value,
                        thumbnailLoader = DlaFlowThumbnailLoader { _, _ -> null },
                        onAction = { action ->
                            if (action == MessagesAction.LoadMore) {
                                loadRequests++
                                state.value = state.value.copy(isLoadingMore = true)
                            }
                        },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Wczytywanie wiadomości…").assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(1, loadRequests)
            val matchingItem = item("matching", "new", providerId = "social").copy(subject = "Starsza rozmowa")
            state.value = state.value.copy(
                listState = DlaFlowUiState.Content(content.copy(items = content.items + matchingItem, nextCursor = null)),
                isLoadingMore = false,
            )
        }
        composeRule.onNodeWithText("Starsza rozmowa").assertIsDisplayed()
        composeRule.onNodeWithText("Wczytywanie wiadomości…").assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(1, loadRequests) }
    }

    private fun item(
        id: String,
        status: String,
        providerId: String = "allegro",
        providerLabel: String = "Allegro",
    ) = MessageListItem(
        id = id,
        providerId = providerId,
        integrationId = "integration",
        providerLabel = providerLabel,
        customerName = "Anna Kowalska",
        customerLogin = "anna",
        subject = "Pytanie o wysyłkę",
        preview = MessagePreview("Czy paczka wyjdzie?", MessageDirection.INBOUND, "2026-08-24T10:00:00Z"),
        lastMessageAt = "2026-08-24T10:00:00Z",
        messageCount = 1,
        orderId = null,
        orderNumber = null,
        readAt = null,
        status = status,
        channel = if (providerId == "social") MessagesChannel.SOCIAL else MessagesChannel.MARKETPLACE,
    )

    private fun detail() = MessageThreadDetail(
        id = "thread-1",
        providerId = "allegro",
        integrationId = "integration",
        providerLabel = "Allegro",
        customerName = "Anna Kowalska",
        customerLogin = "anna",
        customerEmail = null,
        subject = "Pytanie",
        lastMessageAt = "2026-08-24T10:00:00Z",
        readAt = "2026-08-24T10:01:00Z",
        status = "read",
        orderId = null,
        orderNumber = null,
        messages = listOf(MessageBubble("m1", "Anna", MessageDirection.INBOUND, "Stara wiadomość", "2026-08-24T10:00:00Z", "read", emptyList())),
        nextCursor = null,
        customerContext = null,
    )
}
