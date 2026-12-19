package pl.dlaflow.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale
import pl.dlaflow.mobile.core.designsystem.DlaFlowCard
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowDimensions
import pl.dlaflow.mobile.core.designsystem.DlaFlowIcon
import pl.dlaflow.mobile.core.designsystem.DlaFlowPrimaryButton

@Composable
internal fun MobileAppUpdateDialog(
    colors: DlaFlowComposeColors,
    update: MobileAppUpdate,
    blocking: Boolean,
    dismissalsRemaining: Int,
    downloading: Boolean,
    downloadProgress: Int,
    error: String,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    val canDismiss = !blocking && !downloading

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.surfaceSubtle,
            shape = RoundedCornerShape(DlaFlowDimensions.panelRadius),
            border = BorderStroke(DlaFlowDimensions.borderWidth, colors.borderSubtle),
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                MobileUpdateHeader(colors, update, blocking)
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (update.releaseTitle.isNotBlank() || update.releaseNotes.isNotEmpty()) {
                        MobileUpdateReleaseNotes(colors, update)
                    }

                    if (error.isNotBlank()) {
                        Text(
                            text = error,
                            modifier = Modifier.fillMaxWidth()
                                .background(colors.danger.copy(alpha = 0.09f), RoundedCornerShape(DlaFlowDimensions.controlRadius))
                                .padding(DlaFlowDimensions.statusPadding),
                            color = colors.danger,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    if (downloading) {
                        MobileUpdateProgress(colors, downloadProgress)
                    } else {
                        MobileUpdateActions(colors, blocking, dismissalsRemaining, error.isNotBlank(), onInstall, onDismiss)
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileUpdateHeader(colors: DlaFlowComposeColors, update: MobileAppUpdate, blocking: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(colors.primarySoft, colors.surface)))
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(42.dp)
                .background(colors.primarySoft, RoundedCornerShape(DlaFlowDimensions.controlRadius)),
            contentAlignment = Alignment.Center,
        ) {
            DlaFlowIcon(Icons.Rounded.PhoneAndroid, colors.primary, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = stringResource(
                    if (blocking) R.string.app_update_required_title else R.string.app_update_available_title,
                ),
                modifier = Modifier.semantics { heading() },
                color = colors.textStrong,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = stringResource(
                    R.string.app_update_version,
                    update.latestVersionName,
                    formatMobileUpdateBytes(update.sizeBytes),
                ),
                color = colors.textMuted,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun MobileUpdateReleaseNotes(colors: DlaFlowComposeColors, update: MobileAppUpdate) {
    DlaFlowCard(colors) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (update.releaseTitle.isNotBlank()) {
                Text(
                    text = update.releaseTitle,
                    modifier = Modifier.semantics { heading() },
                    color = colors.textStrong,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            update.releaseNotes.take(3).forEach { note ->
                Row(horizontalArrangement = Arrangement.spacedBy(DlaFlowDimensions.inlineGap)) {
                    Box(
                        modifier = Modifier.padding(top = 7.dp).size(5.dp).background(colors.primary, CircleShape),
                    )
                    Text(note, color = colors.text, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun MobileUpdateActions(
    colors: DlaFlowComposeColors,
    blocking: Boolean,
    dismissalsRemaining: Int,
    retry: Boolean,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = when {
                blocking -> stringResource(R.string.app_update_required_description)
                dismissalsRemaining == 1 -> stringResource(R.string.app_update_one_deferral)
                else -> stringResource(R.string.app_update_deferrals, dismissalsRemaining)
            },
            modifier = Modifier.padding(bottom = 6.dp),
            color = if (blocking) colors.warning else colors.textMuted,
            style = MaterialTheme.typography.bodySmall,
        )
        DlaFlowPrimaryButton(
            colors = colors,
            icon = Icons.Rounded.Refresh,
            text = stringResource(if (retry) R.string.app_update_retry else R.string.settings_update_install),
            modifier = Modifier.fillMaxWidth(),
            onClick = onInstall,
        )
        if (!blocking) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = DlaFlowDimensions.minimumTouchTarget),
            ) {
                Text(
                    text = stringResource(R.string.app_update_later),
                    color = colors.textMuted,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun MobileUpdateProgress(colors: DlaFlowComposeColors, progress: Int) {
    val bounded = progress.coerceIn(0, 100)

    DlaFlowCard(colors, accent = true) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.settings_update_progress, bounded),
                color = colors.textStrong,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Box(
                modifier = Modifier.fillMaxWidth()
                    .height(7.dp)
                    .progressSemantics(bounded.toFloat(), 0f..100f)
                    .clip(CircleShape)
                    .background(colors.primarySoft),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(bounded / 100f)
                        .height(7.dp)
                        .background(Brush.linearGradient(listOf(colors.primaryDeep, colors.primary))),
                )
            }
        }
    }
}

private fun formatMobileUpdateBytes(bytes: Int): String {
    return if (bytes >= 1024 * 1024) {
        String.format(Locale.getDefault(), "%.1f MB", bytes.toDouble() / 1024.0 / 1024.0)
    } else {
        "${(bytes / 1024).coerceAtLeast(1)} KB"
    }
}
