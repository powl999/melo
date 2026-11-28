package `in`.melo.auto

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Covers for Android Auto. The car's media browser reads artwork from content addresses, not from
 * the web: this provider serves Melo's web covers from a small cache on the phone.
 *
 * Only covers from the image hosts Melo itself uses are fetched, so other apps cannot use it to
 * reach anything else.
 */
class AutoArtwork : ContentProvider() {
    private val client by lazy {
        OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
    }

    override fun onCreate() = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("Read only")
        val url = uri.getQueryParameter(PARAM) ?: throw FileNotFoundException()
        if (!allowed(url)) throw FileNotFoundException()
        val context = context ?: throw FileNotFoundException()
        val directory = File(context.cacheDir, "auto-art").apply { mkdirs() }
        val file = File(directory, sha1(url))
        if (!file.isFile || file.length() == 0L) {
            val part = File(directory, file.name + ".part")
            try {
                client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    val body = response.body
                    if (!response.isSuccessful || body == null) throw FileNotFoundException()
                    if (body.contentLength() > MAX_BYTES) throw FileNotFoundException()
                    body.byteStream().use { input -> part.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > MAX_BYTES) throw FileNotFoundException()
                            output.write(buffer, 0, count)
                        }
                    } }
                }
                part.renameTo(file)
            } catch (failure: Exception) {
                part.delete()
                throw FileNotFoundException(failure.message)
            }
            trim(directory)
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri) = "image/*"
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    companion object {
        private const val PARAM = "u"
        private const val MAX_BYTES = 4L * 1024 * 1024
        private const val MAX_FILES = 600
        private val HOSTS = listOf("scdn.co", "spotifycdn.com", "ytimg.com", "googleusercontent.com", "ggpht.com")

        private fun authority(context: Context) = "${context.packageName}.autoart"

        private fun allowed(url: String): Boolean {
            val parsed = Uri.parse(url)
            val host = parsed.host?.lowercase() ?: return false
            return parsed.scheme == "https" && HOSTS.any { host == it || host.endsWith(".$it") }
        }

        /** The address Android Auto can read for a cover, or null when there is none. */
        fun uri(context: Context, imageUrl: String?): Uri? {
            val url = `in`.melo.data.largestSpotifyImage(imageUrl) ?: return null
            return when {
                url.startsWith("content://") || url.startsWith("android.resource://") -> Uri.parse(url)
                allowed(url) -> Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(authority(context))
                    .appendPath("cover").appendQueryParameter(PARAM, url).build()
                else -> null
            }
        }

        fun resource(context: Context, id: Int): Uri = Uri.Builder().scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
            .authority(context.packageName).appendPath(context.resources.getResourceTypeName(id))
            .appendPath(context.resources.getResourceEntryName(id)).build()

        private fun sha1(value: String) = MessageDigest.getInstance("SHA-1").digest(value.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 255) }

        private fun trim(directory: File) {
            val files = directory.listFiles()?.filter { !it.name.endsWith(".part") } ?: return
            if (files.size <= MAX_FILES) return
            files.sortedBy { it.lastModified() }.take(files.size - MAX_FILES).forEach { it.delete() }
        }
    }
}
