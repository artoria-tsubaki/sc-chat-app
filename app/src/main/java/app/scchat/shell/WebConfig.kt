package app.scchat.shell

import android.content.Context
import android.net.Uri
import java.net.URI

class WebConfig(context: Context) {
    private val res = context.resources
    private fun setting(id: Int) = res.getString(id).trim()
    val origin = setting(R.string.site_origin).trimEnd('/')
    val javascript = res.getBoolean(R.bool.web_javascript)
    val domStorage = res.getBoolean(R.bool.web_dom_storage)
    val externalLinks = res.getBoolean(R.bool.web_open_external_links)
    private val loginOrigins = res.getStringArray(R.array.web_login_origins).toSet()
    private val conversation = setting(R.string.conversation_path)
    private val moments = setting(R.string.moments_path)
    private val start = setting(R.string.home_path)

    init {
        for (site in loginOrigins + listOfNotNull(origin.takeIf { it.isNotEmpty() })) {
            val uri = URI(site)
            require(uri.scheme == "https" && uri.host != null && uri.userInfo == null &&
                uri.rawPath.isEmpty() && uri.rawFragment == null && uri.rawQuery == null) {
                "WebView 配置需要 HTTPS 来源地址"
            }
        }
        require("{characterId}" in conversation)
        for (path in listOf(start, moments, conversation.replace("{characterId}", "id"))) {
            require(path.startsWith("/") && !path.startsWith("//") && '\\' !in path && URI(path).host == null)
        }
    }

    fun internal(url: Uri): Boolean {
        val uri = runCatching { URI(url.toString()) }.getOrNull() ?: return false
        if (uri.scheme != "https" || uri.host == null || uri.userInfo != null) return false
        val site = "https://" + uri.rawAuthority
        return site == origin || site in loginOrigins
    }

    fun destination(link: Uri?): String? {
        if (origin.isEmpty()) return null
        val parts = link?.takeIf { it.scheme == "scchat" && it.authority == "notice" }?.pathSegments.orEmpty()
        val path = when {
            parts == listOf("moments") -> moments
            parts.size == 2 && parts[0] == "conversation" && parts[1].matches(Regex("[A-Za-z0-9_-]+")) ->
                conversation.replace("{characterId}", Uri.encode(parts[1]))
            else -> start
        }
        return origin + path
    }
}
