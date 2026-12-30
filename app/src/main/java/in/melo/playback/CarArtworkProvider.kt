/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Cover art for Android Auto and Android Automotive, which draw only `content://` artwork: each
 * cover is fetched once from the image hosts Melo uses, kept in the cache, and read from there.
 * Only those hosts over HTTPS, so the provider is never a way to fetch anything else.
 */
class CarArtworkProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        context?.let { authority = it.packageName + AUTHORITY_SUFFIX }
        return true
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Read only")
        val source = uri.getQueryParameter(PARAM) ?: throw FileNotFoundException("No image")
        if (!allowed(source)) throw FileNotFoundException("Not an artwork address")
        val context = context ?: throw FileNotFoundException("No context")
        val file = cached(context, source)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun cached(context: Context, source: String): File {
        val folder = File(context.cacheDir, FOLDER).apply { mkdirs() }
        val file = File(folder, hash(source))
        if (file.length() > 0) return file.also { it.setLastModified(System.currentTimeMillis()) }
        val partial = File(folder, file.name + ".part")
        var connection = connect(source)
        try {
            // The Internet Archive answers with the server that holds the cover; it too must be one of the hosts.
            var hops = 0
            while (connection.responseCode in 301..308 && hops++ < MAX_REDIRECTS) {
                val next = connection.getHeaderField("Location")?.let { URL(connection.url, it).toString() }
                if (next == null || !allowed(next)) throw FileNotFoundException("Not an artwork address")
                connection.disconnect()
                connection = connect(next)
            }
            if (connection.responseCode != 200) throw FileNotFoundException("Artwork unavailable")
            val length = connection.contentLengthLong
            if (length > MAX_BYTES) throw FileNotFoundException("Artwork too large")
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_BYTES) throw FileNotFoundException("Artwork too large")
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (!partial.renameTo(file)) throw FileNotFoundException("Artwork not kept")
        } catch (failure: java.io.IOException) {
            partial.delete()
            throw (failure as? FileNotFoundException) ?: FileNotFoundException("Artwork unavailable")
        } finally {
            connection.disconnect()
        }
        trim(folder)
        return file
    }

    private fun connect(source: String) = (URL(source).openConnection() as HttpURLConnection).apply {
        connectTimeout = TIMEOUT_MS; readTimeout = TIMEOUT_MS; instanceFollowRedirects = false
    }

    /** Keeps the newest covers within the budget. */
    private fun trim(folder: File) {
        val files = folder.listFiles()?.filter { it.isFile && !it.name.endsWith(".part") }?.sortedByDescending { it.lastModified() } ?: return
        var kept = 0L
        files.forEach { file -> kept += file.length(); if (kept > CACHE_BYTES) file.delete() }
    }

    override fun getType(uri: Uri): String = "image/*"
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    companion object {
        private const val PARAM = "u"
        private const val AUTHORITY_SUFFIX = ".carart"
        /** Set when the app's process starts, before anything plays. */
        @Volatile private var authority: String? = null
        private const val FOLDER = "car-artwork"
        private const val TIMEOUT_MS = 8_000
        private const val MAX_REDIRECTS = 3
        private const val MAX_BYTES = 4L * 1024 * 1024
        private const val CACHE_BYTES = 40L * 1024 * 1024
        private val HOSTS = listOf("ytimg.com", "googleusercontent.com", "ggpht.com", "scdn.co", "spotifycdn.com", "archive.org")

        private fun allowed(source: String): Boolean {
            val uri = runCatching { Uri.parse(source) }.getOrNull() ?: return false
            val host = uri.host?.lowercase() ?: return false
            return uri.scheme == "https" && HOSTS.any { host == it || host.endsWith(".$it") }
        }

        private fun hash(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }

        /** The car's address for [source]; anything the provider would not fetch stays as it is. */
        fun uriFor(context: Context, source: String): Uri = uriFor(context.packageName + AUTHORITY_SUFFIX, source)

        /** The cover a playing item carries, so a car's Now Playing can draw it too. */
        fun playingUri(source: String?): Uri? {
            source ?: return null
            return authority?.let { uriFor(it, source) } ?: Uri.parse(source)
        }

        /** The web address behind a cover from [playingUri], for everything that isn't a car. */
        fun sourceOf(uri: Uri?): String? {
            uri ?: return null
            if (uri.scheme == "content" && uri.authority?.endsWith(AUTHORITY_SUFFIX) == true) return uri.getQueryParameter(PARAM)
            return uri.toString()
        }

        private fun uriFor(authority: String, source: String): Uri =
            if (!allowed(source)) Uri.parse(source)
            else Uri.Builder().scheme("content").authority(authority).path("art")
                .appendQueryParameter(PARAM, source).build()
    }
}
