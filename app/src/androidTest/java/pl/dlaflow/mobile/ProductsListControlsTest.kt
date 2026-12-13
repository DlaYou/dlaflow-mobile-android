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

@RunWith(AndroidJUnit4::class)
class ProductsListControlsTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun narrowLargeTextFiltersStayInOneScrollableRow() = verifyControls(360, 1.3f, false)
    @Test fun phoneDarkFiltersAndRefreshRemainAccessible() = verifyControls(412, 1f, true)
    @Test fun wideFiltersKeepTheSameActions() = verifyControls(600, 1.3f, false)

    private fun verifyControls(width: Int, fontScale: Float, dark: Boolean) {
        val filters = mutableListOf<MobileProductFilter>()
        var refreshCount = 0
        composeRule.setContent {
            DlaFlowTheme(dark = dark) { colors ->
                BoxWithConstraints {
                    val density = LocalDensity.current
                    val scale = (maxWidth.value / width).coerceAtMost(1f)
                    CompositionLocalProvider(LocalDensity provides Density(density.density * scale, fontScale)) {
                        var selected by remember { mutableStateOf(MobileProductFilter.ALL) }
                        var refreshing by remember { mutableStateOf(false) }
                        Surface(color = colors.appBg) {
                            Column(Modifier.width(width.dp).padding(20.dp)) {
                                ProductListHeader(colors, "21 produktów", refreshing) {
                                    refreshCount++
                                    refreshing = true
                                }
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
