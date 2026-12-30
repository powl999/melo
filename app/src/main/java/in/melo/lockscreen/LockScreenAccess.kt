/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.lockscreen

import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import `in`.melo.BuildConfig

/**
 * What a phone asks for before an app may open over its lock screen. Android wants "Display over
 * other apps", which lets the player start while Melo is not on screen. Some makers add switches of
 * their own on top: Xiaomi's can be read, the others can only be shown to the user.
 */
internal object LockScreenAccess {
    /** Phones with switches of their own that Melo cannot read. */
    enum class Maker { VIVO, OPPO, HUAWEI, XIAOMI, OTHER }

    val maker: Maker by lazy {
        val name = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase()
        when {
            "vivo" in name || "iqoo" in name -> Maker.VIVO
            "xiaomi" in name || "redmi" in name || "poco" in name -> Maker.XIAOMI
            "oppo" in name || "realme" in name || "oneplus" in name -> Maker.OPPO
            "huawei" in name || "honor" in name -> Maker.HUAWEI
            else -> Maker.OTHER
        }
    }

    /** The TV app has no lock screen to stand over. */
    val supported: Boolean get() = !BuildConfig.IS_TV

    fun canDrawOver(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || Settings.canDrawOverlays(context)

    /** Everything that can be read is on. */
    fun granted(context: Context): Boolean = supported && canDrawOver(context) && xiaomiAllows(context)

    fun openDrawOver(context: Context) {
        val page = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", context.packageName, null))
        if (!open(context, page)) open(context, appInfo(context))
    }

    /** The maker's own page for Melo when it opens, else Melo's app info, which leads there. */
    fun openMakerPage(context: Context) {
        val pages = when (maker) {
            Maker.VIVO -> listOf(
                Intent("secure.intent.action.softPermissionDetail")
                    .setClassName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity")
                    .putExtra("packagename", context.packageName),
            )
            Maker.XIAOMI -> listOf(
                "com.miui.permcenter.permissions.PermissionsEditorActivity",
                "com.miui.permcenter.permissions.AppPermissionsEditorActivity",
            ).map { page ->
                Intent("miui.intent.action.APP_PERM_EDITOR").setClassName("com.miui.securitycenter", page)
                    .putExtra("extra_pkgname", context.packageName)
            }
            else -> emptyList()
        }
        (pages + appInfo(context)).any { open(context, it) }
    }

    private fun appInfo(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))

    private fun open(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private fun xiaomiAllows(context: Context): Boolean = maker != Maker.XIAOMI ||
        (xiaomiSwitchOn(context, XIAOMI_ON_LOCK_SCREEN) && xiaomiSwitchOn(context, XIAOMI_FROM_BACKGROUND))

    private fun xiaomiSwitchOn(context: Context, op: Int): Boolean = try {
        val int = Int::class.javaPrimitiveType
        val check = AppOpsManager::class.java.getMethod("checkOpNoThrow", int, int, String::class.java)
        check.invoke(context.getSystemService(Context.APP_OPS_SERVICE), op, Process.myUid(), context.packageName) ==
            AppOpsManager.MODE_ALLOWED
    } catch (_: ReflectiveOperationException) {
        // Not readable on this version: a switch nobody can satisfy would be worse than trying.
        true
    }

    /** Xiaomi's own numbers for "Show on Lock screen" and "Open new windows while running in the background". */
    private const val XIAOMI_ON_LOCK_SCREEN = 10020
    private const val XIAOMI_FROM_BACKGROUND = 10021
}
