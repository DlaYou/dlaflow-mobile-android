package pl.dlaflow.mobile.feature.orders

import android.content.res.Configuration
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class OrdersFeatureScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val offlineMessage = DlaFlowUiMessage(
        titleRes = R.string.mobile_error_offline_title,
        descriptionRes = R.string.mobile_error_offline_description,
        retryable = true,
    )
    private val isInOrdersCategories = hasAnyAncestor(hasTestTag("orders_categories"))
    private val categoryChipMatcher = isInOrdersCategories and
        SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
    private val categoryLabels = listOf("Wszystkie", "Nowe", "Do wysyłki", "Po terminie")
    private val categoryCounts = OrdersFilterCounts(all = 1204, new = 0, toShip = 37, overdue = 12)

    @Test
    fun noAccessHidesLeadContentListAndRetry() {
        setOrders(
            state = OrdersUiState(listState = DlaFlowUiState.NoAccess, supportsTrash = true),
            actions = mutableListOf(),
        )

        composeRule.onAllNodesWithText("Brak dostępu")[0].assertIsDisplayed()
        composeRule.onNodeWithText("lead-content").assertDoesNotExist()
        composeRule.onNodeWithText("Spróbuj ponownie").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Więcej opcji zamówień").assertDoesNotExist()
    }

    @Test
    fun ownsAStableFeatureLayoutRoot() {
        setOrders(contentState(), mutableListOf())

        composeRule.onNodeWithTag("orders_feature_root")
            .assertIsDisplayed()
    }

    @Test
    fun trashShowsAnAccessibleBackActionAndNoCategories() {
        val actions = mutableListOf<OrdersAction>()
        setOrders(
            state = OrdersUiState(
                query = OrdersQuery(filter = OrdersFilter.TRASH),
                listState = DlaFlowUiState.Empty,
                supportsTrash = true,
            ),
            actions = actions,
            screenWidthDp = 360,
            fontScale = 1.3f,
            dark = true,
        )

        composeRule.onNodeWithText("Kosz").assertIsDisplayed()
        assertTextHasNoVisualOverflow("Kosz")
        composeRule.onNodeWithText("Kosz jest pusty").assertIsDisplayed()
        composeRule.onNodeWithTag("orders_categories").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Więcej opcji zamówień").assertDoesNotExist()
        assertHeaderAction("Odśwież")
        assertHeaderAction("Wróć do zamówień").performClick()
        composeRule.runOnIdle { assertEquals(listOf(OrdersAction.FilterChanged(OrdersFilter.ALL)), actions) }
    }

    @Test
    fun activeOrderDetailDoesNotOfferMovingToTrash() {
        val actions = mutableListOf<OrdersAction>()
        val detail = orderDetail("Nowe").copy(
            orderNumber = "000000350",
            canChangeFolder = true,
            folderOrderId = "internal-order-id",
        )
        setOrders(
            state = OrdersUiState(route = OrdersRoute.Detail(detail.orderNumber), detailState = DlaFlowUiState.Content(detail)),
            actions = actions,
            screenWidthDp = 412,
        )

        composeRule.onNodeWithText("#350").assertIsDisplayed()
        composeRule.onNodeWithText("Przenieś do kosza").assertDoesNotExist()
        composeRule.onNodeWithText("Przywróć zamówienie").assertDoesNotExist()
        composeRule.runOnIdle { assertTrue(actions.isEmpty()) }
    }

    @Test
    fun trashDetailOffersRestoreOnWideDarkDisplay() {
        val actions = mutableListOf<OrdersAction>()
        val detail = orderDetail("Nowe").copy(inTrash = true, canChangeFolder = true, folderOrderId = "internal-order-id")
        setOrders(
            state = OrdersUiState(route = OrdersRoute.Detail(detail.orderNumber), detailState = DlaFlowUiState.Content(detail)),
            actions = actions,
            screenWidthDp = 600,
            dark = true,
        )

        composeRule.onNodeWithText("Przenieś do kosza").assertDoesNotExist()
        composeRule.onNodeWithText("Przywróć zamówienie").performClick()
        composeRule.onNodeWithText("Potwierdź").performClick()
        composeRule.runOnIdle { assertEquals(listOf(OrdersAction.ChangeFolder("internal-order-id", false)), actions) }
    }

    @Test
    fun largeFontKeepsFourCountedCategoriesInOneScrollableRow() {
        val actions = mutableListOf<OrdersAction>()
        setOrders(
            state = contentState().copy(filterCounts = categoryCounts, supportsTrash = true),
            actions = actions,
            screenWidthDp = 360,
            fontScale = 1.3f,
        )

        composeRule.onNodeWithText("Zamówienia").assertIsDisplayed()
        assertTextHasNoVisualOverflow("Zamówienia")
        assertHeaderAction("Odśwież").performClick()
        assertHeaderAction("Więcej opcji zamówień").performClick()
        composeRule.onNodeWithText("Kosz").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Wróć do zamówień").assertDoesNotExist()

        val viewport = composeRule.onNodeWithTag("orders_test_viewport").getUnclippedBoundsInRoot()
        assertEquals(360f, (viewport.right - viewport.left).value, 1f)
        val categories = composeRule.onNodeWithTag("orders_categories").assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        composeRule.onAllNodes(categoryChipMatcher).assertCountEquals(4)
        val all = filterNode("Wszystkie").assertIsSelected().getUnclippedBoundsInRoot()
        val overdue = filterNode("Po terminie").assertIsNotSelected()
        assertTrue(overdue.getUnclippedBoundsInRoot().right > categories.right)

        categoryLabels.zip(listOf("1204", "0", "37", "12")).forEach { (label, count) ->
            filterNode(label).performScrollTo()
            val bounds = assertCategoryChip(label, count)
            assertEquals(all.top.value, bounds.top.value, 1f)
        }
        assertTrue(filterNode("Wszystkie").getUnclippedBoundsInRoot().left < all.left)
        composeRule.onAllNodesWithText("1204", useUnmergedTree = true).assertCountEquals(1)
        overdue.performClick()

        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    OrdersAction.Refresh,
                    OrdersAction.FilterChanged(OrdersFilter.TRASH),
                    OrdersAction.FilterChanged(OrdersFilter.OVERDUE),
                ),
                actions,
            )
        }
    }

    @Test
    fun categoriesFitInOneRowAt412DpWithoutCountsOrTrashSupport() {
        val actions = mutableListOf<OrdersAction>()
        setOrders(contentState(), actions, screenWidthDp = 412)

        val viewport = composeRule.onNodeWithTag("orders_test_viewport").getUnclippedBoundsInRoot()
        assertEquals(412f, (viewport.right - viewport.left).value, 1f)
        composeRule.onAllNodes(categoryChipMatcher).assertCountEquals(4)
        assertSingleCategoryRow(categoryLabels.map { assertCategoryChip(it) })
        composeRule.onNodeWithContentDescription("Więcej opcji zamówień").assertDoesNotExist()
        filterNode("Nowe").performClick()

        composeRule.runOnIdle {
            assertEquals(listOf(OrdersAction.FilterChanged(OrdersFilter.NEW)), actions)
        }
    }

    @Test
    fun countedCategoriesFitInOneRowAt600DpInDarkMode() {
        setOrders(
            state = contentState().copy(
                query = OrdersQuery(filter = OrdersFilter.TO_SHIP),
                filterCounts = categoryCounts,
            ),
            actions = mutableListOf(),
            screenWidthDp = 600,
            fontScale = 1.3f,
            dark = true,
        )

        val viewport = composeRule.onNodeWithTag("orders_test_viewport").getUnclippedBoundsInRoot()
        assertEquals(600f, (viewport.right - viewport.left).value, 1f)
        composeRule.onAllNodes(categoryChipMatcher).assertCountEquals(4)
        filterNode("Do wysyłki").assertIsSelected()
        assertSingleCategoryRow(
            categoryLabels.zip(listOf("1204", "0", "37", "12")).map { (label, count) ->
                assertCategoryChip(label, count)
            },
        )
    }

    @Test
    fun largeFontNarrowScreenStacksOrderTimingValues() {
        setOrders(
            state = contentState(),
            actions = mutableListOf(),
            screenWidthDp = 360,
            fontScale = 1.3f,
        )

        val orderedTop = composeRule.onNodeWithText("Zamówiono", useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
            .top
        val shippingTop = composeRule.onNodeWithText("Wyślij do", useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
            .top

        assertTrue(shippingTop > orderedTop)
    }

    @Test
    fun orderCardExposesBothApiDrivenStatusesToTalkBack() {
        setOrders(contentState(), mutableListOf(), screenWidthDp = 412)

        composeRule.onNodeWithContentDescription("Realizacja, Nowe").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Płatność, Opłacone").assertIsDisplayed()
    }

    @Test
    fun orderCardKeepsAmountVisibleAtNarrowWidth() {
        setOrders(contentState(), mutableListOf(), screenWidthDp = 360)

        val amount = formatOrdersMoney(100.0)
        composeRule.onNodeWithText(amount, useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun statusFieldsStackAt360Dp() {
        setOrders(contentState(), mutableListOf(), screenWidthDp = 360)

        val fulfillmentTop = composeRule.onNodeWithContentDescription("Realizacja, Nowe")
            .fetchSemanticsNode()
            .boundsInRoot
            .top
        val paymentTop = composeRule.onNodeWithContentDescription("Płatność, Opłacone")
            .fetchSemanticsNode()
            .boundsInRoot
            .top

        assertTrue(paymentTop > fulfillmentTop)
    }

    @Test
    fun statusFieldsStaySideBySideAt412Dp() {
        setOrders(contentState(), mutableListOf(), screenWidthDp = 412)

        val fulfillmentTop = composeRule.onNodeWithContentDescription("Realizacja, Nowe")
            .fetchSemanticsNode()
            .boundsInRoot
            .top
        val paymentTop = composeRule.onNodeWithContentDescription("Płatność, Opłacone")
            .fetchSemanticsNode()
            .boundsInRoot
            .top

        assertEquals(fulfillmentTop, paymentTop, 0f)
    }

    @Test
    fun statusFieldsRespectActualViewportWithLargeFontWithoutOverflow() {
        val actualWidthDp = InstrumentationRegistry.getInstrumentation()
            .targetContext.resources.configuration.screenWidthDp
        setOrders(
            state = OrdersUiState(
                listState = DlaFlowUiState.Content(
                    ordersContent(
                        status = "Gotowe do przekazania przewoźnikowi",
                        paymentStatus = "Płatność przy odbiorze",
                    ),
                ),
            ),
            actions = mutableListOf(),
            fontScale = 1.3f,
        )

        val fulfillment = composeRule.onNodeWithContentDescription(
            "Realizacja, Gotowe do przekazania przewoźnikowi",
        ).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val payment = composeRule.onNodeWithContentDescription(
            "Płatność, Płatność przy odbiorze",
        ).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val viewport = composeRule.onNodeWithTag("orders_test_viewport")
            .fetchSemanticsNode().boundsInRoot

        if (actualWidthDp >= 600) {
            assertEquals(fulfillment.top, payment.top, 0f)
        } else {
            assertTrue(payment.top > fulfillment.top)
        }
        assertTrue(fulfillment.left >= viewport.left)
        assertTrue(payment.right <= viewport.right)
        assertTextHasNoVisualOverflow("Gotowe do przekazania przewoźnikowi")
        assertTextHasNoVisualOverflow("Płatność przy odbiorze")
    }

    @Test
    fun missingShippingDeadlineShowsSafeIntegrationFallback() {
        setOrders(
            state = OrdersUiState(
                listState = DlaFlowUiState.Content(ordersContent(shippingDeadlineAt = "")),
            ),
            actions = mutableListOf(),
        )

        composeRule.onNodeWithText("Brak daty z integracji").assertIsDisplayed()
    }

    @Test
    fun refreshingContentKeepsLoadedOrdersVisible() {
        setOrders(
            state = contentState().copy(isRefreshing = true),
            actions = mutableListOf(),
        )

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Odśwież").assertIsNotEnabled()
        composeRule.onNodeWithTag("orders_refresh_overlay").assertDoesNotExist()
        composeRule.onNodeWithText("Odświeżam zamówienia").assertDoesNotExist()
        composeRule.onNodeWithText("Klient testowy").assertIsDisplayed()
        composeRule.onNodeWithTag("orders_list_skeleton").assertDoesNotExist()
    }

    @Test
    fun shippedOrderReplacesDeadlineWithCanonicalDispatchDate() {
        setOrders(
            state = OrdersUiState(
                listState = DlaFlowUiState.Content(ordersContent(
                    shipmentStatus = "W trasie",
                    shipmentStage = "transit",
                    shippedAt = "2026-07-18T14:00:00Z",
                )),
            ),
            actions = mutableListOf(),
        )

        composeRule.onNodeWithText("Wysłano", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Wyślij do", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun cancelledOrderHidesExpiredDeadlineOnCard() {
        val expiredDeadline = Instant.now().minus(Duration.ofHours(2)).toString()
        setOrders(
            state = OrdersUiState(
                listState = DlaFlowUiState.Content(ordersContent(
                    shippingDeadlineAt = expiredDeadline,
                    status = "Anulowane",
                )),
            ),
            actions = mutableListOf(),
            screenWidthDp = 360,
            fontScale = 1.2f,
        )

        composeRule.onNodeWithText("Anulowane", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Zamówiono", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Wyślij do", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNode(
            hasText("Po terminie", substring = true) and !isInOrdersCategories,
            useUnmergedTree = true,
        ).assertDoesNotExist()
    }

    @Test
    fun cancelledOrderWithoutShipmentHidesExpiredDeadlineInDetails() {
        val expiredDeadline = Instant.now().minus(Duration.ofHours(2)).toString()
        setOrders(
            state = contentState().copy(
                route = OrdersRoute.Detail("ORD-1001"),
                detailState = DlaFlowUiState.Content(orderDetail(status = "Anulowane").copy(
                    shippingDeadlineAt = expiredDeadline,
                )),
            ),
            actions = mutableListOf(),
            dark = true,
        )

        composeRule.onAllNodesWithText("Anulowane", useUnmergedTree = true)[0].assertExists()
        composeRule.onNodeWithText("Wyślij do", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Po terminie", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun cancelledOrderWithPreparedLabelHidesExpiredDeadlineInShipmentSection() {
        val expiredDeadline = Instant.now().minus(Duration.ofHours(2)).toString()
        setOrders(
            state = contentState().copy(
                route = OrdersRoute.Detail("ORD-1001"),
                detailState = DlaFlowUiState.Content(orderDetail(status = "Anulowane").copy(
                    shipments = listOf(OrderShipment("shipment-1", "InPost", true, "Gotowa", "TEST")),
                    shippingDeadlineAt = expiredDeadline,
                )),
            ),
            actions = mutableListOf(),
            screenWidthDp = 600,
        )

        composeRule.onNodeWithText("Przesyłki", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Po terminie", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun deliveredOrderWithoutDateShowsSafeIntegrationFallback() {
        setOrders(
            state = OrdersUiState(
                listState = DlaFlowUiState.Content(ordersContent(shipmentStatus = "Dostarczona", shipmentStage = "delivered")),
            ),
            actions = mutableListOf(),
        )

        composeRule.onNodeWithText("Dostarczono", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Brak daty z integracji", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Termin wysyłki", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun deliveredOrderDetailsKeepTheOriginalDeadlineBesideTheDeliveryDate() {
        val deadline = "2026-07-18T12:15:00Z"
        val delivered = "2026-07-19T13:30:00Z"
        val dates = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm").withZone(ZoneId.systemDefault())
        val deadlineText = dates.format(Instant.parse(deadline))
        val deliveredText = dates.format(Instant.parse(delivered))
        val detail = orderDetail(status = "Dostarczone").copy(
            shippingDeadlineAt = deadline,
            shipments = listOf(
                OrderShipment("shipment-1", "InPost", true, "Dostarczona", "TEST", deliveredAt = delivered, stage = "delivered"),
            ),
        )
        setOrders(
            state = contentState().copy(
                route = OrdersRoute.Detail(detail.orderNumber),
                detailState = DlaFlowUiState.Content(detail),
            ),
            actions = mutableListOf(),
            screenWidthDp = 360,
            fontScale = 1.3f,
            dark = true,
        )

        composeRule.onAllNodesWithText("Dostarczono", useUnmergedTree = true)[0].assertIsDisplayed()
        composeRule.onAllNodesWithText(deliveredText, useUnmergedTree = true)[0].assertIsDisplayed()
        composeRule.onNodeWithText("Termin wysyłki", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText(deadlineText, useUnmergedTree = true).assertIsDisplayed()
        assertTextHasNoVisualOverflow("Termin wysyłki")
        assertTextHasNoVisualOverflow(deadlineText)
        composeRule.onNodeWithText("Wyślij do", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithText("Po terminie", substring = true, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun activeShipmentDetailsKeepTheActionableDeadline() {
        val detail = orderDetail(status = "Do wysyłki").copy(
            shippingDeadlineAt = Instant.now().plus(Duration.ofHours(2)).toString(),
            shipments = listOf(
                OrderShipment("shipment-1", "InPost", true, "Oczekuje na nadanie", "TEST", stage = "pending"),
            ),
        )
        setOrders(
            state = contentState().copy(
                route = OrdersRoute.Detail(detail.orderNumber),
                detailState = DlaFlowUiState.Content(detail),
            ),
            actions = mutableListOf(),
            screenWidthDp = 412,
        )

        composeRule.onNodeWithText("Wyślij do", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Termin wysyłki", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun shippedOrderDetailsOmitAnUnknownOriginalDeadline() {
        val detail = orderDetail(status = "Wysłane").copy(
            shipments = listOf(
                OrderShipment("shipment-1", "InPost", true, "W trasie", "TEST", shippedAt = "2026-07-18T11:00:00Z", stage = "transit"),
            ),
        )
        setOrders(
            state = contentState().copy(
                route = OrdersRoute.Detail(detail.orderNumber),
                detailState = DlaFlowUiState.Content(detail),
            ),
            actions = mutableListOf(),
            screenWidthDp = 600,
        )

        composeRule.onAllNodesWithText("Wysłano", useUnmergedTree = true)[0].assertIsDisplayed()
        composeRule.onNodeWithText("Termin wysyłki", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun orderTimingIsCompactSideBySideAtNormalWidth() {
        setOrders(contentState(), mutableListOf(), screenWidthDp = 412)

        val orderedTop = composeRule.onNodeWithText("Zamówiono", useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
            .top
        val shippingTop = composeRule.onNodeWithText("Wyślij do", useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
            .top

        assertEquals(orderedTop, shippingTop, 2f)
    }

    @Test
    fun orderTimingStacksAtNarrowWidth() {
        setOrders(contentState(), mutableListOf(), screenWidthDp = 360)

        val orderedTop = composeRule.onNodeWithText("Zamówiono", useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
            .top
        val shippingTop = composeRule.onNodeWithText("Wyślij do", useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
            .top

        assertTrue(shippingTop > orderedTop)
    }

    @Test
    fun orderCardKeepsDeliveryMethodButHidesPhoneNumber() {
        setOrders(
            state = OrdersUiState(
                listState = DlaFlowUiState.Content(ordersContent(phone = "+48 100 200 300")),
            ),
            actions = mutableListOf(),
        )

        composeRule.onNodeWithText("Paczkomat", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("+48 100 200 300", substring = true).assertDoesNotExist()
    }

    @Test
    fun orderRowIsAccessibleButtonAndEmitsOpenOrder() {
        val actions = mutableListOf<OrdersAction>()
        val content = ordersContent()
        val order = content.items.single().copy(orderNumber = "000000350")
        setOrders(
            contentState().copy(listState = DlaFlowUiState.Content(content.copy(items = listOf(order)))),
            actions,
        )

        val row = composeRule.onNode(hasText("Klient testowy") and hasClickAction())
        row.performScrollTo()
        composeRule.onNodeWithText("#350", useUnmergedTree = true).assertIsDisplayed()
        row.assertHeightIsAtLeast(48.dp)
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        row.performClick()

        composeRule.runOnIdle {
            assertEquals(listOf(OrdersAction.OpenOrder("000000350")), actions)
        }
    }

    @Test
    fun detailLoadingStillShowsCloseAndEmitsCloseDetail() {
        val actions = mutableListOf<OrdersAction>()
        setOrders(
            state = contentState().copy(
                route = OrdersRoute.Detail("ORD-1001"),
                detailState = DlaFlowUiState.Loading,
            ),
            actions = actions,
        )

        composeRule.onNodeWithContentDescription("Wróć").assertIsDisplayed().performClick()

        composeRule.runOnIdle {
            assertEquals(listOf(OrdersAction.CloseDetail), actions)
        }
    }

    @Test
    fun detailDisplaysCanonicalApiStatusWithoutAndroidTranslation() {
        setOrders(
            state = contentState().copy(
                route = OrdersRoute.Detail("ORD-1001"),
                detailState = DlaFlowUiState.Content(orderDetail(status = "mPOS gotowe")),
            ),
            actions = mutableListOf(),
        )

        composeRule.onNodeWithText("mPOS gotowe").assertIsDisplayed()
        composeRule.onNodeWithText("MPOS gotowe").assertDoesNotExist()
    }

    @Test
    fun detailShowsInternalOrderNoteAboveProducts() {
        setOrders(
            state = contentState().copy(
                route = OrdersRoute.Detail("ORD-1001"),
                detailState = DlaFlowUiState.Content(
                    orderDetail(status = "Nowe").copy(
                        internalNotes = listOf(
                            OrderMessage("note-1", "Magazyn", "Przygotować do wysyłki", "2026-07-18T10:05:00Z"),
                        ),
                    ),
                ),
            ),
            actions = mutableListOf(),
        )

        composeRule.onNodeWithText("Notatka wewnętrzna").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Przygotować do wysyłki", substring = true).performScrollTo().assertIsDisplayed()

        val noteTop = composeRule.onNodeWithText("Notatka wewnętrzna")
            .fetchSemanticsNode()
            .boundsInRoot
            .top
        val productTop = composeRule.onNodeWithTag("orders_detail_product_card")
            .fetchSemanticsNode()
            .boundsInRoot
            .top
        assertTrue(noteTop < productTop)
    }

    @Test
    fun variantBKeepsOrderFactsOutsideTheProductCardAndShowsDeliveryTracking() {
        val trackingNumber = "INPOST-PL-123456789012345678901234"
        setOrders(
            state = contentState().copy(
                route = OrdersRoute.Detail("ORD-1001"),
                detailState = DlaFlowUiState.Content(
                    orderDetail(status = "W realizacji").copy(
                        items = listOf(OrderItem("item-1", "Kurtka techniczna", "SKU-KURTKA", 2, 249.98, 124.99, "")),
                        shipments = listOf(OrderShipment("shipment-1", "InPost", true, "Nadana", trackingNumber)),
                    ),
                ),
            ),
            actions = mutableListOf(),
            screenWidthDp = 360,
        )

        val productCard = composeRule.onNodeWithTag("orders_detail_product_card")
        productCard.assertIsDisplayed()
        productCard.assert(hasText("Kurtka techniczna", substring = true))
        productCard.assert(!hasText("W realizacji", substring = true))
        productCard.assert(!hasText("Opłacone", substring = true))

        composeRule.onNodeWithText("W realizacji", substring = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Płatność: Opłacone").assertIsDisplayed()
        composeRule.onNodeWithText("Paczkomat", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Numer przesyłki", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("orders_detail_tracking_number")
            .performScrollTo()
            .assertIsDisplayed()
            .assert(hasText(trackingNumber))
    }

    @Test
    fun detailShowsEveryOrderedProductInApiOrder() {
        setOrders(
            state = contentState().copy(
                route = OrdersRoute.Detail("ORD-1001"),
                detailState = DlaFlowUiState.Content(
                    orderDetail(status = "Nowe").copy(
                        items = listOf(
                            OrderItem("item-1", "Produkt pierwszy", "SKU-1", 1, 10.0, 10.0),
                            OrderItem("item-2", "Produkt drugi", "SKU-2", 2, 20.0, 10.0),
                        ),
                    ),
                ),
            ),
            actions = mutableListOf(),
        )

        composeRule.onAllNodesWithText("Produkt pierwszy", substring = true).assertCountEquals(1)
        composeRule.onAllNodesWithText("Produkt drugi", substring = true).assertCountEquals(1)
        composeRule.onNodeWithText("Produkt drugi", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun offlineRetainsRowsAndRetryEmitsTypedAction() {
        val actions = mutableListOf<OrdersAction>()
        val content = ordersContent()
        setOrders(
            state = OrdersUiState(
                listState = DlaFlowUiState.Offline(content),
                transientMessage = offlineMessage,
            ),
            actions = actions,
        )

        composeRule.onNodeWithText("Klient testowy").assertIsDisplayed()
        composeRule.onNodeWithText("Brak połączenia").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Spróbuj ponownie").performScrollTo().performClick()

        composeRule.runOnIdle {
            assertEquals(listOf(OrdersAction.Retry), actions)
        }
    }

    @Test
    fun nonRetryableDetailFailureDoesNotOfferRetry() {
        setOrders(
            state = contentState().copy(
                route = OrdersRoute.Detail("MISSING"),
                detailState = DlaFlowUiState.Error(
                    DlaFlowUiMessage(
                        titleRes = R.string.orders_not_found_title,
                        descriptionRes = R.string.orders_not_found_description,
                        retryable = false,
                    ),
                ),
            ),
            actions = mutableListOf(),
        )

        composeRule.onNodeWithText("Nie znaleziono zamówienia").assertIsDisplayed()
        composeRule.onNodeWithText("Spróbuj ponownie").assertDoesNotExist()
    }

    @Test
    fun relatedActionsOpenOrderDataAndRenderPdfPages() {
        val document = OrderDocument("receipt-id", "receipt", "P/1", "issued", "original", true)
        val content = ordersContent()
        val order = content.items.single()
        val detail = orderDetail(order.status).copy(
            orderNumber = "00000350",
            documentsCount = 1,
            documents = listOf(document),
            shipments = listOf(OrderShipment("shipment-id", "InPost", true, "Wysłana", "TEST-TRACKING")),
            messages = listOf(OrderMessage("message-id", "Klient", "Wiadomość testowa", "", "thread-id")),
        )
        val listState = OrdersUiState(
            listState = DlaFlowUiState.Content(content.copy(items = listOf(
                order.copy(orderNumber = detail.orderNumber, badges = OrdersBadges(1, 1, 1)),
            ))),
        )
        val state = mutableStateOf(listState)
        val requests = java.util.concurrent.LinkedBlockingQueue<Pair<String, String>>()
        val pdfBytes = createPreviewPdf()
        var openedThread: String? = null
        composeRule.setContent {
            DlaFlowTheme(dark = true) { colors ->
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OrdersFeatureScreen(
                        colors = colors,
                        state = state.value,
                        thumbnailLoader = DlaFlowThumbnailLoader { _, _ -> null },
                        documentLoader = OrderDocumentLoader { number, id ->
                            requests.add(number to id)
                            pdfBytes
                        },
                        leadContent = {},
                        onAction = { action ->
                            when (action) {
                                is OrdersAction.OpenOrder -> state.value = listState.copy(
                                    route = OrdersRoute.Detail(action.orderNumber),
                                    detailState = DlaFlowUiState.Content(detail),
                                )
                                OrdersAction.CloseDetail -> state.value = listState
                                else -> Unit
                            }
                        },
                        onOpenMessages = { openedThread = it },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Dokumenty 1").performScrollTo().performClick()
        composeRule.onNodeWithText("P/1").assertIsDisplayed()
        composeRule.onNodeWithText("Otwórz PDF").performClick()
        val previewPage = hasContentDescription("Paragon") and hasAnyAncestor(hasTestTag("orders_document_preview"))
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodes(previewPage).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(previewPage).assertIsDisplayed()
        composeRule.onNodeWithText("Strona 1 z 2").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Następna strona").performClick()
        composeRule.onNodeWithText("Strona 2 z 2").assertIsDisplayed()
        assertEquals("00000350" to "receipt-id", requests.poll())
        composeRule.onNodeWithContentDescription("Zamknij").performClick()
        composeRule.onNodeWithText("P/1").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Zamknij").performClick()

        composeRule.onNodeWithText("Przesyłki 1").performScrollTo().performClick()
        composeRule.onNode(hasText("TEST-TRACKING") and hasAnyAncestor(hasTestTag("orders_related_dialog"))).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Zamknij").performClick()
        composeRule.onNodeWithText("Wiadomości 1").performScrollTo().performClick()
        composeRule.onNode(hasContentDescription("Zobacz całą rozmowę") and hasAnyAncestor(hasTestTag("orders_related_dialog"))).performClick()
        composeRule.runOnIdle { assertEquals("thread-id", openedThread) }
    }

    private fun createPreviewPdf(): ByteArray {
        val output = ByteArrayOutputStream()
        val pdf = PdfDocument()
        try {
            for (number in 1..2) {
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(200, 300, number).create())
                page.canvas.drawColor(android.graphics.Color.WHITE)
                pdf.finishPage(page)
            }
            pdf.writeTo(output)
            return output.toByteArray()
        } finally {
            pdf.close()
        }
    }

    private fun setOrders(
        state: OrdersUiState,
        actions: MutableList<OrdersAction>,
        fontScale: Float = 1f,
        screenWidthDp: Int? = null,
        dark: Boolean = false,
    ) {
        composeRule.setContent {
            DlaFlowTheme(dark = dark) { colors ->
                BoxWithConstraints {
                    val density = LocalDensity.current
                    // Give wide layouts their requested constraints even on the phone emulator.
                    val viewportScale = screenWidthDp?.let {
                        (maxWidth.value / it).coerceAtMost(1f)
                    } ?: 1f
                    val configuration = Configuration(LocalConfiguration.current).apply {
                        screenWidthDp?.let { this.screenWidthDp = it }
                    }
                    CompositionLocalProvider(
                        LocalDensity provides Density(density.density * viewportScale, fontScale),
                        LocalConfiguration provides configuration,
                    ) {
                        Column(
                            modifier = Modifier
                                .then(screenWidthDp?.let { Modifier.width(it.dp) } ?: Modifier)
                                .testTag("orders_test_viewport")
                                .verticalScroll(rememberScrollState()),
                        ) {
                            OrdersFeatureScreen(
                                colors = colors,
                                state = state,
                                thumbnailLoader = DlaFlowThumbnailLoader { _, _ -> null },
                                leadContent = { Text("lead-content") },
                                onAction = actions::add,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun contentState() = OrdersUiState(
        listState = DlaFlowUiState.Content(ordersContent()),
    )

    private fun assertTextHasNoVisualOverflow(text: String, matcher: SemanticsMatcher = hasText(text)) {
        val layouts = mutableListOf<TextLayoutResult>()
        composeRule.onNode(matcher, useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
                action(layouts)
            }
        val layout = layouts.single()
        // Text(String) reconstructs MultiParagraph for semantics using the parent's maximum
        // width, while layout.size belongs to its intrinsic Paragraph measurement.
        // Check the actual line edges and ellipsis instead of comparing those container widths.
        assertFalse(
            "Text '$text' has visual overflow: size=${layout.size}, lines=${layout.lineCount}, " +
                "width=${layout.didOverflowWidth}, height=${layout.didOverflowHeight}, " +
                "paragraphWidth=${layout.multiParagraph.width}, lineRight=${layout.getLineRight(0)}, " +
                "constraints=${layout.layoutInput.constraints}",
            layout.didOverflowHeight || (0 until layout.lineCount).any { line ->
                layout.isLineEllipsized(line) || layout.getLineLeft(line) < -1f ||
                    layout.getLineRight(line) > layout.size.width + 1f
            },
        )
    }

    private fun filterNode(label: String) = composeRule.onNode(categoryChipMatcher and hasText(label))

    private fun assertSingleCategoryRow(bounds: List<DpRect>) {
        bounds.zipWithNext().forEach { (first, second) ->
            assertEquals(first.top.value, second.top.value, 1f)
            assertTrue(first.right < second.left)
        }
    }

    private fun assertCategoryChip(label: String, count: String? = null): DpRect {
        val chip = filterNode(label)
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
        val expectedText = listOfNotNull(label, count).map { AnnotatedString(it) }
        chip.assert(SemanticsMatcher.expectValue(SemanticsProperties.Text, expectedText))
        assertTextHasNoVisualOverflow(label, hasText(label) and isInOrdersCategories)
        count?.let { assertTextHasNoVisualOverflow(it, hasText(it) and isInOrdersCategories) }

        val bounds = chip.getUnclippedBoundsInRoot()
        val categories = composeRule.onNodeWithTag("orders_categories").getUnclippedBoundsInRoot()
        assertTrue("Category '$label' is clipped on the left", bounds.left >= categories.left - 1.dp)
        assertTrue("Category '$label' is clipped on the right", bounds.right <= categories.right + 1.dp)
        return bounds
    }

    private fun assertHeaderAction(description: String) = composeRule.onNodeWithContentDescription(description)
        .assertIsDisplayed()
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        .assert(hasClickAction())
        .assertHeightIsAtLeast(48.dp)
        .assertWidthIsAtLeast(48.dp)
        .apply {
            val bounds = getUnclippedBoundsInRoot()
            val viewport = composeRule.onNodeWithTag("orders_test_viewport").getUnclippedBoundsInRoot()
            assertTrue("Header action '$description' extends left of the viewport", bounds.left >= viewport.left)
            assertTrue("Header action '$description' extends right of the viewport", bounds.right <= viewport.right)
        }

    private fun orderDetail(status: String) = OrderDetailContent(
        id = "order-1",
        orderNumber = "ORD-1001",
        amount = 100.0,
        currency = "PLN",
        createdAt = "2026-07-18T10:00:00Z",
        shippingDeadlineAt = "",
        status = status,
        statusTone = "info",
        statusColor = "",
        productSummary = "Produkt testowy",
        itemCount = 1,
        customer = OrderCustomer("Klient testowy", "", "", "+48 100 200 300"),
        delivery = OrderDelivery(
            address = OrderAddress("Klient testowy", "", "", "", "", "", "", "+48 100 200 300"),
            method = "Paczkomat",
        ),
        payment = OrderPayment("PLN", "", 100.0, "Opłacone", "success"),
        items = emptyList(),
        shipments = emptyList(),
        messages = emptyList(),
        internalNotes = emptyList(),
        documentsCount = 0,
        internalNotesCount = 0,
        statusHistoryCount = 0,
    )

    private fun ordersContent(
        shippingDeadlineAt: String = Instant.now().plus(Duration.ofHours(18)).toString(),
        shipmentStatus: String = "",
        shipmentStage: String = "",
        shippedAt: String = "",
        deliveredAt: String = "",
        phone: String = "",
        status: String = "Nowe",
        paymentStatus: String = "Opłacone",
    ) = OrdersListContent(
        items = listOf(
            OrdersListItem(
                id = "order-1",
                orderNumber = "ORD-1001",
                amount = 100.0,
                currency = "PLN",
                customer = "Klient testowy",
                channel = "Panel",
                createdAt = "2026-07-18T10:00:00Z",
                shippingDeadlineAt = shippingDeadlineAt,
                shipmentStatus = shipmentStatus,
                shipmentStage = shipmentStage,
                shippedAt = shippedAt,
                deliveredAt = deliveredAt,
                itemCount = 1,
                productSummary = "Produkt testowy",
                paymentStatus = paymentStatus,
                paymentTone = "success",
                phone = phone,
                shippingMethod = "Paczkomat",
                status = status,
                statusTone = "info",
                thumbnailUrl = "",
                badges = OrdersBadges(0, 0, 0),
            ),
        ),
        total = 1,
        nextOffset = null,
    )
}
