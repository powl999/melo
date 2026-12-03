/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.scrobbling

import `in`.melo.BuildConfig

/**
 * A service Melo can report listens to. The three Last.fm-protocol services share one client and
 * differ only in their address and API key; ListenBrainz has its own API and signs in with a token.
 */
enum class ScrobbleService(
    val key: String,
    val label: String,
    /** The Last.fm-protocol endpoint, or null for ListenBrainz. */
    val endpoint: String?,
    /** Where a user creates an account. */
    val signUpUrl: String,
    /** Where a user gets an API key, for services that need their own. */
    val apiKeyUrl: String?,
) {
    LASTFM("lastfm", "Last.fm", "https://ws.audioscrobbler.com/2.0/", "https://www.last.fm/join", "https://www.last.fm/api/account/create"),
    LIBREFM("librefm", "Libre.fm", "https://libre.fm/2.0/", "https://libre.fm/register.php", null),
    SONOSPHERE("sonosphere", "Sonosphere", "https://sonosphere.fm/2.0/", "https://sonosphere.fm/join", "https://sonosphere.fm/"),
    LISTENBRAINZ("listenbrainz", "ListenBrainz", null, "https://listenbrainz.org/login/", null),
    ;

    val usesLastFmProtocol: Boolean get() = endpoint != null

    /** Signs in with a username and password; ListenBrainz uses a user token instead. */
    val signsInWithPassword: Boolean get() = usesLastFmProtocol

    /**
     * The API key and secret this build carries for the service, if any. Libre.fm accepts any
     * 32-character key, so it always has one.
     */
    fun builtInCredentials(): Pair<String, String>? = when (this) {
        LASTFM -> pairOrNull(BuildConfig.LASTFM_API_KEY, BuildConfig.LASTFM_SECRET)
        SONOSPHERE -> pairOrNull(BuildConfig.SONOSPHERE_API_KEY, BuildConfig.SONOSPHERE_SECRET)
        LIBREFM -> LIBREFM_KEY to LIBREFM_KEY
        LISTENBRAINZ -> null
    }

    companion object {
        /** Libre.fm checks only the key's shape. */
        private const val LIBREFM_KEY = "melomelomelomelomelomelomelomelo"

        private fun pairOrNull(key: String, secret: String) =
            if (key.isNotBlank() && secret.isNotBlank()) key to secret else null

        fun of(key: String): ScrobbleService? = entries.firstOrNull { it.key == key }
    }
}
