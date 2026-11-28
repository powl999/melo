package `in`.melo.data

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject

/**
 * Spotify's DJ. Its playlist (37i9dQZF1EYkqdzj48dyYq) holds no tracks of its own: Spotify deals
 * them out per listening session. Its context names the service that does
 * (lexicon_context_url: lexicon-session-provider/context-resolve/v2/session); asked for the DJ's
 * context it answers the session's current songs (pages[].tracks[].uri), checked against a real
 * account. Each opening gets a fresh set, as in Spotify.
 */
internal object SpotifyDj {
    const val PLAYLIST_ID = "37i9dQZF1EYkqdzj48dyYq"
    private const val URI = "spotify:playlist:$PLAYLIST_ID"

    val sessionUrl get() = "https://spclient.wg.spotify.com/lexicon-session-provider/context-resolve/v2/session".toHttpUrl()
        .newBuilder().addQueryParameter("contextUri", URI).build()

    /** The DJ's current songs, as the playlist's page. */
    suspend fun detail(item: Music, response: ByteArray, hydrate: suspend (List<String>) -> List<Music>): CatalogDetail {
        val root = JSONObject(response.toString(Charsets.UTF_8))
        val pages = root.optJSONArray("pages")
        val uris = buildList {
            for (p in 0 until (pages?.length() ?: 0)) {
                val tracks = pages!!.getJSONObject(p).optJSONArray("tracks") ?: continue
                for (t in 0 until tracks.length()) {
                    val uri = tracks.getJSONObject(t).optString("uri")
                    if (uri.startsWith("spotify:track:")) add(uri)
                }
            }
        }.distinct()
        val tracks = if (uris.isEmpty()) emptyList() else hydrate(uris)
        return CatalogDetail(item.copy(title = item.title.ifBlank { "DJ" }), tracks)
    }
}
