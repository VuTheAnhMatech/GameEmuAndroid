package com.vutheanh.gameemuandroid.utils

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.net.URI
import java.net.URISyntaxException

internal object UrlHelper {
    private val dialNumber = Regex("\\+?[0-9]+")
    private val urlScheme = Regex("^[a-z][a-z0-9+.-]*:", RegexOption.IGNORE_CASE)
    private val hostWithPort = Regex("^(?:localhost|(?:[a-z0-9-]+\\.)+[a-z0-9-]+\\.?):[0-9]+(?:[/?#]|$)", RegexOption.IGNORE_CASE)

    fun webUrl(value: String): URI? {
        val text = value.trim()
        val hasScheme = urlScheme.containsMatchIn(text) && !hostWithPort.containsMatchIn(text)
        val uri = try {
            URI(if (hasScheme) text else "https://$text")
        } catch (_: URISyntaxException) {
            return null
        }
        return uri.takeIf {
            !it.host.isNullOrEmpty() && (hasScheme || it.rawUserInfo == null) &&
                (it.scheme.equals("http", true) || it.scheme.equals("https", true))
        }
    }

    fun phoneUrl(value: String): URI? {
        val number = value.filterNot { it.isWhitespace() || it in "().-" }
        return if (dialNumber.matches(number)) URI.create("tel:$number") else null
    }

    fun openWeb(context: Context, value: String): Boolean {
        val url = webUrl(value) ?: return false
        return open(context, Intent(Intent.ACTION_VIEW, Uri.parse(url.toASCIIString())))
    }

    fun dial(context: Context, value: String): Boolean {
        val url = phoneUrl(value) ?: return false
        return open(context, Intent(Intent.ACTION_DIAL, Uri.parse(url.toASCIIString())))
    }

    fun sendEmail(context: Context, to: String, subject: String? = null, body: String? = null): Boolean {
        val address = to.trim()
        if (address.isEmpty() || address.any { it.isWhitespace() || it.isISOControl() }) return false
        val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", address, null)).apply {
            if (subject != null) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body != null) putExtra(Intent.EXTRA_TEXT, body)
        }
        return open(context, intent)
    }

    fun openCastSettings(context: Context): Boolean =
        open(context, Intent(Settings.ACTION_CAST_SETTINGS))

    fun openAppSettings(context: Context): Boolean = open(
        context,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    )

    /** Trang chọn ngôn ngữ riêng của app trong cài đặt hệ thống, chỉ có từ Android 13. */
    fun openAppLanguageSettings(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && open(
            context,
            Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null))
        )

    private fun open(context: Context, intent: Intent): Boolean {
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
