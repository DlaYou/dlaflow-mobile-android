package pl.dlaflow.mobile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URL

@RunWith(AndroidJUnit4::class)
class CombinedLocalApiSmokeTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun signedAppUsesReadAllWorkerAndDisplaysPanelPhotoTask() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("combinedLocalApi") == "true")
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                android.Manifest.permission.POST_NOTIFICATIONS,
            )
        }

        val fixture = control("/seed?withOrder=true")
        val fixtureId = fixture.getString("tenantId")
        val baseUrl = "http://10.0.2.2:62128"
        val store = MobileSessionStore(instrumentation.targetContext)
        val client = MobileApiClient(baseUrl, AndroidKeystoreMobileRequestSigner(), store::readDeviceId)
        val session = client.completePairing(fixture.getString("pairingCode"), "Telefon QA")
        try {
            store.saveSession(baseUrl, session)
            assertEquals(2, client.listMessages(session.token, "", "all", false, null, 20).unreadCount)
            assertTrue(control("/photo-task?fixture=$fixtureId").getBoolean("created"))

            ActivityScenario.launch<MainActivity>(DlaFlowDeepLinks.messagesIntent(instrumentation.targetContext)).use { scenario ->
                waitForText("Rozmowa QA Alfa")
                compose.onNodeWithText("Rozmowa QA Beta").assertIsDisplayed()
                compose.onNodeWithContentDescription("Więcej opcji wiadomości").performClick()
                compose.onNodeWithTag("messages_mark_all_read").performClick()
                compose.waitUntil(timeoutMillis = 30_000L) {
                    control("/outcome?fixture=$fixtureId").optInt("unreadCount", -1) == 0
                }
                compose.waitUntil(timeoutMillis = 15_000L) {
                    compose.onAllNodes(hasContentDescription("Nieprzeczytane", substring = true))
                        .fetchSemanticsNodes().isEmpty()
                }
                compose.onNodeWithContentDescription("Więcej opcji wiadomości").performClick()
                compose.onNodeWithTag("messages_mark_all_read").assertIsNotEnabled()

                scenario.onActivity { activity ->
                    activity.startActivity(DlaFlowDeepLinks.productsIntent(activity))
                }
                compose.waitUntil(timeoutMillis = 30_000L) {
                    compose.onAllNodesWithContentDescription("Zdjęcia z telefonu").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithContentDescription("Zdjęcia z telefonu").performClick()
                waitForText("Produkt zdjęciowy QA")
                compose.onNodeWithText("Zrób").assertIsDisplayed()
            }

            val outcome = control("/outcome?fixture=$fixtureId")
            assertEquals(0, client.listMessages(session.token, "", "all", false, null, 20).unreadCount)
            assertEquals("SUCCEEDED", outcome.getString("status"))
            assertEquals(0, outcome.getInt("unreadCount"))
            assertEquals(2, outcome.getInt("total"))
            assertEquals(1, outcome.getJSONArray("photos").length())
            assertEquals(0, outcome.getInt("unreadCount"))
        } finally {
            store.clearSession()
        }
    }

    private fun waitForText(label: String) {
        compose.waitUntil(timeoutMillis = 30_000L) {
            compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun control(path: String): JSONObject {
        val connection = URL("http://10.0.2.2:62129$path").openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            check(connection.responseCode == 200) { "QA fixture HTTP ${connection.responseCode}" }
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }
}
