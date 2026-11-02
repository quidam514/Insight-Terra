@file:Suppress("MagicNumber")

package com.vasyl.survivalai.feature.onboarding

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PermCameraMic
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vasyl.survivalai.core.ui.R as UiR
import com.vasyl.survivalai.core.ui.components.TerraNoiseOverlay
import com.vasyl.survivalai.core.ui.theme.AccentBlue
import com.vasyl.survivalai.core.ui.theme.AccentGold
import com.vasyl.survivalai.core.ui.theme.AccentPurple
import com.vasyl.survivalai.core.ui.theme.AccentRed
import com.vasyl.survivalai.core.ui.theme.AccentTeal
import com.vasyl.survivalai.core.ui.theme.TerraBorder
import com.vasyl.survivalai.core.ui.theme.TerraWarnDim
import com.vasyl.survivalai.core.ui.theme.TerraTextMuted
import com.vasyl.survivalai.core.ui.theme.TerraTextPrimary
import com.vasyl.survivalai.core.ui.theme.TerraTextSecondary
import kotlinx.coroutines.delay

private val OnboardingBg = Color(0xFF13161C)
private val OnboardingSurface = Color(0xFF181C25)
private val OnboardingSurfaceElevated = Color(0xFF1E2330)
private val OnboardingBorder = TerraBorder
private val OnboardingDivider = Color(0x0AFFFFFF)
private val AccentTealPressed = Color(0xFF00B07A)
private val AccentViolet = AccentPurple
private val AccentEmerald = AccentTeal
private val AccentGreen = AccentTeal
private val AccentAmber = Color(0xFFF5A623)
private val TextPrimary = Color(0xFFE8EDF2)
private val TextSecondary = TerraTextSecondary
private val TextMuted = TerraTextMuted
private val GhostRing = Color(0x0FFFFFFF)
private val ProgressTrack = Color(0x08FFFFFF)
private val MapChipBg = Color(0xFF0A2018)
private val BlueChipBg = Color(0xFF1A2340)
private val VioletChipBg = Color(0xFF1E1A40)
private val VioletReadyChipBg = Color(0xFF1A1030)
private val ReadyChipBg = Color(0xFF0D2020)
private val NeutralTierBadgeBg = AccentGold.copy(alpha = 0.12f)
private val LaunchDisabledBg = OnboardingSurfaceElevated
private val LaunchDisabledText = TextMuted
private val LogoRevealEasing = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)
internal val OnboardingLogoTopPadding = 12.dp
internal val OnboardingLogoMaxWidth = 260.dp
internal val ProgressDividerVerticalPadding = 8.dp

internal fun progressSummaryTextColor(): Color = TextPrimary

internal fun tierLabelTextColor(): Color = TextPrimary.copy(alpha = 0.7f)

internal fun tierValueTextColor(): Color = TextPrimary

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
    val completionRatio = completedCount.toFloat() / totalCount.toFloat()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF0D1420),
                        0.50f to Color(0xFF0A1210),
                        1.00f to Color(0xFF070A0E),
                    ),
                    center = Offset.Unspecified,
                ),
            ),
    ) {
        TerraNoiseOverlay()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            OnboardingMainContent(
                uiState = uiState,
                permissions = permissions,
                summaryState = summaryState,
                actions = actions,
                modifier = Modifier.weight(1f),
            )
            OnboardingFooter(
                completedCount = completedCount,
                totalCount = totalCount,
                completionRatio = completionRatio,
                allComplete = uiState.allRequiredComplete,
                onContinue = actions.onContinue,
            )
        }
    }
}

@Composable
private fun OnboardingMainContent(
    uiState: OnboardingUiState,
    permissions: OnboardingPermissionPanelState,
    summaryState: ProvisioningSummaryState,
    actions: OnboardingScreenActions,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 12.dp),
    ) {
        EntryReveal(delayMillis = 0, slide = false) {
            LogoHeader()
        }
        EntryReveal(delayMillis = 120, slide = true) {
            PermissionsCard(
                rows = permissions.rows,
                hasPrimaryPermissionAction = permissions.hasPrimaryPermissionAction,
                onGrantPermissions = actions.onGrantPermissions,
                onPermissionRowAction = actions.onPermissionRowAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }
        EntryReveal(delayMillis = 200, slide = true) {
            DeviceCapabilityCard(
                deviceInfo = uiState.deviceInfo,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            )
        }
        EntryReveal(delayMillis = 280, slide = true) {
            ProvisioningCard(
                downloads = uiState.downloads,
                summaryState = summaryState,
                onRetryItem = actions.onRetryItem,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun OnboardingFooter(
    completedCount: Int,
    totalCount: Int,
    completionRatio: Float,
    allComplete: Boolean,
    onContinue: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        EntryReveal(delayMillis = 380, slide = false) {
            ProgressSummary(
                completedCount = completedCount,
                totalCount = totalCount,
                ratio = completionRatio,
                allComplete = allComplete,
            )
        }
        EntryReveal(delayMillis = 380, slide = false) {
            ContinueButton(
                enabled = allComplete,
                onContinue = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 24.dp),
            )
        }
    }
}

@Composable
private fun EntryReveal(
    delayMillis: Int,
    slide: Boolean,
    content: @Composable () -> Unit,
) {
    var visible by remember(delayMillis) { mutableStateOf(false) }
    LaunchedEffect(delayMillis) {
        delay(delayMillis.toLong())
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = if (slide) 350 else 400, easing = FastOutSlowInEasing),
        label = "entry_alpha_$delayMillis",
    )
    val offsetY by animateDpAsState(
        targetValue = if (!slide || visible) 0.dp else 24.dp,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "entry_offset_$delayMillis",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(alpha)
            .padding(top = offsetY),
    ) {
        content()
    }
}

@Composable
private fun LogoHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = OnboardingLogoTopPadding, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(UiR.drawable.insight_terra_logo_header),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = OnboardingLogoMaxWidth),
        )
    }
}

@Composable
private fun PermissionsCard(
    rows: List<OnboardingPermissionRow>,
    hasPrimaryPermissionAction: Boolean,
    onGrantPermissions: () -> Unit,
    onPermissionRowAction: (OnboardingPermissionRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = OnboardingSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, OnboardingBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Permissions",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Allow what you need now. Optional items can wait.",
                        color = TextSecondary,
                        fontSize = 11.sp,
                    )
                }
                SetupButton(
                    text = "Grant permissions",
                    onClick = onGrantPermissions,
                    enabled = hasPrimaryPermissionAction,
                )
            }

            rows.forEachIndexed { index, row ->
                PermissionRow(
                    row = row,
                    onAction = { onPermissionRowAction(row) },
                )
                if (index != rows.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(OnboardingDivider),
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    row: OnboardingPermissionRow,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = iconForPermission(row.id),
            contentDescription = null,
            tint = when (row.status) {
                OnboardingPermissionStatus.Ready -> AccentTeal
                OnboardingPermissionStatus.NeedsSetup -> AccentAmber
                OnboardingPermissionStatus.Optional -> TextSecondary
            },
            modifier = Modifier.size(19.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = row.label,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = row.explanation,
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PermissionStatusPill(row.status)
        if (row.status != OnboardingPermissionStatus.Ready && row.runtimePermissions.isNotEmpty()) {
            TextButton(onClick = onAction) {
                Text(
                    text = if (row.shouldOpenSettings) "Open settings" else "Allow",
                    color = AccentTeal,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusPill(status: OnboardingPermissionStatus) {
    val (label, background, content) = when (status) {
        OnboardingPermissionStatus.Ready -> Triple("Ready", ReadyChipBg, AccentTeal)
        OnboardingPermissionStatus.NeedsSetup -> Triple("Needs setup", TerraWarnDim, AccentAmber)
        OnboardingPermissionStatus.Optional -> Triple("Optional", OnboardingSurfaceElevated, TextSecondary)
    }
    Surface(
        color = background,
        shape = RoundedCornerShape(99.dp),
        border = BorderStroke(1.dp, content.copy(alpha = 0.25f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Text(
            text = label,
            color = content,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun SetupButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
) {
    Surface(
        color = if (enabled) AccentTeal else OnboardingSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = if (enabled) OnboardingBg else TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

private fun iconForPermission(id: String) = when (id) {
    "location" -> Icons.Outlined.Place
    "camera" -> Icons.Outlined.PermCameraMic
    "notifications" -> Icons.Outlined.Notifications
    "nearby" -> Icons.Outlined.Memory
    else -> Icons.Outlined.Map
}

@Composable
private fun DeviceCapabilityCard(
    deviceInfo: DeviceInfo?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = OnboardingSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, OnboardingBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        if (deviceInfo == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Checking this device...",
                    color = TextSecondary,
                    fontSize = 12.sp,
                )
            }
        } else {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GaugeMetricCard(
                    value = formatGb(deviceInfo.availableRamGb),
                    label = "GB RAM",
                    progress = if (deviceInfo.totalRamGb > 0.0) {
                        (deviceInfo.availableRamGb / deviceInfo.totalRamGb).toFloat().coerceIn(0f, 1f)
                    } else {
                        0f
                    },
                    ringColor = AccentTeal,
                    modifier = Modifier.weight(1f),
                )
                GaugeMetricCard(
                    value = formatGb(deviceInfo.freeStorageGb),
                    label = "GB FREE",
                    progress = if (deviceInfo.totalStorageGb > 0.0) {
                        (deviceInfo.freeStorageGb / deviceInfo.totalStorageGb).toFloat().coerceIn(0f, 1f)
                    } else {
                        0f
                    },
                    ringColor = AccentBlue,
                    modifier = Modifier.weight(1f),
                )
                ThreadsMetricCard(
                    threadCount = deviceInfo.cpuCores,
                    modifier = Modifier.weight(1f),
                )
                TierMetricCard(
                    deviceInfo = deviceInfo,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun GaugeMetricCard(
    value: String,
    label: String,
    progress: Float,
    ringColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(88.dp),
        color = OnboardingSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            RingGauge(
                progress = progress,
                color = ringColor,
                modifier = Modifier.size(56.dp),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = value,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = label,
                    color = TextSecondary,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun RingGauge(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val animatedSweep = remember { Animatable(0f) }
    LaunchedEffect(progress) {
        animatedSweep.snapTo(0f)
        animatedSweep.animateTo(
            targetValue = progress.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 600, easing = LogoRevealEasing),
        )
    }
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = GhostRing,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            style = stroke,
        )
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * animatedSweep.value,
            useCenter = false,
            style = stroke,
        )
    }
}

@Composable
private fun ThreadsMetricCard(
    threadCount: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(88.dp),
        color = OnboardingSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                listOf(0.40f, 0.65f, 0.85f, 1f).forEach { ratio ->
                    Box(
                        modifier = Modifier
                            .width(5.dp)
                            .height((28.dp * ratio))
                            .clip(RoundedCornerShape(99.dp))
                            .background(AccentViolet),
                    )
                }
            }
            Text(
                text = threadCount.toString(),
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "CPU",
                color = TextMuted,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp,
            )
        }
    }
}

@Composable
private fun TierMetricCard(
    deviceInfo: DeviceInfo,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(88.dp),
        color = OnboardingSurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "FIT",
                color = tierLabelTextColor(),
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = "Ready",
                color = tierValueTextColor(),
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
            Surface(
                color = NeutralTierBadgeBg,
                shape = RoundedCornerShape(99.dp),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
            ) {
                Text(
                    text = deviceInfo.primaryAbi.ifBlank { "x86_64" },
                    color = AccentGreen,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Text(
                text = "On device",
                color = TextMuted,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun ProvisioningCard(
    downloads: List<ProvisioningItemUiModel>,
    summaryState: ProvisioningSummaryState,
    onRetryItem: (ProvisioningItemId) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = OnboardingSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, OnboardingBorder),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 8.dp),
        ) {
            ProvisioningHeader(
                downloads = downloads,
                summaryState = summaryState,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )

            downloads.forEachIndexed { index, item ->
                ProvisioningRow(
                    item = item,
                    onRetryItem = onRetryItem,
                )
                if (index != downloads.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Color(0x08FFFFFF)),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProvisioningHeader(
    downloads: List<ProvisioningItemUiModel>,
    summaryState: ProvisioningSummaryState,
    modifier: Modifier = Modifier,
) {
    val failed = downloads.any { it.status == ProvisioningItemStatus.Failed }
    val isRunning = !failed && summaryState == ProvisioningSummaryState.Running
    val (label, color) = when {
        failed -> "Failed" to AccentRed
        summaryState == ProvisioningSummaryState.Complete -> "Complete" to AccentTeal
        else -> "In progress" to AccentAmber
    }
    val pulse = rememberInfiniteTransition(label = "status_pulse")
    val pulseAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "status_pulse_alpha",
    )

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Offline content",
                color = TextSecondary,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Medium,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(color)
                        .alpha(if (isRunning) pulseAlpha else 1f),
                )
                Text(
                    text = label,
                    color = color,
                    fontSize = 12.sp,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .height(1.dp)
                .background(OnboardingDivider),
        )
    }
}

@Composable
private fun ProvisioningRow(
    item: ProvisioningItemUiModel,
    onRetryItem: (ProvisioningItemId) -> Unit,
) {
    val accent = accentForItem(item.id)
    val label = titleForItem(item)
    val subtitle = subtitleForItem(item)
    val chip = chipForItem(item, accent)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clickable(enabled = item.retryAvailable) { onRetryItem(item.id) }
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(36.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent),
        )
        Icon(
            imageVector = iconForItem(item.id),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        StatusChip(chip = chip)
    }
}

@Composable
private fun StatusChip(chip: ProvisioningChipUi) {
    val pulse = rememberInfiniteTransition(label = "chip_shimmer_${chip.label}")
    val animatedBorderAlpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "chip_border_alpha_${chip.label}",
    )

    Surface(
        color = chip.background,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(
            1.dp,
            chip.border.copy(alpha = if (chip.pulsing) animatedBorderAlpha else 1f),
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Text(
            text = chip.label,
            color = chip.textColor,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun ProgressSummary(
    completedCount: Int,
    totalCount: Int,
    ratio: Float,
    allComplete: Boolean,
) {
    val animatedRatio by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "provisioning_ratio",
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = ProgressDividerVerticalPadding)
                .padding(horizontal = 16.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(ProgressTrack),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedRatio)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(AccentTeal),
            )
        }
        Text(
            text = if (allComplete) {
                "Setup complete"
            } else {
                "$completedCount of $totalCount components ready"
            },
            color = progressSummaryTextColor(),
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
@Suppress("LongMethod")
private fun ContinueButton(
    enabled: Boolean,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) 0.97f else 1f,
        animationSpec = tween(durationMillis = 80),
        label = "launch_scale",
    )
    val background = when {
        !enabled -> LaunchDisabledBg
        pressed -> AccentTealPressed
        else -> AccentTeal
    }
    val contentColor = if (enabled) OnboardingBg else LaunchDisabledText

    Surface(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(14.dp)),
        color = background,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                    enabled = enabled,
                    interactionSource = interaction,
                    indication = null,
                    onClick = onContinue,
                )
                .background(background),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.alpha(scale),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Continue",
                    color = contentColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .size(18.dp),
                )
            }
        }
    }
}

private data class ProvisioningChipUi(
    val label: String,
    val background: Color,
    val border: Color,
    val textColor: Color,
    val pulsing: Boolean = false,
)

private fun accentForItem(id: ProvisioningItemId): Color = when (id) {
    ProvisioningItemId.CoreAiModel -> AccentBlue
    ProvisioningItemId.VisionPack -> AccentViolet
    ProvisioningItemId.MapBoundaryOverlay -> AccentEmerald
}

private fun subtitleForItem(item: ProvisioningItemUiModel): String = when (item.status) {
    ProvisioningItemStatus.Deferred -> "Deferred"
    ProvisioningItemStatus.Skipped -> item.detailMessage ?: "Skipped"
    ProvisioningItemStatus.Complete -> item.detailMessage ?: "Ready"
    ProvisioningItemStatus.Failed -> item.detailMessage ?: "Retry available"
    ProvisioningItemStatus.Pending -> item.detailMessage ?: "Queued"
    ProvisioningItemStatus.Downloading -> item.detailMessage ?: "Preparing"
}

@Suppress("LongMethod", "CyclomaticComplexMethod")
private fun chipForItem(
    item: ProvisioningItemUiModel,
    accent: Color,
): ProvisioningChipUi = when (item.status) {
    ProvisioningItemStatus.Deferred -> when (item.id) {
        ProvisioningItemId.CoreAiModel -> ProvisioningChipUi(
            label = "Later",
            background = BlueChipBg,
            border = accent.copy(alpha = 0.25f),
            textColor = accent,
        )
        ProvisioningItemId.VisionPack -> ProvisioningChipUi(
            label = "Later",
            background = VioletChipBg,
            border = accent.copy(alpha = 0.25f),
            textColor = accent,
        )
        ProvisioningItemId.MapBoundaryOverlay -> ProvisioningChipUi(
            label = "Later",
            background = MapChipBg,
            border = accent.copy(alpha = 0.25f),
            textColor = accent,
        )
    }
    ProvisioningItemStatus.Downloading,
    ProvisioningItemStatus.Pending,
    -> ProvisioningChipUi(
        label = "${(item.progress.coerceIn(0f, 1f) * 100).toInt()}%",
        background = when (item.id) {
            ProvisioningItemId.CoreAiModel -> BlueChipBg
            ProvisioningItemId.VisionPack -> VioletChipBg
            ProvisioningItemId.MapBoundaryOverlay -> MapChipBg
        },
        border = accent.copy(alpha = 0.40f),
        textColor = accent,
        pulsing = true,
    )
    ProvisioningItemStatus.Complete -> ProvisioningChipUi(
            label = "Ready",
        background = when (item.id) {
            ProvisioningItemId.CoreAiModel -> ReadyChipBg
            ProvisioningItemId.VisionPack -> VioletReadyChipBg
            ProvisioningItemId.MapBoundaryOverlay -> MapChipBg
        },
        border = if (item.id == ProvisioningItemId.MapBoundaryOverlay) {
            accent.copy(alpha = 0.25f)
        } else {
            AccentTeal.copy(alpha = 0.25f)
        },
        textColor = when (item.id) {
            ProvisioningItemId.MapBoundaryOverlay -> accent
            else -> if (item.id == ProvisioningItemId.VisionPack) accent else AccentTeal
        },
    )
    ProvisioningItemStatus.Skipped -> ProvisioningChipUi(
        label = "Skipped",
        background = OnboardingSurfaceElevated,
        border = OnboardingBorder,
        textColor = TextSecondary,
    )
    ProvisioningItemStatus.Failed -> ProvisioningChipUi(
        label = "Retry",
        background = Color(0xFF241418),
        border = AccentRed.copy(alpha = 0.25f),
        textColor = AccentRed,
    )
}

private fun iconForItem(id: ProvisioningItemId) = when (id) {
    ProvisioningItemId.CoreAiModel -> Icons.Outlined.SmartToy
    ProvisioningItemId.VisionPack -> Icons.Outlined.Visibility
    ProvisioningItemId.MapBoundaryOverlay -> Icons.Outlined.Map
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
