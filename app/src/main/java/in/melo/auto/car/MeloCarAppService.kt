package `in`.melo.auto.car

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import `in`.melo.R
import `in`.melo.auto.SharedModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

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

    override fun onCreateSession(): Session = MeloCarSession()
}

private class MeloCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        val host = CarSurfaceHost(carContext)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) = host.close()
        })
        return MeloCarScreen(carContext, host)
    }
}

private class MeloCarScreen(carContext: CarContext, private val host: CarSurfaceHost) : Screen(carContext) {
    private val model = SharedModel.get(carContext)

    init {
        host.attach()
        // The card's controls follow the player: redrawn when the track or play state changes.
        lifecycleScope.launch {
            model.player.state.map { Triple(it.track?.id, it.playing, it.track?.title) }.distinctUntilChanged().collect { invalidate() }
        }
    }

    private fun icon(id: Int) = CarIcon.Builder(IconCompat.createWithResource(carContext, id)).build()

    override fun onGetTemplate(): Template {
        val playback = model.player.state.value
        val track = playback.track
        val list = ItemList.Builder()
            .addItem(Row.Builder().setTitle(track?.title ?: carContext.getString(R.string.auto_nothing_playing))
                .apply { track?.subtitle?.takeIf { it.isNotBlank() }?.let { addText(it) } }
                .setImage(icon(R.drawable.auto_note)).build())
            .addItem(Row.Builder().setTitle(carContext.getString(if (playback.playing) R.string.auto_pause else R.string.auto_play))
                .setImage(icon(if (playback.playing) R.drawable.auto_pause else R.drawable.auto_play))
                .setOnClickListener { model.ui.playPause() }.build())
            .addItem(Row.Builder().setTitle(carContext.getString(R.string.auto_next))
                .setImage(icon(R.drawable.auto_next)).setOnClickListener { model.ui.nextSong() }.build())
            .addItem(Row.Builder().setTitle(carContext.getString(R.string.auto_previous))
                .setImage(icon(R.drawable.auto_previous)).setOnClickListener { model.ui.previousSong() }.build())
            .build()
        val content = ListTemplate.Builder()
            .setHeader(Header.Builder().setTitle(carContext.getString(R.string.app_name)).build())
            .setSingleList(list)
            .build()
        val back = Action.Builder().setIcon(icon(R.drawable.auto_back)).setOnClickListener { host.back() }.build()
        return MapWithContentTemplate.Builder()
            .setContentTemplate(content)
            .setActionStrip(ActionStrip.Builder().addAction(back).build())
            .build()
    }
}
