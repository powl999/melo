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
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import `in`.melo.data.preferences.dataStore
import android.util.Base64
import `in`.melo.data.addons.AddonConfig
import `in`.melo.data.addons.AddonStore
import `in`.melo.data.librivox.AudiobookBookmark
import `in`.melo.data.librivox.AudiobookProgress
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.OldLyricsBlur
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.playback.equalizerDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * What a backup holds: settings, pins, local playlists with their cover pictures, search history,
 * equalizer, the Library's arrangement, liked YouTube Music tracks and followed artists, add-ons,
 * listening history, the places kept in audiobooks, the lyrics display options, and the songs rated
 * down, playlist sorts and lyrics timing, and the source picked for a song. Sections a backup lacks leave this phone's
 * as they are, and those a newer Melo wrote are kept for the next backup ([BackupUnknown]). It never
 * holds an account's session (Spotify, YouTube, Discord, scrobbling), nor any audio.
 */
class BackupManager(
    context: Context,
    private val pins: PinnedStore,
    private val playlists: LocalPlaylistStore,
    /** Playlist order, source filters, excluded folders, hidden songs and artists, and folder playlists. */
    private val library: LibraryPrefsStore? = null,
    /** The YouTube Music tracks liked and artists followed on this device, and a way to put them back. */
    private val deviceLikes: DeviceLikes? = null,
    private val history: ListeningHistoryStore? = null,
) {
    /** Liked tracks and followed artists kept on the device alone. */
    class DeviceLikes(
        val read: () -> Pair<List<Music>, List<Music>>,
        val write: (likes: List<Music>, artists: List<Music>) -> Unit,
    )

    private val app = context.applicationContext
    private val settings = SettingsStore.get(app)

    private val unknown = BackupUnknown(File(app.filesDir, BackupUnknown.FILE))
    private val keptLock = Mutex()

    private val uiPrefs get() = app.getSharedPreferences("ui_settings", Context.MODE_PRIVATE)

    private val coverDirectory get() = File(app.filesDir, "playlist-covers")

    /**
     * Restores the sections an older version kept because it did not know them, and this one does.
     * Each is read once: from then on they are this phone's own.
     */
    suspend fun readKept() = withContext(Dispatchers.IO) {
        keptLock.withLock {
            val (known, left) = BackupUnknown.split(unknown.read())
            if (known.length() == 0) return@withLock
            try {
                readSections(known)()
                unknown.write(left)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) { /* Kept for the next start. */ }
        }
    }

    suspend fun export(searchHistory: List<Music>): String = withContext(Dispatchers.IO) {
        readKept()
        val equalizer = JSONObject()
        app.equalizerDataStore.data.first().asMap().forEach { (key, value) ->
            equalizer.put(key.name, JSONObject().put("type", value::class.java.simpleName).put("value", value.toString()))
        }
        val exportSettings = settings.settings.value.toJson().apply { remove("analyticsEnabled"); remove("crashReportsEnabled") }
        val localPlaylists = playlists.playlists.value
        val covers = JSONObject().apply {
            readOwnCovers(localPlaylists, coverDirectory).forEach { (id, bytes) -> put(id, Base64.encodeToString(bytes, Base64.NO_WRAP)) }
        }
        JSONObject()
            .put("format", FORMAT).put("version", VERSION)
            .put("settings", exportSettings)
            .put("pins", JSONArray(encodePins(pins.pins.value)))
            .put("localPlaylists", JSONArray(encodeLocalPlaylists(localPlaylists)))
            .put("playlistCovers", covers)
            .put("searchHistory", JSONArray(encodePins(searchHistory)))
            .put("equalizer", equalizer)
            .apply { library?.let { put("library", JSONObject(encodeLibraryPrefs(it.prefs.value))) } }
            .apply {
                deviceLikes?.read?.invoke()?.let { (likes, artists) ->
                    put("youTubeLikes", JSONArray(encodePins(likes))).put("youTubeArtists", JSONArray(encodePins(artists)))
                }
                put("addons", JSONArray(AddonStore.get(app).exportJson()))
                put("sourcePicks", JSONObject(`in`.melo.data.sources.SourcePicks.exportJson()))
                put("audiobooks", JSONArray(AudiobookProgress.exportJson(app)))
                history?.let { put("listeningHistory", it.exportJson()) }
                put("listeningStats", `in`.melo.data.stats.ListeningStats.store(app).exportJson())
                // The lyrics screen's display options, and the songs rated down, playlist sorts and lyrics timing.
                put("lyricsDisplay", BackupPrefs.encode(app.dataStore.data.first().asMap().mapKeys { it.key.name }.filterKeys { !OldLyricsBlur.holds(it) }))
                put("uiSettings", BackupPrefs.encode(uiPrefs.all.filterKeys(BackupPrefs::isUiChoice)))
            }
            // Melo's own sections win; the rest is what a newer version wrote and this one keeps for it.
            .let { own -> BackupUnknown.merge(own, BackupUnknown.split(unknown.read()).second) }
            .toString(2)
    }

    /** Validates the whole file before changing anything. Returns the search history to restore. */
    suspend fun restore(content: String): List<Music> = withContext(Dispatchers.IO) {
        val root = JSONObject(content)
        require(root.optString("format") == FORMAT) { "Not a Melo backup" }
        // A backup must not silently change this installation's privacy choices.
        val restoredSettings = AppSettings.fromJson(root.getJSONObject("settings"))
            .copy(
                analyticsEnabled = settings.settings.value.analyticsEnabled,
                crashReportsEnabled = settings.settings.value.crashReportsEnabled,
            )
        val restoredPins = decodePins(root.getJSONArray("pins").toString())
        val pictures = root.optJSONObject("playlistCovers")?.let { saved ->
            saved.keys().asSequence().mapNotNull { id ->
                runCatching { id to Base64.decode(saved.getString(id), Base64.DEFAULT) }.getOrNull()
            }.toMap()
        }.orEmpty()
        val restoredPlaylists = relocateCovers(
            decodeLocalPlaylists(root.getJSONArray("localPlaylists").toString()), pictures, coverDirectory,
        ) { UUID.randomUUID().toString() + ".jpg" }
        val applySections = readSections(root)
        // Older backups hold typed queries (strings): only result entries are kept.
        val searches = root.optJSONArray("searchHistory")?.let { list ->
            decodePins(JSONArray((0 until list.length()).mapNotNull { list.optJSONObject(it) }).toString())
        }.orEmpty()
        // First, so the backup's own sections win over ones kept from an earlier one.
        readKept()
        keptLock.withLock {
            val fresh = BackupUnknown.split(root).second
            unknown.write(BackupUnknown.merge(fresh, BackupUnknown.split(unknown.read()).second))
        }
        settings.update { restoredSettings }
        pins.replaceAll(restoredPins)
        playlists.replaceAll(restoredPlaylists)
        deleteUnusedCovers(restoredPlaylists, coverDirectory)
        applySections()
        // A backup from before the lyrics' blur was a setting has just put its old values back.
        OldLyricsBlur.move(app, keep = !root.getJSONObject("settings").has("lyricsBlur"))
        searches
    }

    /**
     * Reads the sections of [root] a backup may lack, and returns what puts them in place. Any that is
     * missing leaves this phone's as it is.
     */
    private fun readSections(root: JSONObject): suspend () -> Unit {
        val restoredLikes = root.optJSONArray("youTubeLikes")?.let { decodePins(it.toString()) }
        val restoredArtists = root.optJSONArray("youTubeArtists")?.let { decodePins(it.toString()) }
        val restoredAddons = root.optJSONArray("addons")?.let { AddonStore.get(app).decodeExport(it.toString()) }
        val restoredBooks = root.optJSONArray("audiobooks")?.let { runCatching { AudiobookProgress.decode(it.toString()) }.getOrNull() }
        val restoredHistory = root.optJSONArray("listeningHistory")?.let { list -> history?.decodeExport(list) }
        return { putInPlace(root, restoredLikes, restoredArtists, restoredAddons, restoredBooks, restoredHistory) }
    }

    private suspend fun putInPlace(
        root: JSONObject,
        restoredLikes: List<Music>?,
        restoredArtists: List<Music>?,
        restoredAddons: List<AddonConfig>?,
        restoredBooks: List<AudiobookBookmark>?,
        restoredHistory: List<HistoryEntry>?,
    ) {
        if (restoredLikes != null || restoredArtists != null) deviceLikes?.let { target ->
            val (likes, artists) = target.read()
            target.write(restoredLikes ?: likes, restoredArtists ?: artists)
        }
        restoredAddons?.let { AddonStore.get(app).replaceAll(it) }
        restoredBooks?.let { AudiobookProgress.restore(app, it) }
        root.optJSONObject("sourcePicks")?.let { `in`.melo.data.sources.SourcePicks.restore(`in`.melo.data.sources.SourcePickStore.decode(it.toString())) }
        restoredHistory?.let { history?.replaceAll(it) }
        root.optJSONObject("listeningStats")?.let { `in`.melo.data.stats.ListeningStats.store(app).replaceAll(it) }
        // Backups from before the Library kept its arrangement leave the current one alone.
        root.optJSONObject("library")?.let { saved -> library?.update { decodeLibraryPrefs(saved.toString(), it) } }
        root.optJSONObject("lyricsDisplay")?.let { saved ->
            val values = BackupPrefs.decode(saved)
            app.dataStore.edit { store ->
                store.clear()
                values.forEach { (name, value) ->
                    when (value) {
                        is Boolean -> store[booleanPreferencesKey(name)] = value
                        is Int -> store[intPreferencesKey(name)] = value
                        is Long -> store[longPreferencesKey(name)] = value
                        is Float -> store[floatPreferencesKey(name)] = value
                        is String -> store[stringPreferencesKey(name)] = value
                        is Set<*> -> store[stringSetPreferencesKey(name)] = value.filterIsInstance<String>().toSet()
                    }
                }
            }
        }
        root.optJSONObject("uiSettings")?.let { saved ->
            val values = BackupPrefs.decode(saved).filterKeys(BackupPrefs::isUiChoice)
            val editor = uiPrefs.edit()
            uiPrefs.all.keys.filter(BackupPrefs::isUiChoice).forEach(editor::remove)
            values.forEach { (key, value) ->
                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is String -> editor.putString(key, value)
                    is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
            editor.commit()
        }
        root.optJSONObject("equalizer")?.let { equalizer ->
            app.equalizerDataStore.edit { store ->
                store.clear()
                equalizer.keys().forEach { name ->
                    val entry = equalizer.getJSONObject(name)
                    val value = entry.getString("value")
                    when (entry.getString("type")) {
                        "Boolean" -> store[booleanPreferencesKey(name)] = value.toBoolean()
                        "Integer" -> store[intPreferencesKey(name)] = value.toInt()
                        "Long" -> store[longPreferencesKey(name)] = value.toLong()
                        "Float" -> store[floatPreferencesKey(name)] = value.toFloat()
                        "String" -> store[stringPreferencesKey(name)] = value
                    }
                }
            }
        }
    }

    companion object {
        private val FORMAT = MeloStorageIds.backupFormat
        private const val VERSION = 2

        /** Whether a restored backup had sections some version has yet to read. */
        fun keepsSections(context: Context): Boolean = BackupUnknown(File(context.filesDir, BackupUnknown.FILE)).exists
    }
}
