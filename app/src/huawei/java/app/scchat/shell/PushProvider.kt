package app.scchat.shell

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.huawei.agconnect.config.AGConnectServicesConfig
import com.huawei.hms.aaid.HmsInstanceId
import com.huawei.hms.push.HmsMessageService
import java.util.concurrent.Executors

object PushProvider {
    private val worker = Executors.newSingleThreadExecutor()
    fun refresh(context: Context, report: (String) -> Unit) {
        worker.execute {
            val result = runCatching {
                val appId = AGConnectServicesConfig.fromContext(context).getString("client/app_id")
                val token = HmsInstanceId.getInstance(context).getToken(appId, "HCM")
                if (token.isNullOrBlank()) "等待华为设备注册" else {
                    remember(context, token)
                    "已取得华为推送 token"
                }
            }.getOrElse { "华为注册失败（" + it.javaClass.simpleName + "）" }
            Handler(Looper.getMainLooper()).post { report(result) }
        }
    }
    fun remember(context: Context, token: String) {
        context.getSharedPreferences("push", Context.MODE_PRIVATE).edit().putString("token", token).apply()
        Handler(Looper.getMainLooper()).post { PushBinding.sync(context.applicationContext, WebConfig(context)) }
    }
}
class HuaweiTokenService : HmsMessageService() {
    override fun onNewToken(token: String) {
        if (token.isNotBlank()) PushProvider.remember(applicationContext, token)
    }
}
