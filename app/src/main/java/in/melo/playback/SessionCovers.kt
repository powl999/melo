/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 */
package `in`.melo.playback

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import androidx.media3.session.MediaSession
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlin.math.roundToInt

/**
 * The covers the media session hands to the system. The session keeps one cover and gives it out
 * again on every change, so a cover the system has recycled meanwhile would end the app. They are
 * made small enough that the system has no reason to replace them with its own, and one that is
 * recycled all the same is read again under a new address (see [current]).
 */
@OptIn(UnstableApi::class)
internal class SessionCovers(context: Context) : BitmapLoader {
    private val limit = coverLimit(MediaSession.getBitmapDimensionLimit(context), systemLimit(context))
    private val loader = DataSourceBitmapLoader.Builder(context).setMaximumOutputDimension(limit * 2 - 1).build()
    @Volatile private var given: Bitmap? = null
    private var reading = 0

    /** [uri] as the session should carry it: unchanged until the cover given for it was recycled. Main thread only. */
    fun current(uri: Uri?): Uri? {
        uri ?: return null
        if (given?.isRecycled == true) { given = null; reading++ }
        return if (reading == 0) uri else uri.buildUpon().fragment(MARK + reading).build()
    }

    override fun supportsMimeType(mimeType: String): Boolean = loader.supportsMimeType(mimeType)
    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = keep(loader.decodeBitmap(data))
    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> =
        keep(loader.loadBitmap(if (uri.fragment?.startsWith(MARK) == true) uri.buildUpon().fragment(null).build() else uri))

    private fun keep(cover: ListenableFuture<Bitmap>): ListenableFuture<Bitmap> =
        Futures.transform(cover, { fitted(it!!).also { fitted -> given = fitted } }, MoreExecutors.directExecutor())

    private fun fitted(cover: Bitmap): Bitmap {
        val longest = maxOf(cover.width, cover.height)
        val small = if (longest <= limit) cover else {
            val scale = limit.toFloat() / longest
            Bitmap.createScaledBitmap(cover, (cover.width * scale).roundToInt().coerceIn(1, limit),
                (cover.height * scale).roundToInt().coerceIn(1, limit), true)
        }
        // Shared here already, so the session passes on this very bitmap and not a copy of it.
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) small.asShared() else small
    }

    private companion object {
        const val MARK = "melo-cover-"

        /** The size above which the system makes its own copy, which some phones set below Media3's; 0 when unknown. */
        @SuppressLint("DiscouragedApi")
        fun systemLimit(context: Context): Int = runCatching {
            val resources = context.resources
            resources.getDimensionPixelSize(resources.getIdentifier("config_mediaMetadataBitmapMaxSize", "dimen", "android"))
        }.getOrDefault(0)
    }
}

/** The smaller of the two limits; the system's counts only when it is known. */
internal fun coverLimit(session: Int, system: Int): Int = if (system > 0) minOf(session, system) else session
