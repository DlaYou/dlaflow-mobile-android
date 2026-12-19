package pl.dlaflow.mobile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Locale
import pl.dlaflow.mobile.core.designsystem.DlaFlowComposeColors
import pl.dlaflow.mobile.core.designsystem.DlaFlowDimensions
import pl.dlaflow.mobile.core.designsystem.DlaFlowIcon
import pl.dlaflow.mobile.core.designsystem.DlaFlowPrimaryButton
import pl.dlaflow.mobile.core.designsystem.DlaFlowSecondaryButton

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
            color = colors.surface,
            shape = RoundedCornerShape(DlaFlowDimensions.panelRadius),
            border = BorderStroke(DlaFlowDimensions.borderWidth, colors.borderSubtle),
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DlaFlowIcon(Icons.Rounded.PhoneAndroid, colors.primary, modifier = Modifier.size(44.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(
                                if (blocking) R.string.app_update_required_title else R.string.app_update_available_title,
                            ),
                            modifier = Modifier.semantics { heading() },
                            color = colors.textStrong,
                            style = MaterialTheme.typography.titleLarge,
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
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                if (update.releaseTitle.isNotBlank() || update.releaseNotes.isNotEmpty()) {
                    MobileUpdateReleaseNotes(colors, update)
                }

                when {
                    downloading -> MobileUpdateProgress(colors, downloadProgress)
                    else -> Text(
                        text = when {
                            blocking -> stringResource(R.string.app_update_required_description)
                            dismissalsRemaining == 1 -> stringResource(R.string.app_update_one_deferral)
                            else -> stringResource(R.string.app_update_deferrals, dismissalsRemaining)
                        },
                        color = if (blocking) colors.warning else colors.textMuted,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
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

                Column(verticalArrangement = Arrangement.spacedBy(DlaFlowDimensions.inlineGap)) {
                    DlaFlowPrimaryButton(
                        colors = colors,
                        icon = Icons.Rounded.Refresh,
                        text = stringResource(
                            when {
                                downloading -> R.string.settings_update_downloading
                                error.isNotBlank() -> R.string.app_update_retry
                                else -> R.string.settings_update_install
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !downloading,
                        onClick = onInstall,
                    )
                    if (!blocking) {
                        DlaFlowSecondaryButton(
                            colors = colors,
                            icon = Icons.Rounded.Close,
                            text = stringResource(R.string.app_update_later),
                            modifier = Modifier.fillMaxWidth(),
                            enabled = canDismiss,
                            onClick = onDismiss,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileUpdateReleaseNotes(colors: DlaFlowComposeColors, update: MobileAppUpdate) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(colors.surfaceSubtle, RoundedCornerShape(DlaFlowDimensions.controlRadius))
            .padding(DlaFlowDimensions.cardPadding),
        verticalArrangement = Arrangement.spacedBy(DlaFlowDimensions.inlineGap),
    ) {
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

@Composable
private fun MobileUpdateProgress(colors: DlaFlowComposeColors, progress: Int) {
    val bounded = progress.coerceIn(0, 100)
    val barShape = RoundedCornerShape(DlaFlowDimensions.pillRadius)

    Column(verticalArrangement = Arrangement.spacedBy(DlaFlowDimensions.inlineGap)) {
        Text(
            text = stringResource(R.string.settings_update_progress, bounded),
            color = colors.primary,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
        )
        Box(
            modifier = Modifier.fillMaxWidth()
                .height(7.dp)
                .progressSemantics(bounded.toFloat(), 0f..100f)
                .clip(barShape)
                .background(colors.primarySoft),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(bounded / 100f)
                    .height(7.dp)
                    .background(colors.primary, barShape),
            )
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
