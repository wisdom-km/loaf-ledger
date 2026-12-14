package io.github.wisdomkm.loafledger.ui

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

fun exactAlarmsAllowed(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < 31) return true
    val alarm = context.getSystemService(AlarmManager::class.java)
    return alarm?.canScheduleExactAlarms() == true
}

fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT < 31) return
    context.startActivity(
        Intent(
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            Uri.parse("package:${context.packageName}"),
        ),
    )
}
