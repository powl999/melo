/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The phone's torch, which needs no camera permission. Its state follows whoever turns it on or off. */
internal class LockTorch(context: Context) {
    private val cameras = context.getSystemService(CameraManager::class.java)
    private val id: String? = try {
        cameras?.cameraIdList?.firstOrNull {
            val traits = cameras.getCameraCharacteristics(it)
            traits.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                traits.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
    } catch (_: CameraAccessException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
    private val mutable = MutableStateFlow(false)
    val on: StateFlow<Boolean> = mutable.asStateFlow()

    private val callback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == id) mutable.value = enabled
        }
    }

    fun open() {
        if (id != null) cameras?.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
    }

    fun close() {
        if (id != null) cameras?.unregisterTorchCallback(callback)
    }

    /** Fails quietly while another app has the camera. */
    fun toggle() {
        val camera = id ?: return
        try {
            cameras?.setTorchMode(camera, !mutable.value)
        } catch (_: CameraAccessException) {
        } catch (_: IllegalArgumentException) {
        }
    }
}

/** The camera as a locked phone opens it: it can take pictures and show none that were there before. */
internal fun openLockedCamera(context: Context): Boolean = try {
    val camera = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(camera.setComponent(lockedCamera(context, camera)))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

/** The one camera to open. With several and no favourite the phone would ask which, on a page that cannot show while locked. */
private fun lockedCamera(context: Context, camera: Intent): ComponentName? {
    val packages = context.packageManager
    val all = packages.queryIntentActivities(camera, PackageManager.MATCH_DEFAULT_ONLY).map { it.activityInfo }
    val favourite = packages.resolveActivity(camera, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
    val chosen = all.firstOrNull { it.packageName == favourite?.packageName && it.name == favourite.name }
        ?: all.firstOrNull { it.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 }
        ?: all.firstOrNull()
    return chosen?.let { ComponentName(it.packageName, it.name) }
}

internal fun batteryPercent(context: Context): Int =
    context.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
