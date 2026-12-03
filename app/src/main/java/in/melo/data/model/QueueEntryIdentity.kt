/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.model

/** Identity of one occurrence in a live queue, independent of its timeline index. */
data class QueueEntryIdentity(
    val mediaId: String,
    val queueEntryId: String?,
    /** Zero-based occurrence among entries with the same media and queue-entry ids. */
    val occurrence: Int,
)
