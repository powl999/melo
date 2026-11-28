package `in`.melo.car

import android.content.Intent
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Melo's screens on Android Auto. Android Auto lists an app either as a music app or with screens
 * of its own; Melo is the music app (its card beside Maps, the steering wheel, starting on its own
 * when the car connects), and these screens come from this small app, which hands each one to
 * Melo to draw ([MeloRender]). Android Auto shows sideloaded apps like this one only with
 * "Unknown sources" on in its developer settings.
 */
private fun validator(service: CarAppService) = HostValidator.Builder(service.applicationContext)
    .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()

/** Beside Google Maps: Melo large, Maps' card small; Android Auto adds a one-row card in the corner. */
class MeloScreenService : CarAppService() {
    override fun createHostValidator() = validator(this)
    override fun onCreateSession(): Session = MeloSession(fullScreen = false)
}

/** The whole screen with no card: declared as a navigation app, it takes the map's place while open. */
class MeloFullScreenService : CarAppService() {
    override fun createHostValidator() = validator(this)
    override fun onCreateSession(): Session = MeloSession(fullScreen = true)
}

private class MeloSession(private val fullScreen: Boolean) : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        val render = MeloRender(carContext, fullScreen)
        render.start()
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(render)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) = render.stop()
        })
        return MeloScreen(carContext, render, fullScreen)
    }
}

private class MeloScreen(carContext: CarContext, private val render: MeloRender, private val fullScreen: Boolean) : Screen(carContext) {
    private fun icon(id: Int) = CarIcon.Builder(IconCompat.createWithResource(carContext, id)).build()

    override fun onGetTemplate(): Template {
        if (!render.available) return MessageTemplate.Builder(carContext.getString(R.string.melo_missing)).build()
        if (fullScreen) {
            // A navigation template needs an action strip: one small button, back to Melo's Home.
            val home = Action.Builder().setIcon(icon(R.drawable.auto_home)).setOnClickListener { render.action("home") }.build()
            return NavigationTemplate.Builder().setActionStrip(ActionStrip.Builder().addAction(home).build()).build()
        }
        // The card Android Auto requires beside the map, one row with no title bar: the Jam.
        val jam = Row.Builder().setTitle(carContext.getString(R.string.jam)).setImage(icon(R.drawable.auto_jam))
            .setOnClickListener { render.action("jam") }.build()
        return MapWithContentTemplate.Builder()
            .setContentTemplate(ListTemplate.Builder().setSingleList(ItemList.Builder().addItem(jam).build()).build())
            .build()
    }
}
