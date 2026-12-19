package pl.dlaflow.mobile

import android.graphics.Bitmap
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import pl.dlaflow.mobile.core.designsystem.DlaFlowTheme
import pl.dlaflow.mobile.feature.dashboard.DashboardAction

@RunWith(AndroidJUnit4::class)
class ProductsListControlsTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun narrowLargeTextFiltersStayInOneScrollableRow() = verifyControls(360, 1.3f, false)
    @Test fun phoneDarkFiltersAndRefreshRemainAccessible() = verifyControls(412, 1f, true)
    @Test fun wideFiltersKeepTheSameActions() = verifyControls(600, 1.3f, false)

    @Test
    fun productsPhotoButtonOpensTasksAndOnlyShowsBadgeForActiveTasks() {
        val task = MobilePhotoTask(
            id = "test-photo-task",
            productName = "Produkt testowy",
            productSku = "TEST",
            status = "pending",
            mediaCount = 0,
            maxPhotos = 4,
            expiresAt = "",
        )
        val tasks = mutableStateOf(emptyList<MobilePhotoTask>())
        val showProducts = mutableStateOf(false)
        val actions = mutableListOf<DashboardAction>()
        composeRule.setContent {
            DlaFlowTheme(dark = true) { colors ->
                var open by remember { mutableStateOf(false) }
                Column {
                    AppHeader(
                        colors = colors,
                        status = "Połączono",
                        unreadCount = 0,
                        unreadAttentionCount = 0,
                        photoTaskCount = tasks.value.size,
                        onOpenPhotoTasks = if (showProducts.value && !open) {
                            { open = true }
                        } else {
                            null
                        },
                        onOpenNotifications = {},
                    )
                    if (open) {
                        PhotoTasksScreen(colors, tasks.value, false, { open = false }, actions::add)
                    }
                }
            }
        }
        val photoButton = composeRule.onNodeWithContentDescription("Zdjęcia z telefonu")
        val emptyMessage = composeRule.onNodeWithText("Brak zadań zdjęciowych.")
        val backButton = composeRule.onNodeWithContentDescription("Wróć ze zdjęć z telefonu")
        photoButton.assertDoesNotExist()
        composeRule.runOnIdle { showProducts.value = true }
        photoButton.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            .assert(!SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription))
        val photoBounds = photoButton.getUnclippedBoundsInRoot()
        val bellBounds = composeRule.onNodeWithContentDescription("Powiadomienia").getUnclippedBoundsInRoot()
        assertEquals(bellBounds.top, photoBounds.top)
        assertEquals(6f, (bellBounds.left - photoBounds.right).value, 0.75f)
        emptyMessage.assertDoesNotExist()
        photoButton.performClick()
        emptyMessage.assertIsDisplayed()
        photoButton.assertDoesNotExist()
        backButton.performClick()
        emptyMessage.assertDoesNotExist()

        composeRule.runOnIdle { tasks.value = listOf(task) }
        photoButton.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "1"))
            .performClick()
        emptyMessage.assertDoesNotExist()
        composeRule.onNodeWithText("Produkt testowy").assertIsDisplayed()
        composeRule.onNodeWithText("Zrób").performClick()
        composeRule.runOnIdle { assertEquals(listOf(DashboardAction.TakePhoto(task.id)), actions) }
        composeRule.runOnIdle { tasks.value = emptyList() }
        emptyMessage.assertIsDisplayed()
        backButton.performClick()
        photoButton.assert(!SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription))
    }

    private fun verifyControls(width: Int, fontScale: Float, dark: Boolean) {
        val filters = mutableListOf<MobileProductFilter>()
        val sorts = mutableListOf<MobileProductSort>()
        var refreshCount = 0
        composeRule.setContent {
            DlaFlowTheme(dark = dark) { colors ->
                BoxWithConstraints {
                    val density = LocalDensity.current
                    val scale = (maxWidth.value / width).coerceAtMost(1f)
                    CompositionLocalProvider(LocalDensity provides Density(density.density * scale, fontScale)) {
                        var selected by remember { mutableStateOf(MobileProductFilter.ALL) }
                        var sort by remember { mutableStateOf(MobileProductSort.DEFAULT) }
                        var refreshing by remember { mutableStateOf(false) }
                        Surface(color = colors.appBg) {
                            Column(Modifier.width(width.dp).padding(20.dp)) {
                                AppHeader(
                                    colors = colors,
                                    status = "Połączono",
                                    unreadCount = 0,
                                    unreadAttentionCount = 0,
                                    photoTaskCount = 2,
                                    onOpenPhotoTasks = {},
                                    onOpenNotifications = {},
                                )
                                ProductListHeader(
                                    colors = colors,
                                    refreshing = refreshing,
                                    onRefresh = {
                                        refreshCount++
                                        refreshing = true
                                    },
                                )
                                ProductSearchControls(
                                    colors = colors,
                                    search = "",
                                    sort = sort,
                                    onSearchChange = {},
                                    onSortChange = {
                                        sorts.add(it)
                                        sort = it
                                    },
                                )
                                ProductFilterChips(colors, selected) {
                                    filters.add(it)
                                    selected = it
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithText("Produkty")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        composeRule.onNodeWithContentDescription("Zdjęcia z telefonu")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
        composeRule.onNodeWithTag("products_categories").assertIsDisplayed()
        val nodes = MobileProductFilter.entries.map { composeRule.onNodeWithText(it.label) }
        val top = nodes.first().getUnclippedBoundsInRoot().top.value
        nodes.forEach {
            assertEquals(top, it.getUnclippedBoundsInRoot().top.value, 1f)
            it.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        }
        nodes.first().assertIsSelected()
        val outputDir = requireNotNull(InstrumentationRegistry.getArguments().getString("additionalTestOutputDir"))
        File(outputDir).mkdirs()
        File(outputDir, "products-controls-${width}dp-font${(fontScale * 100).toInt()}-${if (dark) "dark" else "light"}.png")
            .outputStream().use { stream ->
                assertTrue(composeRule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, stream))
            }
        val sortButton = composeRule.onNodeWithContentDescription("Sortuj")
        sortButton.assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText("Domyślnie").assertIsSelected()
        composeRule.onNodeWithText("Cena od najwyższej").performClick()
        sortButton.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Cena od najwyższej"))
            .performClick()
        composeRule.onNodeWithText("Cena od najwyższej").assertIsSelected().performClick()
        composeRule.runOnIdle { assertEquals(listOf(MobileProductSort.PRICE_DESC), sorts) }

        MobileProductFilter.entries.forEach { filter ->
            composeRule.onNodeWithText(filter.label).performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
        }
        composeRule.onNodeWithContentDescription("Odśwież produkty")
            .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp).performClick().assertIsNotEnabled()
        composeRule.runOnIdle {
            assertEquals(MobileProductFilter.entries, filters)
            assertEquals(1, refreshCount)
        }
    }
}
