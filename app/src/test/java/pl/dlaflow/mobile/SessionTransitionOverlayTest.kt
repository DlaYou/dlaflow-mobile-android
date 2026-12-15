package pl.dlaflow.mobile

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SessionTransitionOverlayTest {
    @Test
    fun `Android and in-app startup share the same background and icon`() {
        val overlay = File("src/main/java/pl/dlaflow/mobile/DlaFlowSessionTransitionOverlay.kt").readText()
        assertTrue(overlay.contains("setBackgroundResource(R.color.df_splash_bg)"))
        assertTrue(overlay.contains("setImageResource(R.drawable.dlaflow_splash_loader_static)"))

        for (folder in listOf("values", "values-night")) {
            val styles = File("src/main/res/$folder/styles.xml").readText()
            val colors = File("src/main/res/$folder/colors.xml").readText()
            assertTrue(styles.contains(">@color/df_splash_bg</item>"))
            assertTrue(styles.contains(">@drawable/dlaflow_splash_loader_static</item>"))
            assertTrue(colors.contains(">@color/df_app_bg</color>"))
        }
    }

    @Test
    fun `system splash has a bounded fallback release`() {
        val source = File("src/main/java/pl/dlaflow/mobile/MainActivity.kt").readText()
        val onCreateSource = source.substringAfter("override fun onCreate").substringBefore("private fun startInitialContent")
        val onResumeSource = source.substringAfter("override fun onResume").substringBefore("override fun onActivityResult")

        assertTrue(source.contains("systemSplashFallbackDelayMs"))
        assertTrue(source.contains("dispatchHandler.postDelayed(::releaseSystemSplash, systemSplashFallbackDelayMs)"))
        assertTrue(source.contains("private fun releaseSystemSplash()"))
        assertTrue(onCreateSource.contains("showSessionTransitionShell()"))
        assertTrue(!onCreateSource.contains("sessionStore = MobileSessionStore(this)"))
        assertTrue(!onCreateSource.contains("startupHasSavedSession = sessionStore.readToken().isNotBlank()"))
        assertTrue(onCreateSource.indexOf("showSessionTransitionShell()") < onCreateSource.indexOf("screenView.doOnPreDraw"))
        assertTrue(onCreateSource.contains("screenView.doOnPreDraw"))
        assertTrue(onCreateSource.contains("dispatchHandler.post(::startInitialContent)"))
        assertTrue(source.contains("private fun startInitialContent()"))
        assertTrue(source.contains("startupHasSavedSession = savedSession != null"))
        assertTrue(source.contains("session = savedSession"))
        assertTrue(onResumeSource.contains("if (!::sessionStore.isInitialized)"))
        assertTrue(source.contains("screenView.addView(composeView, 0"))
    }
}
