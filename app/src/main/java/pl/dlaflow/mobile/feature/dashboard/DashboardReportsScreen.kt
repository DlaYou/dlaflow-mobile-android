package pl.dlaflow.mobile.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import pl.dlaflow.mobile.R
import pl.dlaflow.mobile.core.designsystem.DlaFlowBackHeader
import pl.dlaflow.mobile.core.designsystem.DlaFlowCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowSkeletonBlock
import pl.dlaflow.mobile.core.state.DlaFlowUiState

@Composable
internal fun DashboardReportsScreen(
    colors: DlaFlowComposeColors,
    state: DashboardUiState,
    onBack: () -> Unit,
) {
    val content = state.contentOrNull()
    val locale = Locale.forLanguageTag("pl-PL")
    val money = NumberFormat.getCurrencyInstance(locale)
    DlaFlowBackHeader(
        colors = colors,
        title = stringResource(R.string.dashboard_reports_title),
        subtitle = "",
        backContentDescription = stringResource(R.string.dashboard_reports_back),
        onBack = onBack,
    )
    if (content == null) {
        if (state.contentState == DlaFlowUiState.Loading) {
            DlaFlowCard(colors) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(3) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.38f).height(13.dp))
                            DlaFlowSkeletonBlock(colors, Modifier.fillMaxWidth(0.42f).height(16.dp))
                        }
                    }
                }
            }
        } else {
            Text(stringResource(R.string.dashboard_reports_unavailable), color = colors.textMuted)
        }
        return
    }
    DlaFlowCard(colors) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("dashboard_reports_totals")) {
            ReportRow(colors, stringResource(R.string.dashboard_reports_today), money.format(content.todayRevenue), true)
            if (content.trend.isNotEmpty()) {
                HorizontalDivider(color = colors.borderSubtle)
                ReportRow(colors, stringResource(R.string.dashboard_reports_week), money.format(content.trend.sumOf { it.revenue }), true)
            }
        }
    }
    if (content.trend.isNotEmpty()) {
        DlaFlowCard(colors) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.dashboard_reports_day), color = colors.textMuted, fontSize = 12.sp)
                    Text(stringResource(R.string.dashboard_reports_revenue), color = colors.textMuted, fontSize = 12.sp)
                }
                content.trend.sortedByDescending { it.date }.forEach { point ->
                    HorizontalDivider(color = colors.borderSubtle)
                    val date = runCatching {
                        LocalDate.parse(point.date.take(10)).format(DateTimeFormatter.ofPattern("d MMM", locale))
                    }.getOrDefault(point.date.take(10))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ReportRow(colors, date, money.format(point.revenue))
                        Text(
                            stringResource(R.string.dashboard_reports_order_count, point.orders),
                            color = colors.textMuted,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportRow(colors: DlaFlowComposeColors, label: String, amount: String, prominent: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(label, color = colors.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(amount, color = colors.textStrong, fontSize = if (prominent) 20.sp else 14.sp, fontWeight = FontWeight.Bold)
    }
}
