/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import com.google.firebase.crashlytics.FirebaseCrashlytics
import `in`.melo.data.diagnostics.DiagnosticLog

/**
 * Firebase Crashlytics, under the "Send crash reports" privacy setting. On by default, since a crash
 * nobody reports is a crash nobody fixes, and off for good once the listener says so: reports saved
 * while it was on are deleted then, not sent later.
 *
 * Nothing personal goes with a report: no user id, no account, no track or search. Handled failures
 * are sent with addresses and ids scrubbed from their messages, as the diagnostic report does.
 */
object CrashReporting {
    @Volatile private var enabled = false

    fun setEnabled(on: Boolean) {
        enabled = on
        val crashlytics = crashlytics() ?: return
        crashlytics.isCrashlyticsCollectionEnabled = on
        if (!on) crashlytics.deleteUnsentReports()
    }

    /** A failure Melo recovered from, worth knowing about: it lands as a non-fatal issue. */
    fun nonFatal(note: String, error: Throwable) {
        if (!enabled) return
        val crashlytics = crashlytics() ?: return
        runCatching {
            crashlytics.log(DiagnosticLog.scrub(note))
            crashlytics.recordException(scrubbed(error))
        }
    }

    private val refusedSeen = java.util.Collections.synchronizedSet(HashSet<String>())

    /**
     * A request YouTube turned down as malformed (HTTP 400): something Melo sends has stopped
     * being accepted, which breaks every request alike. Reported once per endpoint and run, with
     * Google's reason; never the request itself.
     */
    fun malformedRequest(service: String, endpoint: String, reason: String?) {
        if (!enabled || !refusedSeen.add("$service/$endpoint")) return
        nonFatal("$service $endpoint answered 400", MalformedRequest("$service $endpoint: ${reason.orEmpty()}".trim()))
    }

    private class MalformedRequest(message: String) : Exception(message)

    /** [error] with its stack traces kept and its messages scrubbed, cause by cause. */
    internal fun scrubbed(error: Throwable): Throwable {
        val chain = generateSequence(error) { it.cause }.take(MAX_CAUSES).toList()
        var cause: Throwable? = null
        for (original in chain.asReversed()) {
            val message = original.message?.let(DiagnosticLog::scrub)
            cause = Reported("${original.javaClass.name}${message?.let { ": $it" }.orEmpty()}", cause)
                .apply { stackTrace = original.stackTrace }
        }
        return cause ?: error
    }

    private class Reported(message: String, cause: Throwable?) : Exception(message, cause)

    // Missing in builds made without the app's Firebase configuration.
    private fun crashlytics(): FirebaseCrashlytics? = runCatching { FirebaseCrashlytics.getInstance() }.getOrNull()

    private const val MAX_CAUSES = 8
}
