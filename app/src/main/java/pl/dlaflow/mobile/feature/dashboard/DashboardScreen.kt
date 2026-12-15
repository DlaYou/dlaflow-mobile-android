package pl.dlaflow.mobile.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.time.Duration
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.app.navigation.MobileKpiDestination
import pl.dlaflow.mobile.core.designsystem.DlaFlowCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowDimensions
import pl.dlaflow.mobile.core.designsystem.DlaFlowNotificationEmptyRow
import pl.dlaflow.mobile.core.designsystem.DlaFlowNotificationRow
import pl.dlaflow.mobile.core.designsystem.DlaFlowPhotoTaskCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowSecondaryButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowSkeletonBlock

internal fun dashboardQuickAction(index: Int): DashboardAction = when (index) {
    0 -> DashboardAction.ScanPackage
    1 -> DashboardAction.OpenProductWork
    2 -> DashboardAction.OpenStatistics
    3 -> DashboardAction.OpenProducts
    else -> error("Unsupported dashboard quick action index: $index")
}

private val dashboardPanelShape = RoundedCornerShape(DlaFlowDimensions.panelRadius)
private val dashboardLocale = Locale.forLanguageTag("pl-PL")
private val dashboardZone = ZoneId.of("Europe/Warsaw")

@Composable
internal fun DashboardFeatureScreen(
    colors: DlaFlowComposeColors,
    sessionUserName: String,
    state: DashboardUiState,
    fallbackPhotoTask: DashboardPhotoTask?,
    onAction: (DashboardAction) -> Unit,
    onOpenNotification: (DashboardNotification) -> Unit = {},
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        var selectedPeriod by rememberSaveable { mutableStateOf(RevenuePeriod.TODAY) }
        val layout = dashboardLayoutPolicy(maxWidth.value.toInt(), LocalDensity.current.fontScale)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (val surface = state.toDashboardSurface()) {
                is DashboardSurface.Dashboard -> {
                    val content = surface.content
                    GreetingRow(
                        colors = colors,
                        userName = content?.userName ?: sessionUserName,
                        generatedAt = content?.generatedAt,
                        layout = layout,
                        loading = content == null,
                    )
                    if (surface.isRefreshing || content == null) {
                        DashboardLoadingSkeleton(colors, layout)
                    } else {
                        surface.notice?.let { notice ->
                            DashboardStateNotice(
                                colors = colors,
                                title = stringResource(notice.message.titleRes),
                                description = stringResource(notice.message.descriptionRes),
                                showRetry = notice.showRetry,
                                onRetry = { onAction(DashboardAction.Refresh) },
                            )
                        }
                        RevenueAndKpis(colors, content, layout, selectedPeriod, { selectedPeriod = it }, onAction)
                        QuickActions(colors, layout, onAction)
                        NotificationsList(
                            colors = colors,
                            content = content,
                            layout = layout,
                            onOpenNotifications = { onAction(DashboardAction.OpenNotifications) },
                            onOpenNotification = onOpenNotification,
                        )
                        ActivePhotoTaskSection(colors, content.activePhotoTask, fallbackPhotoTask, onAction)
                    }
                }

                is DashboardSurface.Failure -> {
                    GreetingRow(colors, sessionUserName, null, layout)
                    DashboardStateNotice(
                        colors = colors,
                        title = surface.message?.let { stringResource(it.titleRes) }
                            ?: stringResource(if (surface.isOffline) R.string.mobile_error_offline_title else R.string.mobile_error_unknown_title),
                        description = surface.message?.let { stringResource(it.descriptionRes) }
                            ?: stringResource(if (surface.isOffline) R.string.mobile_error_offline_description else R.string.mobile_error_unknown_description),
                        showRetry = surface.showRetry,
                        onRetry = { onAction(DashboardAction.Refresh) },
                    )
                }

                DashboardSurface.NoAccess -> {
                    GreetingRow(colors, sessionUserName, null, layout)
                    DashboardStateNotice(
                        colors = colors,
                        title = stringResource(R.string.mobile_error_no_access_title),
                        description = stringResource(R.string.mobile_error_no_access_description),
                        showRetry = false,
                        onRetry = { onAction(DashboardAction.Refresh) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardLoadingSkeleton(colors: DlaFlowComposeColors, layout: DashboardLayoutPolicy) {
    DlaFlowSkeletonBlock(
        colors = colors,
        modifier = Modifier.fillMaxWidth().height((layout.revenueCardHeightDp + 2 * layout.kpiTileHeightDp).dp),
        radius = 16.dp,
    )
    if (layout.stackQuickActions) {
        repeat(3) {
            DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth().height(DlaFlowDimensions.minimumTouchTarget), radius = 12.dp)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            repeat(3) {
                DlaFlowSkeletonBlock(colors, Modifier.weight(1f).height(DlaFlowDimensions.minimumTouchTarget), radius = 12.dp)
            }
        }
    }
    DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.36f).height(15.dp))
    DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth().height(132.dp), radius = 16.dp)
}

@Composable
private fun GreetingRow(
    colors: DlaFlowComposeColors,
    userName: String,
    generatedAt: String?,
    layout: DashboardLayoutPolicy,
    loading: Boolean = false,
) {
    val date = dashboardDate(generatedAt).format(DateTimeFormatter.ofPattern("EEEE, d MMM", dashboardLocale))
        .trimEnd('.')
        .replaceFirstChar { it.titlecase(dashboardLocale) }
    if (layout.stackHeader) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            DashboardGreeting(colors, userName, loading)
            DashboardDate(colors, date)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.weight(1f)) {
                DashboardGreeting(colors, userName, loading)
            }
            DashboardDate(colors, date)
        }
    }
}

private fun dashboardDate(generatedAt: String?): LocalDate =
    generatedAt?.let { timestamp ->
        runCatching { OffsetDateTime.parse(timestamp).atZoneSameInstant(dashboardZone).toLocalDate() }.getOrNull()
    } ?: LocalDate.now(dashboardZone)

@Composable
private fun DashboardGreeting(colors: DlaFlowComposeColors, userName: String, loading: Boolean) {
    if (loading) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(R.string.dashboard_greeting_loading_title),
                color = colors.textStrong,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            DlaFlowSkeletonBlock(
                colors = colors,
                modifier = Modifier.width(56.dp).height(18.dp).testTag("dashboard_greeting_loading_name"),
                radius = 5.dp,
            )
        }
    } else {
        val firstName = displayFirstName(
            value = userName,
            displayFallback = stringResource(R.string.dashboard_name_fallback_display),
            firstNameFallback = stringResource(R.string.dashboard_name_fallback_first),
        )
        Text(
            stringResource(R.string.dashboard_greeting, firstName),
            color = colors.textStrong,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 24.sp,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun DashboardDate(colors: DlaFlowComposeColors, date: String) {
    Text(date, color = colors.textMuted, fontSize = 11.sp, lineHeight = 15.sp)
}

@Composable
private fun DashboardStateNotice(
    colors: DlaFlowComposeColors,
    title: String,
    description: String,
    showRetry: Boolean,
    onRetry: () -> Unit,
) {
    DlaFlowCard(colors) {
        Text(title, color = colors.textStrong, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 18.sp)
        Text(description, color = colors.textMuted, fontSize = 11.sp, lineHeight = 16.sp)
        if (showRetry) {
            Spacer(Modifier.height(10.dp))
            DlaFlowSecondaryButton(
                colors = colors,
                icon = Icons.Rounded.Refresh,
                text = stringResource(R.string.dashboard_retry),
                modifier = Modifier.fillMaxWidth(),
                onClick = onRetry,
            )
        }
    }
}

private enum class RevenuePeriod(val labelRes: Int) {
    TODAY(R.string.dashboard_revenue_today),
    WEEK(R.string.dashboard_revenue_week),
}

@Composable
private fun RevenueAndKpis(
    colors: DlaFlowComposeColors,
    content: DashboardContent,
    layout: DashboardLayoutPolicy,
    selectedPeriod: RevenuePeriod,
    onPeriodChange: (RevenuePeriod) -> Unit,
    onAction: (DashboardAction) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag("dashboard_revenue_panel"),
        shape = dashboardPanelShape,
        color = colors.surface,
        border = BorderStroke(DlaFlowDimensions.borderWidth, colors.border),
    ) {
        Column {
            RevenueSummary(colors, content, layout, selectedPeriod, onPeriodChange) { onAction(DashboardAction.OpenStatistics) }
            HorizontalDivider(color = colors.border)
            KpiGrid(colors, content.kpis, layout) { onAction(DashboardAction.OpenOrdersFilter(it)) }
        }
    }
}

@Composable
private fun RevenueSummary(
    colors: DlaFlowComposeColors,
    content: DashboardContent,
    layout: DashboardLayoutPolicy,
    selectedPeriod: RevenuePeriod,
    onPeriodChange: (RevenuePeriod) -> Unit,
    onOpenStatistics: () -> Unit,
) {
    val hasTrend = content.trend.isNotEmpty()
    val period = if (hasTrend) selectedPeriod else RevenuePeriod.TODAY
    val revenue = if (period == RevenuePeriod.WEEK) content.trend.sumOf { it.revenue } else content.todayRevenue

    Column(
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = layout.revenueCardHeightDp.dp)
            .padding(horizontal = 15.dp, vertical = 8.dp),
    ) {
        if (layout.stackHeader) {
            RevenueLabel(colors)
            RevenuePeriodSelector(colors, period, hasTrend, onPeriodChange)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RevenueLabel(colors)
                RevenuePeriodSelector(colors, period, hasTrend, onPeriodChange)
            }
        }
        Text(
            text = formatMoney(revenue),
            color = colors.textStrong,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            lineHeight = 32.sp,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (period == RevenuePeriod.TODAY) {
                val formattedChange = NumberFormat.getNumberInstance(dashboardLocale).apply {
                    minimumFractionDigits = 1
                    maximumFractionDigits = 1
                }.format(content.revenueChangePercent)
                DashboardBadge(
                    label = stringResource(R.string.dashboard_revenue_comparison, formattedChange),
                    color = colors.text,
                    background = colors.borderSubtle,
                    modifier = if (layout.stackHeader) Modifier.weight(1f, fill = false) else Modifier.widthIn(max = 132.dp),
                )
            }
            DashboardTextAction(
                colors = colors,
                label = stringResource(R.string.dashboard_revenue_details),
                onClick = onOpenStatistics,
            )
            if (!layout.stackHeader && hasTrend) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    RevenueTrendChart(colors, content.trend, Modifier.widthIn(max = 105.dp).fillMaxWidth().height(28.dp))
                }
            }
        }
        if (layout.stackHeader && hasTrend) {
            RevenueTrendChart(colors, content.trend, Modifier.width(105.dp).height(28.dp).align(Alignment.End))
        }
    }
}

@Composable
private fun RevenueLabel(colors: DlaFlowComposeColors) {
    Text(
        stringResource(R.string.dashboard_revenue).uppercase(dashboardLocale),
        color = colors.textMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun RevenuePeriodSelector(
    colors: DlaFlowComposeColors,
    period: RevenuePeriod,
    hasWeek: Boolean,
    onPeriodChange: (RevenuePeriod) -> Unit,
) {
    if (!hasWeek) {
        Box(
            modifier = Modifier.heightIn(min = DlaFlowDimensions.minimumTouchTarget),
            contentAlignment = Alignment.Center,
        ) {
            DashboardBadge(stringResource(RevenuePeriod.TODAY.labelRes), colors.text, colors.borderSubtle)
        }
        return
    }

    Row(
        modifier = Modifier.selectableGroup().testTag("dashboard_revenue_period"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RevenuePeriod.entries.forEach { option ->
            val selected = option == period
            val first = option == RevenuePeriod.TODAY
            val segmentShape = if (first) {
                RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp)
            } else {
                RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)
            }
            Box(
                modifier = Modifier
                    .widthIn(min = DlaFlowDimensions.minimumTouchTarget)
                    .heightIn(min = DlaFlowDimensions.minimumTouchTarget)
                    .selectable(selected = selected, role = Role.Tab, onClick = { onPeriodChange(option) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(option.labelRes),
                    color = if (selected) colors.textStrong else colors.textMuted,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    modifier = Modifier
                        .clip(segmentShape)
                        .background(if (selected) colors.primarySoft else colors.borderSubtle)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun DashboardTextAction(colors: DlaFlowComposeColors, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .widthIn(min = DlaFlowDimensions.minimumTouchTarget)
            .heightIn(min = DlaFlowDimensions.minimumTouchTarget)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (colors.dark) colors.primary else colors.primaryDeep, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DashboardBadge(
    label: String,
    color: Color,
    background: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = label,
        color = color,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 14.sp,
        modifier = modifier.clip(RoundedCornerShape(5.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun RevenueTrendChart(
    colors: DlaFlowComposeColors,
    trend: List<DashboardTrendPoint>,
    modifier: Modifier = Modifier,
) {
    val values = trend.map { it.revenue }
    val min = values.minOrNull() ?: return
    val max = values.maxOrNull() ?: return
    val points = if (min == max) values.map { if (min == 0.0) 0.0 else 0.5 } else values.map { (it - min) / (max - min) }
    val description = stringResource(R.string.dashboard_revenue_chart_description)

    Canvas(modifier = modifier.testTag("dashboard_revenue_sparkline").semantics { contentDescription = description }) {
        val insetX = 4.dp.toPx()
        val topInset = 4.dp.toPx()
        val bottomInset = 4.dp.toPx()
        val drawingHeight = (size.height - topInset - bottomInset).coerceAtLeast(1f)
        val baselineY = size.height - bottomInset
        drawLine(
            color = colors.border,
            start = Offset(insetX, baselineY),
            end = Offset(size.width - insetX, baselineY),
            strokeWidth = 1.dp.toPx(),
        )
        val step = (size.width - 2 * insetX) / (points.size - 1).coerceAtLeast(1)
        val path = Path()
        points.forEachIndexed { index, value ->
            val x = if (points.size == 1) size.width - insetX else insetX + step * index
            val y = topInset + drawingHeight - (drawingHeight * value.toFloat())
            if (index == 0) {
                path.moveTo(x, y)
            } else {
                val previousX = insetX + step * (index - 1)
                val previousY = topInset + drawingHeight - (drawingHeight * points[index - 1].toFloat())
                val controlOffset = step * 0.45f
                path.cubicTo(previousX + controlOffset, previousY, x - controlOffset, y, x, y)
            }
        }
        drawPath(
            path = path,
            color = colors.primary,
            style = Stroke(width = 1.55.dp.toPx(), cap = StrokeCap.Round),
        )
        drawCircle(
            color = colors.primary,
            radius = 2.5.dp.toPx(),
            style = Stroke(1.6.dp.toPx()),
            center = Offset(
                size.width - insetX,
                topInset + drawingHeight - (drawingHeight * points.last().toFloat()),
            ),
        )
    }
}

@Composable
private fun KpiGrid(
    colors: DlaFlowComposeColors,
    kpis: DashboardKpis,
    layout: DashboardLayoutPolicy,
    onKpiClick: (MobileKpiDestination) -> Unit,
) {
    val items = listOf(
        DashboardKpiItem(MobileKpiDestination.NEW_ORDERS, R.string.dashboard_kpi_new_orders, kpis.newOrders, colors.primary),
        DashboardKpiItem(MobileKpiDestination.TO_SHIP, R.string.dashboard_kpi_to_ship, kpis.toShip, colors.success),
        DashboardKpiItem(MobileKpiDestination.OVERDUE, R.string.dashboard_kpi_overdue, kpis.overdueOrProblems, colors.danger, urgent = kpis.overdueOrProblems > 0),
        DashboardKpiItem(MobileKpiDestination.MESSAGES, R.string.dashboard_kpi_messages, kpis.messages, colors.info),
    )
    Column(Modifier.testTag("dashboard_kpi_grid")) {
        items.chunked(2).forEachIndexed { index, rowItems ->
            if (index > 0) HorizontalDivider(color = colors.border)
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                rowItems.forEachIndexed { cellIndex, item ->
                    if (cellIndex > 0) VerticalDivider(color = colors.border)
                    KpiTile(
                        colors = colors,
                        item = item,
                        layout = layout,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        onClick = { onKpiClick(item.destination) },
                    )
                }
            }
        }
    }
}

private data class DashboardKpiItem(
    val destination: MobileKpiDestination,
    val labelRes: Int,
    val value: Int,
    val color: Color,
    val urgent: Boolean = false,
)

@Composable
private fun KpiTile(
    colors: DlaFlowComposeColors,
    item: DashboardKpiItem,
    layout: DashboardLayoutPolicy,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val valueColor = if (item.urgent) item.color else colors.textStrong
    Row(
        modifier = modifier
            .heightIn(min = layout.kpiTileHeightDp.dp)
            .background(if (item.urgent) item.color.copy(alpha = 0.04f) else colors.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(item.color))
                Text(
                    stringResource(item.labelRes),
                    color = if (item.urgent) valueColor else colors.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 15.sp,
                )
            }
            Text(
                NumberFormat.getIntegerInstance(dashboardLocale).format(item.value),
                color = valueColor,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 25.sp,
            )
            if (layout.stackHeader && item.urgent) UrgentBadge(item.color)
        }
        if (!layout.stackHeader && item.urgent) {
            UrgentBadge(item.color)
        } else if (!item.urgent) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun UrgentBadge(color: Color) {
    DashboardBadge(
        stringResource(R.string.dashboard_kpi_urgent),
        color,
        color.copy(alpha = 0.10f),
        Modifier.testTag("dashboard_kpi_urgent"),
    )
}

@Composable
private fun QuickActions(
    colors: DlaFlowComposeColors,
    layout: DashboardLayoutPolicy,
    onAction: (DashboardAction) -> Unit,
) {
    if (layout.stackQuickActions) {
        Column(Modifier.testTag("dashboard_quick_actions"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickActionItems(colors, Modifier.fillMaxWidth(), onAction)
        }
    } else {
        Row(Modifier.fillMaxWidth().testTag("dashboard_quick_actions"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickActionItems(colors, Modifier.weight(1f), onAction)
        }
    }
}

@Composable
private fun QuickActionItems(colors: DlaFlowComposeColors, modifier: Modifier, onAction: (DashboardAction) -> Unit) {
    QuickActionButton(colors, stringResource(R.string.dashboard_quick_scan), Icons.Rounded.QrCodeScanner, colors.primary, modifier) {
        onAction(dashboardQuickAction(0))
    }
    QuickActionButton(colors, stringResource(R.string.dashboard_quick_product_work), Icons.Rounded.Add, colors.success, modifier) {
        onAction(dashboardQuickAction(1))
    }
    QuickActionButton(colors, stringResource(R.string.dashboard_quick_statistics), Icons.Rounded.BarChart, colors.orange, modifier) {
        onAction(dashboardQuickAction(2))
    }
}

@Composable
private fun QuickActionButton(
    colors: DlaFlowComposeColors,
    label: String,
    icon: ImageVector,
    iconColor: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier.heightIn(min = DlaFlowDimensions.minimumTouchTarget)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .border(DlaFlowDimensions.borderWidth, colors.border, shape)
                .padding(horizontal = 7.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        ) {
            Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(15.dp))
            Text(label, color = colors.textStrong, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun NotificationsList(
    colors: DlaFlowComposeColors,
    content: DashboardContent,
    layout: DashboardLayoutPolicy,
    onOpenNotifications: () -> Unit,
    onOpenNotification: (DashboardNotification) -> Unit,
) {
    val unread = content.notifications.filter { it.readAt.isNullOrBlank() }.take(4)
    val allRequireAttention = unread.isNotEmpty() && unread.all {
        when (it.tone.lowercase(Locale.ROOT)) {
            "attention", "error", "warning" -> true
            else -> false
        }
    }
    val heading = stringResource(if (allRequireAttention) R.string.dashboard_notifications_heading else R.string.dashboard_notifications_recent_heading)
        .uppercase(dashboardLocale)
    val unreadCount = content.notificationSummary.unreadCount
    val openAll = if (unreadCount > 0) {
        stringResource(R.string.dashboard_notifications_open_all_count, unreadCount)
    } else {
        stringResource(R.string.dashboard_notifications_open_all)
    }

    Column(Modifier.testTag("dashboard_notifications")) {
        if (layout.stackHeader) {
            DashboardNotificationsHeading(colors, heading)
            DashboardTextAction(colors, openAll, onOpenNotifications)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DashboardNotificationsHeading(colors, heading)
                DashboardTextAction(colors, openAll, onOpenNotifications)
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = dashboardPanelShape,
            color = colors.surface,
            border = BorderStroke(DlaFlowDimensions.borderWidth, colors.border),
        ) {
            if (unread.isEmpty()) {
                Box(Modifier.padding(14.dp)) {
                    DlaFlowNotificationEmptyRow(
                        colors = colors,
                        title = stringResource(R.string.dashboard_notifications_empty_title),
                        subtitle = stringResource(R.string.dashboard_notifications_empty_subtitle),
                    )
                }
            } else {
                Column {
                    unread.forEachIndexed { index, notification ->
                        if (index > 0) HorizontalDivider(color = colors.border)
                        DashboardNotificationPreview(colors, notification, onOpenNotification)
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardNotificationsHeading(colors: DlaFlowComposeColors, headingText: String) {
    Text(
        headingText,
        color = colors.textMuted,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 16.sp,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun DashboardNotificationPreview(
    colors: DlaFlowComposeColors,
    notification: DashboardNotification,
    onOpen: (DashboardNotification) -> Unit,
) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) {
        DlaFlowNotificationRow(
            colors = colors,
            title = notification.title,
            description = notification.description,
            tone = notification.tone,
            occurredLabel = relativeTime(notification.occurredAt),
            onClick = { onOpen(notification) },
            expanded = true,
        )
    }
}

@Composable
private fun ActivePhotoTaskSection(
    colors: DlaFlowComposeColors,
    activePhotoTask: DashboardPhotoTask?,
    fallbackPhotoTask: DashboardPhotoTask?,
    onAction: (DashboardAction) -> Unit,
) {
    val task = activePhotoTask ?: fallbackPhotoTask ?: return
    DlaFlowPhotoTaskCard(
        colors = colors,
        title = stringResource(R.string.dashboard_photo_task_title),
        productName = task.productName,
        skuText = if (task.productSku.isBlank()) "" else stringResource(R.string.dashboard_photo_task_sku, task.productSku),
        photosLabel = stringResource(R.string.dashboard_photo_task_photos),
        photosProgress = stringResource(R.string.dashboard_photo_task_photo_count, task.mediaCount, task.maxPhotos),
        mediaCount = task.mediaCount,
        maxPhotos = task.maxPhotos,
        takePhotoLabel = stringResource(R.string.dashboard_photo_task_take),
        pickPhotoLabel = stringResource(R.string.dashboard_photo_task_pick),
        completeTaskLabel = stringResource(R.string.dashboard_photo_task_complete),
        highlighted = true,
        onTakePhoto = { onAction(DashboardAction.TakePhoto(task.id)) },
        onPickPhoto = { onAction(DashboardAction.PickPhoto(task.id)) },
        onCompletePhotoTask = { onAction(DashboardAction.CompletePhotoTask(task.id)) },
    )
}

private fun displayFirstName(
    value: String,
    displayFallback: String,
    firstNameFallback: String,
): String {
    val clean = value.trim()
    val name = if (clean.isBlank()) {
        displayFallback
    } else {
        clean.substringBefore("@").replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }
    return name.substringBefore(" ").ifBlank { firstNameFallback }
}

private fun formatMoney(value: Double): String {
    return NumberFormat.getCurrencyInstance(dashboardLocale).format(value)
}

private fun shortTime(value: String): String {
    return runCatching {
        OffsetDateTime.parse(value).format(DateTimeFormatter.ofPattern("HH:mm"))
    }.getOrDefault("")
}

@Composable
private fun relativeTime(value: String): String {
    val minutes = runCatching {
        Duration.between(OffsetDateTime.parse(value), OffsetDateTime.now()).toMinutes().coerceAtLeast(0)
    }.getOrNull()

    return when {
        minutes == null -> shortTime(value)
        minutes < 1 -> stringResource(R.string.dashboard_time_now)
        minutes < 60 -> stringResource(R.string.dashboard_time_minutes_ago, minutes)
        minutes < 24 * 60 -> stringResource(R.string.dashboard_time_hours_ago, minutes / 60)
        else -> stringResource(R.string.dashboard_time_days_ago, minutes / (24 * 60))
    }
}
