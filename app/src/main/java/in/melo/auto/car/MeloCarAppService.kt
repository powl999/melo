package `in`.melo.auto.car

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.ItemList
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import `in`.melo.data.JamController
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import `in`.melo.R

/**
 * Melo's own screen on Android Auto beside Google Maps.
 *
 * Android Auto lets an app draw freely only on a map surface. Declared as a weather app (not a
 * navigation app) with a map-and-content template, Melo leaves Google Maps running: Maps keeps
 * its card beside Melo. Android Auto shows sideloaded apps like this one only with "Unknown
 * sources" on in its developer settings.
 */
class MeloCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator = HostValidator.Builder(applicationContext)
        .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()

    override fun onCreateSession(): Session = MeloCarSession(fullScreen = false)
}

/**
 * Melo on the whole car screen, with no card. Declared as a navigation app, the only kind
 * Android Auto lets draw without one: it takes the map's place while it is open (it starts no
 * navigation of its own).
 */
class MeloFullCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator = HostValidator.Builder(applicationContext)
        .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()

    override fun onCreateSession(): Session = MeloCarSession(fullScreen = true)
}

private class MeloCarSession(private val fullScreen: Boolean) : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        val host = CarSurfaceHost(carContext, fullScreen)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) = host.close()
        })
        return if (fullScreen) MeloFullCarScreen(carContext, host) else MeloCarScreen(carContext, host)
    }
}

private class MeloCarScreen(carContext: CarContext, private val host: CarSurfaceHost) : Screen(carContext) {
    private fun icon(id: Int) = CarIcon.Builder(IconCompat.createWithResource(carContext, id)).build()

    init {
        host.attach()
        // The card's row says whether a Jam is on: redrawn when that changes.
        lifecycleScope.launch { JamController.state.map { it is JamController.State.Live }.distinctUntilChanged().collect { invalidate() } }
    }

    override fun onGetTemplate(): Template {
        // Android Auto requires this card beside the map and keeps it to one row at its smallest, with
        // no title bar. Its one row is the Jam: it starts one and opens the player with its QR code.
        val live = JamController.state.value is JamController.State.Live
        val jam = Row.Builder().setTitle(carContext.getString(R.string.jam_show))
            .setImage(icon(R.drawable.auto_jam))
            .setOnClickListener {
                if (!live) JamController.start(carContext)
                host.nowPlaying.value = true
            }.build()
        val content = ListTemplate.Builder().setSingleList(ItemList.Builder().addItem(jam).build()).build()
        return MapWithContentTemplate.Builder().setContentTemplate(content).build()
    }
}

private class MeloFullCarScreen(carContext: CarContext, private val host: CarSurfaceHost) : Screen(carContext) {
    init { host.attach() }

    override fun onGetTemplate(): Template {
        // A navigation template needs an action strip: one small button, back to Home.
        val home = Action.Builder().setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.auto_home)).build())
            .setOnClickListener { host.show(CarTab.Home) }.build()
        return NavigationTemplate.Builder().setActionStrip(ActionStrip.Builder().addAction(home).build()).build()
    }
}
