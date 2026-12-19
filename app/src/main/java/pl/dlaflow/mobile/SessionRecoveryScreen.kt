package pl.dlaflow.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.dlaflow.mobile.core.designsystem.DlaFlowCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowDimensions
import pl.dlaflow.mobile.core.designsystem.DlaFlowPrimaryButton

@Composable
internal fun SessionRecoveryFeatureScreen(
    colors: DlaFlowComposeColors,
    state: MobileSessionUiState,
    session: MobileSession?,
    onRetry: () -> Unit,
) {
    val checking = state == MobileSessionUiState.CHECKING

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RecoveryOverview(colors, checking)
            DlaFlowCard(colors, radius = DlaFlowDimensions.panelRadius) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    session?.let {
                        Text(
                            text = stringResource(R.string.mobile_session_recovery_device),
                            color = colors.textMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (it.deviceName.isNotBlank()) {
                                Text(it.deviceName, color = colors.textStrong, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                            if (it.tenantName.isNotBlank()) {
                                Text(it.tenantName, color = colors.textMuted, fontSize = 13.sp)
                            }
                        }
                        HorizontalDivider(color = colors.borderSubtle)
                    }
                    DlaFlowPrimaryButton(
                        colors = colors,
                        icon = Icons.Rounded.Refresh,
                        text = stringResource(R.string.mobile_session_recovery_retry),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !checking,
                        onClick = onRetry,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecoveryOverview(colors: DlaFlowComposeColors, checking: Boolean) {
    val foreground = colors.material.onPrimary
    val shape = RoundedCornerShape(DlaFlowDimensions.panelRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(colors.pairingPreviewDark, colors.primaryDeep)))
            .padding(18.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(foreground.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (checking) {
                    CircularProgressIndicator(color = foreground, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = foreground, modifier = Modifier.size(21.dp))
                }
            }
            if (!checking) {
                Text(
                    text = stringResource(R.string.mobile_error_offline_title),
                    color = foreground,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .background(foreground.copy(alpha = 0.14f), RoundedCornerShape(DlaFlowDimensions.pillRadius))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                text = stringResource(R.string.mobile_session_recovery_title),
                color = foreground,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(
                    if (checking) R.string.mobile_session_recovery_checking
                    else R.string.mobile_session_recovery_offline_description,
                ),
                color = foreground.copy(alpha = 0.90f),
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }
    }
}
