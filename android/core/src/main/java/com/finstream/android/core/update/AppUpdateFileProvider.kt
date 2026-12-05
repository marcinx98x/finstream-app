package com.finstream.android.core.update

import androidx.core.content.FileProvider

/** Separate FileProvider so TV can keep the home-channel art provider alongside APK updates. */
class AppUpdateFileProvider : FileProvider()
