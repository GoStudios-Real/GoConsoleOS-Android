package com.gostudios.console.cloud

import com.gostudios.console.sdk.ConsoleHost
import com.gostudios.console.sdk.Discovery
import kotlinx.coroutines.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class GameInfo(
    val title: String,
    val platform: String = "",
    val coverUrl: String = "",
    val launchUrl: String = "",
)

enum class ConnectionMode {
    LOCAL,
}

class ConsoleConnection {
    var host: ConsoleHost? = null
        private set
    var isConnected: Boolean = false
        private set
    var connectionMode: ConnectionMode = ConnectionMode.LOCAL
        private set

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private var scanner: Discovery.Scanner? = null

    fun startDiscovery(onHostFound: (ConsoleHost) -> Unit) {
        stopDiscovery()
        scanner = Discovery.Scanner { host ->
            onHostFound(host)
        }
        scanner?.start()
    }

    fun stopDiscovery() {
        scanner?.close()
        scanner = null
    }

    fun connect(host: ConsoleHost) {
        this.host = host
        this.isConnected = true
        this.connectionMode = ConnectionMode.LOCAL
    }

    /** Base HTTP (ACC / API) URL of the connected console, e.g. http://192.168.0.67:39210 */
    fun httpBase(): String {
        val currentHost = host ?: return ""
        return "http://${currentHost.address}:${currentHost.apiPort}"
    }

    /**
     * Verifies a 6-character pairing code shown on the console's
     * Remote Play / Cloud Gaming screen against POST /api/pair/verify.
     */
    suspend fun verifyPairingCode(host: ConsoleHost, code: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val json = JSONObject().put("code", code.trim().uppercase())
            val body = json.toString().toRequestBody(
                "application/json; charset=utf-8".toMediaTypeOrNull()
            )
            val request = Request.Builder()
                .url("http://${host.address}:${host.apiPort}/api/pair/verify")
                .post(body)
                .build()
            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext false
            val bodyText = response.body?.string() ?: return@withContext false
            JSONObject(bodyText).optBoolean("ok", false)
        } catch (e: Exception) {
            false
        }
    }

    fun disconnect() {
        host = null
        isConnected = false
        connectionMode = ConnectionMode.LOCAL
    }

    fun getDashboardUrl(): String {
        val currentHost = host ?: return ""
        return "http://${currentHost.address}:${currentHost.apiPort}/"
    }

    suspend fun fetchGames(): List<GameInfo> = withContext(Dispatchers.IO) {
        try {
            if (host == null) return@withContext emptyList()
            val url = "${httpBase()}/api/games"
            val request = Request.Builder().url(url).get().build()
            val response = client.newCall(request).execute()
            val body = response.body?.string() ?: return@withContext emptyList()
            val json = JSONObject(body)
            val gamesArray = json.optJSONArray("games") ?: return@withContext emptyList()
            val games = mutableListOf<GameInfo>()
            for (i in 0 until gamesArray.length()) {
                val obj = gamesArray.optJSONObject(i)
                if (obj != null) {
                    games.add(
                        GameInfo(
                            title = obj.optString("title", "Unknown"),
                            platform = obj.optString("platform", ""),
                            coverUrl = obj.optString("cover", ""),
                            launchUrl = obj.optString("url", ""),
                        )
                    )
                } else {
                    val name = gamesArray.optString(i)
                    if (name.isNotEmpty()) {
                        games.add(GameInfo(title = name))
                    }
                }
            }
            games
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun launchGame(title: String): Boolean = withContext(Dispatchers.IO) {
        try {
            if (host == null) return@withContext false
            val url = "${httpBase()}/api/games/launch"
            val json = JSONObject().put("title", title)
            val body = json.toString().toRequestBody(
                "application/json; charset=utf-8".toMediaTypeOrNull()
            )
            val request = Request.Builder().url(url).post(body).build()
            val response = client.newCall(request).execute()
            response.isSuccessful
        } catch (e: Exception) {
            false
        }
    }

    fun getStreamUrl(path: String = ""): String {
        if (host == null) return ""
        return "${httpBase()}$path"
    }
}