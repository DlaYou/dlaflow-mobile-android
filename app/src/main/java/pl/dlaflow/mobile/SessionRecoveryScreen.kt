package pl.dlaflow.mobile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.dlaflow.mobile.core.designsystem.DlaFlowCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowIcon
import pl.dlaflow.mobile.core.designsystem.DlaFlowPrimaryButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowStatusBadge

@Composable
internal fun SessionRecoveryFeatureScreen(
    colors: DlaFlowComposeColors,
    state: MobileSessionUiState,
    session: MobileSession?,
    onRetry: () -> Unit,
) {
    val checking = state == MobileSessionUiState.CHECKING
    val accentShape = RoundedCornerShape(18.dp)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 20.dp),
        ) {
            DlaFlowCard(colors, radius = 24.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .background(Brush.linearGradient(listOf(colors.primarySoft, colors.surfaceSubtle)), accentShape)
                            .border(1.dp, colors.primarySoftBorder, accentShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (checking) {
                            CircularProgressIndicator(
                                color = colors.primary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp),
                            )
                        } else {
                            DlaFlowIcon(Icons.Rounded.PhoneAndroid, colors.primary, modifier = Modifier.size(26.dp))
                        }
                    }
                    Column(
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.mobile_session_recovery_title),
                            color = colors.textStrong,
                            fontSize = 23.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = stringResource(
                                if (checking) R.string.mobile_session_recovery_checking
                                else R.string.mobile_session_recovery_offline_description,
                            ),
                            color = colors.textMuted,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                    }
                    session?.let { RecoveryDevice(colors, it, checking) }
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
private fun RecoveryDevice(colors: DlaFlowComposeColors, session: MobileSession, checking: Boolean) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surfaceSubtle, shape)
            .border(1.dp, colors.borderSubtle, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.mobile_session_recovery_device),
            color = colors.textMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = session.deviceName.ifBlank { stringResource(R.string.mobile_session_recovery_device) },
            color = colors.textStrong,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        if (session.tenantName.isNotBlank()) {
            Text(session.tenantName, color = colors.textMuted, fontSize = 13.sp)
        }
        if (!checking) {
            Row(Modifier.padding(top = 4.dp)) {
                DlaFlowStatusBadge(colors, stringResource(R.string.mobile_error_offline_title))
            }
        }
    }
}
