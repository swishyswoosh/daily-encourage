package app.dailyencouragement

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

internal const val RepositoryUrl = "https://github.com/swishyswoosh/daily-encourage"
private const val LatestReleaseApi = "https://api.github.com/repos/swishyswoosh/daily-encourage/releases/latest"

internal enum class AppUpdate { Checking, Available, UpToDate, Unavailable }

internal fun compareReleaseVersions(installed: String, releaseTag: String): AppUpdate {
    fun parts(version: String): List<Int>? {
        val fields = version.removePrefix("v").split('.')
        if (fields.size != 3 || fields.any { field -> field.isEmpty() || field.any { it !in '0'..'9' } }) {
            return null
        }
        val values = fields.mapNotNull(String::toIntOrNull)
        return values.takeIf { it.size == fields.size }
    }

    val current = parts(installed) ?: return AppUpdate.Unavailable
    val latest = parts(releaseTag) ?: return AppUpdate.Unavailable
    val firstDifference = latest.indices.firstOrNull { latest[it] != current[it] }
    return if (firstDifference != null && latest[firstDifference] > current[firstDifference]) {
        AppUpdate.Available
    } else {
        AppUpdate.UpToDate
    }
}

internal suspend fun checkForAppUpdate(installed: String): AppUpdate = withContext(Dispatchers.IO) {
    try {
        val connection = (URL(LatestReleaseApi).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4_000
            readTimeout = 4_000
            setRequestProperty("Accept", "application/vnd.github+json")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext AppUpdate.Unavailable
            }
            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            compareReleaseVersions(installed, JSONObject(body).optString("tag_name"))
        } finally {
            connection.disconnect()
        }
    } catch (_: IOException) {
        AppUpdate.Unavailable
    } catch (_: JSONException) {
        AppUpdate.Unavailable
    }
}
