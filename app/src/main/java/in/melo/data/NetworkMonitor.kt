/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArraySet
import `in`.melo.data.preferences.SettingsStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** What every layer asks before spending time on a request that cannot succeed. */
internal object NetworkMonitor {
    private val mutable = MutableStateFlow(true)
    val online: StateFlow<Boolean> = mutable.asStateFlow()
    /** [online] for the images on screen: one state they all read, not a listener for each. */
    var onlineOnScreen by androidx.compose.runtime.mutableStateOf(true)
        private set
    private val mutableMetered = MutableStateFlow(false)
    /** Whether the network in use is billed by the byte, such as mobile data; quality follows it. */
    val metered: StateFlow<Boolean> = mutableMetered.asStateFlow()
    private val changeListeners = CopyOnWriteArraySet<() -> Unit>()
    private var started = false
    @Volatile private var connected = false
    @Volatile private var userOffline = false
    @Volatile private var testOffline = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private fun publish(invalidate: Boolean = false) {
        val previous = mutable.value
        mutable.value = connected && !userOffline && !testOffline && !`in`.melo.BuildConfig.FORCE_OFFLINE
        if (invalidate || previous != mutable.value) changeListeners.forEach { it() }
    }

    @Synchronized fun start(context: Context) {
        if (started) return
        started = true
        userOffline = SettingsStore.get(context).settings.value.offlineMode
        scope.launch {
            SettingsStore.get(context).settings.collect { setting ->
                userOffline = setting.offlineMode
                publish()
            }
        }
        scope.launch { online.collect { onlineOnScreen = it } }
        val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java)
        connected = hasInternet(manager)
        mutableMetered.value = manager.isActiveNetworkMetered
        publish()
        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            private var current: Network? = manager.activeNetwork
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                val switched = current != network
                current = network
                // Phones with a second, internet-less network (carrier IMS) report it through here too:
                // what counts is the network the device is actually using.
                connected = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) || hasInternet(manager)
                mutableMetered.value = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
                    !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_TEMPORARILY_NOT_METERED)
                // Sockets of the previous network would otherwise stall the first requests of the new one.
                publish(invalidate = switched)
            }
            override fun onLost(network: Network) {
                if (current != network) return
                current = null
                connected = hasInternet(manager)
                publish(invalidate = true)
            }
        })
    }

    private fun hasInternet(manager: ConnectivityManager): Boolean =
        manager.getNetworkCapabilities(manager.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

    /** Instrumented tests only. */
    fun setOfflineForTest(offline: Boolean) { testOffline = offline; publish() }

    /** Called whenever open connections stop being usable. */
    fun onConnectionsInvalidated(listener: () -> Unit): AutoCloseable {
        changeListeners.add(listener)
        return AutoCloseable { changeListeners.remove(listener) }
    }
}
