package com.vasyl.survivalai.feature.onboarding

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vasyl.survivalai.core.ui.R as UiR
import com.vasyl.survivalai.core.ui.components.AppBadge
import com.vasyl.survivalai.core.ui.components.AppBadgeTone
import com.vasyl.survivalai.core.ui.components.AppButton
import com.vasyl.survivalai.core.ui.components.AppButtonStyle
import com.vasyl.survivalai.core.ui.components.AppRow
import com.vasyl.survivalai.core.ui.components.AppSection
import com.vasyl.survivalai.core.ui.theme.AppAccent
import com.vasyl.survivalai.core.ui.theme.AppBackground
import com.vasyl.survivalai.core.ui.theme.AppBorder
import com.vasyl.survivalai.core.ui.theme.AppText
import com.vasyl.survivalai.core.ui.theme.AppTextSecondary

internal val OnboardingLogoTopPadding = 12.dp
internal val OnboardingLogoMaxWidth = 260.dp
private val OnboardingContentMaxWidth = 720.dp
private const val PERCENT = 100

internal fun progressSummaryTextColor(): Color = AppText

data class OnboardingPermissionPanelState(
    val rows: List<OnboardingPermissionRow> = emptyList(),
    val hasPrimaryPermissionAction: Boolean = rows.hasPrimaryPermissionAction(),
)

data class OnboardingScreenActions(
    val onGrantPermissions: () -> Unit = {},
    val onPermissionRowAction: (OnboardingPermissionRow) -> Unit = {},
    val onRetryItem: (ProvisioningItemId) -> Unit,
    val onContinue: () -> Unit,
)

@Composable
fun OnboardingRoute(viewModel: OnboardingViewModel = hiltViewModel()) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val activity = context.findActivity()
    var permissionRefreshKey by remember { mutableIntStateOf(0) }
    var hasRequestedPermissions by rememberSaveable { mutableStateOf(false) }
    val permissionRows = rememberPermissionRows(
        refreshKey = permissionRefreshKey,
        hasRequestedPermissions = hasRequestedPermissions,
        context = context,
        activity = activity,
    )
    val primaryPermissionRequest = remember(permissionRows) {
        permissionRows.primaryRuntimePermissionRequest()
    }
    val permissionPanelState = remember(permissionRows) { OnboardingPermissionPanelState(permissionRows) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        hasRequestedPermissions = true
        permissionRefreshKey++
        viewModel.beginAll(force = true)
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionRefreshKey++
                viewModel.beginAll(force = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    OnboardingScreen(
        uiState = uiState,
        permissions = permissionPanelState,
        actions = OnboardingScreenActions(
            onGrantPermissions = {
                val request = primaryPermissionRequest
                if (request.isNotEmpty()) {
                    permissionLauncher.launch(request)
                } else if (permissionPanelState.hasPrimaryPermissionAction) {
                    context.openAppPermissionSettings()
                }
            },
            onPermissionRowAction = { row ->
                when {
                    row.shouldOpenSettings -> context.openAppPermissionSettings()
                    row.runtimePermissions.isNotEmpty() -> {
                        permissionLauncher.launch(row.runtimePermissions.toTypedArray())
                    }
                }
            },
            onRetryItem = viewModel::retryProvisioningItem,
            onContinue = viewModel::onContinue,
        ),
    )
}

@Composable
private fun rememberPermissionRows(
    refreshKey: Int,
    hasRequestedPermissions: Boolean,
    context: Context,
    activity: Activity?,
): List<OnboardingPermissionRow> =
    remember(refreshKey, hasRequestedPermissions, context, activity) {
        buildPermissionChecklist(
            sdkInt = Build.VERSION.SDK_INT,
            grantedPermissions = knownOnboardingRuntimePermissions().filterTo(mutableSetOf()) { permission ->
                ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
            },
            shouldShowRationale = knownOnboardingRuntimePermissions().filterTo(mutableSetOf()) { permission ->
                activity?.shouldShowRequestPermissionRationale(permission) == true
            },
            hasRequestedPermissions = hasRequestedPermissions,
        )
    }

@Composable
fun OnboardingScreen(
    uiState: OnboardingUiState,
    permissions: OnboardingPermissionPanelState = OnboardingPermissionPanelState(),
    actions: OnboardingScreenActions,
) {
    val summaryState = remember(uiState.downloads) { provisioningSummaryState(uiState.downloads) }
    val completedCount = remember(uiState.downloads) { completedProvisioningItemCount(uiState.downloads) }
    val totalCount = uiState.downloads.size.coerceAtLeast(1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppBackground)
            .statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = OnboardingContentMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LogoHeader()
            PermissionsSection(
                rows = permissions.rows,
                hasPrimaryPermissionAction = permissions.hasPrimaryPermissionAction,
                onGrantPermissions = actions.onGrantPermissions,
                onPermissionRowAction = actions.onPermissionRowAction,
            )
            DeviceSection(deviceInfo = uiState.deviceInfo)
            ProvisioningSection(
                downloads = uiState.downloads,
                summaryState = summaryState,
                onRetryItem = actions.onRetryItem,
            )
        }
        HorizontalDivider(color = AppBorder)
        OnboardingFooter(
            completedCount = completedCount,
            totalCount = totalCount,
            allComplete = uiState.allRequiredComplete,
            onContinue = actions.onContinue,
            modifier = Modifier
                .widthIn(max = OnboardingContentMaxWidth)
                .fillMaxWidth()
                .navigationBarsPadding(),
        )
    }
}

@Composable
private fun OnboardingFooter(
    completedCount: Int,
    totalCount: Int,
    allComplete: Boolean,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ratio = completedCount.toFloat() / totalCount.toFloat()
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp),
            color = AppAccent,
            trackColor = AppBorder,
            drawStopIndicator = {},
        )
        Text(
            text = if (allComplete) "Setup complete" else "$completedCount of $totalCount components ready",
            style = MaterialTheme.typography.bodyMedium,
            color = progressSummaryTextColor(),
        )
        AppButton(
            text = "Continue",
            onClick = onContinue,
            enabled = allComplete,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LogoHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = OnboardingLogoTopPadding),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(UiR.drawable.insight_terra_logo_wordmark),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = OnboardingLogoMaxWidth),
        )
    }
}

@Composable
private fun PermissionsSection(
    rows: List<OnboardingPermissionRow>,
    hasPrimaryPermissionAction: Boolean,
    onGrantPermissions: () -> Unit,
    onPermissionRowAction: (OnboardingPermissionRow) -> Unit,
) {
    AppSection(title = "Permissions") {
        Text(
            text = "Allow what you need now. Optional items can wait.",
            style = MaterialTheme.typography.bodyMedium,
            color = AppTextSecondary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
        )
        rows.forEach { row ->
            PermissionRow(row = row, onAction = { onPermissionRowAction(row) })
        }
        AppButton(
            text = "Grant permissions",
            onClick = onGrantPermissions,
            style = AppButtonStyle.Secondary,
            enabled = hasPrimaryPermissionAction,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        )
    }
}

@Composable
private fun PermissionRow(
    row: OnboardingPermissionRow,
    onAction: () -> Unit,
) {
    AppRow(
        title = row.label,
        summary = row.explanation,
        trailing = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppBadge(text = permissionStatusLabel(row.status), tone = permissionStatusTone(row.status))
                if (row.status != OnboardingPermissionStatus.Ready && row.runtimePermissions.isNotEmpty()) {
                    AppButton(
                        text = if (row.shouldOpenSettings) "Open settings" else "Allow",
                        onClick = onAction,
                        style = AppButtonStyle.Text,
                    )
                }
            }
        },
    )
}

private fun permissionStatusLabel(status: OnboardingPermissionStatus): String = when (status) {
    OnboardingPermissionStatus.Ready -> "Ready"
    OnboardingPermissionStatus.NeedsSetup -> "Needs setup"
    OnboardingPermissionStatus.Optional -> "Optional"
}

private fun permissionStatusTone(status: OnboardingPermissionStatus): AppBadgeTone = when (status) {
    OnboardingPermissionStatus.NeedsSetup -> AppBadgeTone.Warning
    else -> AppBadgeTone.Neutral
}

@Composable
private fun DeviceSection(deviceInfo: DeviceInfo?) {
    AppSection(title = "This device") {
        if (deviceInfo == null) {
            AppRow(title = "Checking this device...")
        } else {
            AppRow(
                title = "Memory",
                summary = "${formatGb(deviceInfo.availableRamGb)} of ${formatGb(deviceInfo.totalRamGb)} GB available",
            )
            AppRow(
                title = "Storage",
                summary = "${formatGb(deviceInfo.freeStorageGb)} of ${formatGb(deviceInfo.totalStorageGb)} GB free",
            )
            AppRow(
                title = "Processor",
                summary = "${deviceInfo.cpuCores} cores, ${deviceInfo.primaryAbi.ifBlank { "unknown" }}",
            )
        }
    }
}

@Composable
private fun ProvisioningSection(
    downloads: List<ProvisioningItemUiModel>,
    summaryState: ProvisioningSummaryState,
    onRetryItem: (ProvisioningItemId) -> Unit,
) {
    val failed = downloads.any { it.status == ProvisioningItemStatus.Failed }
    val (label, tone) = when {
        failed -> "Failed" to AppBadgeTone.Danger
        summaryState == ProvisioningSummaryState.Complete -> "Complete" to AppBadgeTone.Neutral
        else -> "In progress" to AppBadgeTone.Warning
    }
    AppSection(title = "Offline content") {
        AppRow(title = "Status", trailing = { AppBadge(text = label, tone = tone) })
        downloads.forEach { item ->
            val (chipLabel, chipTone) = chipForItem(item)
            AppRow(
                title = titleForItem(item),
                summary = subtitleForItem(item),
                trailing = {
                    if (item.status == ProvisioningItemStatus.Failed && item.retryAvailable) {
                        AppButton(
                            text = "Retry",
                            onClick = { onRetryItem(item.id) },
                            style = AppButtonStyle.Secondary,
                        )
                    } else {
                        AppBadge(text = chipLabel, tone = chipTone)
                    }
                },
            )
        }
    }
}

private fun subtitleForItem(item: ProvisioningItemUiModel): String = when (item.status) {
    ProvisioningItemStatus.Deferred -> "Deferred"
    ProvisioningItemStatus.Skipped -> item.detailMessage ?: "Skipped"
    ProvisioningItemStatus.Complete -> item.detailMessage ?: "Ready"
    ProvisioningItemStatus.Failed -> item.detailMessage ?: "Retry available"
    ProvisioningItemStatus.Pending -> item.detailMessage ?: "Queued"
    ProvisioningItemStatus.Downloading -> item.detailMessage ?: "Preparing"
}

private fun chipForItem(item: ProvisioningItemUiModel): Pair<String, AppBadgeTone> = when (item.status) {
    ProvisioningItemStatus.Deferred -> "Later" to AppBadgeTone.Neutral
    ProvisioningItemStatus.Downloading,
    ProvisioningItemStatus.Pending,
    -> "${(item.progress.coerceIn(0f, 1f) * PERCENT).toInt()}%" to AppBadgeTone.Neutral
    ProvisioningItemStatus.Complete -> "Ready" to AppBadgeTone.Neutral
    ProvisioningItemStatus.Skipped -> "Skipped" to AppBadgeTone.Neutral
    ProvisioningItemStatus.Failed -> "Failed" to AppBadgeTone.Danger
}

private fun titleForItem(item: ProvisioningItemUiModel): String = when (item.id) {
    ProvisioningItemId.CoreAiModel -> "Assistant"
    ProvisioningItemId.VisionPack -> "Image model"
    ProvisioningItemId.MapBoundaryOverlay -> item.title
}

private fun knownOnboardingRuntimePermissions(): List<String> = buildList {
    add(android.Manifest.permission.ACCESS_FINE_LOCATION)
    add(android.Manifest.permission.ACCESS_COARSE_LOCATION)
    add(android.Manifest.permission.CAMERA)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        add(android.Manifest.permission.BLUETOOTH_SCAN)
        add(android.Manifest.permission.BLUETOOTH_CONNECT)
        add(android.Manifest.permission.BLUETOOTH_ADVERTISE)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun Context.openAppPermissionSettings() {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}

private fun formatGb(value: Double): String = String.format(java.util.Locale.US, "%.1f", value)
