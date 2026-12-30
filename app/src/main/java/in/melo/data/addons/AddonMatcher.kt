/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.addons
import kotlin.math.abs
import java.text.Normalizer
import java.util.Locale
/**
 * Decides whether an add-on's row is the very recording a queued track names.
 *
 * Strict on purpose: the answer is played from the first note in place of the
 * listener's track. Titles compare by their core words and must carry the same
 * version marks (a live take or a remix is another recording), the credited
 * artists must overlap, and the runtime must agree. Japanese kana titles also
 * compare by their romanised form, so either script finds the other.
 */
internal object AddonMatcher {
    /** What is known of the queued track. */
    data class Target(
        val title: String,
        val artist: String = "",
        val durationSec: Int? = null,
        val album: String? = null,
        /** The YouTube recording queued, when it is known. */
        val videoId: String? = null,
        /** The length of the copy playing now, taken as well as [durationSec] when the two differ. */
        val playingSec: Int? = null,
    ) {
        /** How far [seconds] is from the nearest length known for the track, or null when none is. */
        fun drift(seconds: Int): Int? = listOfNotNull(durationSec, playingSec).minOfOrNull { abs(it - seconds) }
    }
    /** Searches to try in turn: title with the lead artist, the title alone, then the title in another script. */
    fun queries(target: Target): List<String> {
        val title = searchableTitle(target.title, target.artist)
        if (title.isBlank()) return emptyList()
        val artist = primaryArtist(target.artist)
        val out = if (artist.isBlank()) mutableListOf(title) else mutableListOf("$title $artist", title)
        val latin = romajiOf(title).trim()
        val otherScript = latin.takeIf { it.isNotBlank() && it != title && it.all { c -> c in LATIN_QUERY_CHARS } }
            ?: scriptMates(target.title).firstOrNull { it.isNotBlank() && it != title }
        otherScript?.let { out += it }
        return out.distinct()
    }
    internal fun searchableTitle(title: String, artist: String = ""): String =
        parseTitle(title, artist).let { (it.words + it.versions).joinToString(" ") }
    internal fun primaryArtist(artist: String): String {
        val primary = normalize(`in`.melo.data.ArtistCredits.primary(artist)).trim()
        return primary.takeUnless { it in YOUTUBE_TYPE_LABELS }.orEmpty()
    }
    fun sharesArtist(wanted: String, got: String): Boolean {
        val want = artistNames(wanted)
        val have = artistNames(got)
        return want.isNotEmpty() && have.isNotEmpty() &&
                want.any { w -> have.any { h -> sameArtist(w, h) } }
    }
    /**
     * The rows that are the queued recording, best first. A row's length has to be within [slack]
     * seconds; one that states none needs the whole title, and is measured once it is opened. The
     * artist has to be shared, unless the album is the same and the title and length agree exactly:
     * one source credits a film song's composer and another its singer.
     */
    fun accepted(candidates: List<AddonTrack>, target: Target, slack: Int): List<AddonTrack> =
        ranked(candidates.filter { creditAgrees(it, target) && lengthAgrees(it, target, slack) }, target)

    private fun creditAgrees(row: AddonTrack, target: Target): Boolean =
        target.artist.isBlank() || sharesArtist(target.artist, row.artist) || sameRelease(row, target)

    private fun lengthAgrees(row: AddonTrack, target: Target, slack: Int): Boolean =
        target.durationSec == null || withinSeconds(row, target, slack) ||
            (row.durationSec == null && sameTitleAndArtist(row, target))

    private fun sameRelease(row: AddonTrack, target: Target): Boolean =
        sameAlbum(target.album, row.album) && sameTitle(row, target) && withinSeconds(row, target, CREDIT_OVERRIDE_SEC)

    /** Candidates that match at all, best first; rows crediting the artist go ahead of rows that do not. */
    fun ranked(candidates: List<AddonTrack>, target: Target): List<AddonTrack> =
        candidates
            .mapNotNull { candidate -> score(candidate, target)?.let { candidate to it } }
            .let { scored ->
                val credited = scored.filter { (candidate, _) ->
                    artistScore(target.artist, candidate.artist) != null
                }
                credited.ifEmpty { scored }
            }
            .sortedByDescending { it.second }
            .map { it.first }
    /** A confidence score, or null when the row is another recording. */
    fun score(candidate: AddonTrack, target: Target): Int? {
        val wanted = parseTitle(target.title, target.artist)
        val got = parseTitle(candidate.title, candidate.artist)
        if (wanted.core.isBlank() || got.core.isBlank()) return null
        val shared = sharesArtist(target.artist, candidate.artist)
        val title = titleScore(wanted, got, shared && withinSeconds(candidate, target, SPELLING_SEC),
            shared && withinSeconds(candidate, target, CREDIT_OVERRIDE_SEC), candidate, target) ?: return null
        val albumMarks = albumVersionMarkers(candidate.album)
        val gotVersions = got.versions + (albumMarks intersect NOVOCAL_TAKES) + (albumMarks intersect wanted.versions)
        // A live album's row may leave "Live" to the album's name on either side.
        val wantedVersions = wanted.versions + (albumVersionMarkers(target.album) intersect got.versions)
        if (wantedVersions != gotVersions) return null
        if (wanted.remixers.isNotEmpty() && got.remixers.isNotEmpty() && wanted.remixers.none { it in got.remixers }) return null
        // The same song sung in another language is another recording.
        if (languageMarks(target.title, target.album) != languageMarks(candidate.title, candidate.album)) return null
        val creditedArtist = artistScore(target.artist, candidate.artist)
        val duration = durationScore(candidate.durationSec?.let(target::drift), allowVideoDrift = creditedArtist != null) ?: return null
        val artist = creditedArtist
            ?: CREDITS_DISAGREE.takeIf {
                withinSeconds(candidate, target, CREDIT_OVERRIDE_SEC)
            }
            ?: return null
        return BASE + title + artist + duration + albumScore(target.album, candidate.album) +
                contextScore(wanted, got)
    }

    /**
     * How well two titles agree, or null when they name different songs. A title spelled another
     * way ("Hee" for "Hi") counts only with [spellingSafe]: the same artist and length. A title
     * inside a longer one counts when the album or artist accounts for the rest, or with [closeCopy].
     */
    private fun titleScore(wanted: TitleParts, got: TitleParts, spellingSafe: Boolean, closeCopy: Boolean,
                           candidate: AddonTrack, target: Target): Int? {
        if (sameCore(wanted, got) || isTranslationMatch(wanted, got)) return TITLE_EXACT
        if (spellingSafe && soundOf(wanted.core) == soundOf(got.core)) return TITLE_SPELLING
        if (wanted.core.length <= 3 || got.core.length <= 3) return null
        if (containsCJKChar(wanted.core) || containsCJKChar(got.core)) {
            return TITLE_PART.takeIf { wanted.core.contains(got.core) || got.core.contains(wanted.core) }
        }
        val (longer, shorter) = if (wanted.words.size >= got.words.size) wanted.words to got.words else got.words to wanted.words
        if (!runOf(longer, shorter)) return null
        if (closeCopy && shorter.size > 1) return TITLE_PART
        val explained = listOf(target.album.orEmpty(), candidate.album, target.artist, candidate.artist)
            .flatMap { normalize(it).split(WORD_SPLIT) }.mapTo(HashSet()) { it.replace(NON_ALNUM, "") }
        val rest = longer.toMutableList().apply { shorter.forEach { remove(it) } }
        return TITLE_PART.takeIf { rest.all { it in explained || it in NOISE_WORDS } }
    }

    private fun sameCore(wanted: TitleParts, got: TitleParts): Boolean =
        wanted.core == got.core || romajiOf(wanted.core) == romajiOf(got.core)

    /** Whether [row] carries the whole title, not a part of it or another spelling. */
    fun sameTitle(row: AddonTrack, target: Target): Boolean {
        val wanted = parseTitle(target.title, target.artist)
        return wanted.core.isNotBlank() && sameCore(wanted, parseTitle(row.title, row.artist))
    }

    /** One form for the ways a word is written in Latin letters: "Channa" and "Chana", "Hee" and "Hi". */
    internal fun soundOf(text: String): String = SOUND_SWAPS.fold(foldLatin(text)) { word, (from, to) -> word.replace(from, to) }
        .replace(DOUBLED, "$1")

    /** Whether the whole title and a credited artist agree, asked of a row whose length cannot vouch for it. */
    fun sameTitleAndArtist(candidate: AddonTrack, target: Target): Boolean {
        val wanted = parseTitle(target.title, target.artist)
        val got = parseTitle(candidate.title, candidate.artist)
        return wanted.core.isNotBlank() && wanted.versions == got.versions && sameCore(wanted, got) &&
            sharesArtist(target.artist, candidate.artist)
    }
    fun withinSeconds(candidate: AddonTrack, target: Target, seconds: Int): Boolean {
        val drift = candidate.durationSec?.let(target::drift) ?: return false
        return drift <= seconds
    }
    internal data class TitleParts(
        val words: List<String>,
        val core: String,
        val versions: Set<String>,
        val context: Set<String>,
        /** Who a named remix is by, so two of them are told apart. */
        val remixers: Set<String> = emptySet(),
    )
    internal fun parseTitle(raw: String, artist: String = ""): TitleParts {
        val versions = sortedSetOf<String>()
        val context = mutableSetOf<String>()
        val remixers = mutableSetOf<String>()
        var text = normalize(raw)
        text = text.replace(PT_BR_FEATURING, " ")
        // "Pt. 2", "Part II" and "(Part 2)" are one mark, and part 1 is not part 2.
        val withoutParts = text.replace(PART, " ")
        if (withoutParts.any(Char::isLetterOrDigit)) {
            PART.findAll(text).forEach { match ->
                val name = if (match.groupValues[1] == "chapter") "chapter" else "part"
                versions += "$name ${PART_NUMBERS[match.groupValues[2]] ?: match.groupValues[2].trimStart('0')}"
            }
            text = withoutParts
        }
        repeat(BRACKET_PASSES) {
            if (!BRACKETED.containsMatchIn(text)) return@repeat
            text = BRACKETED.replace(text) { match ->
                classify(match.groupValues[1], versions, context, remixers)
                " "
            }
        }
        text.indexOfFirst { it == '(' || it == '[' }.takeIf { it >= 0 }?.let { open ->
            classify(text.substring(open), versions, context, remixers)
            text = text.substring(0, open)
        }
        repeat(DASH_PASSES) {
            val dash = DASH.find(text) ?: return@repeat
            val head = text.substring(0, dash.range.first)
            val tail = text.substring(dash.range.last + 1)
            text = if (isArtistName(head, artist)) {
                classify(head, versions, context, remixers)
                tail
            } else if (!hasFilingLatin(head) && hasFilingLatin(tail) && !isArtistName(tail, artist)) {
                classify(head, versions, context, remixers)
                tail
            } else {
                classify(tail, versions, context, remixers)
                head
            }
        }
        text = text.replace(FEATURING, " ")
        // "Song with Guest" credits a guest; in "Dance With Me" and "With You" the word is the title's own.
        WITH.find(text)?.takeIf { it.range.first > 0 && isArtistName(it.groupValues[1], artist) }?.let { text = text.substring(0, it.range.first) }
        val containsCJK = text.any { Character.UnicodeBlock.of(it) in CJK_BLOCKS }
        var words = text.split(WORD_SPLIT)
            .map { it.replace(NON_ALNUM, "") }
            .filter { it.isNotEmpty() && it !in JOINING_WORDS }
        while (words.size > 1) {
            val last = words.last()
            if (last in TRAILING_NOISE) words = words.dropLast(1)
            else if (last in TRAILING_TAKES) {
                versions += SAME_MARK[last] ?: last
                words = words.dropLast(1)
            } else break
        }
        val coreString = if (containsCJK) {
            text.replace(Regex("""[\s\p{Punct}・～〜ー-]+"""), "")
        } else {
            foldLatin(words.joinToString(""))
        }
        return TitleParts(
            words = words,
            core = coreString,
            versions = versions,
            context = context,
            remixers = remixers,
        )
    }
    private fun classify(
        segment: String,
        versions: MutableSet<String>,
        context: MutableSet<String>,
        remixers: MutableSet<String>,
    ) {
        val words = segment.split(WORD_SPLIT)
            .map { it.replace(NON_ALNUM, "") }
            .filter { it.isNotEmpty() }
        if (words.isEmpty()) return
        if (words.joinToString("") in NEUTRAL_SEGMENTS || isOrdinaryCut(words)) return
        val marks = words.filter { it in VERSION_WORDS }.mapTo(sortedSetOf()) { SAME_MARK[it] ?: it }
        if (marks.isNotEmpty()) {
            versions += marks
            if (marks.any { it in REWORKS }) {
                remixers += words.filter { it.length > 1 && it !in VERSION_WORDS && it !in NOISE_WORDS && it !in REMIX_FILLER }
            }
            return
        }
        context += words.filter { (it.length > 2 || containsCJKChar(it)) && it !in NOISE_WORDS }
    }
    /** "Film Version", "Single Edit", "2011 Remastered Version": a label for the recording itself. Its length tells a cut apart. */
    private fun isOrdinaryCut(words: List<String>): Boolean {
        if (words == listOf("edit")) return true
        val cut = words.filter { it in CUT_WORDS }
        val rest = words.filterNot { it in CUT_WORDS }
        // A year's own mix ("2019 Mix") was made again from the tapes.
        return cut.isNotEmpty() && rest.any { it in ORDINARY_CUTS } &&
            rest.all { it in ORDINARY_CUTS || ("mix" !in cut && YEAR.matches(it)) }
    }
    internal fun isTranslationMatch(wanted: TitleParts, got: TitleParts): Boolean {
        val wantedCJK = containsCJKChar(wanted.core) && !hasFilingLatin(wanted.core)
        val gotCJK = containsCJKChar(got.core) && !hasFilingLatin(got.core)
        val wantedLatin = hasFilingLatin(wanted.core)
        val gotLatin = hasFilingLatin(got.core)
        if ((wantedCJK && gotLatin) || (gotCJK && wantedLatin)) {
            if (foldLatin(wanted.context.joinToString("")) == got.core) return true
            if (foldLatin(got.context.joinToString("")) == wanted.core) return true
        }
        return false
    }
    private fun containsCJKChar(text: String): Boolean = text.any {
        Character.UnicodeBlock.of(it) in CJK_BLOCKS
    }
    private fun isArtistName(text: String, artist: String): Boolean {
        if (artist.isBlank()) return false
        val words =
            text.split(WORD_SPLIT).map { it.replace(NON_ALNUM, "") }.filter { it.isNotEmpty() }
        if (words.isEmpty()) return false
        val credited = normalize(artist).split(WORD_SPLIT)
            .map { it.replace(NON_ALNUM, "") }
            .filter { it.isNotEmpty() }
            .toSet()
        return words.all { it in credited }
    }
    internal fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace("&", " and ")
            .replace(CJK_OPEN, "(")
            .replace(CJK_CLOSE, ")")
    internal fun foldLatin(text: String): String = buildString(text.length) {
        text.forEach { c ->
            when {
                c == 'ı' -> append('i')
                c.code < 0x80 || Character.UnicodeScript.of(c.code) != Character.UnicodeScript.LATIN -> append(c)
                else -> Normalizer.normalize(c.toString(), Normalizer.Form.NFD).forEach {
                    if (Character.getType(it) != Character.NON_SPACING_MARK.toInt()) append(it)
                }
            }
        }
    }
    internal fun hasFilingLatin(text: String): Boolean =
        text.split(WORD_SPLIT)
            .map { it.replace(NON_ALNUM, "") }
            .filter { it.isNotEmpty() }
            .any {
                LATIN.containsMatchIn(it) && it !in VERSION_WORDS && it !in NOISE_WORDS &&
                    it !in TRAILING_NOISE && it !in JOINING_WORDS
            }
    internal fun scriptMates(raw: String): List<String> {
        val text = normalize(raw)
        val dash = DASH.find(text) ?: return emptyList()
        val head = searchableTitle(text.substring(0, dash.range.first))
        val tail = searchableTitle(text.substring(dash.range.last + 1))
        if (head.isBlank() || tail.isBlank() || head == tail) return emptyList()
        return if (romajiOf(head) == tail || romajiOf(tail) == head) listOf(head, tail)
        else emptyList()
    }
    fun romajiOf(text: String): String {
        val out = StringBuilder()
        var i = 0
        var geminate = false
        var lastVowel: Char? = null
        fun emit(roma: String) {
            var r = roma
            if (geminate) {
                geminate = false
                r = when {
                    r.startsWith("ch") -> "t$r"
                    r.startsWith("sh") -> "s$r"
                    r.startsWith("ts") -> "t$r"
                    else -> "${r[0]}$r"
                }
            }
            out.append(r)
            lastVowel = r.lastOrNull { it in "aeiou" }
        }
        while (i < text.length) {
            var c = text[i]
            if (c in 'ァ'..'ヶ') c = (c.code - 0x60).toChar()
            when (c) {
                'っ' -> { geminate = true; i++ }
                'ー' -> { lastVowel?.let(out::append); i++ }
                'ん' -> {
                    val peek = text.getOrNull(i + 1)?.let { nc ->
                        val fc = if (nc in 'ァ'..'ヶ') (nc.code - 0x60).toChar() else nc
                        KANA_ROMAJI[fc]?.firstOrNull()
                    }
                    emit(if (peek == 'b' || peek == 'm' || peek == 'p') "m" else "n")
                    i++
                }
                else -> {
                    val base = KANA_ROMAJI[c]
                    if (base == null) {
                        out.append(c); lastVowel = null; geminate = false; i++
                    } else {
                        val n1 = text.getOrNull(i + 1)?.let { nc ->
                            if (nc in 'ァ'..'ヶ') (nc.code - 0x60).toChar() else nc
                        }
                        val small = n1?.let { SMALL_Y[it] ?: SMALL_V[it] }
                        if (small != null) {
                            val cons = CONS_OVERRIDES.entries
                                .firstOrNull { base.startsWith(it.key) }?.value
                                ?: base.dropLast(1)
                            val glide = if (cons == "sh" || cons == "ch" || cons == "j") small.removePrefix("y") else small
                            emit(cons + glide)
                            i += 2
                        } else {
                            emit(base); i++
                        }
                    }
                }
            }
        }
        return out.toString()
    }
    private fun artistScore(wanted: String, got: String): Int? {
        val want = artistNames(wanted)
        val have = artistNames(got)
        if (want.isEmpty() || have.isEmpty()) return 0
        val shared = sharesArtist(wanted, got)
        if (!shared) return null
        return if (want == have) ARTIST_EXACT else ARTIST_SHARED
    }
    internal fun artistNames(value: String): Set<List<String>> = `in`.melo.data.ArtistCredits.candidates(value).map { foldLatin(normalize(it)) }
        .map { name ->
            name.split(WORD_SPLIT)
                .map { it.replace(NON_ALNUM, "") }
                .filter { it.length > 1 }
        }
        .filter { it.isNotEmpty() }
        .toSet()
    private fun sameArtist(a: List<String>, b: List<String>) = runOf(a, b) || runOf(b, a) ||
        (a.size > 1 && a.map(::soundOf) == b.map(::soundOf))
    private fun runOf(outer: List<String>, inner: List<String>): Boolean {
        if (inner.isEmpty() || inner.size > outer.size) return false
        return (0..outer.size - inner.size).any { at ->
            outer.subList(at, at + inner.size) == inner
        }
    }
    private fun durationScore(drift: Int?, allowVideoDrift: Boolean = false): Int? {
        if (drift == null) return 0
        return when {
            drift > DURATION_LIMIT_SEC && allowVideoDrift && drift <= VIDEO_DURATION_LIMIT_SEC -> 0
            drift > DURATION_LIMIT_SEC -> null
            drift <= DURATION_TIGHT_SEC -> DURATION_TIGHT
            else -> DURATION_LOOSE
        }
    }
    /** The languages a title or an album's name calls out ("Gee (Japanese Ver.)"). */
    private fun languageMarks(title: String, album: String?): Set<String> =
        languagesIn(normalize(title)) + albumLanguages(normalize(album.orEmpty()))

    /** "Best Hindi Songs" says where a song was collected, not that it is a Hindi version; "Film (Hindi)" does. */
    private fun albumLanguages(album: String): Set<String> {
        val body = album.replace(BRACKETED, " ").replace(DASH_TAIL, " ")
        val collected = body.split(WORD_SPLIT).any { it.replace(NON_ALNUM, "") in COLLECTION_WORDS }
        return if (collected) languagesIn(album) - languagesIn(body) else languagesIn(album)
    }

    private fun languagesIn(text: String): Set<String> = text.split(WORD_SPLIT)
        .map { it.replace(NON_ALNUM, "") }
        .filterTo(sortedSetOf()) { it in LANGUAGE_MARKS }

    /** Whether two album names are the same album, ignoring edition words. False when either is unknown. */
    internal fun sameAlbum(wanted: String?, got: String?): Boolean {
        val want = albumKey(wanted) ?: return false
        return want == albumKey(got)
    }

    private fun albumScore(wanted: String?, got: String?): Int {
        val want = albumKey(wanted) ?: return 0
        val have = albumKey(got) ?: return 0
        return if (want == have) ALBUM_EXACT else 0
    }
    internal fun albumVersionMarkers(album: String?): Set<String> =
        if (album.isNullOrBlank()) emptySet() else parseTitle(album).versions
    private fun albumKey(value: String?): String? {
        var text = normalize(value.orEmpty()).trim()
        if (text.isEmpty()) return null
        repeat(BRACKET_PASSES) { text = BRACKETED.replace(text, " ") }
        val words = text.split(WORD_SPLIT)
            .map { it.replace(NON_ALNUM, "") }
            .filter { it.isNotEmpty() && it !in ALBUM_NOISE_WORDS }
        return words.joinToString("").takeIf { it.isNotEmpty() }
    }
    private fun contextScore(wanted: TitleParts, got: TitleParts): Int =
        if (wanted.context.any { it in got.context }) CONTEXT_SHARED else 0
    // Score weights.
    private const val BASE = 100
    private const val TITLE_EXACT = 30
    private const val TITLE_SPELLING = 10
    private const val TITLE_PART = 0
    /** How close the lengths have to be before a title spelled another way is taken. */
    private const val SPELLING_SEC = 3
    private const val ARTIST_EXACT = 25
    private const val ARTIST_SHARED = 10
    private const val CREDITS_DISAGREE = -30
    private const val CREDIT_OVERRIDE_SEC = 2
    private const val DURATION_TIGHT = 40
    private const val DURATION_LOOSE = 15
    private const val ALBUM_EXACT = 35
    private const val CONTEXT_SHARED = 20
    private const val DURATION_TIGHT_SEC = 3
    const val DURATION_LIMIT_SEC = 30
    private const val VIDEO_DURATION_LIMIT_SEC = 90
    private const val BRACKET_PASSES = 3
    private const val DASH_PASSES = 3
    private val CJK_BLOCKS = setOf(
        Character.UnicodeBlock.HIRAGANA,
        Character.UnicodeBlock.KATAKANA,
        Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS,
        Character.UnicodeBlock.HANGUL_SYLLABLES,
    )
    private val BRACKETED = Regex("""[(\[]([^()\[\]]*)[)\]]""")
    private val DASH = Regex("""\s+[-–—|]+\s+""")
    private val FEATURING = Regex("""\b(feat|ft|featuring)\b.*""")
    private val WITH = Regex("""\bwith\b(.*)""")
    private val DASH_TAIL = Regex("""\s+[-–—|]+\s+.*$""")
    /** A numbered part. A Roman numeral or a number word counts only at the end, so "the part I love" stays whole. */
    private val PART = Regex("""[,:]?\s*\b(part|pt|chapter)\b\.?\s*(\d+|(?:[ivx]+|one|two|three|four)(?=\s*(?:$|[)\](\[,:\-–|])))""")
    private val PART_NUMBERS = mapOf("i" to "1", "ii" to "2", "iii" to "3", "iv" to "4", "v" to "5", "vi" to "6", "vii" to "7",
        "viii" to "8", "ix" to "9", "x" to "10", "one" to "1", "two" to "2", "three" to "3", "four" to "4")
    private val YEAR = Regex("""(?:19|20)\d{2}""")
    /** Spellings that stand for one sound when Hindi and its neighbours are written in Latin letters. */
    private val SOUND_SWAPS = listOf(Regex("ee|y") to "i", Regex("oo") to "u", Regex("ph") to "f", Regex("w") to "v",
        Regex("ck|q") to "k", Regex("(?<=[bcdgjkt])h|h$") to "")
    private val DOUBLED = Regex("""(\p{L})\1+""")
    private val PT_BR_FEATURING = Regex(
        """\bpart\.\s+(?!(?:\d|[ivx]+\b))[^)\]]*[)\]]?|\bpart\s+(?:esp\.?|especial)\b[^)\]]*[)\]]?""",
        RegexOption.IGNORE_CASE,
    )
    private val WORD_SPLIT = Regex("""[\s.·~〜]+""")
    private val NON_ALNUM = Regex("""[^\p{L}\p{N}]""")
    private val LATIN = Regex("[a-z0-9]")
    private const val LATIN_QUERY_CHARS = "abcdefghijklmnopqrstuvwxyz0123456789 "
    private val KANA_ROMAJI: Map<Char, String> = run {
        fun row(consonant: String, kana: String, vowels: String = "aiueo"): Map<Char, String> =
            kana.toList().zip(vowels.toList()).associate { (k, v) -> k to "$consonant$v" }
        buildMap {
            putAll(row("", "あいうえお"))
            putAll(row("k", "かきくけこ")); putAll(row("g", "がぎぐげご"))
            putAll(row("s", "さしすせそ")); put('し', "shi")
            putAll(row("z", "ざじずぜぞ")); put('じ', "ji")
            putAll(row("t", "たちつてと")); put('ち', "chi"); put('つ', "tsu")
            putAll(row("d", "だぢづでど")); put('ぢ', "ji"); put('づ', "zu")
            putAll(row("n", "なにぬねの"))
            putAll(row("h", "はひふへほ")); put('ふ', "fu")
            putAll(row("b", "ばびぶべぼ")); putAll(row("p", "ぱぴぷぺぽ"))
            putAll(row("m", "まみむめも"))
            put('や', "ya"); put('ゆ', "yu"); put('よ', "yo")
            putAll(row("r", "らりるれろ"))
            put('わ', "wa"); put('を', "wo"); put('ん', "n")
            put('ゔ', "vu")
            put('ぁ', "a"); put('ぃ', "i"); put('ぅ', "u"); put('ぇ', "e"); put('ぉ', "o")
            put('ゃ', "ya"); put('ゅ', "yu"); put('ょ', "yo"); put('ゎ', "wa")
            put('ゕ', "ka"); put('ゖ', "ke")
        }
    }
    private val SMALL_Y = mapOf('ゃ' to "ya", 'ゅ' to "yu", 'ょ' to "yo")
    private val SMALL_V = mapOf('ぁ' to "a", 'ぃ' to "i", 'ぅ' to "u", 'ぇ' to "e", 'ぉ' to "o")
    private val CONS_OVERRIDES = mapOf(
        "shi" to "sh", "chi" to "ch", "tsu" to "ts", "fu" to "f", "ji" to "j", "zu" to "z",
    )
    private val CJK_OPEN = Regex("[「『【〈《〔［｛]")
    private val CJK_CLOSE = Regex("[」』】〉》〕］｝]")
    private val VERSION_WORDS = setOf(
        "remix", "remixes", "rmx", "refix", "flip", "bootleg", "mashup", "medley",
        "live", "concert", "unplugged", "acoustic", "instrumental", "karaoke",
        "vocals", "vocal", "acapella", "acappella", "backing", "stems", "stem",
        "cover", "demo", "reprise", "remake", "rework", "extended", "edit",
        "version", "ver", "mix", "dub", "vip", "session", "sessions",
        "sped", "slowed", "reverb", "nightcore", "lofi", "orchestral", "symphonic",
        "part", "pt", "chapter",
        "カバー", "カラオケ", "リミックス", "ライブ", "アコースティック",
        "インスト", "バージョン", "歌ってみた", "踊ってみた", "弾いてみた",
        "翻唱", "现场", "混音",
        "커버", "라이브", "리믹스",
    )
    /** One word for the marks that are written several ways. */
    private val SAME_MARK = mapOf("ver" to "version", "pt" to "part", "rmx" to "remix", "remixes" to "remix",
        "acappella" to "acapella", "vocals" to "vocal", "sessions" to "session", "stems" to "stem")
    private val REWORKS = setOf("remix", "refix", "flip", "bootleg", "rework", "edit", "mix")
    private val REMIX_FILLER = setOf("by", "dj")
    private val CUT_WORDS = setOf("version", "ver", "edit", "mix", "cut")
    private val ORDINARY_CUTS = setOf(
        "album", "original", "single", "radio", "stereo", "mono", "studio", "full", "standard", "explicit", "deluxe",
        "film", "movie", "motion", "picture", "video", "audio", "soundtrack", "ost", "main", "title", "official", "lyrical", "lyric",
        "remaster", "remastered", "digital",
    )
    private val COLLECTION_WORDS = setOf(
        "hits", "superhits", "songs", "collection", "playlist", "essentials", "classics", "melodies", "best", "greatest", "top",
    )
    private val LANGUAGE_MARKS = setOf(
        "english", "korean", "japanese", "chinese", "mandarin", "cantonese", "hindi", "tamil",
        "telugu", "punjabi", "bengali", "marathi", "malayalam", "kannada", "gujarati", "spanish",
        "french", "german", "italian", "portuguese", "arabic", "turkish", "russian", "thai",
        "vietnamese", "indonesian",
    )
    private val TRAILING_TAKES = setOf(
        "instrumental", "karaoke", "acapella", "acappella", "remix", "rmx", "nightcore",
    )
    private val NOVOCAL_TAKES = setOf(
        "instrumental", "karaoke", "acapella", "acappella", "backing", "stems", "stem",
    )
    private val NEUTRAL_SEGMENTS = setOf(
        "albumversion", "originalversion", "originalmix", "singleversion",
        "radioversion", "radioedit", "stereoversion", "monoversion",
        "studioversion", "fullversion", "standardversion", "explicitversion",
        "deluxeversion", "originaltrack",
    )
    private val YOUTUBE_TYPE_LABELS = setOf(
        "música", "musica", "vídeo", "video", "song", "album", "álbum", "artista", "artist",
    )
    private val NOISE_WORDS = setOf(
        "official", "video", "audio", "lyrics", "lyric", "lyrical", "visualizer",
        "song", "songs", "full", "music", "the", "and", "from", "feat", "ft",
        "featuring", "with", "new", "latest", "free", "download", "remaster",
        "remastered", "explicit", "clean", "bonus", "track", "deluxe", "original",
        "album", "single", "hd", "hq", "4k", "mp3",
    )
    private val ALBUM_NOISE_WORDS = setOf(
        "album", "deluxe", "edition", "expanded", "remaster", "remastered",
        "version", "explicit", "clean", "bonus", "anniversary",
    )
    private val TRAILING_NOISE = setOf(
        "song", "songs", "video", "audio", "lyrics", "lyric", "lyrical",
        "official", "full", "hd", "hq", "4k", "mp3", "ost", "soundtrack",
    )
    private val JOINING_WORDS = setOf("and")
}
