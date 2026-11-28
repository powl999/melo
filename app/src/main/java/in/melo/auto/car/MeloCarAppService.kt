package `in`.melo.auto.car

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.lifecycleScope
import `in`.melo.MeloModel
import `in`.melo.data.Music
import `in`.melo.data.MusicKind
import kotlinx.coroutines.launch
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import `in`.melo.R
import `in`.melo.auto.SharedModel

/**
 * Melo's own screen on Android Auto: the phone's interface, drawn on the car's display.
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
    private val model = SharedModel.get(carContext)

    init {
        host.attach()
    }

    private fun icon(id: Int) = CarIcon.Builder(IconCompat.createWithResource(carContext, id)).build()

    override fun onGetTemplate(): Template {
        // Android Auto requires this card beside the map and keeps it to one row at its smallest. Melo's
        // own menu sits under it, as in full screen; the card's one row starts the liked songs, shuffled.
        val liked = Row.Builder().setTitle(carContext.getString(R.string.auto_shuffle_liked))
            .setImage(icon(R.drawable.auto_liked))
            .setOnClickListener {
                lifecycleScope.launch {
                    val tracks = runCatching { model.tracksOf(likedSongs()) }.getOrDefault(emptyList()).filter { it.kind == MusicKind.Track }
                    if (tracks.isNotEmpty()) model.play(tracks.shuffled(), 0)
                }
            }.build()
        val content = ListTemplate.Builder()
            .setHeader(Header.Builder().setTitle(carContext.getString(R.string.app_name)).build())
            .setSingleList(ItemList.Builder().addItem(liked).build())
            .build()
        return MapWithContentTemplate.Builder().setContentTemplate(content).build()
    }

    private fun likedSongs() = Music(MeloModel.LIKED_SONGS, carContext.getString(R.string.auto_liked), "", MusicKind.Playlist)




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
