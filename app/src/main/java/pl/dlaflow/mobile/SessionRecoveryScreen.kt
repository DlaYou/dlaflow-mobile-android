package pl.dlaflow.mobile

import android.animation.ValueAnimator
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.dlaflow.mobile.core.designsystem.DlaFlowCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowDimensions
import pl.dlaflow.mobile.core.designsystem.DlaFlowSecondaryButton

@Composable
internal fun SessionRecoveryFeatureScreen(
    colors: DlaFlowComposeColors,
    state: MobileSessionUiState,
    session: MobileSession?,
    onRetry: () -> Unit,
) {
    val checking = state == MobileSessionUiState.CHECKING
    val background = colors.material.background

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(background),
        contentAlignment = Alignment.TopCenter,
    ) {
        val viewportHeight = maxHeight
        RecoveryBackground(
            colors = colors,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .height(viewportHeight * 0.74f),
        )
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight)
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Box(
                Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                RecoveryOverview(colors, checking)
            }

            session?.takeIf { it.deviceName.isNotBlank() || it.tenantName.isNotBlank() }?.let {
                DlaFlowCard(colors, radius = DlaFlowDimensions.panelRadius) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier.size(40.dp).background(colors.primarySoft, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.PhoneAndroid, null, tint = recoveryAccent(colors), modifier = Modifier.size(18.dp))
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = stringResource(R.string.mobile_session_recovery_device),
                                color = colors.textMuted,
                                fontSize = 11.sp,
                            )
                            Text(
                                text = it.deviceName.ifBlank { it.tenantName },
                                color = colors.textStrong,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (it.deviceName.isNotBlank() && it.tenantName.isNotBlank()) {
                                Text(it.tenantName, color = colors.textMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            DlaFlowSecondaryButton(
                colors = colors.copy(primary = recoveryAccent(colors)),
                icon = Icons.Rounded.Refresh,
                text = stringResource(R.string.mobile_session_recovery_retry),
                modifier = Modifier.fillMaxWidth(),
                enabled = !checking,
                onClick = onRetry,
            )
        }
    }
}

@Composable
private fun RecoveryBackground(colors: DlaFlowComposeColors, modifier: Modifier) {
    val phase = if (ValueAnimator.areAnimatorsEnabled()) {
        rememberInfiniteTransition(label = "recovery-background").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "recovery-glow-position",
        )
    } else {
        null
    }
    val backdrop = remember(colors) {
        val tint = colors.primaryGlow.copy(alpha = if (colors.dark) 0.16f else 0.20f)
        Brush.verticalGradient(listOf(tint, colors.primarySoft, colors.material.background))
    }
    val glow = remember(colors) {
        val tint = colors.primaryGlow.copy(alpha = if (colors.dark) 0.36f else 0.42f)
        Brush.radialGradient(listOf(tint, tint.copy(alpha = 0f)))
    }

    Box(modifier.clipToBounds().background(backdrop)) {
        Box(
            Modifier.matchParentSize()
                .graphicsLayer {
                    val position = phase?.value ?: 0.5f
                    translationX = size.width * (position - 0.5f) * 0.62f
                    translationY = size.height * (-0.32f + position * 0.24f)
                }
                .background(glow),
        )
    }
}

@Composable
private fun RecoveryOverview(colors: DlaFlowComposeColors, checking: Boolean) {
    Column(
        modifier = Modifier.widthIn(max = 340.dp).semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RecoverySignal(colors, checking)
        if (!checking) {
            Text(
                text = stringResource(R.string.mobile_error_offline_title),
                color = recoveryAccent(colors),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .background(colors.primarySoft, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        Text(
            text = stringResource(R.string.mobile_session_recovery_title),
            color = colors.textStrong,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(
                if (checking) R.string.mobile_session_recovery_checking
                else R.string.mobile_session_recovery_offline_description,
            ),
            color = colors.textMuted,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center,
        )
    }
}

private fun recoveryAccent(colors: DlaFlowComposeColors) = if (colors.dark) colors.primary else colors.primaryDeep

@Composable
private fun RecoverySignal(colors: DlaFlowComposeColors, checking: Boolean) {
    val foreground = colors.material.onPrimary
    val motion = checking && ValueAnimator.areAnimatorsEnabled()
    val pulse = if (motion) {
        rememberInfiniteTransition(label = "recovery-signal").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1250, easing = LinearEasing), RepeatMode.Reverse),
            label = "recovery-ring",
        )
    } else {
        null
    }
    Box(Modifier.size(156.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(146.dp)
                .graphicsLayer {
                    val phase = pulse?.value ?: 0f
                    scaleX = 0.92f + phase * 0.13f
                    scaleY = scaleX
                    alpha = 0.76f - phase * 0.45f
                }
                .border(DlaFlowDimensions.borderWidth, colors.primary.copy(alpha = 0.32f), CircleShape),
        )
        Box(Modifier.size(110.dp).border(DlaFlowDimensions.borderWidth, colors.primarySoftBorder, CircleShape))
        Box(
            Modifier.size(76.dp).background(
                Brush.linearGradient(listOf(colors.pairingPreviewDark, colors.primaryDeep)),
                CircleShape,
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (motion) {
                CircularProgressIndicator(color = foreground, strokeWidth = 2.dp, modifier = Modifier.size(38.dp))
            }
            Icon(Icons.Rounded.PhoneAndroid, null, tint = foreground, modifier = Modifier.size(25.dp))
        }
    }
}
