/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube.innertubex.potoken

import android.util.Log
import `in`.melo.BuildConfig

/** The PoToken minter's lines: debug ones on debug builds only. */
internal object PoTokenLog {
    fun d(tag: String, message: String) { if (BuildConfig.DEBUG) Log.d(tag, message) }
    fun w(tag: String, message: String) { Log.w(tag, message) }
    fun e(tag: String, message: String) { Log.e(tag, message) }
}
