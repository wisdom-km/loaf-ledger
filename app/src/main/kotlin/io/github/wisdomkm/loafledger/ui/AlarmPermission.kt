package io.github.wisdomkm.loafledger.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

fun exactAlarmsAllowed(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 31) return true
    val alarm = context.getSystemService(AlarmManager::class.java)
    return alarm?.canScheduleExactAlarms() == true
}

fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT < 31) return
    val opened = startSettings(
        context,
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
    )
    if (!opened) openAppDetails(context)
}

fun notificationsAllowed(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= 33) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) return false
    }
    val manager = context.getSystemService(NotificationManager::class.java) ?: return false
    return manager.areNotificationsEnabled()
}

fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= 26) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent("android.settings.APP_NOTIFICATION_SETTINGS")
            .putExtra("app_package", context.packageName)
            .putExtra("app_uid", context.applicationInfo.uid)
    }
    if (!startSettings(context, intent)) openAppDetails(context)
}

fun fullScreenIntentAllowed(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 34) return true
    val manager = context.getSystemService(NotificationManager::class.java) ?: return false
    return manager.canUseFullScreenIntent()
}

fun openFullScreenSettings(context: Context) {
    if (Build.VERSION.SDK_INT < 34) {
        openAppDetails(context)
        return
    }
    val opened = startSettings(
        context,
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")),
    )
    if (!opened) openAppDetails(context)
}

fun batteryUnrestricted(context: Context): Boolean {
    val power = context.getSystemService(PowerManager::class.java) ?: return false
    return power.isIgnoringBatteryOptimizations(context.packageName)
}

fun openBatterySettings(context: Context) {
    val packageUri = Uri.parse("package:${context.packageName}")
    if (startSettings(context, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri))) return
    if (startSettings(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) return
    openAppDetails(context)
}

fun openAppDetails(context: Context) {
    startSettings(
        context,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
    )
}

fun startSettings(context: Context, intent: Intent): Boolean {
    return runCatching { context.startActivity(intent) }.isSuccess
}
