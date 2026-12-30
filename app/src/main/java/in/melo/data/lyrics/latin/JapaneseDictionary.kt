/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.lyrics.latin

import android.content.Context
import android.util.Log
import com.atilika.kuromoji.TokenBase
import com.atilika.kuromoji.TokenizerBase
import com.atilika.kuromoji.dict.CharacterDefinitions
import com.atilika.kuromoji.dict.ConnectionCosts
import com.atilika.kuromoji.dict.Dictionary
import com.atilika.kuromoji.dict.InsertedDictionary
import com.atilika.kuromoji.dict.TokenInfoDictionary
import com.atilika.kuromoji.dict.UnknownDictionary
import com.atilika.kuromoji.trie.DoubleArrayTrie
import com.atilika.kuromoji.util.ResourceResolver
import com.atilika.kuromoji.viterbi.TokenFactory
import com.atilika.kuromoji.viterbi.ViterbiNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.lang.ref.SoftReference
import java.security.MessageDigest
import java.util.zip.ZipFile

/**
 * The dictionary that says how kanji are read. It is fetched only when somebody asks for it, since
 * most people never play a Japanese song, and it is kept packed: the reader takes it from there.
 */
object JapaneseDictionary {
    sealed interface State {
        data object Missing : State
        data class Downloading(val fraction: Float) : State
        data object Failed : State
        data object Ready : State
    }

    private const val TAG = "JapaneseDictionary"
    private const val URL = "https://repo1.maven.org/maven2/com/atilika/kuromoji/kuromoji-ipadic/0.9.0/kuromoji-ipadic-0.9.0.jar"
    private const val SHA256 = "24909fd751c0b439f7af5131b080eb65bc85062f0c4977ca4a71c76abe74e0b6"
    private const val BYTES = 13_343_016L
    internal const val FOLDER = "com/atilika/kuromoji/ipadic/"

    /** Its size, for the button that fetches it. */
    const val MEGABYTES = (BYTES / 1_000_000).toInt()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var job: Job? = null
    @Volatile private var file: File? = null

    /** The reader takes tens of megabytes of memory, so the system may have it back between songs. */
    private var reader = SoftReference<JapaneseReader>(null)

    private val _state = MutableStateFlow<State>(State.Missing)
    val state: StateFlow<State> = _state.asStateFlow()

    fun install(context: Context) {
        val kept = File(context.applicationContext.noBackupFilesDir, "japanese-dictionary.zip")
        file = kept
        // Only a checked copy is ever given this name, so its size is enough to know it by.
        if (kept.length() == BYTES) _state.value = State.Ready
    }

    fun download() {
        val target = file ?: return
        synchronized(lock) {
            if (job?.isActive == true || _state.value == State.Ready) return
            _state.value = State.Downloading(0f)
            job = scope.launch {
                _state.value = try {
                    fetch(target)
                    State.Ready
                } catch (error: Exception) {
                    Log.w(TAG, "download failed", error)
                    State.Failed
                }
            }
        }
    }

    fun delete() {
        synchronized(lock) {
            if (job?.isActive == true) return
            _state.value = State.Missing
        }
        synchronized(this) {
            file?.delete()
            reader = SoftReference(null)
        }
    }

    /** Opens the dictionary, which takes a moment the first time; null when it is not here. */
    @Synchronized
    internal fun reader(): JapaneseReader? {
        reader.get()?.let { return it }
        val packed = file?.takeIf { _state.value == State.Ready } ?: return null
        return try {
            ZipFile(packed).use { zip ->
                DictionaryReader { name -> zip.getInputStream(zip.getEntry(FOLDER + name) ?: throw IOException("no $name")) }
            }.also { reader = SoftReference(it) }
        } catch (error: Exception) {
            Log.w(TAG, "could not be opened", error)
            null
        } catch (error: OutOfMemoryError) {
            Log.w(TAG, "does not fit in memory", error)
            null
        }
    }

    private fun fetch(target: File) {
        val part = File(target.parentFile, "${target.name}.part")
        try {
            OkHttpClient().newCall(Request.Builder().url(URL).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val digest = MessageDigest.getInstance("SHA-256")
                var read = 0L
                (response.body ?: throw IOException("empty")).byteStream().use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            read += n
                            if (read > BYTES) throw IOException("larger than expected")
                            output.write(buffer, 0, n)
                            digest.update(buffer, 0, n)
                            val percent = (read * 100 / BYTES).toInt() / 100f
                            if ((_state.value as? State.Downloading)?.fraction != percent) _state.value = State.Downloading(percent)
                        }
                    }
                }
                if (read != BYTES || digest.digest().joinToString("") { "%02x".format(it) } != SHA256) throw IOException("not the file expected")
            }
            if (!part.renameTo(target)) throw IOException("could not be kept")
        } finally {
            part.delete()
        }
    }
}

/** Reads Japanese with the dictionary whose files [open] gives by name. */
internal class DictionaryReader(open: (String) -> InputStream) : JapaneseReader {
    private val tokenizer = Tokenizer(Files(open))

    override fun read(sentence: String): List<JapanesePiece> = tokenizer.tokenize(sentence).map { token ->
        token as Token
        JapanesePiece(token.position, token.surface, token.feature(READING).takeUnless { it == "*" || it.isEmpty() }, token.feature(PART), token.feature(KIND))
    }

    private class Token(wordId: Int, surface: String, type: ViterbiNode.Type, position: Int, dictionary: Dictionary) :
        TokenBase(wordId, surface, type, position, dictionary) {
        fun feature(index: Int): String = getFeature(index).orEmpty()
    }

    private class Tokenizer(files: Files) : TokenizerBase() {
        init {
            configure(files)
        }
    }

    private class Files(private val open: (String) -> InputStream) : TokenizerBase.Builder() {
        init {
            totalFeatures = FEATURES
            readingFeature = READING_COLUMN
            partOfSpeechFeature = PART_COLUMN
            tokenFactory = TokenFactory { wordId, surface, type, position, dictionary -> Token(wordId, surface, type, position, dictionary) }
        }

        override fun loadDictionaries() {
            penalties = emptyList()
            resolver = ResourceResolver { name -> Whole(open(name)) }
            doubleArrayTrie = DoubleArrayTrie.newInstance(resolver)
            connectionCosts = ConnectionCosts.newInstance(resolver)
            tokenInfoDictionary = TokenInfoDictionary.newInstance(resolver)
            characterDefinitions = CharacterDefinitions.newInstance(resolver)
            unknownDictionary = UnknownDictionary.newInstance(resolver, characterDefinitions, totalFeatures)
            insertedDictionary = InsertedDictionary(totalFeatures)
        }

        @Suppress("UNCHECKED_CAST")
        override fun <T : TokenizerBase> build(): T = Tokenizer(this) as T
    }

    /** Always has more to give until it ends: a table is read in one go, which stops where a stream says it would wait. */
    private class Whole(input: InputStream) : FilterInputStream(input) {
        override fun available(): Int = 1
    }

    private companion object {
        const val FEATURES = 9

        // Where the builder wants a word's part of speech and reading, counted within its own columns.
        const val PART_COLUMN = 0
        const val READING_COLUMN = 7

        // The dictionary puts four columns of numbers before those.
        const val PART = PART_COLUMN + 4
        const val KIND = PART + 1
        const val READING = READING_COLUMN + 4
    }
}
