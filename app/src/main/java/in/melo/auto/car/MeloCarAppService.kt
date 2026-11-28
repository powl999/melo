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
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.core.graphics.drawable.IconCompat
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
    }

    private fun icon(id: Int) = CarIcon.Builder(IconCompat.createWithResource(carContext, id)).build()

    private fun headerTab(icon: Int, tab: CarTab) = Action.Builder().setIcon(icon(icon)).setOnClickListener { host.show(tab) }.build()

    override fun onGetTemplate(): Template {
        // Android Auto requires this card beside the map, and keeps it to one row at its smallest:
        // it carries Melo's menu (Home and Library in its title bar, the queue as its row), so the
        // column under it is left to the player.
        val queue = Row.Builder().setTitle(carContext.getString(R.string.auto_queue))
            .setImage(icon(R.drawable.auto_queue)).setOnClickListener { host.show(CarTab.Queue) }.build()
        val content = ListTemplate.Builder()
            .setHeader(Header.Builder().setTitle(carContext.getString(R.string.app_name))
                .addEndHeaderAction(headerTab(R.drawable.auto_home, CarTab.Home))
                .addEndHeaderAction(headerTab(R.drawable.auto_library, CarTab.Library))
                .build())
            .setSingleList(ItemList.Builder().addItem(queue).build())
            .build()
        return MapWithContentTemplate.Builder().setContentTemplate(content).build()
    }



}
