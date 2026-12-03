/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics

import `in`.melo.data.model.Lyrics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-demand lyric translation.
 *
 * No translation model is installed on the phone: one per language would cost tens of megabytes,
 * and a translated song is a few kilobytes. Lines go out in a few batched requests, and the answer
 * is kept in a bounded cache under the app's cache directory, which Android may reclaim.
 */
object LyricsTranslation {
    sealed interface Result {
        /** One entry per line asked for; null where that line was blank. */
        data class Translated(val lines: List<String?>, val sourceLanguage: String, val fromCache: Boolean) : Result
        data class SameLanguage(val language: String) : Result
        data object Unavailable : Result
    }

    private const val ENDPOINT = "https://translate.googleapis.com/translate_a/single"
    private const val INPUT_TOOLS_ENDPOINT = "https://inputtools.google.com/request"
    private const val USER_AGENT = "Melo"
    private const val CACHE_VERSION = 3
    /** A song rarely has more lines the translator skipped; past this, the rest stay as they are. */
    private const val MAX_LINE_RETRIES = 24
    private const val CACHE_DIRECTORY = "lyrics_translation_v1"
    private const val MAX_CACHE_BYTES = 2L * 1024L * 1024L
    private const val MAX_BATCH_CHARS = 3_500
    private const val MAX_PARALLEL_REQUESTS = 2

    // Input Tools turns ASCII digits into the destination script, so the private-use wrapper is
    // matched rather than the counter. Either private-use character closes it: a Chinese answer
    // comes back with the closing U+E001 turned into a second U+E000.
    private val markerRegex = Regex("\\uE000[^\\uE000\\uE001]*[\\uE000\\uE001]")

    /** A batch's answer, cut back into one string per line it was sent. */
    internal fun splitMarked(body: String): List<String> = body.split(markerRegex).map(String::trim)

    private val json = Json { ignoreUnknownKeys = true }
    private val diskMutex = Mutex()
    private val memory = object {
        private val entries = object : LinkedHashMap<String, CachedTranslation>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: Map.Entry<String, CachedTranslation>) = size > 12
        }

        @Synchronized fun get(key: String): CachedTranslation? = entries[key]

        @Synchronized fun put(key: String, value: CachedTranslation) {
            entries[key] = value
        }
    }

    /** Where translations are kept between runs; null keeps them in memory only. */
    @Volatile
    var cacheDir: File? = null

    private val client by lazy {
        OkHttpClient.Builder()
            .callTimeout(12, TimeUnit.SECONDS)
            .connectTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    @Serializable
    private data class CachedTranslation(
        val version: Int = CACHE_VERSION,
        val sourceLanguage: String,
        val targetLanguage: String,
        val texts: List<String>,
    )

    private data class TextSlot(val lineIndex: Int, val text: String, val sectionHeader: Boolean)
    private data class Batch(val slots: List<TextSlot>, val payload: String)
    private data class BatchAnswer(val translations: List<String>, val sourceLanguage: String, val sourceWeight: Int)

    /**
     * The language "follow the app" means. Only the base language is kept, except for Chinese:
     * bare "zh" comes back Simplified, so the script decides between zh-TW and zh-CN.
     */
    fun appTarget(locale: Locale): String {
        val language = locale.language.lowercase(Locale.ROOT)
        if (language != "zh") return language.ifBlank { "en" }
        val traditional = locale.script.equals("Hant", ignoreCase = true) ||
            locale.country.uppercase(Locale.ROOT) in setOf("TW", "HK", "MO")
        return if (traditional) "zh-TW" else "zh-CN"
    }

    /** The text of each line as it should be translated, one entry per line of [lyrics]. */
    fun sourceLines(lyrics: Lyrics): List<String> =
        lyrics.synced?.map { it.line } ?: lyrics.plain?.map { it.substringBefore('\n') } ?: emptyList()

    /** [lyrics] with [lines] (from [translate], index for index) as each line's translation. */
    fun apply(lyrics: Lyrics, lines: List<String?>): Lyrics {
        val synced = lyrics.synced
        return if (synced != null) {
            // The asked-for translation replaces whatever the lyrics source put under its lines,
            // which can be another line of the song: a line with nothing to translate shows nothing.
            lyrics.copy(synced = synced.mapIndexed { index, line ->
                line.copy(translation = lines.getOrNull(index)?.takeIf(String::isNotBlank))
            })
        } else {
            lyrics.copy(plainTranslations = lines)
        }
    }

    suspend fun translate(trackId: String, lines: List<String>, targetLanguageTag: String): Result {
        // Sent as given rather than reduced to a base language: zh-CN and zh-TW are one language
        // in two scripts. The narrowing happens only in [sameLanguage].
        val target = targetLanguageTag.trim()
        if (target.isBlank() || lines.isEmpty()) return Result.Unavailable

        val slots = flatten(lines)
        if (slots.isEmpty()) return Result.Unavailable
        val cacheKey = cacheKey(trackId, target, slots)
        val cached = memory.get(cacheKey) ?: readCache(cacheKey)?.also { memory.put(cacheKey, it) }
        if (cached != null && cached.version == CACHE_VERSION && cached.texts.size == slots.size) {
            return if (sameLanguage(cached.sourceLanguage, target)) Result.SameLanguage(cached.sourceLanguage)
            else Result.Translated(rebuild(lines.size, slots, cached.texts), cached.sourceLanguage, fromCache = true)
        }

        val batches = batches(slots)
        val answers = coroutineScope {
            // Two short requests at a time keeps a long song fast without taking every connection
            // playback might want.
            batches.chunked(MAX_PARALLEL_REQUESTS).flatMap { group ->
                group.map { batch -> async { requestBatch(batch, target) } }.awaitAll()
            }
        }
        if (answers.any { it == null }) return Result.Unavailable
        val complete = answers.filterNotNull()
        val source = complete
            .groupBy { canonicalLanguage(it.sourceLanguage) }
            .maxByOrNull { (_, values) -> values.sumOf { it.sourceWeight } }
            ?.key
            .orEmpty()
        if (source.isBlank()) return Result.Unavailable

        var translated = complete.flatMap { it.translations }
        if (translated.size != slots.size) return Result.Unavailable

        // Auto-detection understands most Latin-script Hindi, Urdu or Punjabi, but sometimes hands
        // phrases back unchanged. When any line of a Latin-script song survived untouched, restore
        // the detected language's own script and translate that; only the lines that came back
        // unchanged take the new answer, so names and truly bilingual lyrics do not get worse.
        if (
            !sameLanguage(source, target) &&
            predominantlyLatin(slots) &&
            unchangedWeight(slots, translated) > 0
        ) {
            // One request per line: a converted batch can lose its line markers and shift every
            // answer after it onto the wrong line.
            val unchanged = slots.indices.filter { comparable(slots[it].text) == comparable(translated[it]) }.take(MAX_LINE_RETRIES)
            val retried = retryRomanizedLines(unchanged.map { slots[it] }, source, target)
            if (retried != null) {
                val updated = translated.toMutableList()
                unchanged.zip(retried).forEach { (index, text) ->
                    if (text != null && comparable(text) != comparable(slots[index].text)) updated[index] = text
                }
                translated = updated
            }
        }
        val entry = CachedTranslation(sourceLanguage = source, targetLanguage = target, texts = translated)
        memory.put(cacheKey, entry)
        writeCache(cacheKey, entry)

        return if (sameLanguage(source, target)) Result.SameLanguage(source)
        else Result.Translated(rebuild(lines.size, slots, translated), source, fromCache = false)
    }

    private fun flatten(lines: List<String>): List<TextSlot> = buildList {
        lines.forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isBlank()) return@forEachIndexed
            val header = line.length > 2 && line.startsWith('[') && line.endsWith(']')
            add(TextSlot(index, if (header) line.substring(1, line.length - 1).trim() else line, header))
        }
    }

    private fun rebuild(size: Int, slots: List<TextSlot>, translated: List<String>): List<String?> {
        val out = arrayOfNulls<String>(size)
        // A line handed back as it was has no translation to show under it.
        slots.zip(translated).forEach { (slot, text) ->
            if (comparable(slot.text) == comparable(text)) return@forEach
            out[slot.lineIndex] = if (slot.sectionHeader) "[$text]" else text
        }
        return out.toList()
    }

    private fun batches(slots: List<TextSlot>): List<Batch> {
        val result = mutableListOf<Batch>()
        var current = mutableListOf<TextSlot>()
        var length = 0

        fun flush() {
            if (current.isEmpty()) return
            result += Batch(current.toList(), payload(current))
            current = mutableListOf()
            length = 0
        }

        slots.forEach { slot ->
            val added = slot.text.length + if (current.isEmpty()) 0 else 8
            if (current.isNotEmpty() && length + added > MAX_BATCH_CHARS) flush()
            current += slot
            length += added
        }
        flush()
        return result
    }

    private fun payload(slots: List<TextSlot>): String = buildString {
        slots.forEachIndexed { index, slot ->
            if (index > 0) append('\n').append(marker(index)).append('\n')
            append(slot.text)
        }
    }

    private fun marker(index: Int): String = "\uE000${index.toString().padStart(4, '0')}\uE001"

    private suspend fun requestBatch(batch: Batch, target: String, sourceLanguage: String = "auto"): BatchAnswer? {
        val body = FormBody.Builder()
            .add("client", "dict-chrome-ex")
            .add("sl", sourceLanguage)
            .add("tl", target)
            .add("dt", "t")
            .add("q", batch.payload)
            .build()
        val response = post(ENDPOINT, body) ?: return null
        return runCatching {
            val root = json.parseToJsonElement(response).jsonArray
            val translatedBody = root[0].jsonArray.joinToString(separator = "") { segment ->
                segment.jsonArray.getOrNull(0)?.jsonPrimitive?.contentOrNull.orEmpty()
            }
            val source = root.getOrNull(2)?.jsonPrimitive?.contentOrNull.orEmpty()
            val parts = splitMarked(translatedBody)
            if (parts.size != batch.slots.size || parts.any { it.isBlank() }) return@runCatching null
            BatchAnswer(parts, source, batch.payload.length)
        }.getOrNull()
    }

    private suspend fun retryRomanizedLines(lines: List<TextSlot>, sourceLanguage: String, target: String): List<String?>? =
        coroutineScope {
            val source = canonicalLanguage(sourceLanguage)
            if (source.isBlank() || source == "en" || lines.isEmpty()) return@coroutineScope null
            lines.chunked(MAX_PARALLEL_REQUESTS).flatMap { group ->
                group.map { slot ->
                    async {
                        val native = requestNativeScript(slot.text, source) ?: return@async null
                        requestBatch(Batch(listOf(slot), native), target, source)?.translations?.singleOrNull()
                    }
                }.awaitAll()
            }
        }

    private suspend fun requestNativeScript(text: String, sourceLanguage: String): String? {
        val body = FormBody.Builder()
            .add("text", text)
            .add("itc", "$sourceLanguage-t-i0-und")
            .add("num", "1")
            .add("cp", "0")
            .add("cs", "1")
            .add("ie", "utf-8")
            .add("oe", "utf-8")
            .build()
        val response = post(INPUT_TOOLS_ENDPOINT, body) ?: return null
        return runCatching {
            val root = json.parseToJsonElement(response).jsonArray
            if (root.getOrNull(0)?.jsonPrimitive?.contentOrNull != "SUCCESS") return@runCatching null
            root[1].jsonArray[0].jsonArray[1].jsonArray[0].jsonPrimitive.contentOrNull?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private suspend fun post(url: String, body: FormBody): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .post(body)
            .build()
        return try {
            client.newCall(request).awaitBody()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            null
        }
    }

    private fun predominantlyLatin(slots: List<TextSlot>): Boolean {
        var latin = 0
        var other = 0
        slots.forEach { slot ->
            slot.text.codePoints().forEach { codePoint ->
                if (Character.isLetter(codePoint)) {
                    if (Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.LATIN) latin++ else other++
                }
            }
        }
        return latin > 0 && latin >= other * 4
    }

    private fun unchangedWeight(slots: List<TextSlot>, transformed: List<String>): Int =
        slots.zip(transformed).sumOf { (slot, text) -> if (comparable(slot.text) == comparable(text)) slot.text.length else 0 }

    private val whitespace = Regex("\\s+")
    private fun comparable(text: String): String = text.trim().lowercase(Locale.ROOT).replace(whitespace, " ")

    private suspend fun Call.awaitBody(): String = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val body = if (it.isSuccessful) it.body?.string() else null
                    if (!continuation.isActive) return
                    if (body != null) continuation.resume(body)
                    else continuation.resumeWithException(IOException("Translation HTTP ${it.code}"))
                }
            }
        })
    }

    private fun canonicalLanguage(tag: String): String =
        when (val language = Locale.forLanguageTag(tag.replace('_', '-')).language.lowercase(Locale.ROOT)) {
            "iw" -> "he"
            "in" -> "id"
            "ji" -> "yi"
            else -> language
        }

    private fun sameLanguage(first: String, second: String): Boolean = canonicalLanguage(first) == canonicalLanguage(second)

    private fun cacheKey(trackId: String, target: String, slots: List<TextSlot>): String {
        val source = buildString {
            append(trackId).append('\u0000').append(target)
            slots.forEach { append('\u0000').append(it.text) }
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(source.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    private suspend fun readCache(key: String): CachedTranslation? = withContext(Dispatchers.IO) {
        diskMutex.withLock {
            val root = cacheDir ?: return@withLock null
            val file = File(File(root, CACHE_DIRECTORY), "$key.json.gz")
            if (!file.isFile) return@withLock null
            runCatching {
                val value = GZIPInputStream(FileInputStream(file)).bufferedReader().use {
                    json.decodeFromString<CachedTranslation>(it.readText())
                }
                file.setLastModified(System.currentTimeMillis())
                value.takeIf { it.version == CACHE_VERSION }
            }.getOrNull()
        }
    }

    private suspend fun writeCache(key: String, value: CachedTranslation) = withContext(Dispatchers.IO) {
        diskMutex.withLock {
            val root = cacheDir ?: return@withLock
            val directory = File(root, CACHE_DIRECTORY)
            if (!directory.exists() && !directory.mkdirs()) return@withLock
            val destination = File(directory, "$key.json.gz")
            val temporary = File(directory, "$key.tmp")
            runCatching {
                GZIPOutputStream(FileOutputStream(temporary)).bufferedWriter().use {
                    it.write(json.encodeToString(CachedTranslation.serializer(), value))
                }
                if (!temporary.renameTo(destination)) {
                    temporary.copyTo(destination, overwrite = true)
                    temporary.delete()
                }
                trimCache(directory)
            }.onFailure { temporary.delete() }
        }
    }

    private fun trimCache(directory: File) {
        val files = directory.listFiles { file -> file.extension == "gz" }?.sortedByDescending(File::lastModified).orEmpty()
        var kept = 0L
        files.forEach { file ->
            kept += file.length()
            if (kept > MAX_CACHE_BYTES) file.delete()
        }
    }
}
