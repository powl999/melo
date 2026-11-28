package `in`.melo.auto

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import `in`.melo.MeloModel

/**
 * One [MeloModel] for the whole process, shared by the phone activity, the Android Auto screen and
 * the Android Auto media browser: the same player, queue, library and settings everywhere.
 *
 * Each host holds it while it is open. The model is cleared once the last host lets go, a little
 * later, so a host that comes straight back (a rotation, the car screen reconnecting) keeps it.
 */
object SharedModel : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    override val viewModelStore = ViewModelStore()
    private var application: Application? = null
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = ViewModelProvider.AndroidViewModelFactory.getInstance(checkNotNull(application))
    private val holders = HashSet<Any>()
    private val main = Handler(Looper.getMainLooper())
    private val clear = Runnable { if (holders.isEmpty()) viewModelStore.clear() }

    fun get(context: Context): MeloModel {
        application = context.applicationContext as Application
        return ViewModelProvider(this, defaultViewModelProviderFactory)[MeloModel::class.java]
    }

    fun acquire(holder: Any) { main.removeCallbacks(clear); holders.add(holder) }

    fun release(holder: Any) {
        if (holders.remove(holder) && holders.isEmpty()) main.postDelayed(clear, RELEASE_DELAY_MS)
    }

    /** The activity's owner: held from creation to the end of the activity, kept across a rotation. */
    fun owner(activity: ComponentActivity): ViewModelStoreOwner {
        application = activity.application
        acquire(activity)
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) = release(activity)
        })
        return this
    }

    private const val RELEASE_DELAY_MS = 30_000L
}
