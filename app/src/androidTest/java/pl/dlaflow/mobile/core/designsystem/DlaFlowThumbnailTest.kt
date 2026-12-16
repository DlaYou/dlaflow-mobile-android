package pl.dlaflow.mobile.core.designsystem

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DlaFlowThumbnailTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showsStaticPlaceholderAfterImageRetriesFail() {
        val attempts = AtomicInteger()
        val failingLoader = DlaFlowThumbnailLoader { _, _ ->
            attempts.incrementAndGet()
            null
        }

        composeRule.setContent {
            DlaFlowTheme(dark = false) { colors ->
                DlaFlowThumbnail(
                    colors = colors,
                    url = "test-thumbnail",
                    loader = failingLoader,
                    contentDescription = "Zdjęcie produktu",
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000) { attempts.get() == 3 }
        composeRule.onNodeWithContentDescription("Zdjęcie produktu").assertIsDisplayed()
    }
}
