package com.vutheanh.gameemuandroid.utils

import android.content.Context
import androidx.core.content.pm.PackageInfoCompat
import com.vutheanh.gameemuandroid.R

internal class AppInfo(context: Context) {
    val name: String = context.getString(R.string.app_name)
    val applicationId: String = context.packageName

    @Suppress("DEPRECATION")
    private val packageInfo = context.packageManager.getPackageInfo(applicationId, 0)

    val versionName: String = packageInfo.versionName.orEmpty()
    val versionCode: Long = PackageInfoCompat.getLongVersionCode(packageInfo)
    val versionAndBuild: String = if (versionName.isEmpty()) "$versionCode" else "$versionName ($versionCode)"
}
