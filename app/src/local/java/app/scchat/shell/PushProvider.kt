package app.scchat.shell
import android.content.Context

object PushProvider {
    fun refresh(context: Context, report: (String) -> Unit) = report("本机通知版")
}
