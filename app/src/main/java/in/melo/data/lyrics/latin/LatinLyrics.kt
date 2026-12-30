/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics.latin

import `in`.melo.data.model.Lyrics
import `in`.melo.data.model.SyncedLine
import `in`.melo.data.model.SyncedWord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer

/** Where lyrics in another script show their Latin letters. */
enum class LatinLyricsMode(val key: String) {
    Off("off"),
    Under("under"),
    Instead("instead");

    companion object {
        fun of(key: String?): LatinLyricsMode = entries.firstOrNull { it.key == key } ?: Off
    }
}

/**
 * A song's lyrics as shown, with their Latin letters. It is a copy for the screen: the lyrics that
 * are saved, exported and translated stay in the script they came in.
 */
object LatinLyrics {
    /** Whether any line of [lyrics] can be written in Latin letters here. */
    suspend fun isAvailable(lyrics: Lyrics): Boolean = withContext(Dispatchers.Default) {
        // Told without opening the dictionary: this is asked of every song, with Latin letters off too.
        val writer = writerFor(lyrics) { null }
        writer.needsDictionary || lyrics.synced?.any { writer.write(it.line).isChanged } == true ||
            lyrics.plain?.any { writer.write(it.substringBefore('\n')).isChanged } == true
    }

    /** Whether some of [lyrics] can only be read with the Japanese dictionary. */
    suspend fun needsJapanese(lyrics: Lyrics): Boolean = withContext(Dispatchers.Default) { writerFor(lyrics).needsDictionary }

    suspend fun shown(lyrics: Lyrics, mode: LatinLyricsMode): Lyrics =
        if (mode == LatinLyricsMode.Off) lyrics else withContext(Dispatchers.Default) { apply(lyrics, mode) }

    internal fun apply(lyrics: Lyrics, mode: LatinLyricsMode): Lyrics {
        if (mode == LatinLyricsMode.Off) return lyrics
        val writer = writerFor(lyrics)
        val under = mode == LatinLyricsMode.Under
        return lyrics.copy(
            synced = lyrics.synced?.map { if (under) under(it, writer) else instead(it, writer) },
            plain = lyrics.plain?.map { if (under) it else insteadPlain(it, writer) },
            plainLatin = if (under) lyrics.plain?.map { latinOf(it.substringBefore('\n'), writer) } else null,
        )
    }

    private fun writerFor(lyrics: Lyrics, japanese: () -> JapaneseReader? = JapaneseDictionary::reader) = LatinWriter(
        (lyrics.synced?.map { it.line } ?: lyrics.plain).orEmpty().joinToString("\n"), HanSounds.system, japanese,
    )

    private fun latinOf(line: String, writer: LatinWriter): String? =
        writer.write(line).takeIf { it.isChanged }?.text?.takeIf(String::isNotBlank)

    /** Only the words sung: a translation carried below them stays as it is. */
    private fun insteadPlain(entry: String, writer: LatinWriter): String {
        val sung = entry.substringBefore('\n')
        return writer.write(sung).text + entry.drop(sung.length)
    }

    private fun under(line: SyncedLine, writer: LatinWriter) = line.copy(romanization = latinOf(line.line, writer))

    private fun instead(line: SyncedLine, writer: LatinWriter) = line.copy(
        line = writer.write(line.line).text,
        words = line.words?.let { words(it, writer) },
    )

    /**
     * The timed pieces in Latin letters, each keeping its moment. They are written as whole words,
     * since a letter's sound can depend on the next piece, and then cut where the pieces were.
     */
    internal fun words(words: List<SyncedWord>, writer: LatinWriter): List<SyncedWord> {
        val ends = IntArray(words.size)
        val joined = StringBuilder()
        words.forEachIndexed { i, word ->
            if (i > 0 && word.startsNewWord) joined.append(' ')
            joined.append(Normalizer.normalize(word.word, Normalizer.Form.NFC))
            ends[i] = joined.length
        }
        val latin = writer.write(joined.toString())
        // A mark that only joins up when the pieces meet would move every cut after it.
        if (latin.source.length != joined.length) return words.map { it.copy(word = writer.write(it.word).text) }
        val out = mutableListOf<SyncedWord>()
        var startsNewWord = false
        words.forEachIndexed { i, word ->
            val from = if (i == 0) 0 else ends[i - 1]
            val cut = latin.slice(from, ends[i])
            val text = cut.trim()
            // Chinese and Japanese have no spaces of their own; their Latin letters do.
            startsNewWord = startsNewWord || word.startsNewWord || (out.isNotEmpty() && cut.startsWith(' '))
            // A piece whose sound went to its neighbour has nothing left to show.
            if (text.isEmpty()) return@forEachIndexed
            out += word.copy(word = text, startsNewWord = startsNewWord)
            startsNewWord = false
        }
        return out
    }
}
