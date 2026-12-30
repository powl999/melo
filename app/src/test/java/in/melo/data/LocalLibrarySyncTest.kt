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
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.content.pm.PackageManager
import java.lang.reflect.Proxy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LocalLibrarySyncTest {
    @Test fun folderPlaylistIsKeptWithoutTheAudioPermission() = runBlocking {
        val context = NoAudioPermissionContext()
        val playlists = LocalPlaylistStore(context)
        val prefs = LibraryPrefsStore(context)
        val tracks = listOf(Music("${LOCAL_TRACK_PREFIX}1", "One", "", MusicKind.Track))
        val id = playlists.create("Folder", tracks).id
        // The folder also held a second file, which the user took out of the playlist.
        val link = FolderLink("external_primary", "Music/Folder/", setOf("${LOCAL_TRACK_PREFIX}1", "${LOCAL_TRACK_PREFIX}2"))
        prefs.link(id, link)
        val scope = CoroutineScope(Dispatchers.Unconfined + Job())

        LocalLibrarySync(context, scope, LocalLibrary(context), playlists, prefs, MutableStateFlow(tracks)).rescan().join()
        scope.cancel()

        assertEquals(tracks, playlists.get(id)?.tracks)
        assertEquals(link, prefs.prefs.value.folderLinks[id])
    }

    private class NoAudioPermissionContext : ContextWrapper(null) {
        private val preferences = HashMap<String, SharedPreferences>()
        override fun getApplicationContext(): Context = this
        override fun checkPermission(permission: String, pid: Int, uid: Int): Int = PackageManager.PERMISSION_DENIED
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            preferences.getOrPut(name) { memoryPreferences() }
    }
}

/** Just enough of SharedPreferences to hold the strings the two stores write. */
private fun memoryPreferences(): SharedPreferences {
    val values = HashMap<String, String?>()
    lateinit var editor: SharedPreferences.Editor
    editor = fake { method, args ->
        if (method == "putString") values[args[0] as String] = args[1] as String?
        if (method == "apply") null else editor
    }
    return fake { method, args ->
        when (method) {
            "getString" -> values[args[0]] ?: args[1]
            "edit" -> editor
            else -> null
        }
    }
}

private inline fun <reified T : Any> fake(crossinline call: (String, Array<out Any?>) -> Any?): T =
    T::class.java.cast(Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
        call(method.name, args.orEmpty())
    })!!
