package `in`.melo.tv

import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import `in`.melo.MeloModel
import `in`.melo.presentation.utils.LocalReducedMotion
import `in`.melo.ui.theme.MeloTheme
import `in`.melo.utils.AppLocales
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** The Android TV app: the phone app's model and playback, laid out for a remote and a big screen. */
class TvActivity : ComponentActivity() {
    private val mutableKeys = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    /** Remote keys the TV screens act on wherever focus is (the remote's own media and Menu keys). */
    val keys: SharedFlow<Int> = mutableKeys.asSharedFlow()

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLocales.wrap(newBase))

    override fun onStart() {
        super.onStart()
        `in`.melo.update.AppUpdater.get(this).check()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val model: MeloModel = viewModel()
            MeloTheme(darkTheme = true) {
                CompositionLocalProvider(LocalReducedMotion provides false) {
                    TvApp(model, keys)
                    `in`.melo.update.UpdatePrompt()
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode in HANDLED_KEYS && event.repeatCount == 0) mutableKeys.tryEmit(keyCode)
        return super.onKeyDown(keyCode, event)
    }

    private companion object {
        val HANDLED_KEYS = setOf(
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
            KeyEvent.KEYCODE_MEDIA_REWIND,
            KeyEvent.KEYCODE_MENU,
        )
    }
}
