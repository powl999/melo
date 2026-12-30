/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import `in`.melo.MainActivity
import `in`.melo.data.preferences.SettingsStore
import `in`.melo.presentation.utils.PerformanceMode
import `in`.melo.presentation.utils.resting
import `in`.melo.ui.HideStatusBar
import `in`.melo.widget.PlayerDeepLink
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The player that stands over the phone's lock screen. The lock itself is untouched underneath:
 * leaving here hands over to it, and nothing beyond the playing song can be reached without it.
 */
class LockScreenActivity : ComponentActivity() {
    private val keyguard get() = getSystemService(KeyguardManager::class.java)
    private var listening = false
    private val torch by lazy { LockTorch(this) }

    private val unlocked = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = leave()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LockScreenSession.opened()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) setShowWhenLocked(true)
        else @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        val bars = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        // Unlocked before it got here, by a quick fingerprint: there is nothing to stand over.
        if (keyguard?.isKeyguardLocked != true) return leave()
        ContextCompat.registerReceiver(
            this, unlocked, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        listening = true
        torch.open()
        setContent {
            val saved by SettingsStore.get(this).settings.collectAsStateWithLifecycle()
            // Settled as it opens, so nothing changes while it is looked at.
            val pauses = remember { PerformanceMode.get(this).now.value }
            val settings = remember(saved) { saved.resting(pauses) }
            val link by LockScreenSession.link.collectAsStateWithLifecycle()
            val torchOn by torch.on.collectAsStateWithLifecycle()
            LaunchedEffect(settings.lockScreen, link) { if (!settings.lockScreen || link == null) leave() }
            BackHandler(onBack = ::handOver)
            if (settings.playerHideStatusBar) HideStatusBar { true }
            // Two looks turn light with the phone, and the phone's own icons have to stay readable on them.
            val bright = !isSystemInDarkTheme() && LockScreenLook.of(settings).face.let { it == LockFace.MATERIAL || it == LockFace.POSTER }
            LaunchedEffect(bright) {
                WindowCompat.getInsetsController(window, window.decorView).run {
                    isAppearanceLightStatusBars = bright
                    isAppearanceLightNavigationBars = bright
                }
            }
            link?.let { playing ->
                KeepLit(settings.lockScreenKeepOn, playing)
                LockScreenContent(
                    playing, settings, torchOn, torch::toggle, onCamera = { openLockedCamera(this) },
                    onUnlock = { unlock() }, onOpenMelo = { unlock(::openMelo) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        LockScreenSession.opened()
    }

    override fun onStart() {
        super.onStart()
        LockScreenSession.visible = true
    }

    override fun onResume() {
        super.onResume()
        if (keyguard?.isKeyguardLocked != true) leave()
    }

    override fun onStop() {
        LockScreenSession.visible = false
        super.onStop()
    }

    override fun onDestroy() {
        if (listening) {
            unregisterReceiver(unlocked)
            torch.close()
        }
        super.onDestroy()
    }

    /** Holds the screen on while music plays, for a while and never on a low battery. */
    @Composable
    private fun KeepLit(wanted: Boolean, link: LockScreenLink) {
        val song by rememberLockSong(link)
        LifecycleResumeEffect(wanted, song?.playing) {
            val lit = lifecycleScope.launch {
                if (!wanted || song?.playing != true) return@launch
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val until = SystemClock.elapsedRealtime() + LIT_FOR_MS
                while (SystemClock.elapsedRealtime() < until && batteryPercent(this@LockScreenActivity) >= LIT_BATTERY) delay(30_000)
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            onPauseOrDispose {
                lit.cancel()
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    /** Asks the phone to unlock, with its own PIN or fingerprint page; [then] runs only once it has. */
    private fun unlock(then: () -> Unit = {}) {
        val lock = keyguard
        if (lock == null) return handOver()
        lock.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() {
                then()
                leave()
            }

            // Some phones refuse this from an app: their own lock screen is then the way in.
            override fun onDismissError() = handOver()
        })
    }

    private fun openMelo() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(PlayerDeepLink.EXTRA_OPEN_PLAYER, true),
        )
    }

    /** Back to the phone's own lock screen, until the screen next goes dark. */
    private fun handOver() {
        LockScreenSession.dismissed = true
        leave()
    }

    private fun leave() {
        if (isFinishing) return
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    private companion object {
        const val LIT_FOR_MS = 10 * 60_000L
        const val LIT_BATTERY = 20
    }
}
