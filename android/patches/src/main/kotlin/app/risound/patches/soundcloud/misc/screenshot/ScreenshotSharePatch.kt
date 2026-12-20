package app.risound.patches.soundcloud.misc.screenshot

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.patches.soundcloud.misc.hooks.FiresOn
import app.risound.patches.soundcloud.misc.hooks.GuardExit
import app.risound.patches.soundcloud.misc.hooks.insertGuard
import app.risound.patches.soundcloud.misc.settings.settingsPatch
import app.revanced.patcher.definingClass
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.bytecodePatch

private const val EXTENSION_CLASS_DESCRIPTOR =
    "Lcom/risound/extension/system/screenshot/ScreenshotShare;"

/**
 * Captures the screen and opens the "Share screenshot" sheet. Called from the screenshot callback of the full screen
 * player and from the one of the screen under it, both at once.
 */
private val BytecodePatchContext.shareScreenshotMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/architecture/screenshots/ScreenshotsController;")
    name("e")
    parameterTypes(
        "Landroid/view/Window;",
        "Lcom/soundcloud/android/architecture/screenshots/ScreenToCapture;",
        "Lcom/soundcloud/android/architecture/screenshots/ScreenshotCapturedEvent;",
    )
}

/** Registers a screen's screenshot callback with the activity (static, Android 14+). */
private val BytecodePatchContext.registerCallbackMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/architecture/screenshots/ScreenshotsController;")
    name("d")
    parameterTypes("Landroidx/fragment/app/FragmentActivity;", "Landroid/app/Activity\$ScreenCaptureCallback;")
}

/** Unregisters it again. */
private val BytecodePatchContext.unregisterCallbackMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/architecture/screenshots/ScreenshotsController;")
    name("f")
    parameterTypes("Landroidx/fragment/app/FragmentActivity;", "Landroid/app/Activity\$ScreenCaptureCallback;")
}

/**
 * Screenshot share sheet: off by default; when turned on, it opens once per screenshot instead of twice.
 * Part of the "RiSound" patch, not shown on its own.
 */
val screenshotSharePatch = bytecodePatch {
    dependsOn(settingsPatch)

    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))

    apply {
        shareScreenshotMethod.insertGuard(
            "invoke-static { }, $EXTENSION_CLASS_DESCRIPTOR->shouldShare()Z",
            GuardExit.ReturnVoid,
            FiresOn.FALSE,
        )
        // With the sheet off the screens do not watch for screenshots at all, so Android does not report the app
        // as one that detected them.
        mapOf(registerCallbackMethod to "register", unregisterCallbackMethod to "unregister").forEach { (method, call) ->
            method.insertGuard(
                "invoke-static { p1 }, $EXTENSION_CLASS_DESCRIPTOR->$call(Ljava/lang/Object;)Z",
                GuardExit.ReturnVoid,
                FiresOn.FALSE,
            )
        }
    }
}
