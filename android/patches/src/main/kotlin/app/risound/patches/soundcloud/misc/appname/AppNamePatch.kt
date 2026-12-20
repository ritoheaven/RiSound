package app.risound.patches.soundcloud.misc.appname

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.resources.findStringOrNull
import app.revanced.patcher.patch.resourcePatch
import app.revanced.patcher.patch.stringOption

/** Custom app name: Changes the app name shown on the home screen and in the "Open with" dialog. Part of the "RiSound" patch, not shown on its own. */
val appNamePatch = resourcePatch {
    compatibleWith(SOUNDCLOUD_PACKAGE)

    val appName by stringOption(
        default = "RiSound",
        name = "App name",
        description = "The name of the app.",
        required = true,
    )

    apply {
        // The application, its launcher activity and the "Open with" dialog all use this string.
        // Some translations override it, so every values folder is updated.
        get("res").listFiles { file -> file.isDirectory && file.name.startsWith("values") }!!
            .map { it.resolve("strings.xml") }
            .filter { it.exists() }
            .forEach { stringsFile ->
                document("res/${stringsFile.parentFile.name}/strings.xml").use { document ->
                    document.findStringOrNull("app_name")?.textContent = appName!!
                }
            }
    }
}
