package `in`.melo.data

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * A Spotify Jam on the signed-in account, through the social-connect service the Spotify apps use
 * (no public API offers Jams). The routes come from the Spotify desktop client, as recorded by the
 * Star Music project (docs/jam.md); this client checks each against the real service.
 *
 *  - GET    social-connect/v2/sessions/current_or_new?activate=true  opens the account's Jam (or creates one)
 *  - DELETE social-connect/v2/sessions/<session_id>                  ends it, as its host
 */
internal class SpotifyJam(private val context: Context) {
    data class Session(
        val id: String,
        val joinToken: String,
        val members: List<Member>,
        val isOwner: Boolean,
        val raw: JSONObject,
    ) {
        /** The link people open (or scan as a QR code) to join, as Spotify's own share sheet gives it. */
        val joinUrl: String get() = "https://open.spotify.com/socialsession/$joinToken"
    }

    data class Member(val id: String, val username: String, val name: String, val imageUrl: String?, val isCurrentUser: Boolean)

    /** The account's Jam, created when it has none. */
    suspend fun openOrCreate(): Session = parse(request("GET", "social-connect/v2/sessions/current_or_new?activate=true"))

    /** The account's Jam as it is now (Spotify opens one when there is none, so only while one is live). */
    suspend fun read(): Session = parse(request("GET", "social-connect/v2/sessions/current_or_new?activate=false"))

    suspend fun end(sessionId: String) {
        request("DELETE", "social-connect/v2/sessions/$sessionId", expected = setOf(404))
    }

    /** One request (only its size is logged: the answer names the account and its members); the body as text. */
    suspend fun request(method: String, path: String, json: String? = null, expected: Set<Int> = emptySet()): String {
        val session = SpotifyAccount.require(context)
        val transport = SpotifyAccount.transport
        val url = "https://spclient.wg.spotify.com/$path"
        suspend fun send(headers: SpotifySession.Headers): String {
            val body = (json ?: if (method == "POST") "{}" else null)?.toRequestBody("application/json".toMediaType())
            val request = Request.Builder().url(url)
                .header("Authorization", "Bearer ${headers.user}")
                .header("client-token", headers.client)
                .header("Accept", "application/json")
                .method(method, body)
                .build()
            return transport.send(request, "jam $method $path", expected).toString(Charsets.UTF_8)
        }
        val headers = session.headers("spclient.wg.spotify.com")
        val text = try {
            send(headers)
        } catch (failure: SpotifyFailure) {
            if (failure.status != 401) throw failure
            send(session.headers("spclient.wg.spotify.com", rejected = headers))
        }
        android.util.Log.i(TAG, "$method $path -> ${text.length} bytes")
        return text
    }

    private fun parse(text: String): Session {
        val root = JSONObject(text)
        val members = root.optJSONArray("session_members")
        return Session(
            id = root.getString("session_id"),
            joinToken = root.getString("join_session_token"),
            members = (0 until (members?.length() ?: 0)).map { index ->
                val member = members!!.getJSONObject(index)
                Member(
                    id = member.optString("id"),
                    username = member.optString("username"),
                    name = member.optString("display_name").ifBlank { member.optString("username") },
                    imageUrl = member.optString("image_url").takeIf { it.startsWith("https://") },
                    isCurrentUser = member.optBoolean("is_current_user"),
                )
            },
            isOwner = root.optBoolean("is_session_owner"),
            raw = root,
        )
    }

    companion object { const val TAG = "MeloJam" }
}
