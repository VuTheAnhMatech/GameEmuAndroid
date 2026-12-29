package com.vutheanh.gameemuandroid.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.util.Log
import com.vutheanh.gameemuandroid.R
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import com.google.firebase.remoteconfig.FirebaseRemoteConfigValue
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "RemoteConfig"

/** Fetch khi mở app, nhận cập nhật realtime và đọc giá trị theo [RemoteConfigKey]. Đọc key ngay lúc cần để có giá trị mới nhất. */
internal class RemoteConfigService(private val context: Context) {
    // Chưa có google-services.json thì không có FirebaseApp: mọi key trả giá trị mặc định.
    private val config = if (FirebaseApp.getApps(context).isEmpty()) null else FirebaseRemoteConfig.getInstance()
    private var firstFetch: Task<*>? = null

    /** Chạy trên main thread sau lần fetch đầu (kể cả lỗi, để đẩy giá trị đã cache) và sau mỗi cập nhật realtime. */
    var onActivated: (() -> Unit)? = null

    fun start() {
        val config = config ?: return run { Log.w(TAG, "Firebase chưa cấu hình, dùng giá trị mặc định") }
        val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        // Debug fetch mỗi lần mở app; release giữ mặc định 12 giờ của Firebase, cập nhật nhanh nhờ realtime.
        val settings = remoteConfigSettings { if (debuggable) minimumFetchIntervalInSeconds = 0 }
        firstFetch = config.setConfigSettingsAsync(settings)
            .continueWithTask { config.setDefaultsAsync(R.xml.remote_config_defaults) }
            .continueWithTask { config.fetchAndActivate() }
            .addOnFailureListener { Log.w(TAG, "Fetch lỗi", it) }
            .addOnCompleteListener { onActivated?.invoke() }
        config.addOnConfigUpdateListener(object : ConfigUpdateListener {
            override fun onUpdate(configUpdate: ConfigUpdate) {
                config.activate().addOnSuccessListener { onActivated?.invoke() }
            }

            override fun onError(error: FirebaseRemoteConfigException) {
                Log.w(TAG, "Cập nhật realtime lỗi", error)
            }
        })
    }

    /**
     * Splash gọi trước khi đọc key: chờ nạp XML mặc định và fetch lần đầu xong.
     * Fetch lỗi hoặc quá [timeoutMs] thì đi tiếp với giá trị đang có. Gọi nhiều lần chỉ chờ một fetch.
     */
    suspend fun awaitFetch(timeoutMs: Long = 3_000) {
        val task = firstFetch ?: return
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { continuation -> task.addOnCompleteListener { continuation.resume(Unit) } }
        }
    }

    // Chưa fetch: lấy theo remote_config_defaults.xml. Không có trong XML, sai kiểu hoặc chưa cấu hình Firebase: false, 0, 0.0 hoặc "".
    fun boolean(key: RemoteConfigKey) = read(key) { asBoolean() } ?: false
    fun int(key: RemoteConfigKey) = read(key) { asLong().toInt() } ?: 0
    fun long(key: RemoteConfigKey) = read(key) { asLong() } ?: 0L
    fun double(key: RemoteConfigKey) = read(key) { asDouble() } ?: 0.0
    fun string(key: RemoteConfigKey) = read(key) { asString() }.orEmpty()

    // null khi Firebase chưa có key: SDK dùng file mặc định trong assets.
    fun json(key: RemoteConfigKey): String? = string(key).ifEmpty { null }

    private inline fun <T> read(key: RemoteConfigKey, parse: FirebaseRemoteConfigValue.() -> T): T? {
        val value = config?.getValue(key.name) ?: return null
        return try {
            value.parse()
        } catch (_: IllegalArgumentException) {
            Log.w(TAG, "${key.name} sai kiểu: ${value.asString()}")
            null
        }
    }
}
