package dev.carloslira.cheguei.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.carloslira.cheguei.R
import dev.carloslira.cheguei.ui.home.UpdatePhase
import dev.carloslira.cheguei.ui.home.UpdateUiErrorReason
import dev.carloslira.cheguei.ui.home.UpdateUiState
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun UpdateDialog(
    state: UpdateUiState,
    onDismiss: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenUnknownAppSources: () -> Unit,
    onInstallNow: () -> Unit,
) {
    val phase = state.phase
    val canDismiss = phase !is UpdatePhase.Downloading && phase !is UpdatePhase.Verifying

    AlertDialog(
        onDismissRequest = { if (canDismiss) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.update_dialog_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val normalizedVersion = state.currentVersionName.removePrefix("v")
                if (normalizedVersion.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.update_dialog_current_version, normalizedVersion),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                val lastCheckText = if (state.lastCheckEpochMs > 0L) {
                    DateFormat.getDateTimeInstance(
                        DateFormat.SHORT,
                        DateFormat.SHORT,
                        Locale.getDefault(),
                    ).format(Date(state.lastCheckEpochMs))
                } else {
                    stringResource(R.string.update_dialog_last_check_never)
                }
                Text(
                    text = stringResource(R.string.update_dialog_last_check, lastCheckText),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(4.dp))

                when (phase) {
                    UpdatePhase.Idle -> Unit

                    UpdatePhase.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = stringResource(R.string.update_dialog_checking),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    UpdatePhase.UpToDate -> {
                        Text(
                            text = stringResource(R.string.update_dialog_up_to_date),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    is UpdatePhase.Available -> {
                        Text(
                            text = stringResource(
                                R.string.update_dialog_available_title,
                                phase.release.tagName,
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (phase.release.releaseNotes.isNotBlank()) {
                            Text(
                                text = phase.release.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    is UpdatePhase.Downloading -> {
                        val progress = phase.progress
                        if (progress != null) {
                            val percent = (progress * 100f).roundToInt().coerceIn(0, 100)
                            Text(
                                text = stringResource(R.string.update_dialog_downloading, percent),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.update_dialog_downloading_indeterminate),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        if (phase.totalBytes > 0L) {
                            Text(
                                text = String.format(
                                    Locale.getDefault(),
                                    "%.1f / %.1f MB",
                                    phase.downloadedBytes / (1024f * 1024f),
                                    phase.totalBytes / (1024f * 1024f),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is UpdatePhase.Verifying -> {
                        Text(
                            text = stringResource(R.string.update_dialog_verifying),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    is UpdatePhase.AwaitingInstallPermission -> {
                        Text(
                            text = stringResource(R.string.update_dialog_permission_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.update_dialog_permission_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    is UpdatePhase.ReadyToInstall -> {
                        Text(
                            text = stringResource(
                                R.string.update_dialog_available_title,
                                phase.release.tagName,
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    is UpdatePhase.Error -> {
                        val errorRes = when (phase.reason) {
                            UpdateUiErrorReason.NETWORK -> R.string.update_dialog_error_network
                            UpdateUiErrorReason.RATE_LIMITED -> R.string.update_dialog_error_rate_limited
                            UpdateUiErrorReason.NOT_FOUND -> R.string.update_dialog_error_not_found
                            UpdateUiErrorReason.INVALID_RESPONSE -> R.string.update_dialog_error_invalid_response
                            UpdateUiErrorReason.CHECKSUM_MISMATCH -> R.string.update_dialog_error_checksum
                        }
                        Text(
                            text = stringResource(errorRes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        dismissButton = {
            when (phase) {
                is UpdatePhase.Downloading,
                is UpdatePhase.Verifying,
                -> {
                    TextButton(onClick = onCancelDownload) {
                        Text(text = stringResource(R.string.update_dialog_cancel))
                    }
                }

                else -> {
                    TextButton(onClick = onDismiss) {
                        Text(text = stringResource(R.string.update_dialog_close))
                    }
                }
            }
        },
        confirmButton = {
            when (phase) {
                UpdatePhase.Idle,
                UpdatePhase.UpToDate,
                -> {
                    TextButton(onClick = onCheckForUpdates) {
                        Text(text = stringResource(R.string.update_dialog_check_button))
                    }
                }

                UpdatePhase.Checking -> {
                    TextButton(onClick = {}, enabled = false) {
                        Text(text = stringResource(R.string.update_dialog_check_button))
                    }
                }

                is UpdatePhase.Available -> {
                    TextButton(onClick = onStartDownload) {
                        Text(text = stringResource(R.string.update_dialog_download_install))
                    }
                }

                is UpdatePhase.Downloading,
                is UpdatePhase.Verifying,
                -> Unit

                is UpdatePhase.AwaitingInstallPermission -> {
                    TextButton(onClick = onOpenUnknownAppSources) {
                        Text(text = stringResource(R.string.update_dialog_permission_allow))
                    }
                }

                is UpdatePhase.ReadyToInstall -> {
                    TextButton(onClick = onInstallNow) {
                        Text(text = stringResource(R.string.update_dialog_install))
                    }
                }

                is UpdatePhase.Error -> {
                    val onRetry = if (phase.release != null) onStartDownload else onCheckForUpdates
                    TextButton(onClick = onRetry) {
                        Text(text = stringResource(R.string.update_dialog_retry))
                    }
                }
            }
        },
    )
}
