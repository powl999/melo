/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.discord

import android.os.Build
import android.util.Base64
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

/**
 * The `X-Super-Properties` header Discord's Android client sends on every request.
 *
 * The gateway accepts a presence without it, but the REST endpoint that mirrors
 * cover art answers 401 to a request with no client fingerprint, so the artwork
 * would silently stop appearing. The UUIDs are made once per process, as a real
 * client does.
 */
object SuperProperties {
    private const val CLIENT_VERSION = "314.13 - Stable"
    private const val CLIENT_BUILD_NUMBER = 314013
    private const val RELEASE_CHANNEL = "googleRelease"

    val superProperties: JSONObject by lazy {
        JSONObject().apply {
            put("os", "Android")
            put("browser", "Discord Android")
            put("device", Build.DEVICE)
            put("system_locale", Locale.getDefault().toString())
            put("client_version", CLIENT_VERSION)
            put("release_channel", RELEASE_CHANNEL)
            put("device_vendor_id", UUID.randomUUID().toString())
            put("client_uuid", UUID.randomUUID().toString())
            put("client_launch_id", UUID.randomUUID().toString())
            put("os_version", Build.VERSION.RELEASE)
            put("os_sdk_version", Build.VERSION.SDK_INT.toString())
            put("client_build_number", CLIENT_BUILD_NUMBER)
            put("client_event_source", JSONObject.NULL)
            put("design_id", 0)
        }
    }

    val superPropertiesBase64: String by lazy {
        Base64.encodeToString(superProperties.toString().toByteArray(), Base64.NO_WRAP)
    }

    val userAgent: String by lazy { "Discord-Android/$CLIENT_BUILD_NUMBER;RNA" }
}
