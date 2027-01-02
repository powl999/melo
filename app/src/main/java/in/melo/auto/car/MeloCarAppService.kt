package `in`.melo.auto.car

import android.content.Intent
import android.graphics.Rect
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import `in`.melo.R
import `in`.melo.data.JamController

/**
 * Melo's own screens on Android Auto. Melo is a screen app there (not a list-and-player music app):
 * Android Auto then ties Melo's music card to these screens, so tapping the card opens Melo
 * Screen. Android Auto shows sideloaded apps like this one only with "Unknown sources" on in its
 * developer settings.
 *
 * Hosts Melo's car screens accept: the library's sample list only knows Android Auto's original
 * signing certificate; Google rotated it, so the current host (gearhead 18.x) is added here.
 * Digest verified with apksigner against the real Android Auto APK (Signer #1, SHA-256).
 */
internal val EXTRA_HOSTS = mapOf(
    // GlassDrive (the user's own Android Auto replacement) hosts Melo's car screens too
    "app.glassdrive" to listOf("7009194eec3fc88c8a15203cb23ab55d5db46042be99b50927f024b125964e6d"),
    // The real Android Auto host with its current signing certificate (rotated after the sample list)
    "com.google.android.projection.gearhead" to listOf("1ca8dcc0bed3cbd872d2cb791200c0292ca9975768a82d676b8b424fb65b5295"),
)

private fun validator(service: CarAppService): HostValidator {
    val builder = HostValidator.Builder(service.applicationContext)
        .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
    EXTRA_HOSTS.forEach { (pkg, digests) -> digests.forEach { builder.addAllowedHost(pkg, it) } }
    return builder.build()
}

/** Beside Google Maps: Melo large, Maps' card small; Android Auto adds a one-row card in the corner. */
class MeloCarAppService : CarAppService() {
    override fun createHostValidator() = validator(this)
    override fun onCreateSession(): Session = MeloCarSession(fullScreen = false)
}

/** The whole screen with no card: declared as a navigation app, it takes the map's place while open. */
class MeloFullCarAppService : CarAppService() {
    override fun createHostValidator() = validator(this)
    override fun onCreateSession(): Session = MeloCarSession(fullScreen = true)
}

private class MeloCarSession(private val fullScreen: Boolean) : Session() {
    override fun onCreateScreen(intent: Intent): Screen {
        val host = CarSurfaceHost(carContext, fullScreen)
        host.attach()
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(object : SurfaceCallback {
            override fun onSurfaceAvailable(container: SurfaceContainer) {
                container.surface?.let { host.onSurfaceAvailable(it, container.width, container.height, container.dpi) }
            }
            override fun onVisibleAreaChanged(visibleArea: Rect) = host.onVisibleAreaChanged(visibleArea)
            override fun onSurfaceDestroyed(container: SurfaceContainer) = host.onSurfaceDestroyed()
            override fun onClick(x: Float, y: Float) = host.onClick(x, y)
            override fun onScroll(distanceX: Float, distanceY: Float) = host.onScroll(distanceX, distanceY)
            override fun onFling(velocityX: Float, velocityY: Float) = host.onFling(velocityX, velocityY)
        })
        // Opened as the car connects (Android Auto reopens the screen app used last): the music goes on.
        CarAutoResume.screenOpened(carContext)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) { host.close(); CarAutoResume.screenClosed(carContext) }
        })
        return MeloCarScreen(carContext, host)
    }
}

private class MeloCarScreen(carContext: CarContext, private val host: CarSurfaceHost) : Screen(carContext) {
    private fun icon(id: Int) = CarIcon.Builder(IconCompat.createWithResource(carContext, id)).build()

    override fun onGetTemplate(): Template {
        if (host.fullScreen) {
            // A navigation template needs an action strip: one small button, back to Home.
            val home = Action.Builder().setIcon(icon(R.drawable.auto_home)).setOnClickListener { host.show(CarTab.Home) }.build()
            return NavigationTemplate.Builder().setActionStrip(ActionStrip.Builder().addAction(home).build()).build()
        }
        // The card Android Auto requires beside the map, one row with no title bar: the Jam.
        val jam = Row.Builder().setTitle(carContext.getString(R.string.jam_show)).setImage(icon(R.drawable.auto_jam))
            .setOnClickListener {
                if (JamController.state.value !is JamController.State.Live) JamController.start(carContext)
                host.nowPlaying.value = true
            }.build()
        return MapWithContentTemplate.Builder()
            .setContentTemplate(ListTemplate.Builder().setSingleList(ItemList.Builder().addItem(jam).build()).build())
            .build()
    }
}
