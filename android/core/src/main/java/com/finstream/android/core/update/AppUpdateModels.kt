package com.finstream.android.core.update

import kotlinx.serialization.Serializable

enum class AppUpdateChannel {
    Mobile,
    Tv,
}

data class AppUpdateConfig(
    val channel: AppUpdateChannel,
    val localVersionCode: Int,
    val localVersionName: String,
    val fileProviderAuthority: String,
    val manifestUrl: String = DEFAULT_MANIFEST_URL,
) {
    companion object {
        const val DEFAULT_MANIFEST_URL =
            "https://github.com/marcinx98x/finstream-app/releases/latest/download/latest.json"
    }
}

@Serializable
data class AppUpdateManifest(
    val mobile: AppUpdatePackageInfo? = null,
    val tv: AppUpdatePackageInfo? = null,
)

@Serializable
data class AppUpdatePackageInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val changelog: String = "",
)

sealed class AppUpdateUiStatus {
    data object Idle : AppUpdateUiStatus()
    data object Checking : AppUpdateUiStatus()
    data object UpToDate : AppUpdateUiStatus()
    data class Available(val info: AppUpdatePackageInfo) : AppUpdateUiStatus()
    data class Downloading(val info: AppUpdatePackageInfo, val progressPercent: Int) : AppUpdateUiStatus()
    data class ReadyToInstall(val info: AppUpdatePackageInfo, val apkPath: String) : AppUpdateUiStatus()
    data class PermissionNeeded(val info: AppUpdatePackageInfo, val apkPath: String) : AppUpdateUiStatus()
    data class Error(val message: String) : AppUpdateUiStatus()
}
