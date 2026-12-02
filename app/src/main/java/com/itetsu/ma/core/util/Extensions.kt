package com.itetsu.ma.core.util

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.itetsu.ma.R

@Composable fun currentLocale() = LocalConfiguration.current.locales[0]

@Composable
fun installedVersion(): String {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    return remember(context) {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
}

fun Context.notificationAllowed() = getSystemService(NotificationManager::class.java).areNotificationsEnabled()

fun Context.openSystemSetting(action: String, packageUri: Boolean = false) {
    val settingsIntent = Intent(action).apply {
        if (packageUri) data = Uri.fromParts("package", packageName, null)
        if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
    }
    try {
        startActivity(settingsIntent)
    } catch (_: android.content.ActivityNotFoundException) {
        android.widget.Toast.makeText(this, R.string.permissions_missing_title, android.widget.Toast.LENGTH_SHORT).show()
    }
}
