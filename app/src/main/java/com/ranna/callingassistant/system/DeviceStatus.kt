package com.ranna.callingassistant.system

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.app.role.RoleManager
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat

data class DeviceStatus(
    val hasCallPhone: Boolean = false,
    val hasReadPhoneState: Boolean = false,
    val hasReadCallLog: Boolean = false,
    val hasAnswerPhoneCalls: Boolean = false,
    val hasReadContacts: Boolean = false,
    val hasNotifications: Boolean = true,
    val isDefaultDialer: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = false,
) {
    val hasPhonePermissions: Boolean
        get() = hasCallPhone && hasReadPhoneState && hasReadCallLog && hasAnswerPhoneCalls

    /** Minimum required for automatic calling: call permission, phone state, and the default phone app role. */
    val canAutoCall: Boolean
        get() = hasCallPhone && hasReadPhoneState && isDefaultDialer

    val isFullySetUp: Boolean
        get() = hasPhonePermissions && isDefaultDialer && hasNotifications && isIgnoringBatteryOptimizations

    val missingCoreLabels: List<String>
        get() = buildList {
            if (!hasPhonePermissions) add("Phone permissions")
            if (!isDefaultDialer) add("Default phone app")
        }

    val missingRecommendedLabels: List<String>
        get() = buildList {
            if (!hasNotifications) add("Notifications")
            if (!isIgnoringBatteryOptimizations) add("Battery: Unrestricted")
        }
}

class DeviceStatusChecker(
    private val context: Context,
) {
    fun current(): DeviceStatus {
        val roleManager = context.getSystemService(RoleManager::class.java)
        val telecomManager = context.getSystemService(TelecomManager::class.java)
        val powerManager = context.getSystemService(PowerManager::class.java)

        val hasNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            granted(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }

        val holdsDialerRole = roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
        val defaultPackage = runCatching { telecomManager?.defaultDialerPackage }.getOrNull()
        val isDefaultDialer = holdsDialerRole && defaultPackage == context.packageName

        return DeviceStatus(
            hasCallPhone = granted(Manifest.permission.CALL_PHONE),
            hasReadPhoneState = granted(Manifest.permission.READ_PHONE_STATE),
            hasReadCallLog = granted(Manifest.permission.READ_CALL_LOG),
            hasAnswerPhoneCalls = granted(Manifest.permission.ANSWER_PHONE_CALLS),
            hasReadContacts = granted(Manifest.permission.READ_CONTACTS),
            hasNotifications = hasNotifications,
            isDefaultDialer = isDefaultDialer,
            isIgnoringBatteryOptimizations = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true,
        )
    }

    fun isReadyToAutoCall(): Boolean = current().canAutoCall

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
