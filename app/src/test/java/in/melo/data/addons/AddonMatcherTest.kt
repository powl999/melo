package `in`.melo.data.addons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Which rows are the queued recording, whatever a source writes around its title, and which never are. */
class AddonMatcherTest {
    private fun row(title: String, artist: String = "Singer", sec: Int? = 200, album: String = "") =
        AddonTrack(id = title, title = title, artist = artist, album = album, duration = sec?.toDouble())
    private fun want(title: String, artist: String = "Singer", sec: Int? = 200, album: String? = null) =
        AddonMatcher.Target(title, artist, sec, album)
    private fun taken(row: AddonTrack, target: AddonMatcher.Target) =
        assertNotNull("${row.title} / ${row.album} for ${target.title}", AddonMatcher.score(row, target))
    private fun refused(row: AddonTrack, target: AddonMatcher.Target) =
        assertNull("${row.title} / ${row.album} for ${target.title}", AddonMatcher.score(row, target))

    @Test fun aLabelForTheOrdinaryCutIsNoOtherVersion() {
        for (label in listOf("Film Version", "Original Motion Picture Soundtrack Version", "Video Edit", "Edit", "2011 Remastered Version", "Full Audio Version"))
            taken(row("Kun Sa Gaana ($label)"), want("Kun Sa Gaana"))
        taken(row("Kun Sa Gaana - Single Edit"), want("Kun Sa Gaana"))
        taken(row("Kun Sa Gaana (Lounge Ver.)"), want("Kun Sa Gaana (Lounge Version)"))
    }

    @Test fun anotherTakeIsStillRefused() {
        for (label in listOf("Remix", "Live", "Live at the Arena", "Cover", "Acoustic", "Karaoke", "Instrumental", "Reprise", "Female Version", "Singer's Version",
            "Slowed + Reverb", "DJ Somebody Edit", "Club Mix", "Extended Mix", "Demo", "Unplugged"))
            refused(row("Kun Sa Gaana ($label)"), want("Kun Sa Gaana"))
        refused(row("Kun Sa Gaana"), want("Kun Sa Gaana (Live)"))
    }

    @Test fun twoNamedRemixesAreTwoRecordings() {
        refused(row("Track (Alpha Remix)"), want("Track (Beta Remix)"))
        taken(row("Track (DJ Alpha Remix)"), want("Track (Remix By DJ Alpha)"))
        taken(row("Track (Remix)"), want("Track (Beta Remix)"))
    }

    @Test fun partsAreToldApartHoweverTheyAreWritten() {
        taken(row("Brick, Pt. 2"), want("Brick (Part 2)"))
        taken(row("Brick, Pt. II"), want("Brick Part 2"))
        refused(row("Brick (Part 1)"), want("Brick (Part 2)"))
        refused(row("Brick (Part 1)"), want("Brick"))
        taken(row("Chapter 1"), want("Chapter 1"))
    }

    @Test fun theWordWithBelongsToTheTitle() {
        taken(row("With You"), want("With You"))
        taken(row("With Or Without You"), want("With Or Without You"))
        refused(row("Stay"), want("Stay With Me"))
        assertEquals("dance with me singer", AddonMatcher.queries(want("Dance With Me")).first())
        taken(row("Kesar"), want("Kesar with Singer"))
    }

    @Test fun aLanguageInACompilationsNameSaysNothingOfTheSong() {
        taken(row("Gaana", album = "Best Hindi Songs 2013"), want("Gaana", album = "Film Name"))
        taken(row("Gaana", album = "Top 50 Punjabi Hits"), want("Gaana"))
        refused(row("Gaana", album = "Film Name (Telugu)"), want("Gaana", album = "Film Name"))
        refused(row("Gaana", album = "Love Songs - Tamil"), want("Gaana", album = "Love Songs"))
        refused(row("Gaana (Tamil)"), want("Gaana"))
    }

    @Test fun anotherSpellingOfTheTitleOrArtistIsTheSameSong() {
        taken(row("Tum Hee Ho", "Arijit Singh", 262), want("Tum Hi Ho", "Mithoon, Arijit Singh", 262))
        taken(row("Chana Mereya", "Arijit Singh", 289), want("Channa Mereya", "Arijit Singh", 289))
        taken(row("Pehli Nazar Mein", "Aatif Aslam", 312), want("Pehli Nazar Mein", "Atif Aslam", 313))
        // Spelling is only forgiven when the artist and the length both agree.
        refused(row("Tum Hee Ho", "Someone Else", 262), want("Tum Hi Ho", "Arijit Singh", 262))
        refused(row("Tum Hee Ho", "Arijit Singh", 270), want("Tum Hi Ho", "Arijit Singh", 262))
    }

    @Test fun aTitleInsideALongerWordIsAnotherSong() {
        refused(row("Lovely"), want("Love"))
        taken(row("Gaana Mera"), want("Gaana Mera Film Name"))
    }

    @Test fun composerAndSingerCreditsMeetOnTheSameAlbum() {
        val target = want("Kun Sa Gaana", "Composer", 262, "Film Name")
        fun ids(vararg rows: AddonTrack) = AddonMatcher.accepted(rows.toList(), target, 5).size
        assertEquals(1, ids(row("Kun Sa Gaana", "Singer", 262, "Film Name (Original Motion Picture Soundtrack)")))
        assertEquals(0, ids(row("Kun Sa Gaana", "Singer", 262, "Another Album")))
        assertEquals(0, ids(row("Kun Sa Gaana", "Singer", 266, "Film Name")))
        assertEquals(0, ids(row("Kun Sa Gaana (Remix)", "Singer", 262, "Film Name")))
    }

    @Test fun lengthIsCheckedAgainstTheCatalogueAndWhatPlays() {
        val target = want("Gaana", sec = 262).copy(playingSec = 275)
        fun ok(sec: Int?) = AddonMatcher.accepted(listOf(row("Gaana", sec = sec)), target, 5).isNotEmpty()
        assertEquals(listOf(true, true, false, true), listOf(ok(262), ok(276), ok(290), ok(null)))
    }
}
