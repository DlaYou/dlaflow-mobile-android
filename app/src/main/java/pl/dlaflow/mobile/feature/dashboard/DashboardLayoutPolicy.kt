package pl.dlaflow.mobile.feature.dashboard

internal data class DashboardLayoutPolicy(
    val revenueCardHeightDp: Int,
    val kpiTileHeightDp: Int,
    val stackHeader: Boolean,
    val stackQuickActions: Boolean,
)

internal fun dashboardLayoutPolicy(widthDp: Int, fontScale: Float): DashboardLayoutPolicy {
    val stackHeader = widthDp < 310 || (widthDp < 420 && fontScale >= 1.2f) || fontScale >= 1.5f
    return DashboardLayoutPolicy(
        revenueCardHeightDp = if (stackHeader) 172 else 122,
        kpiTileHeightDp = if (fontScale >= 1.2f) 96 else 76,
        stackHeader = stackHeader,
        stackQuickActions = widthDp < 310 || (widthDp < 470 && fontScale >= 1.2f) || fontScale >= 1.5f,
    )
}
