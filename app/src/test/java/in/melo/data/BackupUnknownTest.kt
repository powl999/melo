/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackupUnknownTest {
    @get:Rule val folder = TemporaryFolder()

    private fun JSONObject.sections() = keys().asSequence().toSet()

    private val newer = JSONObject(
        """{"format":"melo","pins":[1],"groups":[{"name":"Gym"}],"library":{"order":["a"],"smart":[{"name":"New"}]}}""",
    )

    @Test fun `only what this version does not know is kept`() {
        val (known, unknown) = BackupUnknown.split(newer)
        assertEquals(setOf("format", "pins", "library"), known.sections())
        assertEquals(setOf("order"), known.getJSONObject("library").sections())
        assertEquals(setOf("groups", "library"), unknown.sections())
        assertEquals(setOf("smart"), unknown.getJSONObject("library").sections())
    }

    @Test fun `kept sections go into the next backup and Melo's own win`() {
        val own = JSONObject("""{"pins":[2],"library":{"order":["b"],"smart":["own"]}}""")
        val kept = BackupUnknown.split(newer).second.put("pins", JSONArray("[9]"))
        val out = BackupUnknown.merge(own, kept)
        assertEquals("[2]", out.getJSONArray("pins").toString())
        assertEquals("Gym", out.getJSONArray("groups").getJSONObject(0).getString("name"))
        assertEquals("""["b"]""", out.getJSONObject("library").getJSONArray("order").toString())
        assertEquals("""["own"]""", out.getJSONObject("library").getJSONArray("smart").toString())
        assertEquals("[2]", own.getJSONArray("pins").toString())
    }

    @Test fun `a section a later version knows is read once and leaves the file`() {
        val file = BackupUnknown(File(folder.root, BackupUnknown.FILE))
        file.write(BackupUnknown.split(newer).second)
        val (known, left) = BackupUnknown.split(
            file.read(), BackupUnknown.SECTIONS + "groups", LIBRARY_PARTS + "smart",
        )
        assertEquals(setOf("groups", "library"), known.sections())
        file.write(left)
        assertFalse(file.exists)
        assertEquals(0, file.read().length())
    }

    @Test fun `restoring another backup keeps what it lacks`() {
        val first = BackupUnknown.split(newer).second
        val second = JSONObject("""{"groups":["later"]}""")
        val kept = BackupUnknown.merge(second, first)
        assertEquals("""["later"]""", kept.getJSONArray("groups").toString())
        assertTrue(kept.getJSONObject("library").has("smart"))
    }

    @Test fun `a damaged file is an empty one`() {
        val path = File(folder.root, BackupUnknown.FILE).apply { writeText("{\"groups\":") }
        assertEquals(0, BackupUnknown(path).read().length())
        BackupUnknown(path).write(JSONObject("""{"groups":[]}"""))
        assertTrue(BackupUnknown(path).read().has("groups"))
    }

    /** A section written but not listed would be kept as a stranger's instead of being read. */
    @Test fun `every section the backup writes is a known one`() {
        val source = listOf("src/main/java/in/melo/data/BackupManager.kt", "app/src/main/java/in/melo/data/BackupManager.kt")
            .map(::File).first(File::exists).readText()
        val export = source.substringAfter("suspend fun export").substringBefore("suspend fun restore")
        val written = Regex("""put\("(\w+)"""").findAll(export).map { it.groupValues[1] }.toSet() - setOf("type", "value")
        assertTrue(written.size > 10)
        assertEquals(emptySet<String>(), written - BackupUnknown.SECTIONS)
        assertEquals(JSONObject(encodeLibraryPrefs(LibraryPrefs())).sections(), LIBRARY_PARTS)
    }

    @Test fun `hidden artists survive a backup`() {
        val prefs = LibraryPrefs(hiddenArtists = listOf(HiddenArtist("Aurora", "UCa"), HiddenArtist("Beach House")))
        assertEquals(prefs, decodeLibraryPrefs(encodeLibraryPrefs(prefs)))
        assertEquals(2, JSONObject(encodeLibraryPrefs(prefs)).getInt("version"))
    }

    @Test fun `an older backup leaves the hidden artists of this phone in place`() {
        val phone = LibraryPrefs(playlistOrder = listOf("x"), hiddenArtists = listOf(HiddenArtist("Aurora")))
        val older = """{"version":1,"order":["a","b"],"seen":{},"filters":{},"excluded":[],"hidden":{},"folders":{}}"""
        val restored = decodeLibraryPrefs(older, phone)
        assertEquals(listOf("a", "b"), restored.playlistOrder)
        assertEquals(phone.hiddenArtists, restored.hiddenArtists)
        // One that has the section, even empty, replaces them.
        assertEquals(emptyList<HiddenArtist>(), decodeLibraryPrefs("""{"hiddenArtists":[]}""", phone).hiddenArtists)
        assertEquals(phone, decodeLibraryPrefs("""{"hiddenArtists":[{"id":"UCa"}]}""", phone))
    }

    /** What version 1 did with a newer backup: it read the parts it knew. */
    @Test fun `the older parts of a new backup read as before`() {
        val prefs = LibraryPrefs(playlistOrder = listOf("a"), firstSeen = mapOf("a" to 5L), hiddenArtists = listOf(HiddenArtist("Aurora")))
        val root = JSONObject(encodeLibraryPrefs(prefs)).apply { remove("hiddenArtists") }
        assertEquals(prefs.copy(hiddenArtists = emptyList()), decodeLibraryPrefs(root.toString()))
    }
}
