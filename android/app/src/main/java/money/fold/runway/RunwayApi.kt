package money.fold.runway

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

object RunwayApi {
    fun request(path: String, post: Boolean = false): JSONObject {
        check(!BuildConfig.RUNWAY_API_URL.contains("example.workers.dev") && BuildConfig.RUNWAY_API_TOKEN != "not-configured") { "API not configured" }
        val connection = URL(BuildConfig.RUNWAY_API_URL.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = if (post) "POST" else "GET"
            connection.setRequestProperty("Authorization", "Bearer ${BuildConfig.RUNWAY_API_TOKEN}")
            connection.setRequestProperty("Accept", "application/json")
            connection.connectTimeout = 15_000
            connection.readTimeout = 45_000
            val status = connection.responseCode
            if (status !in 200..299) throw IOException(errorMessage(status))
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    internal fun errorMessage(status: Int): String = when (status) {
        401, 403 -> "Runway app access was rejected. The app's API configuration needs updating."
        502 -> "Fold refresh failed. Try again; if it persists, tap Reconnect Fold and sign in."
        503 -> "No snapshot available yet. Tap Reconnect Fold to set up access."
        else -> "Server error ($status). Please try again later."
    }

    internal fun isFoldAuthorizationUrl(value: String): Boolean = try {
        val uri = URI(value)
        uri.scheme == "https" && uri.host == "mcp.fold.money" && uri.port == -1 &&
            uri.rawUserInfo == null && uri.path == "/oauth/authorize"
    } catch (_: Exception) { false }
}
