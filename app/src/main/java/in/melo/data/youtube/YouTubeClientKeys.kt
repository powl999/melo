/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.youtube

/**
 * The API keys YouTube's own web players send with every request. They are not secrets: every
 * visitor's browser receives them in the page source, they name the client rather than an account,
 * and they allow nothing an anonymous visitor cannot already do. Secret scanners flag them by their
 * shape alone; they live here, together, so there is one place to review.
 */
internal object YouTubeClientKeys {
    /** music.youtube.com (WEB_REMIX), used for search, browse and the radio. */
    const val WEB_REMIX = "AIzaSyC9XL3ZjWddXya6X74dJoCTL-WEYFDNX30"

    /** www.youtube.com (WEB), used by the proof-of-origin attestation. */
    const val WEB = "AIzaSyDyT5W0Jh49F30Pqqtyfdf7pDLFKLJoAnw"
}
