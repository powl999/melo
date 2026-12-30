/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.playback

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver

/**
 * A headset or routine's play button while Melo isn't running. The service it starts must put up
 * its notification within seconds, which only happens once something plays; with no queue left to
 * resume nothing would, and the system would end the app. So the press starts the service only
 * when there is a queue to pick up, and [StartNotice] stands in until that song plays.
 */
@OptIn(UnstableApi::class)
class MeloMediaButtonReceiver : MediaButtonReceiver() {
    override fun shouldStartForegroundService(context: Context, intent: Intent): Boolean =
        LastQueue.hasQueue(context).also { if (it) StartNotice.expect() }
}
