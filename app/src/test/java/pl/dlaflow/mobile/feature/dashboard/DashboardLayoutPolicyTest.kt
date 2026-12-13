package pl.dlaflow.mobile.feature.dashboard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardLayoutPolicyTest {
    @Test
    fun `standard width and font preserve dashboard parity dimensions`() {
        val policy = dashboardLayoutPolicy(widthDp = 412, fontScale = 1.0f)

        assertEquals(122, policy.revenueCardHeightDp)
        assertEquals(76, policy.kpiTileHeightDp)
        assertFalse(policy.stackHeader)
        assertFalse(policy.stackQuickActions)
    }

    @Test
    fun `narrow dashboard with larger font grows owned cards without shrinking text`() {
        val policy = dashboardLayoutPolicy(widthDp = 360, fontScale = 1.3f)

        assertTrue(policy.revenueCardHeightDp > 122)
        assertTrue(policy.kpiTileHeightDp > 76)
        assertTrue(policy.stackHeader)
        assertTrue(policy.stackQuickActions)
    }
}
