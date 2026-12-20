package app.risound.patches.soundcloud

import app.risound.patches.all.misc.packagename.changePackageNamePatch
import app.risound.patches.soundcloud.ads.hidePlanTransitionsPatch
import app.risound.patches.soundcloud.ads.playbackAdsPatch
import app.risound.patches.soundcloud.analytics.disableTelemetryPatch
import app.risound.patches.soundcloud.debug.playbackTimelinePatch
import app.risound.patches.soundcloud.debug.playerBarLogPatch
import app.risound.patches.soundcloud.download.downloadButtonsPatch
import app.risound.patches.soundcloud.download.downloadTrackPatch
import app.risound.patches.soundcloud.download.headerDownloadButtonPatch
import app.risound.patches.soundcloud.library.hideImportBannerPatch
import app.risound.patches.soundcloud.local.localMusicPatch
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_PACKAGE
import app.risound.patches.soundcloud.misc.SOUNDCLOUD_VERSION
import app.risound.patches.soundcloud.navbar.bottomTabsPatch
import app.risound.patches.soundcloud.misc.account.accountTypePatch
import app.risound.patches.soundcloud.misc.account.accountSwitchPatch
import app.risound.patches.soundcloud.misc.account.signInAccountPatch
import app.risound.patches.soundcloud.misc.permissions.removePhonePermissionPatch
import app.risound.patches.soundcloud.misc.playservices.playServicesDialogPatch
import app.risound.patches.soundcloud.misc.screenshot.screenshotSharePatch
import app.risound.patches.soundcloud.misc.appname.appNamePatch
import app.risound.patches.soundcloud.misc.branding.brandMarkPatch
import app.risound.patches.soundcloud.misc.branding.brandingPatch
import app.risound.patches.soundcloud.misc.translation.russianTranslationPatch
import app.risound.patches.soundcloud.misc.theme.themePatch
import app.risound.patches.soundcloud.misc.theme.waveformColourPatch
import app.risound.patches.soundcloud.misc.settings.settingsPatch
import app.risound.patches.soundcloud.network.networkPatch
import app.risound.patches.soundcloud.offline.downloadedPlaybackPatch
import app.risound.patches.soundcloud.offline.nativeOfflinePatch
import app.risound.patches.soundcloud.offline.offlinePlaybackGatePatch
import app.risound.patches.soundcloud.offline.offlineFirstPatch
import app.risound.patches.soundcloud.power.powerSavingPatch
import app.risound.patches.soundcloud.player.currentPlayStatePatch
import app.risound.patches.soundcloud.player.equalizerPatch
import app.risound.patches.soundcloud.player.feedMarqueePatch
import app.risound.patches.soundcloud.player.feedMuteIconPatch
import app.risound.patches.soundcloud.player.listeningStatsPatch
import app.risound.patches.soundcloud.player.lyricsPatch
import app.risound.patches.soundcloud.player.mixWithOtherAppsPatch
import app.risound.patches.soundcloud.player.notificationArtworkPatch
import app.risound.patches.soundcloud.player.notificationPausePatch
import app.risound.patches.soundcloud.player.originIslandPatch
import app.risound.patches.soundcloud.player.playModePatch
import app.risound.patches.soundcloud.player.playerCommentsPatch
import app.risound.patches.soundcloud.player.progressRingPatch
import app.risound.patches.soundcloud.player.smoothSheetPatch
import app.risound.patches.soundcloud.player.drmLicenseGuardPatch
import app.risound.patches.soundcloud.player.streamCachePatch
import app.risound.patches.soundcloud.player.trackTransitionsPatch
import app.risound.patches.soundcloud.player.vivoMusicCardPatch
import app.risound.patches.soundcloud.player.lyricsSearchPatch
import app.risound.patches.soundcloud.player.playNextPatch
import app.risound.patches.soundcloud.player.queueSwipePatch
import app.risound.patches.soundcloud.recommendations.duplicateFilterPatch
import app.risound.patches.soundcloud.recommendations.streamRepostsPatch
import app.risound.patches.soundcloud.region.regionHintPatch
import app.risound.patches.soundcloud.upsell.hideSubscriptionOffersPatch
import app.risound.patches.soundcloud.widget.likesWidgetPatch
import app.risound.patches.soundcloud.widget.playerWidgetHeartPatch
import app.risound.patches.soundcloud.widget.widgetDiagnosticsPatch
import app.risound.patches.soundcloud.widget.squarePlayerWidgetPatch
import app.revanced.patcher.patch.Patch
import app.revanced.patcher.patch.bytecodePatch

/*
 * The patches users see. Features are switched in the app (SoundCloud settings → RiSound), so every group is
 * enabled by default and there is nothing to choose while patching.
 *
 * There are several groups instead of one on purpose: ReVanced Manager suggests and downloads the app version
 * compatible with the most visible patches across all patch sources, and the official ReVanced Patches have
 * four SoundCloud patches for an older version. With more RiSound patches, Manager suggests the right version.
 */

/** What every group needs: the RiSound settings screen, the icon and name, and installing next to the original. */
private val basePatch = bytecodePatch {
    dependsOn(
        settingsPatch,
        accountTypePatch,
        removePhonePermissionPatch,
        playServicesDialogPatch,
        appNamePatch,
        brandingPatch,
        brandMarkPatch,
        russianTranslationPatch,
        themePatch,
        waveformColourPatch,
        // Renames the package after every other patch.
        changePackageNamePatch,
    )
}

private fun risoundGroup(name: String, description: String, vararg features: Patch) = bytecodePatch(
    name = name,
    description = description,
) {
    dependsOn(basePatch, *features)
    compatibleWith(SOUNDCLOUD_PACKAGE(SOUNDCLOUD_VERSION, SOUNDCLOUD_VERSION))
}

@Suppress("unused")
val risoundBaseGroup = risoundGroup(
    "RiSound: основа",
    "Меню «RiSound» в настройках SoundCloud, своя иконка, выключенная телеметрия, проверка обновлений. " +
        "Ставится рядом с оригинальным SoundCloud.",
    disableTelemetryPatch,
    playerBarLogPatch,
    playbackTimelinePatch,
    notificationArtworkPatch,
    notificationPausePatch,
    originIslandPatch,
    bottomTabsPatch,
    playModePatch,
    currentPlayStatePatch,
    vivoMusicCardPatch,
    likesWidgetPatch,
    playerWidgetHeartPatch,
    widgetDiagnosticsPatch,
    squarePlayerWidgetPatch,
    accountSwitchPatch,
    signInAccountPatch,
)

@Suppress("unused")
val risoundNoAdsGroup = risoundGroup(
    "RiSound: без лишнего",
    "Без предложений подписки Go и Go+, баннера «Transfer your gems», окна «Поделиться скриншотом» и лишних вставок " +
        "в интерфейсе.",
    playbackAdsPatch,
    hideSubscriptionOffersPatch,
    hidePlanTransitionsPatch,
    hideImportBannerPatch,
    screenshotSharePatch,
)

@Suppress("unused")
val risoundDownloadsGroup = risoundGroup(
    "RiSound: скачивание",
    "Скачивание доступных треков в «Музыка/RiSound» или в любую выбранную папку, в том числе на SD-карте, и " +
        "воспроизведение скачанного из файла. Кнопки скачивания SoundCloud скачивают через RiSound.",
    downloadTrackPatch,
    downloadedPlaybackPatch,
    headerDownloadButtonPatch,
    downloadButtonsPatch,
    nativeOfflinePatch,
    offlinePlaybackGatePatch,
)

@Suppress("unused")
val risoundLocalMusicGroup = risoundGroup(
    "RiSound: своя музыка",
    "Импорт аудиофайлов с телефона, локальные треки в любых плейлистах, свой порядок плейлистов.",
    localMusicPatch,
)

@Suppress("unused")
val risoundPlaylistsGroup = risoundGroup(
    "RiSound: мгновенные плейлисты",
    "Плейлисты и альбомы открываются сразу, в том числе без интернета.",
    offlineFirstPatch,
)

@Suppress("unused")
val risoundNetworkGroup = risoundGroup(
    "RiSound: сеть и батарея",
    "Свой DNS, запрет выхода в сеть с IP выбранных стран, статус сети, вопрос перед проверкой устройства, экономия батареи.",
    networkPatch,
    powerSavingPatch,
    regionHintPatch,
)

@Suppress("unused")
val risoundRecommendationsGroup = risoundGroup(
    "RiSound: без дубликатов",
    "Скрывает перезаливы одного и того же трека в рекомендациях и на главной, по желанию репосты в Ленте.",
    duplicateFilterPatch,
    streamRepostsPatch,
)

@Suppress("unused")
val risoundPlayerGroup = risoundGroup(
    "RiSound: плеер",
    "Эквалайзер, размер и срок хранения кэша потоков, статистика прослушиваний, игра вместе с другими приложениями, " +
        "плавное сворачивание плеера, кольцо прогресса без лишних кадров, Лента без бегущей строки и без мигания подсказки, тексты песен, плавный переход между треками, загрузка следующего трека заранее, " +
        "скрытие всплывающих комментариев, обложка целиком в полноэкранном плеере, свайп строки очереди («играть следующим», «сохранить очередь»), поиск в лайках по тексту песни, «Играть следующим» по порядку нажатий, " +
        "зашифрованные треки больше не встают на паузу сами на телефоне, который потерял сохранённую лицензию.",
    streamCachePatch,
    drmLicenseGuardPatch,
    listeningStatsPatch,
    equalizerPatch,
    mixWithOtherAppsPatch,
    smoothSheetPatch,
    progressRingPatch,
    feedMarqueePatch,
    feedMuteIconPatch,
    lyricsPatch,
    trackTransitionsPatch,
    playerCommentsPatch,
    queueSwipePatch,
    playNextPatch,
    lyricsSearchPatch,
)
