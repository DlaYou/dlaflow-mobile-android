package pl.dlaflow.mobile.feature.orders

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import pl.dlaflow.mobile.core.designsystem.DlaFlowTheme
import pl.dlaflow.mobile.core.designsystem.DlaFlowThumbnailLoader
import pl.dlaflow.mobile.core.state.DlaFlowUiState

@RunWith(AndroidJUnit4::class)
class OrdersVisualSnapshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun capturesSyntheticListInLight() {
        capture("orders-list-light", dark = false, state = listState(), expectedText = "Anna Testowa")
    }

    @Test
    fun capturesSyntheticListInDark() {
        capture("orders-list-dark", dark = true, state = listState(), expectedText = "Anna Testowa")
    }

    @Test
    fun capturesSyntheticDetailInLight() {
        captureDetail("orders-detail-light", dark = false)
    }

    @Test
    fun capturesSyntheticDetailInDark() {
        val order = detail().copy(
            status = "Dostarczone",
            statusTone = "success",
            shippingDeadlineAt = "2026-07-19T21:59:59Z",
            shipments = listOf(
                OrderShipment("shipment-1", "InPost", true, "Dostarczona", "TEST-TRACK",
                    stage = "delivered", deliveredAt = "2026-07-19T16:02:00Z"),
            ),
        )
        captureDetail("orders-detail-dark", dark = true, order = order)
    }

    @Test
    fun opensProductPhotoZoomsAndReturnsToOrder() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val photo = instrumentation.context.assets.open(SampleProductPhoto).use { input ->
            requireNotNull(BitmapFactory.decodeStream(input)).asImageBitmap()
        }
        composeRule.setContent {
            DlaFlowTheme(dark = true) { colors ->
                Surface(color = colors.appBg) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                        OrderDetailPanel(
                            colors = colors,
                            orderNumber = SampleOrderNumber,
                            state = DlaFlowUiState.Content(detail()),
                            thumbnailLoader = DlaFlowThumbnailLoader { _, _ -> photo },
                            onClose = {},
                            onRetry = {},
                        )
                    }
                }
            }
        }

        val thumbnail = composeRule.onNodeWithTag("orders_detail_product_photo", useUnmergedTree = true)
        thumbnail.performScrollTo().performClick()
        val preview = composeRule.onNodeWithTag("orders_detail_photo_preview")
        val image = composeRule.onNodeWithContentDescription("Zdjęcie produktu: Pamiątka Pierwszej Komunii")
        val zoomOut = composeRule.onNodeWithContentDescription("Pomniejsz zdjęcie")
        preview.assertIsDisplayed()
        image.assertIsDisplayed()
        zoomOut.assertIsNotEnabled()
        image.performTouchInput { doubleClick() }
        zoomOut.assertIsEnabled()
        zoomOut.performClick().assertIsNotEnabled()
        image.performTouchInput {
            pinch(
                start0 = center - Offset(30f, 0f),
                end0 = center - Offset(90f, 0f),
                start1 = center + Offset(30f, 0f),
                end1 = center + Offset(90f, 0f),
            )
        }
        zoomOut.assertIsEnabled()
        image.performTouchInput { doubleClick() }
        zoomOut.assertIsNotEnabled()

        val context = instrumentation.targetContext
        val outputDir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
            ?.let(::File)?.apply { mkdirs() } ?: requireNotNull(context.getExternalFilesDir("qa"))
        File(outputDir, "orders-product-photo-preview.png").outputStream().use { stream ->
            assertTrue(preview.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, stream))
        }

        composeRule.onNodeWithContentDescription("Zamknij podgląd zdjęcia").performClick()
        preview.assertDoesNotExist()
        thumbnail.assertIsDisplayed().performClick()
        preview.assertIsDisplayed()
        ParcelFileDescriptor.AutoCloseInputStream(
            instrumentation.uiAutomation.executeShellCommand("input keyevent KEYCODE_BACK"),
        ).use { it.readBytes() }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("orders_detail_photo_preview").fetchSemanticsNodes().isEmpty()
        }
        thumbnail.assertIsDisplayed()
    }

    private fun captureDetail(name: String, dark: Boolean, order: OrderDetailContent = detail()) {
        capture(
            name = name,
            dark = dark,
            expectedText = "#350",
            state = listState().copy(
                route = OrdersRoute.Detail(SampleOrderNumber),
                detailState = DlaFlowUiState.Content(order),
            ),
        )
    }

    private fun capture(name: String, dark: Boolean, state: OrdersUiState, expectedText: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val photo = instrumentation.context.assets.open(SampleProductPhoto).use { input ->
            requireNotNull(BitmapFactory.decodeStream(input)).asImageBitmap()
        }
        composeRule.setContent {
            DlaFlowTheme(dark = dark) { colors ->
                Surface(color = colors.appBg) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                        OrdersFeatureScreen(
                            colors = colors,
                            state = state,
                            thumbnailLoader = DlaFlowThumbnailLoader { url, _ -> photo.takeIf { url == SampleProductPhoto } },
                            leadContent = {},
                            onAction = {},
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithText(expectedText).assertIsDisplayed()
        val isDetail = state.route is OrdersRoute.Detail
        for (counter in listOf("Wiadomości 1", "Przesyłki 1", "Dokumenty 1")) {
            composeRule.onAllNodesWithText(counter).onFirst().assertIsDisplayed()
        }
        if (isDetail) {
            composeRule.onNodeWithTag("orders_detail_carrier_logo", useUnmergedTree = true).assertIsDisplayed()
        }
        val photoTag = if (isDetail) "orders_detail_product_photo" else "orders_list_product_photo"
        val photoBounds = composeRule.onAllNodesWithTag(photoTag, useUnmergedTree = true)
            .onFirst().assertIsDisplayed().getUnclippedBoundsInRoot()
        val minimumSize = if (isDetail) 96.dp else 140.dp
        assertTrue(photoBounds.right - photoBounds.left >= minimumSize)
        assertTrue(photoBounds.bottom - photoBounds.top >= minimumSize)
        composeRule.waitForIdle()

        val context = instrumentation.targetContext
        val configuration = context.resources.configuration
        val fontPercent = (configuration.fontScale * 100).toInt()
        val outputDir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
            ?.let(::File)?.apply { mkdirs() } ?: requireNotNull(context.getExternalFilesDir("qa"))
        val output = File(outputDir, "$name-${configuration.screenWidthDp}dp-font$fontPercent.png")
        output.outputStream().use { stream ->
            assertTrue(composeRule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, stream))
        }
        assertTrue(output.length() > 0)
    }

    private fun listState() = OrdersUiState(
        supportsTrash = true,
        filterCounts = OrdersFilterCounts(24, 7, 8, 0),
        listState = DlaFlowUiState.Content(
            OrdersListContent(
                items = listOf(
                    row("order-1", SampleOrderNumber, "Anna Testowa", "Pamiątka Pierwszej Komunii", "warning").copy(thumbnailUrl = SampleProductPhoto),
                    row("order-2", "ORD-1002", "Jan Testowy", "Buty testowe", "info"),
                    row("order-3", "ORD-1003", "Firma Przykładowa", "Akcesoria magazynowe", "success"),
                ),
                total = 24,
                nextOffset = 20,
            ),
        ),
    )

    private fun row(id: String, number: String, customer: String, product: String, tone: String) = OrdersListItem(
        id = id,
        orderNumber = number,
        amount = 149.99,
        currency = "PLN",
        customer = customer,
        channel = "Panel",
        createdAt = "2026-07-18T10:00:00Z",
        shippingDeadlineAt = Instant.now().plus(Duration.ofHours(18)).toString(),
        itemCount = 2,
        productSummary = product,
        paymentStatus = "Opłacone",
        paymentTone = "success",
        phone = "+48 100 200 300",
        shippingMethod = "Paczkomat",
        status = when (tone) {
            "warning" -> "Do wysyłki"
            "success" -> "Wysłane"
            else -> "W realizacji"
        },
        statusTone = tone,
        thumbnailUrl = "",
        badges = OrdersBadges(documents = 1, messages = 1, shipments = 1),
    )

    private fun detail() = OrderDetailContent(
        id = "order-1",
        orderNumber = SampleOrderNumber,
        amount = 149.99,
        currency = "PLN",
        createdAt = "2026-07-18T10:00:00Z",
        shippingDeadlineAt = Instant.now().plus(Duration.ofHours(18)).toString(),
        status = "W realizacji",
        statusTone = "info",
        productSummary = "Pamiątka Pierwszej Komunii",
        itemCount = 2,
        customer = OrderCustomer("Anna Testowa", "anna@example.invalid", "anna-test", "+48 100 200 300"),
        delivery = OrderDelivery(
            address = OrderAddress("Anna Testowa", "", "WAW01", "Testowa 1", "00-001", "Warszawa", "PL", "+48 100 200 300"),
            method = "Paczkomat",
        ),
        payment = OrderPayment("PLN", "Przelew", 149.99, "Opłacone", "success"),
        items = listOf(OrderItem("item-1", "Pamiątka Pierwszej Komunii", "SKU-TEST", 2, 149.99, 74.995, image = SampleProductPhoto)),
        shipments = listOf(OrderShipment("shipment-1", "InPost", true, "Nadana", "TEST-TRACK")),
        messages = listOf(OrderMessage("message-1", "Klient", "Proszę o szybką wysyłkę.", "2026-07-18T10:00:00Z")),
        documentsCount = 1,
        internalNotesCount = 0,
        statusHistoryCount = 2,
    )

    private companion object {
        const val SampleOrderNumber = "00000350"
        const val SampleProductPhoto = "orders-product-fixture.jpg"
    }
}
