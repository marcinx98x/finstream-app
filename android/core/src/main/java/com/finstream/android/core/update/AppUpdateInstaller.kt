package com.finstream.android.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

sealed class AppUpdateInstallResult {
    data object Launched : AppUpdateInstallResult()
    data object PermissionRequired : AppUpdateInstallResult()
}

class AppUpdateInstaller(
    private val config: AppUpdateConfig,
) {
    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun install(context: Context, apkPath: String): AppUpdateInstallResult {
        if (!canInstallPackages(context)) {
            openUnknownSourcesSettings(context)
            return AppUpdateInstallResult.PermissionRequired
        }
        val apkFile = File(apkPath)
        require(apkFile.isFile) { "APK missing: $apkPath" }
        val uri = FileProvider.getUriForFile(context, config.fileProviderAuthority, apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return AppUpdateInstallResult.Launched
    }
}
