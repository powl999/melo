/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube.innertubex

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.util.concurrent.atomic.AtomicInteger

/**
 * Keeps a phone whose cipher solver crashes the whole app from crashing it again and again.
 *
 * The solver runs in a native JavaScript engine, and when that engine segfaults the process dies
 * before any code can catch it. So the guard leaves a note before each solve and removes it after:
 * a note still there at the next start means the last process died mid-solve. That is no crash by
 * itself: an update, the app swiped away or the system short of memory end it the same way, so
 * Android is asked how it ended. Two crashes in a day pause the solver for a day, and tracks open
 * through the other YouTube path, which is slower, meanwhile.
 */
internal object CipherSolverGuard {
    private const val CRASH_LIMIT = 2
    private const val WINDOW_MS = 24L * 60 * 60 * 1000
    private const val EXITS_READ = 10
    private const val PAUSE_MS = 24L * 60 * 60 * 1000
    private const val PREFS = "cipher_solver_guard"
    private const val RUNNING = "running"
    private const val SINCE = "running_since"
    // Not "crashes": that list, of earlier versions, holds every death and not only crashes.
    private const val HISTORY = "native_crashes"

    /** The crashes still inside the window that counts them. */
    internal fun recentCrashes(history: List<Long>, now: Long): List<Long> =
        history.filter { now - it in 0..WINDOW_MS }

    /** When the pause ends: 0 when there is none. */
    internal fun pausedUntil(history: List<Long>, now: Long): Long {
        val recent = recentCrashes(history, now)
        return if (recent.size >= CRASH_LIMIT) recent.max() + PAUSE_MS else 0L
    }

    /**
     * Whether a process that ended for [reason] while solving crashed. Null, when Android keeps no
     * record of it (before Android 11), counts as one: that phone may be one the guard is for.
     */
    internal fun countsAsCrash(reason: Int?): Boolean = when (reason) {
        null, ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_CRASH -> true
        else -> false
    }

    /** How the app's last process ended, when it ended after [since]. */
    private fun lastExit(context: Context, since: Long): Int? {
        if (Build.VERSION.SDK_INT < 30) return null
        return runCatching {
            context.getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(context.packageName, 0, EXITS_READ)
                .firstOrNull { it.processName == context.packageName && it.timestamp >= since }?.reason
        }.getOrNull()
    }

    @Volatile private var prefs: android.content.SharedPreferences? = null
    private val active = AtomicInteger(0)

    fun init(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val stored = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (stored.getBoolean(RUNNING, false)) {
                val now = System.currentTimeMillis()
                val crashed = countsAsCrash(lastExit(context.applicationContext, stored.getLong(SINCE, 0L)))
                val history = recentCrashes(read(stored), now) + if (crashed) listOf(now) else emptyList()
                stored.edit().putString(HISTORY, history.joinToString(",")).putBoolean(RUNNING, false).commit()
            }
            prefs = stored
        }
    }

    /** Whether the solver is paused after repeated crashes. */
    val paused: Boolean
        get() {
            val stored = prefs ?: return false
            val now = System.currentTimeMillis()
            return now < pausedUntil(read(stored), now)
        }

    /** Runs [block] with the note in place, however many solves overlap. */
    suspend fun <T> guarded(block: suspend () -> T): T {
        if (active.getAndIncrement() == 0) prefs?.edit()?.putBoolean(RUNNING, true)?.putLong(SINCE, System.currentTimeMillis())?.commit()
        try {
            return block()
        } finally {
            if (active.decrementAndGet() == 0) prefs?.edit()?.putBoolean(RUNNING, false)?.commit()
        }
    }

    private fun read(stored: android.content.SharedPreferences): List<Long> =
        stored.getString(HISTORY, null).orEmpty().split(',').mapNotNull { it.toLongOrNull() }
}
