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
 * Melo's own screen on Android Auto: the phone's interface, drawn on the car's display.
 *
 * Android Auto lets an app draw freely only on a navigation app's map surface, so this entry is
 * declared as one. It starts no navigation and never takes navigation focus. Android Auto shows
 * apps like this one only with "Unknown sources" on in its developer settings.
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
    init { host.attach() }

    override fun onGetTemplate(): Template {
        val back = Action.Builder()
            .setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.auto_back)).build())
            .setOnClickListener { host.back() }
            .build()
        return NavigationTemplate.Builder()
            .setActionStrip(ActionStrip.Builder().addAction(back).build())
            .build()
    }
}
