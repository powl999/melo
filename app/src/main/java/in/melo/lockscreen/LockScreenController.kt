/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import `in`.melo.data.diagnostics.DiagnosticLog
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.playback.AutoLibrary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the playback service and the lock screen player tell each other; both run in one process. */
internal object LockScreenSession {
    /** How the last try to open the player went, for the Settings page. */
    enum class Outcome { NONE, SHOWN, BLOCKED }

    private val mutableOutcome = MutableStateFlow(Outcome.NONE)
    val outcome: StateFlow<Outcome> = mutableOutcome.asStateFlow()

    @Volatile var visible = false
    /** Sent away by the user: it stays away until the screen next goes dark or the phone is unlocked. */
    @Volatile var dismissed = false
    @Volatile var startedAt = 0L

    /** The playing service's player; null when it is not running, and then there is nothing to show. */
    val link = MutableStateFlow<LockScreenLink?>(null)

    val starting: Boolean get() = startedAt != 0L

    /** The player really opened: a refused start says nothing, so only this proves one worked. */
    fun opened() {
        startedAt = 0L
        mutableOutcome.value = Outcome.SHOWN
    }

    fun blocked() {
        startedAt = 0L
        mutableOutcome.value = Outcome.BLOCKED
    }

    fun unlocked() {
        dismissed = false
    }
}

/**
 * Opens [LockScreenActivity] over the phone's own lock screen while music plays. It opens as the
 * screen goes dark, so it is already drawn when the screen lights up; the screen coming on is the
 * second chance, for a phone that locks late or put the first try off.
 *
 * The phone's lock is never replaced: it waits underneath with its PIN, pattern or fingerprint.
 * Main thread only, like the player.
 */
internal class LockScreenController(
    private val context: Context,
    private val player: Player,
    private val library: AutoLibrary,
    private val scope: CoroutineScope,
) {
    private val settings = SettingsStore.get(context).settings
    private val keyguard = context.getSystemService(KeyguardManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private var pausedAt: Long? = null
    private var attempt: Job? = null
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    LockScreenSession.dismissed = false
                    attempt()
                }
                Intent.ACTION_SCREEN_ON -> attempt()
                Intent.ACTION_USER_PRESENT -> {
                    attempt?.cancel()
                    LockScreenSession.unlocked()
                }
            }
        }
    }

    private val listener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            pausedAt = if (playWhenReady) null else SystemClock.elapsedRealtime()
        }
    }

    fun start() {
        if (!LockScreenAccess.supported || registered) return
        player.addListener(listener)
        ContextCompat.registerReceiver(context, receiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        registered = true
        LockScreenSession.link.value = LockScreenLink(context, player, library)
    }

    fun close() {
        if (!registered) return
        registered = false
        LockScreenSession.link.value = null
        attempt?.cancel()
        player.removeListener(listener)
        context.unregisterReceiver(receiver)
    }

    private fun situation() = settings.value.let { chosen ->
        LockScreenSituation(
            enabled = chosen.lockScreen,
            // Read only when it matters: it asks the system.
            permitted = chosen.lockScreen && LockScreenAccess.granted(context),
            playing = player.currentMediaItem != null && player.playWhenReady && player.playbackState != Player.STATE_ENDED,
            pausedForMs = pausedAt?.takeIf { player.currentMediaItem != null }?.let { SystemClock.elapsedRealtime() - it },
            showWhenPaused = chosen.lockScreenWhenPaused,
            keyguardLocked = keyguard?.isKeyguardLocked == true,
            dismissed = LockScreenSession.dismissed,
            busy = inCall() || alarmSounding(),
            visible = LockScreenSession.visible,
            starting = LockScreenSession.starting,
        )
    }

    private fun attempt() {
        attempt?.cancel()
        // A start still unanswered when the screen changes is tried again.
        LockScreenSession.startedAt = 0L
        attempt = scope.launch {
            repeat(LOCK_CHECKS) {
                when (LockScreenPolicy.decide(situation())) {
                    LockScreenDecision.SHOW -> return@launch open()
                    LockScreenDecision.STAY_AWAY -> return@launch
                    LockScreenDecision.WAIT_FOR_LOCK -> delay(LOCK_CHECK_MS)
                }
            }
        }
    }

    private suspend fun open() {
        LockScreenSession.startedAt = SystemClock.elapsedRealtime()
        val screen = if (power?.isInteractive == true) "on" else "off"
        try {
            context.startActivity(
                Intent(context, LockScreenActivity::class.java).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
                ),
            )
        } catch (error: RuntimeException) {
            // The music must never suffer for the lock screen.
            LockScreenSession.blocked()
            DiagnosticLog.record("LockScreen", "start failed, screen $screen: ${error.javaClass.simpleName}")
            return
        }
        delay(ANSWER_MS)
        if (LockScreenSession.starting) {
            LockScreenSession.blocked()
            DiagnosticLog.record("LockScreen", "start not answered, screen $screen")
        } else DiagnosticLog.record("LockScreen", "opened, screen $screen")
    }

    private fun inCall(): Boolean = when (audio?.mode) {
        AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION, AudioManager.MODE_RINGTONE -> true
        else -> false
    }

    private fun alarmSounding(): Boolean = audio?.activePlaybackConfigurations.orEmpty()
        .any { it.audioAttributes.usage == AudioAttributes.USAGE_ALARM }

    private companion object {
        /** A phone can lock a few seconds after its screen goes dark. */
        const val LOCK_CHECK_MS = 700L
        const val LOCK_CHECKS = 9
        const val ANSWER_MS = 2_000L
    }
}
