/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Last known library and detail pages, on private storage: what the app shows first, with or without network. */
internal class CatalogStore(context: Context) {
    private val root = File(context.applicationContext.noBackupFilesDir, "catalog")
    private val detailsDir = File(root, "details")
    private val libraryFile = File(root, "library.json")

    /**
     * The library is read and written as a stream: a large one (tens of thousands of saved tracks)
     * would otherwise need its whole text in memory at once, several times over.
     */
    fun loadLibrary(): HomeLibrary? = try {
        if (libraryFile.exists()) libraryFile.inputStream().buffered().use { LIBRARY_JSON.decodeFromStream<StoredLibrary>(it).toLibrary() } else null
    } catch (_: IOException) { null } catch (_: SerializationException) { null } catch (_: IllegalArgumentException) { null }

    fun saveLibrary(library: HomeLibrary) = writeWith(libraryFile) { out ->
        LIBRARY_JSON.encodeToStream(StoredLibrary.of(library), out)
    }
    fun libraryAgeMs(): Long = age(libraryFile)
    /** Changes whenever the saved library does, so a reader can keep its last copy until then. */
    fun libraryVersion(): Pair<Long, Long> = libraryFile.lastModified() to libraryFile.length()

    // Fork: Spotify's DJ is dealt out per session (SpotifyDj), so it is never kept.
    fun loadDetail(id: String): CatalogDetail? = if (id.endsWith(SpotifyDj.PLAYLIST_ID)) null else read(detailFile(id))?.let(::decodeDetail)
    fun saveDetail(id: String, detail: CatalogDetail) { if (!id.endsWith(SpotifyDj.PLAYLIST_ID)) write(detailFile(id), encodeDetail(detail)) }
    fun detailAgeMs(id: String): Long = age(detailFile(id))
    fun removeDetail(id: String) { detailFile(id).delete() }

    fun sizeBytes(): Long = root.walkTopDown().filter(File::isFile).sumOf(File::length)
    fun clear() { root.deleteRecursively() }

    private fun detailFile(id: String): File {
        val hash = MessageDigest.getInstance("SHA-1").digest(id.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(detailsDir, "$hash.json")
    }
    private fun age(file: File): Long = if (file.exists()) System.currentTimeMillis() - file.lastModified() else Long.MAX_VALUE
    private fun read(file: File): String? = try { if (file.exists()) file.readText() else null } catch (_: java.io.IOException) { null }
    /** A page cut short by the system must not replace the previous one. */
    private fun write(file: File, text: String) = writeWith(file) { it.write(text.toByteArray()) }
    private fun writeWith(file: File, body: (java.io.OutputStream) -> Unit) {
        val temporary = File(file.path + ".tmp")
        try {
            file.parentFile?.mkdirs()
            temporary.outputStream().buffered().use(body)
            if (!temporary.renameTo(file)) temporary.delete()
        } catch (_: IOException) {
            temporary.delete() // The next refresh writes it again.
        } catch (_: SerializationException) {
            temporary.delete()
        }
    }
}

private val LIBRARY_JSON = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }

/** The saved library, in the same shape older versions wrote with org.json. */
@Serializable
private class StoredLibrary(
    val playlists: List<StoredPin>,
    val albums: List<StoredPin>,
    val artists: List<StoredPin>,
    val savedTracks: List<StoredPin>,
    val savedTrackCount: Int,
    val savedTrackUris: List<String>,
    val savedTracksLoaded: Int,
) {
    fun toLibrary() = HomeLibrary(
        playlists = playlists.mapNotNull(StoredPin::toMusic),
        albums = albums.mapNotNull(StoredPin::toMusic),
        artists = artists.mapNotNull(StoredPin::toMusic),
        savedTracks = savedTracks.mapNotNull(StoredPin::toMusic),
        savedTrackCount = savedTrackCount,
        savedTrackUris = savedTrackUris,
        savedTracksLoaded = savedTracksLoaded,
    )

    companion object {
        fun of(library: HomeLibrary) = StoredLibrary(
            playlists = library.playlists.map(StoredPin::of),
            albums = library.albums.map(StoredPin::of),
            artists = library.artists.map(StoredPin::of),
            savedTracks = library.savedTracks.map(StoredPin::of),
            savedTrackCount = library.savedTrackCount,
            savedTrackUris = library.savedTrackUris,
            savedTracksLoaded = library.savedTracksLoaded,
        )
    }
}

/** One item as [encodePins] writes it; empty fields are left out. */
@Serializable
private class StoredPin(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val kind: String = "",
    val imageUrl: String? = null,
    val durationMs: Int = 0,
    val album: String = "",
    val mediaUri: String? = null,
    val quality: String = "",
    val ownerUsername: String? = null,
    val note: String = "",
    val genre: String = "",
    val artwork: Int = 0,
    val audio: Int? = null,
    val tracks: List<String> = emptyList(),
    val isVideo: Boolean = false,
    val showId: String? = null,
) {
    fun toMusic(): Music? {
        val kind = MusicKind.entries.firstOrNull { it.name == kind } ?: return null
        return Music(
            id = id, title = title,
            subtitle = `in`.melo.utils.localizeTrackCount(mendSavedSubtitle(subtitle, kind)), kind = kind,
            imageUrl = imageUrl, durationMs = durationMs, album = album, mediaUri = mediaUri, quality = quality,
            ownerUsername = ownerUsername?.takeIf(String::isNotBlank), note = note, genre = genre,
            artwork = artwork, audio = audio, tracks = tracks, isVideo = isVideo, showId = showId,
        )
    }

    companion object {
        fun of(item: Music) = StoredPin(
            id = item.id, title = item.title, subtitle = item.subtitle, kind = item.kind.name,
            imageUrl = item.imageUrl, durationMs = item.durationMs, album = item.album, mediaUri = item.mediaUri,
            quality = item.quality, ownerUsername = item.ownerUsername, note = item.note, genre = item.genre,
            artwork = item.artwork, audio = item.audio, tracks = item.tracks, isVideo = item.isVideo, showId = item.showId,
        )
    }
}

internal fun encodeLibrary(library: HomeLibrary): String = LIBRARY_JSON.encodeToString(StoredLibrary.serializer(), StoredLibrary.of(library))

internal fun decodeLibrary(text: String): HomeLibrary? = try {
    LIBRARY_JSON.decodeFromString(StoredLibrary.serializer(), text).toLibrary()
} catch (_: SerializationException) { null } catch (_: IllegalArgumentException) { null }

internal fun encodeDetail(detail: CatalogDetail): String = JSONObject()
    .put("item", JSONArray(encodePins(listOf(detail.item))))
    .put("tracks", JSONArray(encodePins(detail.tracks)))
    .put("related", JSONArray(encodePins(detail.related)))
    .put("nextPage", detail.nextPage ?: JSONObject.NULL)
    .put("total", detail.total)
    .apply { detail.artist?.let { put("artist", encodeArtistProfile(it)) } }
    .toString()

private fun encodeArtistProfile(profile: ArtistProfile): JSONObject = JSONObject()
    .put("monthlyListeners", profile.monthlyListeners ?: JSONObject.NULL)
    .put("subscribers", profile.subscribers ?: JSONObject.NULL)
    .put("worldRank", profile.worldRank ?: JSONObject.NULL)
    .put("playCounts", JSONObject(profile.playCounts as Map<*, *>))
    .put("popularReleases", JSONArray(profile.popularReleases))
    .put("albums", JSONArray(profile.albums))
    .put("singles", JSONArray(profile.singles))
    .put("compilations", JSONArray(profile.compilations))
    .put("appearsOn", JSONArray(profile.appearsOn))
    .put("biography", profile.biography)
    .put("headerImageUrl", profile.headerImageUrl ?: JSONObject.NULL)
    .put("approximate", profile.approximate)

private fun decodeArtistProfile(json: JSONObject): ArtistProfile {
    fun ids(name: String) = json.optJSONArray(name)?.let { list -> (0 until list.length()).map(list::getString) }.orEmpty()
    val counts = json.optJSONObject("playCounts")
    return ArtistProfile(
        monthlyListeners = if (json.isNull("monthlyListeners")) null else json.optLong("monthlyListeners"),
        subscribers = if (json.isNull("subscribers")) null else json.optLong("subscribers"),
        worldRank = if (json.isNull("worldRank")) null else json.optInt("worldRank"),
        playCounts = counts?.keys()?.asSequence()?.associateWith { counts.getLong(it) }.orEmpty(),
        popularReleases = ids("popularReleases"), albums = ids("albums"), singles = ids("singles"),
        compilations = ids("compilations"), appearsOn = ids("appearsOn"),
        biography = json.optString("biography"),
        headerImageUrl = if (json.isNull("headerImageUrl")) null else json.optString("headerImageUrl"),
        approximate = json.optBoolean("approximate"),
    )
}

internal fun decodeDetail(text: String): CatalogDetail? = try {
    val json = JSONObject(text)
    decodePins(json.getJSONArray("item").toString()).firstOrNull()?.let { item ->
        CatalogDetail(
            item = item,
            tracks = decodePins(json.getJSONArray("tracks").toString()),
            related = decodePins(json.getJSONArray("related").toString()),
            nextPage = if (json.isNull("nextPage")) null else json.getString("nextPage"),
            total = json.getInt("total"),
            artist = json.optJSONObject("artist")?.let(::decodeArtistProfile),
        )
    }
} catch (_: org.json.JSONException) { null }
