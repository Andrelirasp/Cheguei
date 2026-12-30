package dev.carloslira.cheguei.ui.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.carloslira.cheguei.BuildConfig
import dev.carloslira.cheguei.R
import dev.carloslira.cheguei.domain.geo.formatDistance
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.schedule.formatScheduleSummary
import dev.carloslira.cheguei.service.MonitoringNotificationHelper
import dev.carloslira.cheguei.ui.debug.DebugSimulatorSheet
import dev.carloslira.cheguei.ui.editor.AlarmEditorSheet
import dev.carloslira.cheguei.ui.permissions.MonitoringPermissionRationaleDialog
import dev.carloslira.cheguei.ui.permissions.areMonitoringPermissionsGranted
import dev.carloslira.cheguei.ui.permissions.hasMonitoringPermissions
import dev.carloslira.cheguei.ui.permissions.requiredMonitoringPermissions
import dev.carloslira.cheguei.ui.trigger.AlarmTriggerActivity
import dev.carloslira.cheguei.ui.update.ApkInstaller
import dev.carloslira.cheguei.ui.update.UpdateDialog

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var pendingEnableAlarmId by remember { mutableStateOf<Long?>(null) }
    var showPermissionRationale by remember { mutableStateOf(false) }
    var showDebugSheet by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val alarmId = pendingEnableAlarmId
        pendingEnableAlarmId = null
        if (alarmId != null && areMonitoringPermissionsGranted(context, grants)) {
            viewModel.onToggleAlarm(alarmId, true)
        }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionAndBatteryStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(uiState.triggeredAlarm) {
        val triggered = uiState.triggeredAlarm ?: return@LaunchedEffect
        val intent = Intent(context, AlarmTriggerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MonitoringNotificationHelper.EXTRA_ALARM_ID, triggered.alarmId)
            putExtra(MonitoringNotificationHelper.EXTRA_ALARM_LABEL, triggered.label)
            putExtra(MonitoringNotificationHelper.EXTRA_TRIGGER_MODE, triggered.triggerMode.name)
        }
        context.startActivity(intent)
    }

    LaunchedEffect(uiState.updateState.phase) {
        val ready = uiState.updateState.phase as? UpdatePhase.ReadyToInstall ?: return@LaunchedEffect
        ApkInstaller.launchApkInstaller(context, ready.apkFile)
        viewModel.onInstallLaunched()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = viewModel::onCreateAlarmClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.home_add_alarm_cd),
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (BuildConfig.DEBUG) {
                        AssistChip(
                            onClick = { showDebugSheet = true },
                            label = {
                                Text(
                                    text = stringResource(R.string.debug_simulator_chip),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.BugReport,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }

                    IconButton(onClick = viewModel::onOpenUpdateDialog) {
                        BadgedBox(
                            badge = {
                                if (uiState.updateState.hasAvailableUpdate) {
                                    Badge()
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = stringResource(R.string.update_icon_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (uiState.showFullScreenIntentBanner) {
                FullScreenIntentBanner(
                    onConfigureClick = { openFullScreenIntentSettings(context) },
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (uiState.showBatteryOptimizationBanner) {
                BatteryOptimizationBanner(
                    onConfigureClick = { openBatteryOptimizationSettings(context) },
                    onDismissClick = viewModel::onDismissBatteryBanner,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (uiState.updateState.showUpdateBanner) {
                val release = (uiState.updateState.phase as? UpdatePhase.Available)?.release
                if (release != null) {
                    UpdateAvailableBanner(
                        versionTag = release.tagName,
                        onUpdateClick = viewModel::onUpdateBannerClick,
                        onDismissClick = viewModel::onDismissUpdateBanner,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (uiState.alarms.isEmpty()) {
                EmptyAlarmsState(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                )
            } else {
                Text(
                    text = stringResource(R.string.home_section_alarms),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    items(
                        items = uiState.alarms,
                        key = { it.id },
                    ) { alarm ->
                        AlarmListItem(
                            alarm = alarm,
                            isWeakSignal = uiState.isWeakSignal,
                            isDeadReckoning = uiState.isDeadReckoning,
                            onClick = { viewModel.onEditAlarmClick(alarm.id) },
                            onToggle = { enabled ->
                                if (!enabled || hasMonitoringPermissions(context)) {
                                    viewModel.onToggleAlarm(alarm.id, enabled)
                                } else {
                                    pendingEnableAlarmId = alarm.id
                                    showPermissionRationale = true
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (showPermissionRationale) {
        MonitoringPermissionRationaleDialog(
            onContinue = {
                showPermissionRationale = false
                permissionLauncher.launch(requiredMonitoringPermissions())
            },
            onDismiss = {
                showPermissionRationale = false
                pendingEnableAlarmId = null
            },
        )
    }

    uiState.editorTarget?.let { target ->
        AlarmEditorSheet(
            target = target,
            onDismiss = viewModel::onDismissEditor,
        )
    }

    if (BuildConfig.DEBUG && showDebugSheet) {
        DebugSimulatorSheet(
            alarms = uiState.alarms,
            onDismiss = { showDebugSheet = false },
        )
    }

    if (uiState.updateState.isUpdateDialogOpen) {
        UpdateDialog(
            state = uiState.updateState,
            onDismiss = viewModel::onDismissUpdateDialog,
            onCheckForUpdates = viewModel::onCheckForUpdatesClick,
            onStartDownload = viewModel::onStartUpdateDownload,
            onCancelDownload = viewModel::onCancelUpdateDownload,
            onOpenUnknownAppSources = { ApkInstaller.openUnknownAppSourcesSettings(context) },
            onInstallNow = {
                val ready = uiState.updateState.phase as? UpdatePhase.ReadyToInstall
                if (ready != null) {
                    ApkInstaller.launchApkInstaller(context, ready.apkFile)
                    viewModel.onInstallLaunched()
                }
            },
        )
    }
}

@Composable
private fun UpdateAvailableBanner(
    versionTag: String,
    onUpdateClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.update_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.update_banner_body, versionTag),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismissClick) {
                    Text(text = stringResource(R.string.update_banner_dismiss))
                }
                FilledTonalButton(
                    onClick = onUpdateClick,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(text = stringResource(R.string.update_banner_action))
                }
            }
        }
    }
}

@Composable
private fun FullScreenIntentBanner(
    onConfigureClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.fsi_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.fsi_banner_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            FilledTonalButton(
                onClick = onConfigureClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(text = stringResource(R.string.fsi_banner_configure))
            }
        }
    }
}

@Composable
private fun BatteryOptimizationBanner(
    onConfigureClick: () -> Unit,
    onDismissClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.BatteryAlert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.battery_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismissClick,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.battery_banner_dismiss),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Text(
                text = stringResource(R.string.battery_banner_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp),
            )

            Spacer(modifier = Modifier.height(12.dp))

            FilledTonalButton(
                onClick = onConfigureClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(text = stringResource(R.string.battery_banner_configure))
            }
        }
    }
}

private fun openBatteryOptimizationSettings(context: Context) {
    val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    try {
        context.startActivity(batteryIntent)
    } catch (_: ActivityNotFoundException) {
        openAppDetailsSettings(context)
    }
}

private fun openFullScreenIntentSettings(context: Context) {
    val packageUri = Uri.fromParts("package", context.packageName, null)
    val fsiIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
    }
    try {
        context.startActivity(fsiIntent)
    } catch (_: ActivityNotFoundException) {
        openAppDetailsSettings(context)
    }
}

private fun openAppDetailsSettings(context: Context) {
    val detailsIntent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    )
    context.startActivity(detailsIntent)
}

@Composable
private fun AlarmListItem(
    alarm: LocationAlarm,
    isWeakSignal: Boolean,
    isDeadReckoning: Boolean,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (alarm.isEnabled) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val borderColor = if (alarm.isEnabled) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AlarmStatusDot(
                        isEnabled = alarm.isEnabled,
                        isWeakSignal = isWeakSignal || isDeadReckoning,
                    )
                    Text(
                        text = alarm.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (alarm.address.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = alarm.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (alarm.isEnabled && isDeadReckoning) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.home_monitoring_gps_lost),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.home_alarm_radius,
                        formatDistance(alarm.radiusMeters.toFloat()),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (alarm.scheduleEnabled) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatScheduleSummary(
                            daysMask = alarm.scheduleDaysMask,
                            startMinutes = alarm.scheduleStartMinutes,
                            endMinutes = alarm.scheduleEndMinutes,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Switch(
                checked = alarm.isEnabled,
                onCheckedChange = onToggle,
            )
        }
    }
}

@Composable
private fun EmptyAlarmsState(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.AddLocationAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.home_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.home_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AlarmStatusDot(
    isEnabled: Boolean,
    isWeakSignal: Boolean,
    modifier: Modifier = Modifier,
) {
    val dotColor = when {
        !isEnabled -> MaterialTheme.colorScheme.error
        isWeakSignal -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }

    if (isEnabled && !isWeakSignal) {
        val infiniteTransition = rememberInfiniteTransition(label = "alarmStatusPulse")
        val pulse by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "pulse",
        )
        Canvas(modifier = modifier.size(14.dp)) {
            val maxRadius = size.minDimension / 2f
            drawCircle(
                color = dotColor.copy(alpha = (1f - pulse) * 0.45f),
                radius = maxRadius * (0.45f + 0.55f * pulse),
            )
            drawCircle(
                color = dotColor,
                radius = maxRadius * 0.45f,
            )
        }
    } else {
        Canvas(modifier = modifier.size(14.dp)) {
            val maxRadius = size.minDimension / 2f
            drawCircle(
                color = dotColor,
                radius = maxRadius * 0.45f,
            )
        }
    }
}
