package app.risound.patches.soundcloud.misc.theme

import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.applicationOnCreateMethod
import app.risound.patches.soundcloud.misc.branding.brandingPatch
import app.risound.patches.soundcloud.misc.manifest.addApplicationComponent
import app.risound.util.indexOfFirstInstruction
import app.risound.util.indexOfFirstInstructionOrThrow
import app.revanced.com.android.tools.smali.dexlib2.mutable.MutableMethod
import app.revanced.patcher.definingClass
import app.revanced.patcher.firstClassDef
import app.revanced.patcher.extensions.addInstruction
import app.revanced.patcher.extensions.addInstructions
import app.revanced.patcher.extensions.getInstruction
import app.revanced.patcher.extensions.replaceInstruction
import app.revanced.patcher.extensions.wideLiteral
import app.revanced.patcher.extensions.methodReference
import app.revanced.patcher.gettingFirstMethodDeclaratively
import app.revanced.patcher.instructions
import app.revanced.patcher.method
import app.revanced.patcher.name
import app.revanced.patcher.parameterTypes
import app.revanced.patcher.patch.BytecodePatchContext
import app.revanced.patcher.patch.PatchException
import app.revanced.patcher.patch.bytecodePatch
import app.revanced.patcher.patch.resourcePatch
import app.revanced.patcher.returnType
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction

/** The dark veil over the "Your likes" bar on the home screen; two copies of that bar exist in SoundCloud. */
private val BytecodePatchContext.shortcutHeaderStaticMethod by gettingFirstMethodDeclaratively {
    name("<clinit>")
    definingClass("Lcom/soundcloud/android/sdui/components/composables/shortcuts/ShortcutActionHeaderKt;")
}
private val BytecodePatchContext.sectionsShortcutsStaticMethod by gettingFirstMethodDeclaratively {
    name("<clinit>")
    definingClass("Lcom/soundcloud/android/sections/ui/components/ShortcutsKt;")
}

private const val ASYNC_IMAGE = "Lcoil/compose/SingletonAsyncImageKt;"

/** The hearts picture of the "Your likes" bar on the home screen, in each of its two copies: drawn by AsyncImage. */
private val BytecodePatchContext.likesBarPictureMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/sdui/components/composables/shortcuts/ShortcutActionHeaderKt;")
    instructions(method { definingClass == ASYNC_IMAGE && name == "b" })
}
private val BytecodePatchContext.sectionsLikesBarPictureMethod by gettingFirstMethodDeclaratively {
    definingClass("Lcom/soundcloud/android/sections/ui/components/ShortcutsKt;")
    instructions(method { definingClass == ASYNC_IMAGE && name == "b" })
}

/** The picture behind a page title ("Your likes", purchases): CollapsableAppBarBackground.Drawable(resource, 1f). */
private val BytecodePatchContext.appBarPictureMethod by gettingFirstMethodDeclaratively {
    name("a")
    definingClass("Lcom/soundcloud/android/ui/components/compose/toolbars/CollapsableAppBarBackground\$Companion;")
    returnType("Lcom/soundcloud/android/ui/components/compose/toolbars/CollapsableAppBarBackground\$Drawable;")
}

/**
 * The Downloads page of the new design draws its own picture and the dark veil over it with two plain Image calls,
 * located dynamically by looking for access to R$drawable.downloads_banner.
 */
private val BytecodePatchContext.downloadsHeaderMethod: MutableMethod?
    get() = classes.asSequence()
        .flatMap { it.methods.asSequence() }
        .filterIsInstance<MutableMethod>()
        .firstOrNull { method ->
            method.name == "invoke" &&
                method.parameterTypes.size == 2 &&
                method.implementation?.instructions?.any { instruction ->
                    instruction.opcode == Opcode.SGET &&
                        (instruction as? com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction)
                            ?.reference?.toString()?.endsWith("R\$drawable;->downloads_banner:I") == true
                } == true
        }

/**
 * Builds the rows of the Library tab ("Your likes", "Playlists", ...), each without a leading icon.
 * Nullable: from 2026.12.04 the Library tab is Compose and this view class is gone.
 */
private val BytecodePatchContext.libraryHeaderItemConstructorMethod: MutableMethod?
    get() = if (classes.any { it.type == "Lcom/soundcloud/android/features/library/LibraryHeaderItem;" }) {
        firstClassDef("Lcom/soundcloud/android/features/library/LibraryHeaderItem;")
            .methods.firstOrNull {
                it.name == "<init>" &&
                    it.parameterTypes.map { param -> param.toString() } == listOf("Landroid/content/Context;", "Landroid/util/AttributeSet;")
            }
    } else {
        null
    }

/**
 * Builds the state of the Downloads row again when the Library list is bound: {@code LibraryLinksViewHolder.a(Z)},
 * the only method of the holder that returns a row state. The row view is not at hand there.
 */
private val BytecodePatchContext.libraryDownloadsStateMethod: MutableMethod?
    get() = if (classes.any { it.type == "Lcom/soundcloud/android/features/library/LibraryLinksViewHolder;" }) {
        firstClassDef("Lcom/soundcloud/android/features/library/LibraryLinksViewHolder;")
            .methods.firstOrNull {
                it.returnType == "Lcom/soundcloud/android/ui/components/actionlists/ActionListItem\$ViewState;" &&
                    it.parameterTypes.map { param -> param.toString() } == listOf("Z")
            }
    } else {
        null
    }

/** SoundCloud's veil colour: 70 % black. */
private const val SHORTCUT_SCRIM = 0xb3000000L

/**
 * The files of the themes (description, fonts) as app assets, the resources each theme brings, and a start screen per
 * theme. The writers run in this order; the start screen tints the drawing letter that the branding patch writes.
 */
private val themeResourcesPatch = resourcePatch {
    dependsOn(brandingPatch)

    apply {
        val json = themeResource("themes.json").use { it.readBytes() }
        writeThemeAssets(json)
        val themes = readThemes(String(json))
        writeThemeResources(themes)
        writeSplashScreens(themes)
        // Wakes the app right after an update, so the theme's resource table is built then and not at the first start.
        document("AndroidManifest.xml").use { document ->
            val receiver = document.addApplicationComponent(
                "receiver",
                "android:name" to "com.risound.extension.ui.theme.ThemeUpdateReceiver",
                "android:exported" to "false",
            )
            val filter = document.createElement("intent-filter")
            filter.appendChild(document.createElement("action").apply {
                setAttribute("android:name", "android.intent.action.MY_PACKAGE_REPLACED")
            })
            receiver.appendChild(filter)
        }
    }
}

/** RiSound themes: Applies the colour theme chosen in Settings → RiSound → Appearance. Part of the "RiSound" patch, not shown on its own. */
val themePatch = bytecodePatch {
    dependsOn(themeResourcesPatch, wallpaperSurfacesPatch, cardSurfacesPatch, readMoreLinkPatch)
    compatibleWith(SOUNDCLOUD_PACKAGE)

    apply {
        applicationOnCreateMethod.addInstruction(
            0,
            "invoke-static { p0 }, Lcom/risound/extension/ui/theme/RiSoundTheme;" +
                "->onApplicationCreate(Landroid/app/Application;)V",
        )
        // Each Library row asks the theme for a leading icon. The rows are built in LibraryHeaderItem; the Downloads
        // row is built again when the list is bound (LibraryLinksViewHolder.a).
        val headerConstructor = libraryHeaderItemConstructorMethod
        val downloadsState = libraryDownloadsStateMethod
        val rows = (headerConstructor?.addLibraryRowIcons(RowIconSource.ByView) ?: 0) +
            (downloadsState?.addLibraryRowIcons(RowIconSource.ByRowName("downloads")) ?: 0)
        if ((headerConstructor != null || downloadsState != null) && rows < 9) error("Library rows not found ($rows)")
        // The picture behind a page title takes its opacity from HeaderArtwork (zero hides it): the constant 1f
        // is replaced by the call, its result goes into the same register.
        appBarPictureMethod.apply {
            // 1.0f, not just any CONST_HIGH16. (narrowLiteral of a const/high16 is the whole 32-bit value,
            // the 16 bits shifted up: 0x3f800000, as the smali shows it.)
            val index = indexOfFirstInstructionOrThrow {
                opcode == Opcode.CONST_HIGH16 && (this as NarrowLiteralInstruction).narrowLiteral == 0x3f800000
            }
            val register = getInstruction<OneRegisterInstruction>(index).registerA
            // The resource id is the last parameter, an int: the method's last register.
            val resource = implementation!!.registerCount - 1
            // invoke-static (35c) takes v0..v15 only: a high register would fail later as a format error.
            if (resource > 15) throw PatchException("appBarPicture: the resource register v$resource is above v15")
            replaceInstruction(
                index,
                "invoke-static { v$resource }, Lcom/risound/extension/ui/theme/HeaderArtwork;->alpha(I)F",
            )
            addInstruction(index + 1, "move-result v$register")
        }
        // The picture of the Downloads page and the veil over it take their opacity from HeaderArtwork too: both
        // Image calls get the alpha as an argument (the "default" bit of the alpha is taken off the mask).
        downloadsHeaderMethod?.apply {
            val bannerIndex = indexOfFirstInstructionOrThrow {
                opcode == Opcode.SGET && (this as com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction)
                    .reference.toString().endsWith("R\$drawable;->downloads_banner:I")
            }
            val isImage: com.android.tools.smali.dexlib2.iface.instruction.Instruction.() -> Boolean = {
                opcode == Opcode.INVOKE_STATIC_RANGE &&
                    (this as com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction)
                        .reference.toString().startsWith("Landroidx/compose/foundation/ImageKt;->Image(")
            }
            val bannerImage = indexOfFirstInstruction(bannerIndex, isImage)
            if (bannerImage != -1) {
                val veilImage = indexOfFirstInstruction(bannerImage + 1, isImage)
                val calls = if (veilImage != -1) listOf(veilImage, bannerImage) else listOf(bannerImage)
                // Later call first, so the index of the earlier one stays right.
                for (call in calls) {
                    val start = getInstruction<RegisterRangeInstruction>(call).startRegister
                    val alpha = start + 5
                    val mask = start + 9
                    addInstructions(
                        call,
                        """
                            invoke-static { }, Lcom/risound/extension/ui/theme/HeaderArtwork;->downloadsAlpha()F
                            move-result v$alpha
                            and-int/lit8 v$mask, v$mask, -0x21
                        """,
                    )
                }
            }
        }
        // The hearts of the "Your likes" bar come from the server as a picture: they get the theme's colour filter
        // where they are drawn. AsyncImage(model, description, modifier, alignment, scale, colorFilter, composer,
        // changed, changed1, defaults) is called with a register range: the filter is its sixth register, and the
        // last one is Kotlin's mask of the parameters left to their defaults, where SoundCloud marks the filter (bit 8:
        // the mask counts Coil's parameters as written, before the shrinking took some out).
        // That bit is taken off, or the filter passed would be ignored; the default filter is none anyway.
        for (method in listOf(likesBarPictureMethod, sectionsLikesBarPictureMethod)) {
            method.apply {
                val index = indexOfFirstInstructionOrThrow {
                    opcode == Opcode.INVOKE_STATIC_RANGE && methodReference?.definingClass == ASYNC_IMAGE &&
                        methodReference?.name == "b"
                }
                val start = getInstruction<RegisterRangeInstruction>(index).startRegister
                val filter = start + 5
                val defaults = start + 9
                addInstructions(
                    index,
                    """
                        invoke-static/range { v$filter .. v$filter }, Lcom/risound/extension/ui/theme/HomeLikesHeart;->filter(Landroidx/compose/ui/graphics/ColorFilter;)Landroidx/compose/ui/graphics/ColorFilter;
                        move-result-object v$filter
                        invoke-static/range { v$defaults .. v$defaults }, Lcom/risound/extension/ui/theme/HomeLikesHeart;->useFilter(I)I
                        move-result v$defaults
                    """,
                )
            }
        }
        // The theme may lighten the veil over the "Your likes" bar, so the bar shows the theme's colours.
        for (method in listOf(shortcutHeaderStaticMethod, sectionsShortcutsStaticMethod)) {
            method.apply {
                val index = indexOfFirstInstructionOrThrow {
                    opcode == Opcode.CONST_WIDE && wideLiteral == SHORTCUT_SCRIM
                }
                val register = getInstruction<OneRegisterInstruction>(index).registerA
                addInstructions(
                    index + 1,
                    """
                        invoke-static { v$register, v${register + 1} }, Lcom/risound/extension/ui/theme/RiSoundTheme;->shortcutScrim(J)J
                        move-result-wide v$register
                    """,
                )
            }
        }
    }
}
