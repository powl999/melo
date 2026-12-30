/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.utils

/**
 * Work that has to be done before the first use of something, whoever comes first: a background
 * thread that runs it ahead of time, or a caller that needs the answer now. It runs once. Whoever
 * comes while it runs waits for it, so nobody sees it half done.
 */
internal class FirstUse(work: () -> Unit) {
    private val done = lazy(LazyThreadSafetyMode.SYNCHRONIZED) { work() }

    fun ready() = done.value
}
