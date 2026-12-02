package dev.skroot.warden.feature.module

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

/**
 * 市场目录与模块包下载。市场 JSON 与上游 SkrModMarketFetcher 使用同一个地址；
 * 下载的 zip 放 cacheDir/modules，安装交给 ModulePort，安装完即删。
 */
class ModuleRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    @Volatile
    private var activeConnection: HttpURLConnection? = null

    /** 取消进行中的模块下载：断开连接让阻塞读立即返回。 */
    fun cancelActiveDownload() {
        activeConnection?.disconnect()
    }

    suspend fun fetchMarket(): List<MarketModule> = withContext(Dispatchers.IO) {
        parseMarket(httpGet(MARKET_URL))
    }

    suspend fun download(
        item: MarketModule,
        onProgress: (bytesRead: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): File = withContext(Dispatchers.IO) {
        if (item.downloadUrl.isBlank()) throw IOException("模块未提供下载地址")
        val target = File(modulesDir(), "${sanitize(item.id)}_${sanitize(item.version)}.zip")
        val connection = open(item.downloadUrl)
        activeConnection = connection
        var completed = false
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            val total = connection.contentLengthLong
            onProgress(0L, total)
            var read = 0L
            var lastPercent = -1
            val buffer = ByteArray(16 * 1024)
            connection.inputStream.use { input ->
                target.outputStream().buffered().use { output ->
                    while (true) {
                        ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        output.write(buffer, 0, count)
                        read += count
                        if (total > 0) {
                            val percent = (read * 100 / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(read, total)
                            }
                        } else {
                            onProgress(read, 0L)
                        }
                    }
                }
            }
            completed = true
            onProgress(read, if (total > 0) total else read)
        } finally {
            if (activeConnection === connection) activeConnection = null
            connection.disconnect()
            if (!completed) target.delete()
        }
        if (target.length() == 0L) {
            target.delete()
            throw IOException("下载内容为空")
        }
        target
    }

    /** 本地 zip 通过 SAF 选择，复制到缓存目录后再交给 SDK（SDK 只接受文件路径）。 */
    suspend fun copyToCache(uri: Uri): File = withContext(Dispatchers.IO) {
        val target = File(modulesDir(), "local_${System.currentTimeMillis()}.zip")
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("无法读取所选文件")
        input.use { source ->
            target.outputStream().use { output -> source.copyTo(output) }
        }
        target
    }

    fun delete(file: File) {
        runCatching { file.delete() }
    }

    private fun modulesDir(): File = File(context.cacheDir, "modules").apply { mkdirs() }

    private fun httpGet(url: String): String {
        val connection = open(url)
        try {
            val code = connection.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            requestMethod = "GET"
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SKRootWarden/0.1")
        }

    private fun sanitize(value: String): String =
        value.replace(Regex("[\\\\/:*?\"<>|\\s]"), "_").ifBlank { "module" }

    private companion object {
        const val MARKET_URL =
            "https://abcz316.github.io/SKRoot-linuxKernelRoot/skroot_pro_app/module_market.json"
    }
}

internal fun parseMarket(json: String): List<MarketModule> {
    val root = JSONObject(json)
    val array = root.optJSONArray("module_list") ?: return emptyList()
    val items = ArrayList<MarketModule>(array.length())
    for (index in 0 until array.length()) {
        val item = array.optJSONObject(index) ?: continue
        if (item.optBoolean("ban", false)) continue
        val chnName = item.optString("chn_name", "")
        val engName = item.optString("eng_name", "")
        items += MarketModule(
            displayName = chnName.ifBlank { engName },
            englishName = engName,
            description = item.optString("desc", ""),
            version = item.optString("ver", ""),
            id = item.optString("id32", ""),
            author = item.optString("author", ""),
            updateDate = item.optString("update_date", ""),
            sourceUrl = item.optString("source_url", ""),
            downloadUrl = item.optString("download_url", ""),
            changelogUrl = item.optString("changelog_url", ""),
            installAlert = item.optString("download_chn_alert", "")
                .ifBlank { item.optString("download_eng_alert", "") },
        )
    }
    return items
}
