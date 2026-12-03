/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data.scrobbling

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import `in`.melo.data.NetworkMonitor
import `in`.melo.data.preferences.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * The Android half of durable scrobbling.
 *
 * [ScrobbleOutbox] decides what to keep and when to retry; this object gives it somewhere to
 * keep it, turns a queued row into the call it stands for, and asks WorkManager to come back
 * later. Playback hands listens to [submit] and never waits for a network response.
 */
object ScrobbleRetry {
    private const val TAG = "MeloScrobble"
    private const val PREFS_NAME = "scrobble_outbox"
    private const val PREF_KEY = "pending"
    private const val WORK_NAME = "scrobble-outbox"
    private const val RETRY_BACKOFF_SECONDS = 30L
    private const val RETRY_AFTER_RATE_LIMIT_MS = 15 * 60 * 1000L

    /** Its own scope: delivery must outlive the playback service being torn down. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var outbox: ScrobbleOutbox? = null
    @Volatile private var appContext: Context? = null

    /** Called once from the Application. */
    fun install(context: Context) {
        appContext = context.applicationContext
        if (outbox == null) synchronized(this) {
            if (outbox == null) outbox = ScrobbleOutbox(SharedPreferencesStore(context.applicationContext))
        }
    }

    private fun requireOutbox(): ScrobbleOutbox? {
        outbox?.let { return it }
        install(appContext ?: return null)
        return outbox
    }

    /**
     * Queues one finished listen for [account], then starts delivery. The listen is on disk before
     * this returns, so a process death a moment later cannot lose it.
     */
    suspend fun submit(
        account: ScrobbleAccount,
        artist: String,
        track: String,
        album: String?,
        durationSeconds: Int?,
        startedAtSeconds: Long,
    ) {
        val box = requireOutbox() ?: return
        val timestamp = clampListenedAt(startedAtSeconds)
        val queued = withContext(Dispatchers.IO) {
            box.enqueue(
                PendingScrobble(
                    provider = account.service,
                    account = account.outboxAccount,
                    artist = artist,
                    track = track,
                    album = album,
                    durationSeconds = durationSeconds,
                    timestampSeconds = timestamp,
                    listenedAtSeconds = timestamp,
                    startMs = timestamp * 1000L,
                    endMs = System.currentTimeMillis(),
                ),
            )
        }
        if (queued) flushAsync() else scheduleRetry()
    }

    fun flushAsync() {
        scope.launch { runCatching { flush() } }
    }

    /**
     * Delivers everything that is due, then schedules whatever is left. The accounts are read now,
     * not cached: a listen must never be sent under an account it does not belong to.
     */
    suspend fun flush() {
        val context = appContext ?: return
        val box = requireOutbox() ?: return
        val active = ScrobbleAccounts.get(context).active()
        val byId = active.associateBy { it.outboxAccount }
        // Leftovers from a replaced credential or a sign-out: not deliverable, and not kept.
        withContext(Dispatchers.IO) { box.retainAccounts(ScrobbleAccounts.get(context).accounts.value.values.map { it.outboxAccount }.toSet()) }
        if (byId.isEmpty()) return
        // Offline mode holds listens until it is turned off; they stay queued meanwhile.
        if (SettingsStore.get(context).settings.value.offlineMode || !NetworkMonitor.online.value) {
            scheduleRetry()
            return
        }
        val result = box.drain(byId.keys) { event ->
            val account = byId[event.account] ?: return@drain ScrobbleDelivery.Permanent("signed out")
            deliver(account, event)
        }
        if (result.sent > 0 || result.dropped > 0) {
            Log.d(TAG, "drain: sent=${result.sent} dropped=${result.dropped} retrying=${result.retrying}")
        }
        if (result.remaining > 0) scheduleRetry()
    }

    fun pendingCount(): Int = requireOutbox()?.pendingCount() ?: 0

    /** Sign-out: the listens belong to the account that just left. */
    fun clear(service: ScrobbleService) {
        requireOutbox()?.clearProvider(service)
    }

    private suspend fun deliver(account: ScrobbleAccount, event: PendingScrobble): ScrobbleDelivery =
        if (event.provider == ScrobbleService.LISTENBRAINZ) {
            classifyListenBrainz(
                ListenBrainz.submitListen(
                    token = account.secret,
                    artist = event.artist,
                    track = event.track,
                    album = event.album,
                    durationSeconds = event.durationSeconds,
                    listenedAtSeconds = event.listenedAtSeconds,
                ),
            )
        } else {
            val client = account.lastFm() ?: return ScrobbleDelivery.Permanent("no API key")
            client.scrobble(
                sessionKey = account.secret,
                artist = event.artist,
                track = event.track,
                timestamp = event.timestampSeconds,
                album = event.album,
                duration = event.durationSeconds,
            ).fold(onSuccess = { ScrobbleDelivery.Sent }, onFailure = { classifyLastFm(it) })
        }

    /**
     * Turns a Last.fm-protocol failure into a retry decision. The question is whether waiting can
     * ever help: a bad session or a suspended key cannot, an outage or a rate limit can.
     */
    internal fun classifyLastFm(failure: Throwable): ScrobbleDelivery {
        val code = (failure as? LastFm.LastFmException)?.code
        val reason = failure.message ?: failure::class.java.simpleName
        return when {
            code == null -> ScrobbleDelivery.Transient(reason)
            code == 29 || code == 429 -> ScrobbleDelivery.Transient("rate limited", RETRY_AFTER_RATE_LIMIT_MS)
            code == 408 || code in 500..599 -> ScrobbleDelivery.Transient(reason)
            code == 8 || code == 11 || code == 16 -> ScrobbleDelivery.Transient(reason)
            else -> ScrobbleDelivery.Permanent(reason)
        }
    }

    /** A negative code means no answer at all, which is the definition of "try again". */
    internal fun classifyListenBrainz(code: Int): ScrobbleDelivery = when {
        code in 200..299 -> ScrobbleDelivery.Sent
        code == ListenBrainz.HTTP_TRANSPORT_FAILURE -> ScrobbleDelivery.Transient("no response")
        code == 429 -> ScrobbleDelivery.Transient("rate limited", RETRY_AFTER_RATE_LIMIT_MS)
        code == 401 || code == 403 -> ScrobbleDelivery.Permanent("token rejected")
        code == 408 || code in 500..599 -> ScrobbleDelivery.Transient("HTTP $code")
        code in 400..499 -> ScrobbleDelivery.Permanent("HTTP $code")
        else -> ScrobbleDelivery.Transient("HTTP $code")
    }

    private fun scheduleRetry() {
        val context = appContext ?: return
        val request = OneTimeWorkRequestBuilder<ScrobbleRetryWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RETRY_BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()
        runCatching {
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }.onFailure { Log.w(TAG, "could not schedule a retry: ${it.javaClass.simpleName}") }
    }

    /** A clock that says 1970 has not synced yet; both services reject such listens. */
    private fun clampListenedAt(seconds: Long): Long =
        if (seconds >= ListenBrainz.MIN_LISTEN_TIMESTAMP) seconds else System.currentTimeMillis() / 1000L

    private class SharedPreferencesStore(context: Context) : ScrobbleStore {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        override fun read(): String? = prefs.getString(PREF_KEY, null)
        // commit(), not apply(): the listen must be on disk when this returns. It runs on IO.
        override fun write(text: String) {
            prefs.edit().putString(PREF_KEY, text).commit()
        }
    }
}

/** WorkManager's wake-up call for a queue that still has listens in it. */
class ScrobbleRetryWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        ScrobbleRetry.install(applicationContext)
        return try {
            ScrobbleRetry.flush()
            if (ScrobbleRetry.pendingCount() > 0) Result.retry() else Result.success()
        } catch (cancellation: kotlinx.coroutines.CancellationException) {
            throw cancellation
        } catch (_: IOException) {
            Result.retry()
        }
    }
}
