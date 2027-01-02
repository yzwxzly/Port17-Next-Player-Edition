package port17.workshop

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import okhttp3.Request
import top.apricityx.workshop.steam.protocol.SteamDirectoryClient
import top.apricityx.workshop.steam.protocol.OkHttpSteamCmSession
import top.apricityx.workshop.steam.protocol.SteamAccountSession
import top.apricityx.workshop.steam.protocol.SteamAuthSessionDetails
import top.apricityx.workshop.steam.protocol.SteamAuthenticationClient
import top.apricityx.workshop.steam.protocol.SteamCredentialAuthSession
import top.apricityx.workshop.steam.protocol.SteamGuardChallengeType
import top.apricityx.workshop.steam.protocol.newDefaultOkHttpClient
import top.apricityx.workshop.workshop.*
import java.io.File
import java.net.URLEncoder

interface WsCallback {
    fun onState(state: String)
    fun onProgress(written: Long, total: Long)
    fun onLog(line: String)
    fun onDone(ok: Boolean, message: String)
}

object Bridge {
    private var proxyHost: String? = null
    private var proxyPort: Int = 0

    @JvmStatic
    fun setProxy(host: String, port: Int) {
        proxyHost = if (host.isNullOrBlank()) null else host
        proxyPort = port
    }

    private var guardData: String? = null
    private var pendingAuth: SteamCredentialAuthSession? = null
    private var account: SteamAccountSession? = null

    @JvmStatic
    fun setAccount(name: String, steamId: Long, refreshToken: String, guard: String?) {
        guardData = if (guard.isNullOrBlank()) null else guard
        account = if (refreshToken.isBlank()) null else SteamAccountSession(accountName = name, steamId = steamId, refreshToken = refreshToken)
    }

    @JvmStatic
    fun getGuardData(): String = guardData ?: ""

    @JvmStatic
    fun logout() {
        try {
            pendingAuth?.close()
        } catch (_: Throwable) {
        }
        pendingAuth = null
        account = null
    }

    @JvmStatic
    fun isLoggedIn(): Boolean = account != null

    @JvmStatic
    fun loginBegin(user: String, pass: String): String {
        return try {
            val c = client()
            val dir = SteamDirectoryClient(c)
            val auth = SteamAuthenticationClient(dir) { OkHttpSteamCmSession(c) }
            val sess = runBlocking {
                auth.beginAuthSession(SteamAuthSessionDetails(username = user, password = pass, guardData = guardData, deviceFriendlyName = "Port17 Next"))
            }
            pendingAuth = sess
            "OK:" + sess.challenges.joinToString(",") { it.type.name }
        } catch (e: Throwable) {
            "ERR:" + (e.message ?: e.javaClass.simpleName)
        }
    }

    @JvmStatic
    fun loginSubmitGuard(code: String): String {
        return try {
            val s = pendingAuth ?: return "ERR:请先点登录"
            val ch = s.challenges.firstOrNull { it.type == SteamGuardChallengeType.EmailCode || it.type == SteamGuardChallengeType.DeviceCode }
            if (ch == null) return "ERR:这个账号不需要输入验证码（可能要在手机上确认）"
            runBlocking { s.submitGuardCode(ch.type, code) }
            "OK:已提交验证码"
        } catch (e: Throwable) {
            "ERR:" + (e.message ?: e.javaClass.simpleName)
        }
    }

    @JvmStatic
    fun loginPoll(): String {
        return try {
            val s = pendingAuth ?: return "ERR:请先点登录"
            val r = runBlocking { s.pollStatus() } ?: return "WAIT"
            try {
                s.close()
            } catch (_: Throwable) {
            }
            pendingAuth = null
            guardData = r.newGuardData ?: guardData
            account = SteamAccountSession(accountName = r.accountName, steamId = r.steamId, refreshToken = r.refreshToken)
            "OK:" + r.accountName + "\t" + r.steamId + "\t" + r.refreshToken
        } catch (e: Throwable) {
            "ERR:" + (e.message ?: e.javaClass.simpleName)
        }
    }

    private fun client(): OkHttpClient {
        val c = newDefaultOkHttpClient()
        val h = proxyHost
        return if (h != null && proxyPort > 0) {
            c.newBuilder().proxy(java.net.Proxy(java.net.Proxy.Type.HTTP, java.net.InetSocketAddress(h, proxyPort))).build()
        } else c
    }

    @JvmStatic
    fun details(appId: Long, id: Long): String {
        return try {
            val client = client()
            val resolver = PublishedFileResolver(client)
            val r = runBlocking { resolver.resolve(appId.toUInt(), id.toULong()) }
            r.metadataJson
        } catch (e: Throwable) {
            "ERR:" + (e.message ?: e.javaClass.simpleName)
        }
    }

    @JvmStatic
    fun download(appId: Long, id: Long, outDir: String, cb: WsCallback) {
        try {
            val client = client()
            val resolver = PublishedFileResolver(client)
            val direct = DirectWorkshopDownloader(client)
            val dir = SteamDirectoryClient(client)
            val ugc = UgcWorkshopDownloader(client, dir, sessionConnector = { session, servers ->
                val a = account
                if (a != null) session.connectWithRefreshToken(servers, a) else session.connectAnonymous(servers)
            })
            val engine = WorkshopDownloadEngine(resolver, direct, ugc)
            val req = WorkshopDownloadRequest(appId.toUInt(), id.toULong(), File(outDir))
            runBlocking {
                engine.download(req).collect { ev ->
                    when (ev) {
                        is DownloadEvent.StateChanged -> cb.onState(ev.state.name)
                        is DownloadEvent.LogAppended -> cb.onLog(ev.line)
                        is DownloadEvent.Progress -> cb.onProgress(ev.writtenBytes, ev.totalBytes ?: -1L)
                        is DownloadEvent.FileCompleted -> cb.onLog("file: " + ev.file.relativePath)
                        is DownloadEvent.Completed -> cb.onDone(true, "完成 " + ev.files.size + " 个文件")
                        is DownloadEvent.Failed -> cb.onDone(false, ev.message)
                    }
                }
            }
        } catch (e: Throwable) {
            try { cb.onDone(false, e.message ?: e.javaClass.simpleName) } catch (_: Throwable) {}
        }
    }

    @JvmStatic
    fun fetchImage(url: String): ByteArray? {
        return try {
            val req = okhttp3.Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
            client().newCall(req).execute().use { it.body?.bytes() }
        } catch (e: Throwable) {
            null
        }
    }

    @JvmStatic
    fun detailsBatch(appId: Long, ids: LongArray): String {
        return try {
            val client = client()
            val form = okhttp3.FormBody.Builder().add("itemcount", ids.size.toString())
            for ((i, id) in ids.withIndex()) form.add("publishedfileids[" + i + "]", id.toString())
            val req = okhttp3.Request.Builder()
                .url("https://api.steampowered.com/ISteamRemoteStorage/GetPublishedFileDetails/v1/")
                .post(form.build()).build()
            val body = client.newCall(req).execute().use { it.body?.string().orEmpty() }
            val root = Json.parseToJsonElement(body).jsonObject
            val arr = root["response"]?.jsonObject?.get("publishedfiledetails")?.jsonArray ?: return "ERR:no response"
            val out = StringBuilder()
            for (el in arr) {
                val o = el.jsonObject
                val id = o["publishedfileid"]?.jsonPrimitive?.content ?: continue
                val title = (o["title"]?.jsonPrimitive?.content ?: "").replace('\t', ' ').replace('\n', ' ')
                val tu = o["time_updated"]?.jsonPrimitive?.longOrNull ?: 0L
                val sz = o["file_size"]?.jsonPrimitive?.longOrNull ?: 0L
                val hc = o["hcontent_file"]?.jsonPrimitive?.longOrNull ?: 0L
                val pv = (o["preview_url"]?.jsonPrimitive?.contentOrNull ?: "").replace('\t', ' ')
                val sd = (o["description"]?.jsonPrimitive?.contentOrNull ?: "").replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').take(4000)
                val tagsArr = o["tags"]?.jsonArray
                val tg = if (tagsArr == null) "" else tagsArr.joinToString(",") { it.jsonObject["tag"]?.jsonPrimitive?.contentOrNull ?: "" }
                out.append(id).append('\t').append(title).append('\t').append(tu).append('\t').append(sz).append('\t').append(hc).append('\t').append(pv).append('\t').append(sd).append('\t').append(tg).append('\n')
            }
            out.toString()
        } catch (e: Throwable) {
            "ERR:" + (e.message ?: e.javaClass.simpleName)
        }
    }

    @JvmStatic
    fun search(appId: Long, query: String, page: Int, sort: String, days: Int): String {
        return try {
            val client = client()
            val s = if (sort == "textsearch" || sort.isEmpty()) "trend" else sort
            var url = "https://steamcommunity.com/workshop/browse/?appid=" + appId +
                (if (query.isEmpty()) "" else "&searchtext=" + URLEncoder.encode(query, "UTF-8")) +
                "&childpublishedfileid=0&browsesort=" + s + "&section=readytouseitems&actualsort=" + s + "&p=" + page +
                "&l=schinese&numperpage=30"
            if (days > 0 && s == "trend") url += "&days=" + days
            val req = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
            val html = client.newCall(req).execute().use { it.body?.string().orEmpty() }
            parseSearch(html)
        } catch (e: Throwable) {
            "ERR:" + (e.message ?: e.javaClass.simpleName)
        }
    }

    private fun parseSearch(html: String): String {
        val out = StringBuilder()
        val idRe = Regex("""\\?"publishedfileid\\?":\\?"(\d+)\\?"""")
        val titleRe = Regex("""\\?"title\\?":\\?"([^"\\]*)""")
        val seen = HashSet<String>()
        var pos = 0
        while (true) {
            val m = idRe.find(html, pos) ?: break
            val id = m.groupValues[1]
            pos = m.range.last + 1
            if (!seen.add(id)) continue
            val end = minOf(html.length, m.range.last + 1 + 1500)
            val window = html.substring(m.range.last + 1, end)
            val title = titleRe.find(window)?.groupValues?.get(1) ?: ""
            out.append(id).append('\t').append(unescape(title)).append('\n')
        }
        return out.toString()
    }

    private fun unescape(s: String): String =
        s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")
}
