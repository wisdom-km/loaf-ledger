package io.github.wisdomkm.loafledger.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent

fun openXiaomiPermissions(context: Context) {
    val editor = Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", context.packageName)
    val withPage = Intent(editor).setClassName(
        "com.miui.securitycenter",
        "com.miui.permcenter.permissions.PermissionsEditorActivity",
    )
    if (startSettings(context, withPage)) return
    if (startSettings(context, editor)) return
    openAppDetails(context)
}

fun openXiaomiAutostart(context: Context) {
    val page = Intent().setComponent(
        ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
        ),
    )
    if (!startSettings(context, page)) openAppDetails(context)
}

fun openOppoBackground(context: Context) {
    val pages = listOf(
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
        ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
        ComponentName("com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"),
        ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
        ComponentName("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"),
        ComponentName("com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"),
    )
    for (page in pages) {
        if (startSettings(context, Intent().setComponent(page))) return
    }
    openAppDetails(context)
}
