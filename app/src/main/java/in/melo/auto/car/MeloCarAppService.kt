package `in`.melo.auto.car

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import `in`.melo.R

/**
 * Melo's own screen on Android Auto, over the whole car screen and with no card.
 *
 * Android Auto lets an app draw freely only on a navigation app's map surface, so this entry is
 * declared as one. It starts no navigation of its own; while it is open it takes the map's place
 * (a navigation already running goes on, with its voice). Android Auto shows sideloaded apps like
 * this one only with "Unknown sources" on in its developer settings.
 */
class MeloFullCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator = HostValidator.Builder(applicationContext)
        .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()

    override fun onCreateSession(): Session = MeloCarSession()
}

private class MeloCarSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        val host = CarSurfaceHost(carContext, fullScreen = true)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) = host.close()
        })
        return MeloFullCarScreen(carContext, host)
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
