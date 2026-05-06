package com.vasyl.survivalai.feature.onboarding

import android.annotation.SuppressLint
import android.Manifest
import android.os.Build

enum class OnboardingPermissionStatus {
    Ready,
    NeedsSetup,
    Optional,
}

data class OnboardingPermissionRow(
    val id: String,
    val label: String,
    val explanation: String,
    val required: Boolean,
    val runtimePermissions: List<String>,
    val status: OnboardingPermissionStatus,
    val shouldOpenSettings: Boolean = false,
)

@SuppressLint("InlinedApi")
internal fun buildPermissionChecklist(
    sdkInt: Int,
    grantedPermissions: Set<String>,
    shouldShowRationale: Set<String>,
    hasRequestedPermissions: Boolean = false,
): List<OnboardingPermissionRow> {
    fun runtimeRow(
        id: String,
        label: String,
        explanation: String,
        required: Boolean,
        permissions: List<String>,
    ): OnboardingPermissionRow {
        val activePermissions = permissions.filter { permission -> permission.isNotBlank() }
        val ready = activePermissions.isNotEmpty() && if (id == "location") {
            activePermissions.any { it in grantedPermissions }
        } else {
            activePermissions.all { it in grantedPermissions }
        }
        val deniedAfterRequest = hasRequestedPermissions &&
            activePermissions.any { it !in grantedPermissions && it !in shouldShowRationale }
        return OnboardingPermissionRow(
            id = id,
            label = label,
            explanation = explanation,
            required = required,
            runtimePermissions = activePermissions,
            status = when {
                ready -> OnboardingPermissionStatus.Ready
                required -> OnboardingPermissionStatus.NeedsSetup
                else -> OnboardingPermissionStatus.Optional
            },
            shouldOpenSettings = deniedAfterRequest,
        )
    }

    return listOf(
        runtimeRow(
            id = "location",
            label = "Location",
            explanation = "Shows your position on the map and helps choose nearby offline content.",
            required = true,
            permissions = listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        ),
        runtimeRow(
            id = "camera",
            label = "Camera",
            explanation = "Lets you attach photos or scan codes when you choose to.",
            required = false,
            permissions = listOf(Manifest.permission.CAMERA),
        ),
        runtimeRow(
            id = "notifications",
            label = "Notifications",
            explanation = "Can alert you about nearby messages and long downloads.",
            required = false,
            permissions = if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
                listOf(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                emptyList()
            },
        ),
        runtimeRow(
            id = "nearby",
            label = "Nearby devices",
            explanation = "Allows Insight Mesh discovery when you use nearby messaging.",
            required = false,
            permissions = if (sdkInt >= Build.VERSION_CODES.S) {
                listOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                )
            } else {
                listOf(Manifest.permission.ACCESS_FINE_LOCATION)
            },
        ),
        OnboardingPermissionRow(
            id = "offline_content",
            label = "Offline content",
            explanation = "Downloads use app storage and do not need a separate permission.",
            required = false,
            runtimePermissions = emptyList(),
            status = OnboardingPermissionStatus.Ready,
        ),
    )
}

internal fun List<OnboardingPermissionRow>.runtimePermissionRequest(): Array<String> =
    flatMap { row ->
        if (row.status == OnboardingPermissionStatus.Ready || row.shouldOpenSettings) {
            emptyList()
        } else {
            row.runtimePermissions
        }
    }.distinct().toTypedArray()

internal fun List<OnboardingPermissionRow>.primaryRuntimePermissionRequest(): Array<String> =
    filter { row ->
        row.required && row.status != OnboardingPermissionStatus.Ready
    }.flatMap { row ->
        if (row.shouldOpenSettings) {
            emptyList()
        } else {
            row.runtimePermissions
        }
    }.distinct().toTypedArray()

internal fun List<OnboardingPermissionRow>.hasPrimaryPermissionAction(): Boolean = any { row ->
    row.required &&
        row.status != OnboardingPermissionStatus.Ready &&
        (row.runtimePermissions.isNotEmpty() || row.shouldOpenSettings)
}
