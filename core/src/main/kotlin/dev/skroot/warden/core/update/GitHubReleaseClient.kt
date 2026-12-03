package dev.skroot.warden.core.update

import dev.skroot.warden.contract.model.UpdateInfo
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal object GitHubReleaseClient {

    private const val API = "https://api.github.com/repos/moxisuki/skroot-warden/releases/latest"
    private const val USER_AGENT = "SKRoot-Warden-Updater"

    fun fetchLatest(): UpdateInfo? {
        val connection = (URL(API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_NOT_FOUND) return null
            if (status !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException("GitHub 返回 HTTP $status${detail.takeIf { it.isNotBlank() }?.let { ": $it" }.orEmpty()}")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return parse(JSONObject(body))
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(json: JSONObject): UpdateInfo {
        val tag = json.optString("tag_name").ifBlank { json.optString("name") }
        val version = tag.trim().removePrefix("v")
        if (version.isBlank()) throw IllegalStateException("Release 缺少版本号")

        val assets = json.optJSONArray("assets") ?: JSONArray()
        var selected: JSONObject? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            if (name == "warden-release.apk") {
                selected = asset
                break
            }
            if (selected == null &&
                name.endsWith(".apk", ignoreCase = true) &&
                !name.contains("debug", ignoreCase = true)
            ) {
                selected = asset
            }
        }
        val asset = selected ?: throw IllegalStateException("Release 缺少 APK 资产")
        val url = asset.optString("browser_download_url")
        if (url.isBlank()) throw IllegalStateException("Release APK 缺少下载地址")
        val digest = asset.optString("digest").takeIf { it.startsWith("sha256:") }
            ?.removePrefix("sha256:")

        return UpdateInfo(
            versionName = version,
            tagName = tag,
            title = json.optString("name").ifBlank { tag },
            notes = json.optString("body").trim(),
            apkUrl = url,
            apkSize = asset.optLong("size", 0L),
            publishedAt = json.optString("published_at"),
            prerelease = json.optBoolean("prerelease", false),
            sha256 = digest,
        )
    }
}

internal fun isNewerVersion(candidate: String, current: String): Boolean {
    val remote = ParsedVersion.parse(candidate) ?: return candidate.trim() != current.trim()
    val local = ParsedVersion.parse(current) ?: return candidate.trim() != current.trim()
    return remote > local
}

internal data class ParsedVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val channel: Int,
    val channelNumber: Int,
) : Comparable<ParsedVersion> {
    override fun compareTo(other: ParsedVersion): Int {
        compareValues(major, other.major).takeIf { it != 0 }?.let { return it }
        compareValues(minor, other.minor).takeIf { it != 0 }?.let { return it }
        compareValues(patch, other.patch).takeIf { it != 0 }?.let { return it }
        compareValues(channel, other.channel).takeIf { it != 0 }?.let { return it }
        return compareValues(channelNumber, other.channelNumber)
    }

    companion object {
        private val PATTERN = Regex(
            """^(\d+)\.(\d+)\.(\d+)(?:-([A-Za-z]+)\.?(\d+))?$""",
        )

        fun parse(value: String): ParsedVersion? {
            val match = PATTERN.matchEntire(value.trim().removePrefix("v")) ?: return null
            val channel = when (match.groupValues[4].lowercase()) {
                "beta" -> 0
                "rc" -> 1
                "" -> 2
                else -> 0
            }
            return ParsedVersion(
                major = match.groupValues[1].toIntOrNull() ?: return null,
                minor = match.groupValues[2].toIntOrNull() ?: return null,
                patch = match.groupValues[3].toIntOrNull() ?: return null,
                channel = channel,
                channelNumber = match.groupValues[5].toIntOrNull() ?: 0,
            )
        }
    }
}
