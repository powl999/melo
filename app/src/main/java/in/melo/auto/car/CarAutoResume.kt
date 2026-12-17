package `in`.melo.auto.car

import android.content.Context
import `in`.melo.auto.SharedModel

/**
 * The music goes on when a drive starts: Android Auto reopens the screen app used last as the
 * car connects, and Melo resumes its queue then. Only for a new drive (no car screen open for a
 * while), so pausing and reopening Melo Screen on the way stays paused.
 */
internal object CarAutoResume {
    private const val PREFS = "car_screens"
    private const val CLOSED_AT = "closed_at"
    private const val NEW_DRIVE_MS = 10 * 60_000L
    private var open = 0

    fun screenOpened(context: Context) {
        val preferences = context.getSharedPreferences(PREFS, 0)
        val closedAt = preferences.getLong(CLOSED_AT, 0L)
        val newDrive = open == 0 && System.currentTimeMillis() - closedAt > NEW_DRIVE_MS
        open++
        if (!newDrive) return
        val model = SharedModel.get(context)
        // The player restores the last queue once connected: resume once it is there.
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (!model.player.state.value.playing && model.player.state.value.queue.isNotEmpty()) model.ui.playPause()
        }, RESUME_DELAY_MS)
    }

    fun screenClosed(context: Context) {
        open = (open - 1).coerceAtLeast(0)
        if (open == 0) context.getSharedPreferences(PREFS, 0).edit().putLong(CLOSED_AT, System.currentTimeMillis()).apply()
    }

    private const val RESUME_DELAY_MS = 1_500L
}
