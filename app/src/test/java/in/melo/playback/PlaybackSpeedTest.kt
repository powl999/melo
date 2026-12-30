/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import `in`.melo.data.decodePins
import `in`.melo.data.encodePins
import `in`.melo.data.librivox.LibriVox
import `in`.melo.data.model.toMusic
import `in`.melo.data.model.toSong
import `in`.melo.data.preferences.AppSettings
import `in`.melo.data.preferences.SHOW_SPEEDS_KEPT
import `in`.melo.data.preferences.SpeedHold
import `in`.melo.data.preferences.holdOf
import `in`.melo.data.preferences.show
import `in`.melo.data.preferences.speedFor
import `in`.melo.data.preferences.speedNumber
import `in`.melo.data.preferences.speedOf
import `in`.melo.data.preferences.speedPresets
import `in`.melo.data.preferences.speedStep
import `in`.melo.data.preferences.withPodcastSpeed
import `in`.melo.data.preferences.withSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class PlaybackSpeedTest {
    private val song = Music("spotify:track:1", "Paper Harbour", "Nola Vantreese", MusicKind.Track)
    private val episode = Music("ytm:abc", "Why bridges hum", "The Quiet Engine", MusicKind.Track, showId = "ytmpodcast:quiet")
    private val otherShow = episode.copy(id = "ytm:def", showId = "ytmpodcast:other")
    private fun AppSettings.plays(track: Music, hold: SpeedHold? = null) = speedFor(track.show, this, hold)

    @Test fun nothingChangesUntilASpeedIsChosen() {
        val fresh = AppSettings()
        assertEquals(1f, fresh.plays(song))
        assertEquals(1f, fresh.plays(episode))
        assertEquals(false, fresh.skipSilence)
    }

    @Test fun aSongAfterAPodcastGoesBackToTheMusicSpeed() {
        val settings = AppSettings(podcastSpeed = 150)
        assertEquals(1.5f, settings.plays(episode))
        assertEquals(1f, settings.plays(song))
    }

    @Test fun aPodcastAfterASongTakesThePodcastSpeed() {
        val settings = AppSettings(musicSpeed = 125, podcastSpeed = 175)
        assertEquals(1.25f, settings.plays(song))
        assertEquals(1.75f, settings.plays(episode))
    }

    @Test fun aShowKeepsASpeedOfItsOwn() {
        val settings = AppSettings(podcastSpeed = 125).withSpeed(episode.show, 200)
        assertEquals(2f, settings.plays(episode))
        assertEquals(1.25f, settings.plays(otherShow))
        assertEquals(1f, settings.plays(song))
        // Even when the speed of all the others is moved, unless it was moved from this show's page.
        assertEquals(2f, settings.withPodcastSpeed(otherShow.show, 150).plays(episode))
        assertEquals(1.5f, settings.withPodcastSpeed(episode.show, 150).plays(episode))
    }

    @Test fun aShowCanBeSetToNormalWhileTheOthersAreFaster() {
        assertEquals(1f, AppSettings(podcastSpeed = 200).withSpeed(episode.show, 100).plays(episode))
    }

    @Test fun roomsCastingAndBitPerfectPlayAtNormalSpeedAndForgetNothing() {
        val settings = AppSettings(musicSpeed = 150, podcastSpeed = 200)
        SpeedHold.entries.forEach { hold ->
            assertEquals(1f, settings.plays(song, hold))
            assertEquals(1f, settings.plays(episode, hold))
        }
        assertEquals(1.5f, settings.plays(song))
        assertNull(holdOf(casting = false, room = false, bitPerfect = false))
        assertEquals(SpeedHold.ROOM, holdOf(casting = false, room = true, bitPerfect = true))
        assertEquals(SpeedHold.CASTING, holdOf(casting = true, room = false, bitPerfect = true))
        assertEquals(SpeedHold.BIT_PERFECT, holdOf(casting = false, room = false, bitPerfect = true))
    }

    @Test fun aRestoredQueueStillKnowsItsShows() {
        val back = LastQueue.decodeTracks(LastQueue.encodeTracks(listOf(song, episode)))
        assertEquals(listOf(song, episode), back)
        val settings = AppSettings().withSpeed(episode.show, 150)
        assertEquals(listOf(1f, 1.5f), back.map { settings.plays(it) })
    }

    @Test fun aSavedEpisodeStillKnowsItsShow() =
        assertEquals(listOf(null, episode.showId), decodePins(encodePins(listOf(song, episode))).map { it.showId })

    @Test fun theShowSurvivesTheAppsOwnModels() = assertEquals(episode.showId, episode.toSong().toMusic().showId)

    @Test fun aBookIsKnownByItsChapters() {
        val chapter = Music(LibriVox.trackIdOf("some_book", "chapter_01.mp3"), "One", "Reader", MusicKind.Track)
        val next = chapter.copy(id = LibriVox.trackIdOf("some_book", "chapter_02.mp3"))
        assertEquals("librivox:some_book", chapter.show)
        assertEquals(chapter.show, next.show)
        assertNull(song.show)
    }

    @Test fun theSettingsAreWrittenDownAndReadBack() {
        val settings = AppSettings(musicSpeed = 95, podcastSpeed = 250, skipSilence = true)
            .withSpeed("ytmpodcast:a", 125).withSpeed("ytmpodcast:b", 300)
        val back = AppSettings.fromJson(settings.toJson())
        assertEquals(settings.showSpeeds, back.showSpeeds)
        assertEquals(listOf(95, 250, true), listOf(back.musicSpeed, back.podcastSpeed, back.skipSilence))
    }

    @Test fun speedsOutOfRangeAreBroughtBackIn() {
        val odd = AppSettings().toJson().put("musicSpeed", 900).put("podcastSpeed", 3)
        val back = AppSettings.fromJson(odd)
        assertEquals(200, back.musicSpeed)
        assertEquals(50, back.podcastSpeed)
        assertEquals(125, speedStep(126.4f, false))
        assertEquals(200, speedStep(300f, false))
        assertEquals(300, speedStep(300f, true))
        assertEquals(100, speedStep(Float.NaN, true))
    }

    @Test fun onlySoManyShowsAreRememberedAndTheOldestGoFirst() {
        val all = (0..SHOW_SPEEDS_KEPT).fold(AppSettings()) { settings, n -> settings.withSpeed("show$n", 150) }
        assertEquals(SHOW_SPEEDS_KEPT, all.showSpeeds.size)
        assertNull(all.showSpeeds["show0"])
        assertEquals(150, all.speedOf("show$SHOW_SPEEDS_KEPT"))
        // Changing one again makes it the newest.
        val touched = all.withSpeed("show1", 175).withSpeed("another", 150)
        assertEquals(175, touched.showSpeeds["show1"])
        assertNull(touched.showSpeeds["show2"])
    }

    @Test fun podcastsHaveTwoMorePresets() {
        assertEquals(listOf(75, 100, 125, 150, 175, 200), speedPresets(false))
        assertEquals(listOf(250, 300), speedPresets(true) - speedPresets(false).toSet())
        assertTrue(speedPresets(true).all { it == speedStep(it.toFloat(), true) })
    }

    @Test fun aSpeedIsWrittenAsTheLanguageWritesNumbers() {
        assertEquals("1.25", speedNumber(125, Locale.US))
        assertEquals("1,25", speedNumber(125, Locale.GERMANY))
        assertEquals("1", speedNumber(100, Locale.US))
        assertNotEquals(speedNumber(105, Locale.US), speedNumber(110, Locale.US))
    }
}
