package moe.shizuku.manager.adb

import android.Manifest.permission.WRITE_SECURE_SETTINGS
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import moe.shizuku.manager.utils.Logger.LOGGER

object AdbSettings {

    fun enableDebugging(context: Context) {
        putGlobalSettingIfChanged(context, Settings.Global.ADB_ENABLED, "1")
        putGlobalSettingIfChanged(context, "adb_allowed_connection_time", "0")
    }

    fun disableUsbDebugging(context: Context): Boolean {
        return putGlobalSettingIfChanged(context, Settings.Global.ADB_ENABLED, "0")
    }

    fun setWirelessDebuggingEnabled(context: Context, enabled: Boolean): Boolean {
        return putGlobalSettingIfChanged(context, "adb_wifi_enabled", if (enabled) "1" else "0")
    }

    private fun putGlobalSettingIfChanged(context: Context, name: String, value: String): Boolean {
        if (context.checkSelfPermission(WRITE_SECURE_SETTINGS) != PackageManager.PERMISSION_GRANTED) {
            return false
        }

        val cr = context.contentResolver
        try {
            val current = Settings.Global.getString(cr, name)
            if (current == value) {
                return true
            }
        } catch (_: Throwable) {
        }

        return try {
            // Android 17 QPR3+ and Android 18 require signature|privileged MANAGE_DEBUGGING
            // for ADB global settings even when WRITE_SECURE_SETTINGS is granted.
            Settings.Global.putString(cr, name, value)
        } catch (e: SecurityException) {
            LOGGER.w("Cannot change $name (MANAGE_DEBUGGING required); falling back to active debugging state", e)
            false
        }
    }
}
