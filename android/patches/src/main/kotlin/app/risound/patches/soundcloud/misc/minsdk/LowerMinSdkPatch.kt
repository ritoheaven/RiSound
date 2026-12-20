package app.risound.patches.soundcloud.misc.minsdk

import app.revanced.patcher.patch.resourcePatch
import app.revanced.patcher.patch.stringOption
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import org.w3c.dom.Element

/**
 * Lower the minimum Android version: SoundCloud asks for Android 12L (API 32). This lets the app install on older
 * Android, down to Android 11 (API 30): NewPipe Extractor and its libraries call Java methods such as List.of and
 * Map.of that Android has only since API 30. Experimental and off by default: SoundCloud's code is built for 12L,
 * and calls to newer system functions can fail on an older Android.
 */
@Suppress("unused")
val lowerMinSdkPatch = resourcePatch(
    name = "Lower minimum Android version",
    description = "Experimental: lets SoundCloud install on Android 11 or 12 instead of 12L. Parts of the app may not work there.",
    use = false,
) {
    compatibleWith(SOUNDCLOUD_PACKAGE)

    val minSdk by stringOption(
        default = "30",
        name = "Min SDK",
        description = "The lowest Android API level the app installs on, 30 (Android 11) to 32 (Android 12L), for example 31 for Android 12.",
        required = true,
    ) { it!!.toIntOrNull()?.let { level -> level in 30..32 } == true }

    apply {
        document("AndroidManifest.xml").use { document ->
            val manifest = document.getElementsByTagName("manifest").item(0) as Element
            val usesSdk = document.getElementsByTagName("uses-sdk").item(0) as Element?
                ?: document.createElement("uses-sdk").also { manifest.insertBefore(it, manifest.firstChild) }
            usesSdk.setAttribute("android:minSdkVersion", minSdk!!)
        }
    }
}
