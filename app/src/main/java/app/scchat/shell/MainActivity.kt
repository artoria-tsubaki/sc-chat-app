package app.scchat.shell

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Menu
import android.view.MenuItem
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var config: WebConfig
    private lateinit var web: WebView
    private val notifications by lazy { requireNotNull(getSystemService(NotificationManager::class.java)) }
    private val timer = Handler(Looper.getMainLooper())
    private val sync = object : Runnable {
        override fun run() {
            PushBinding.sync(applicationContext, config)
            timer.postDelayed(this, 15_000)
        }
    }
    private var status = "尚未请求推送注册"
    private var testAfterGrant = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        config = WebConfig(this)
        web = WebView(this)
        notifications.createNotificationChannels(listOf(
            NotificationChannel("reach_out", "搭话", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel("moments", "朋友圈", NotificationManager.IMPORTANCE_DEFAULT)
        ))
        web.settings.apply {
            javaScriptEnabled = config.javascript
            domStorageEnabled = config.domStorage
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (config.internal(request.url)) return false
                if (request.isForMainFrame && request.hasGesture() && config.externalLinks &&
                    request.url.scheme in listOf("https", "http")) {
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                }
                return true
            }
            override fun onPageFinished(view: WebView, url: String) {
                PushBinding.sync(applicationContext, config)
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) message("网页加载失败，可以从菜单重新加载")
            }
        }
        testAfterGrant = state?.getBoolean("testAfterGrant") ?: false
        val page = config.destination(intent.data)
        if (page == null) {
            setContentView(TextView(this).apply {
                gravity = android.view.Gravity.CENTER
                text = "可从右上角菜单发送测试通知。\n配置 webview.xml 的 site_origin 后即可访问站点。"
            })
        } else {
            setContentView(web)
            if (state == null || web.restoreState(state) == null) web.loadUrl(page)
        }
        if (notifications.areNotificationsEnabled()) register()
    }

    override fun onResume() { super.onResume(); timer.post(sync) }
    override fun onPause() { timer.removeCallbacks(sync); super.onPause() }
    override fun onSaveInstanceState(out: Bundle) {
        web.saveState(out)
        out.putBoolean("testAfterGrant", testAfterGrant)
        super.onSaveInstanceState(out)
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        config.destination(intent.data)?.let { web.loadUrl(it) }
    }
    override fun onDestroy() { web.destroy(); super.onDestroy() }
    @Deprecated("System back callback for WebView history")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        listOf("开启通知", "发送本机测试通知", "推送注册状态", "重新加载").forEachIndexed { i, label ->
            menu.add(0, i + 1, i, label)
        }
        return true
    }
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            1 -> enable(false)
            2 -> enable(true)
            3 -> {
                val token = getSharedPreferences("push", MODE_PRIVATE).getString("token", null)
                val dialog = AlertDialog.Builder(this).setTitle("推送注册状态")
                    .setMessage(listOf(status, PushBinding.status).filter { it.isNotEmpty() }.joinToString("\n"))
                    .setNegativeButton("关闭", null)
                if (token != null) dialog.setPositiveButton("复制测试设备 token") { _, _ ->
                    requireNotNull(getSystemService(ClipboardManager::class.java))
                        .setPrimaryClip(ClipData.newPlainText("华为测试设备", token))
                }
                dialog.show()
            }
            4 -> web.reload()
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }
    private fun enable(test: Boolean) {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
            testAfterGrant = test
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        } else if (!notifications.areNotificationsEnabled()) {
            notificationSettings()
        } else {
            register()
            if (test) sample() else message("已开启通知")
        }
    }
    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (code != 1) return
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            register()
            if (testAfterGrant) sample()
        } else {
            AlertDialog.Builder(this).setMessage("系统通知权限尚未开启，可继续使用网页。")
                .setNegativeButton("关闭", null).setPositiveButton("通知设置") { _, _ -> notificationSettings() }.show()
        }
        testAfterGrant = false
    }
    private fun notificationSettings() {
        startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
    }
    private fun register() = PushProvider.refresh(applicationContext) { status = it }
    private fun sample() {
        if (notifications.getNotificationChannel("reach_out").importance == NotificationManager.IMPORTANCE_NONE) {
            notificationSettings()
            return
        }
        val back = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        notifications.notify(1, Notification.Builder(this, "reach_out")
            .setSmallIcon(R.drawable.ic_notice).setContentTitle("SC Chat 测试通知")
            .setContentText("点此返回应用").setContentIntent(back).setAutoCancel(true).build())
    }
    private fun message(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
}
