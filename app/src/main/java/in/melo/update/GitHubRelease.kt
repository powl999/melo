/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.update

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import `in`.melo.BuildConfig

internal data class GitHubRelease(
    val tag: String,
    val notes: String,
    val page: String,
    val apk: ReleaseApk?,
) {
    companion object {
        val REPOSITORY = BuildConfig.UPDATE_REPOSITORY
        val LATEST_PAGE = "https://github.com/$REPOSITORY/releases/latest"
        val API = "https://api.github.com/repos/$REPOSITORY/releases"
        private const val TV_PREFIX = "Melo-TV-"

        fun parse(json: String, repository: String = REPOSITORY, tv: Boolean = BuildConfig.IS_TV): GitHubRelease? {
            if (repository.isBlank()) return null
            val root = JSONObject(json)
            if (root.optBoolean("draft") || root.optBoolean("prerelease")) return null
            val tag = root.optString("tag_name")
            if (Version.parse(tag) == null) return null
            val page = root.optString("html_url").takeIf { isRepositoryUrl(it, "/releases/tag/", repository) } ?: "https://github.com/$repository/releases/latest"
            val assets = root.optJSONArray("assets")
            val apks = (0 until (assets?.length() ?: 0)).mapNotNull { index ->
                val asset = assets!!.getJSONObject(index)
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (!name.endsWith(".apk", ignoreCase = true) || !isRepositoryUrl(url, "/releases/download/", repository)) return@mapNotNull null
                if (asset.optString("state", "uploaded") != "uploaded") return@mapNotNull null
                val digest = asset.optString("digest").takeUnless { it.isBlank() || it == "null" }
                if (digest != null && !digest.matches(Regex("sha256:[0-9a-fA-F]{64}"))) return@mapNotNull null
                ReleaseApk(name, url, asset.optLong("size", -1), digest?.substringAfter(':')?.lowercase())
            }
            // Never guess between split builds, alternative signing keys or architectures.
            // The TV app takes only its own APK; the phone app never takes the TV one.
            val expected = if (tv) "Melo-TV-v${Version.parse(tag)}.apk" else "Melo-v${Version.parse(tag)}.apk"
            val apk = apks.singleOrNull { it.name.equals(expected, ignoreCase = true) }
                ?: if (tv) null else apks.filterNot { it.name.startsWith(TV_PREFIX, ignoreCase = true) }.singleOrNull()
            return GitHubRelease(tag, root.optString("body").takeUnless { it == "null" }.orEmpty(), page, apk)
        }

        private fun isRepositoryUrl(value: String, suffix: String, repository: String): Boolean {
            val url = value.toHttpUrlOrNull() ?: return false
            return url.scheme == "https" && url.host == "github.com" && url.port == 443 &&
                url.username.isEmpty() && url.password.isEmpty() &&
                url.encodedPath.startsWith("/$repository$suffix", ignoreCase = true)
        }
    }
}

internal data class ReleaseApk(val name: String, val url: String, val bytes: Long, val sha256: String?)

/** Numeric release tags only; prereleases are deliberately outside the stable channel. */
internal class Version private constructor(private val parts: List<Long>) : Comparable<Version> {
    override fun compareTo(other: Version): Int {
        for (index in 0 until maxOf(parts.size, other.parts.size)) {
            val comparison = (parts.getOrNull(index) ?: 0).compareTo(other.parts.getOrNull(index) ?: 0)
            if (comparison != 0) return comparison
        }
        return 0
    }

    override fun toString() = parts.joinToString(".")

    companion object {
        fun parse(value: String): Version? {
            val normalized = value.trim().removePrefix("v").removePrefix("V")
            if (!normalized.matches(Regex("[0-9]+(\\.[0-9]+)*"))) return null
            val parts = normalized.split('.').map { it.toLongOrNull() ?: return null }
            return Version(parts)
        }
    }
}
