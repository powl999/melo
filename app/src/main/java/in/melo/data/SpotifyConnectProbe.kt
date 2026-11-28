package `in`.melo.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject

/**
 * Protocol checks for Spotify Connect, run from adb (CarTestInput): opens the dealer socket, logs
 * the shape of what it sends (never tokens or account data) and tries a device registration.
 */
internal object SpotifyConnectProbe {
    private const val TAG = "MeloConnect"
    private var socket: WebSocket? = null

    suspend fun run(context: Context, deviceBody: String?) {
        val session = SpotifyAccount.require(context)
        val headers = session.headers("spclient.wg.spotify.com")
        val connectionId = CompletableDeferred<String>()
        val client = OkHttpClient()
        socket?.close(1000, null)
        socket = client.newWebSocket(Request.Builder().url("wss://dealer.spotify.com/?access_token=${headers.user}").build(),
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) { Log.i(TAG, "dealer open ${response.code}") }
                override fun onMessage(webSocket: WebSocket, text: String) {
                    val json = runCatching { JSONObject(text) }.getOrNull()
                    val uri = json?.optString("uri").orEmpty()
                    val type = json?.optString("type").orEmpty()
                    Log.i(TAG, "dealer message type=$type uri=$uri keys=${json?.keys()?.asSequence()?.toList()}")
                    if (type == "request") Log.i(TAG, "request payload keys=${json?.optJSONObject("payload")?.keys()?.asSequence()?.toList()}")
                    val id = json?.optJSONObject("headers")?.optString("Spotify-Connection-Id").orEmpty()
                    if (id.isNotEmpty() && !connectionId.isCompleted) connectionId.complete(id)
                }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { Log.w(TAG, "dealer failure ${response?.code} $t") }
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { Log.i(TAG, "dealer closed $code") }
            })
        val id = withTimeout(10_000) { connectionId.await() }
        Log.i(TAG, "connection id received (${id.length} chars)")
        if (deviceBody == null) return
        val device = session.deviceIdentifier.replace("-", "").take(40)
        val url = "https://spclient.wg.spotify.com/connect-state/v1/devices/$device"
        val request = Request.Builder().url(url)
            .header("Authorization", "Bearer ${headers.user}").header("client-token", headers.client)
            .header("X-Spotify-Connection-Id", id).header("Content-Type", "application/json")
            .put(okhttp3.RequestBody.create(null, deviceBody.toByteArray()))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            Log.i(TAG, "PUT state -> ${response.code} ${response.header("Content-Type")} ${body.length} bytes; keys=${runCatching { JSONObject(body).keys().asSequence().toList() }.getOrNull()}")
            if (!response.isSuccessful) Log.i(TAG, "error body: ${body.take(300)}")
        }
    }
}
