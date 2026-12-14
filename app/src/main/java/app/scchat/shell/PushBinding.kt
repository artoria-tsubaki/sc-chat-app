package app.scchat.shell

import android.content.Context
import android.webkit.CookieManager
import org.json.JSONObject
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

/** Serialize registrations so an old login cannot overwrite a subsequent login. */
object PushBinding {
    private val worker = Executors.newSingleThreadExecutor()
    private var lastBinding: Triple<String, String, String>? = null
    @Volatile var status: String = ""
        private set
    fun sync(context: Context, config: WebConfig) {
        if (config.origin.isEmpty()) return
        val endpoint = config.origin + "/api/android-push/device"
        val session = CookieManager.getInstance().getCookie(endpoint).orEmpty()
            .split(';').map { it.trim() }.firstOrNull { it.startsWith("eidolon_session=") }
        val prefs = context.getSharedPreferences("push", Context.MODE_PRIVATE)
        val token = prefs.getString("token", null)
        worker.execute {
            if (session == null || token.isNullOrEmpty()) {
                lastBinding = null
                status = if (token != null) "登录后会绑定此设备" else ""
                return@execute
            }
            val key = Triple(endpoint, session, token)
            if (key == lastBinding) return@execute
            val device = prefs.getString("device", null) ?: UUID.randomUUID().toString().also {
                prefs.edit().putString("device", it).commit()
            }
            val body = JSONObject().put("device", device).put("token", token).toString()
            runCatching {
                val connection = URL(endpoint).openConnection() as HttpsURLConnection
                try {
                    connection.requestMethod = "PUT"
                    connection.instanceFollowRedirects = false
                    connection.connectTimeout = 7000
                    connection.readTimeout = 7000
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.setRequestProperty("Cookie", session)
                    connection.setRequestProperty("Origin", config.origin)
                    connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                    val code = connection.responseCode
                    status = when (code) {
                        204 -> {
                            lastBinding = key
                            "已绑定当前账号"
                        }
                        401 -> "请重新登录"
                        428 -> "请先在站点完成隐私授权"
                        503 -> "服务端推送尚未就绪"
                        else -> "设备绑定失败（HTTP $code）"
                    }
                } finally {
                    connection.disconnect()
                }
            }.onFailure { status = "连接失败，应用打开时会重试" }
        }
    }
}
