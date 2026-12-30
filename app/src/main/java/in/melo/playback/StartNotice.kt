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

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.IntentCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSessionService
import `in`.melo.MainActivity
import `in`.melo.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The notification a play press owes the system within seconds of starting the service. The
 * session shows its own only once a song plays, which a slow phone, a slow network or a song that
 * fails can keep from happening in time, and the system then ends the app. This one goes up at
 * once, in the same place, so the session's own replaces it.
 */
@OptIn(UnstableApi::class)
internal class StartNotice(private val service: MediaSessionService, private val scope: CoroutineScope) {
    private val manager = service.getSystemService(NotificationManager::class.java)

    /** Before the player is built, which is what takes long on a slow phone. */
    fun onCreate() { if (takeExpected()) show() }

    /** For a press that reaches a service already running, or its paused notification's play button. */
    fun onStartCommand(intent: Intent?) {
        val expected = takeExpected()
        val key = intent?.takeIf { it.action == Intent.ACTION_MEDIA_BUTTON }
            ?.let { IntentCompat.getParcelableExtra(it, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java) }
        if (!service.isPlaybackOngoing && (expected || (key != null && startsPlayback(key.action, key.keyCode)))) show()
    }

    private fun show() {
        try {
            // The paused song's notification stays as it is, when there is one.
            val shown = shown()?.notification ?: notice()
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
            ServiceCompat.startForeground(service, ID, shown, type)
        } catch (refused: IllegalStateException) {
            // Android 12+ may refuse a start from the background; then nothing is owed either.
            Log.w("MeloStartNotice", "foreground start refused", refused)
            return
        }
        scope.launch {
            delay(GIVE_UP_MS)
            // Still ours, or not shown at all with notifications off: nothing came of the press, and
            // a notice with no song would stay for good.
            if (!service.isPlaybackOngoing && shown()?.notification?.extras?.getBoolean(OURS) != false) {
                ServiceCompat.stopForeground(service, ServiceCompat.STOP_FOREGROUND_REMOVE)
                service.stopSelf()
            }
        }
    }

    private fun shown() = runCatching { manager.activeNotifications.firstOrNull { it.id == ID && it.tag == null } }.getOrNull()

    private fun notice(): Notification {
        val channel = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
        if (manager.getNotificationChannel(channel) == null) {
            manager.createNotificationChannel(NotificationChannel(channel,
                service.getString(DefaultMediaNotificationProvider.DEFAULT_CHANNEL_NAME_RESOURCE_ID), NotificationManager.IMPORTANCE_LOW))
        }
        val open = PendingIntent.getActivity(service, 0, Intent(service, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(service, channel).setSmallIcon(R.drawable.ic_stat_melo)
            .setContentTitle(service.getString(R.string.app_name)).setContentIntent(open)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addExtras(android.os.Bundle().apply { putBoolean(OURS, true) }).build()
    }

    companion object {
        /** The session's own notification, so that one takes the other's place. */
        private const val ID = DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID
        private const val OURS = "in.melo.start_notice"
        private const val GIVE_UP_MS = 20_000L
        private const val EXPECTED_FOR_MS = 15_000L
        @Volatile private var expectedAt = 0L

        /** A press is about to start the service in the foreground. */
        fun expect() { expectedAt = SystemClock.elapsedRealtime() }

        private fun takeExpected(): Boolean {
            val at = expectedAt
            expectedAt = 0L
            return at != 0L && SystemClock.elapsedRealtime() - at < EXPECTED_FOR_MS
        }

        /** The presses the system may start the service in the foreground for. */
        internal fun startsPlayback(action: Int, keyCode: Int): Boolean = action == KeyEvent.ACTION_DOWN &&
            (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || keyCode == KeyEvent.KEYCODE_HEADSETHOOK)
    }
}
