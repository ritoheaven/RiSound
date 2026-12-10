# Fingerprint dry-run check (index: /mnt/hdd2/StudioProjects/RiSound/android/local/dexindex)

Anchors checked: 194 (name literals total: 170, names outside parsed blocks: 6)
OK: 189  WARN: 0  FAIL: 0  SKIP: 5

## Non-OK rows

| File | definingClass | name | signature | verdict |
|---|---|---|---|---|
| patches/src/main/kotlin/app/risound/patches/shared/misc/extension/Fingerprints.kt | `None` | `getPatchesReleaseVersion` | `()Ljava/lang/String;` | SKIP no-definingClass |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/DownloadTrackPatch.kt | `Lcom/soundcloud/android/features/library/downloads/DownloadsDataSource$loadTracksAndPlaylists$2;` | `apply` | `` | SKIP guarded-absent |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/Fingerprints.kt | `Lcom/soundcloud/android/features/bottomsheet/track/TrackBottomSheetFragment$onCreateDialog$1$2;` | `accept` | `` | SKIP template-unresolved |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/Fingerprints.kt | `Lcom/soundcloud/android/features/bottomsheet/playlist/PlaylistBottomSheetDialogFragment$onCreateDialog$1$2;` | `accept` | `` | SKIP template-unresolved |
| patches/src/main/kotlin/app/risound/patches/soundcloud/widget/PlayerWidgetHeartPatch.kt | `None` | `None` | `(Landroid/content/Context;Lcom/soundcloud/android/playback/widget/WidgetIntentFactory;Lcom/soundcloud/android/playback/widget/WidgetResourceProvider;)Lcom/soundcloud/android/playback/widget/PlayerWidgetRemoteViews;` | SKIP no-definingClass |

## All anchors

| File | definingClass | name | signature | verdict |
|---|---|---|---|---|
| patches/src/main/kotlin/app/risound/patches/shared/misc/extension/Fingerprints.kt | `None` | `getPatchesReleaseVersion` | `()Ljava/lang/String;` | SKIP no-definingClass |
| patches/src/main/kotlin/app/risound/patches/soundcloud/ads/PlanTransitionsPatch.kt | `Lcom/soundcloud/android/configuration/DefaultConfigurationUpdatesLifecycleObserver;` | `a` | `()V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/ads/PlaybackAdsPatch.kt | `Lcom/soundcloud/android/ads/promoted/PromotedPlayerAdsController;` | `None` | `(Lcom/soundcloud/android/ads/player/PlayerAdsController$AdFetchReason;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/ads/PlaybackAdsPatch.kt | `Lcom/soundcloud/android/configuration/features/DefaultFeatureOperations;` | `getShouldRequestAds` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/ads/PlaybackAdsPatch.kt | `Lcom/soundcloud/android/ads/promoted/PromotedAdsOperations;` | `e` | `(Lcom/soundcloud/android/foundation/playqueue/PlayQueueItem$Playable$Track;Lcom/soundcloud/android/foundation/ads/AdWithPriority;Lcom/soundcloud/android/foundation/ads/AdPlacement;Lcom/soundcloud/android/foundation/ads/ApiAdsForTrack;Lcom/soundcloud/android/foundation/ads/ProgrammaticTrackers;Ljava/lang/String;Lcom/soundcloud/android/foundation/ads/TrackType;)Ljava/util/List;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/ads/PlaybackAdsPatch.kt | `Lcom/soundcloud/android/ads/promoted/queuestart/ShouldInsertQueueStartAd;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/ads/PlaybackAdsPatch.kt | `Lcom/soundcloud/android/ads/display/ui/interstitial/DefaultInterstitialAdController;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/ads/PlaybackAdsPatch.kt | `None` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/ads/PlaybackAdsPatch.kt | `None` | `b` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/ads/PlaybackAdsPatch.kt | `None` | `c` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/ads/PlaybackAdsPatch.kt | `None` | `d` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/ads/PlaybackAdsPatch.kt | `None` | `e` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/analytics/Fingerprints.kt | `None` | `b` | `(Lcom/soundcloud/android/foundation/events/TrackingEvent;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/analytics/Fingerprints.kt | `None` | `e` | `(Lcom/soundcloud/android/foundation/events/PlaybackPerformanceEvent;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/analytics/Fingerprints.kt | `None` | `g` | `(Lcom/soundcloud/android/foundation/events/PlaybackErrorEvent;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/debug/PlayerBarLogPatch.kt | `None` | `a` | `(Landroid/view/View;Lcom/soundcloud/android/foundation/playqueue/PlayQueueItem;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/debug/PlayerBarLogPatch.kt | `None` | `c` | `(Landroid/view/View;Lcom/soundcloud/android/playback/session/PlayState;Z)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/DownloadButtonsPatch.kt | `Lcom/soundcloud/android/navigation/Navigator;` | `None` | `(Lcom/soundcloud/android/foundation/navigation/NavigationTarget;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/DownloadButtonsPatch.kt | `Lcom/soundcloud/android/configuration/features/DefaultFeatureOperations;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/DownloadTrackPatch.kt | `Lcom/soundcloud/android/features/library/downloads/DownloadsDataSource$loadTracksAndPlaylists$2;` | `apply` | `` | SKIP guarded-absent |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/DownloadTrackPatch.kt | `Lcom/soundcloud/android/features/library/downloadsv2/DownloadsV2DataSource$loadContent$offlineCollectablesFlow$1;` | `invokeSuspend` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/DownloadTrackPatch.kt | `Lcom/soundcloud/android/offline/DefaultOfflinePropertiesProvider;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/DownloadsSearchPatch.kt | `Lcom/soundcloud/android/features/library/downloadsv2/DownloadsV2ViewModel;` | `None` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/DownloadsSearchPatch.kt | `Lcom/soundcloud/android/features/library/downloadsv2/DownloadsV2ViewModel$updateContent$2;` | `invokeSuspend` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/Fingerprints.kt | `Lcom/soundcloud/android/api/oauth/OAuth;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/Fingerprints.kt | `Lcom/soundcloud/android/features/bottomsheet/track/TrackBottomSheetFragment$onCreateDialog$1$2;` | `accept` | `` | SKIP template-unresolved |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/Fingerprints.kt | `Lcom/soundcloud/android/uievo/statemappers/MetaLabelsKt;` | `None` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/Fingerprints.kt | `Lcom/soundcloud/android/features/bottomsheet/playlist/PlaylistBottomSheetDialogFragment$onCreateDialog$1$2;` | `accept` | `` | SKIP template-unresolved |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/Fingerprints.kt | `Lcom/soundcloud/android/uievo/statemappers/MetaLabelsKt;` | `None` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/HeaderDownloadButtonPatch.kt | `Lcom/soundcloud/android/playlist/view/renderers/PlaylistEngagementsPlayableRenderer;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/download/HeaderDownloadButtonPatch.kt | `Lcom/soundcloud/android/ui/components/compose/buttons/DownloadActionButtonKt;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/library/HideImportBannerPatch.kt | `Lcom/soundcloud/android/playlistimport/migrator/data/storage/PlaylistImportBannerHelper;` | `generateImportBannerState` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportEntryPatch.kt | `Lcom/soundcloud/android/settings/playlistimport/PlaylistImportSettingsScreenKt;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportEntryPatch.kt | `None` | `invoke` | `(Ljava/lang/Object;)Ljava/lang/Object;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportedLikesPatch.kt | `None` | `pagedLiveLoadTrackLikes` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportedLikesPatch.kt | `None` | `loadLikedTrackPlayItems` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportedLikesPatch.kt | `Lcom/soundcloud/android/features/library/mytracks/TrackLikesPresenter;` | `None` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportedLikesPatch.kt | `Lcom/soundcloud/android/collections/data/likes/LikedStatuses;` | `isLiked` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportedLikesPatch.kt | `Lcom/soundcloud/android/collections/data/likes/LikeToggler;` | `toggleTrackLike` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportedLikesPatch.kt | `Lcom/soundcloud/android/collections/data/likes/LikeToggler;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportedLikesPatch.kt | `Lcom/soundcloud/android/foundation/events/EngagementsTracking;` | `likeTrackUrn` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportedLikesPatch.kt | `Lcom/soundcloud/android/collections/data/likes/LikesStateProvider;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportedLikesPatch.kt | `Lcom/soundcloud/android/likedby/api/RelatedLikersService;` | `getUsersLikedTracks` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/ImportedLikesPatch.kt | `Lcom/soundcloud/android/data/track/LocalFileAwareTrackRepository;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/LocalCoversPatch.kt | `Lcom/soundcloud/android/data/track/LocalFileAwareTrackRepository$track$2;` | `apply` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/LocalCoversPatch.kt | `Lcom/soundcloud/android/foundation/domain/playlists/Playlist;` | `getArtworkImageUrl` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistCellCountPatch.kt | `Lcom/soundcloud/android/ui/utils/MetaLabelUtilsKt;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistHeaderPatch.kt | `None` | `bindItem` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistHeaderPatch.kt | `None` | `invoke` | `(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistOrderPatch.kt | `Lcom/soundcloud/android/collections/data/MyPlaylistOperations;` | `filterAndSort` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistOrderPatch.kt | `Lcom/soundcloud/android/features/library/playlists/PlaylistCollectionFragment;` | `None` | `(Lcom/soundcloud/android/uniflow/AsyncLoaderState;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistOrderPatch.kt | `Lcom/soundcloud/android/playlist/view/PlaylistDetailFragment;` | `onViewCreated` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistOrderPatch.kt | `Lcom/soundcloud/android/features/library/playlists/PlaylistCollectionFragment;` | `None` | `(Landroid/view/View;Landroid/os/Bundle;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistTracksPatch.kt | `Lcom/soundcloud/android/playlists/DataSourceProvider$liveTracksForPlaylist$3$1;` | `apply` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistTracksPatch.kt | `Lcom/soundcloud/android/playlists/DefaultPlaylistOperations;` | `trackUrnsForPlayback` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistTracksPatch.kt | `Lcom/soundcloud/android/playlists/DefaultPlaylistOperations;` | `editPlaylistTracks` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistTracksPatch.kt | `Lcom/soundcloud/android/data/track/LocalFileAwareTrackRepository;` | `tracks` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistTracksPatch.kt | `Lcom/soundcloud/android/libs/engagements/DefaultTrackEngagements;` | `removeFromPlaylist` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistTracksPatch.kt | `Lcom/soundcloud/android/playback/session/PlaybackInitiator;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/PlaylistTracksPatch.kt | `Lcom/soundcloud/android/periodic/DatabaseCleanupWorker;` | `doWork` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/SavedPlaylistsPatch.kt | `Lcom/soundcloud/android/playlists/DefaultPlaylistOperations;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/SavedPlaylistsPatch.kt | `Lcom/soundcloud/android/playlists/DataSourceProvider$syncIfNotOwnedOrNotFound$1;` | `apply` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/SavedPlaylistsPatch.kt | `Lcom/soundcloud/android/collections/data/MyPlaylistOperations;` | `myPlaylists` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/SavedPlaylistsPatch.kt | `Lcom/soundcloud/android/collections/data/posts/PostsStorage;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/SavedPlaylistsPatch.kt | `Lcom/soundcloud/android/sync/posts/LocalPlaylistPostsLoader;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/SavedPlaylistsPatch.kt | `Lcom/soundcloud/android/playlists/DefaultPlaylistOperations;` | `c` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/SavedPlaylistsPatch.kt | `Lcom/soundcloud/android/playlist/addMusic/TrackSuggestionsDataSource;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/SavedPlaylistsPatch.kt | `Lcom/soundcloud/android/sync/playlists/SinglePlaylistSyncer;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/TrackCellMarksPatch.kt | `Lcom/soundcloud/android/playlist/view/renderers/PlaylistTrackItemRenderer$PlaylistTrackItemViewHolder;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/TrackCellMarksPatch.kt | `Lcom/soundcloud/android/playlist/view/renderers/e;` | `invoke` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/TrackCellMarksPatch.kt | `Lcom/soundcloud/android/playlist/view/renderers/c;` | `invoke` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/local/TrackCellMarksPatch.kt | `Lcom/soundcloud/android/uievo/statemappers/MetaLabelsKt;` | `None` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/AppFingerprints.kt | `Lcom/soundcloud/android/app/RealSoundCloudApplication;` | `onCreate` | `()V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/account/AccountSwitchPatch.kt | `Lcom/soundcloud/android/onboarding/auth/AuthenticatorService$SoundCloudAuthenticator;` | `getAccountRemovalAllowed` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/account/SignInAccountPatch.kt | `Lcom/soundcloud/android/onboardingaccounts/AccountOperations;` | `None` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/extension/SharedExtensionPatch.kt | `None` | `attachBaseContext` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/extension/SharedExtensionPatch.kt | `None` | `onTrimMemory` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/screenshot/ScreenshotSharePatch.kt | `Lcom/soundcloud/android/architecture/screenshots/ScreenshotsController;` | `e` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/screenshot/ScreenshotSharePatch.kt | `Lcom/soundcloud/android/architecture/screenshots/ScreenshotsController;` | `d` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/screenshot/ScreenshotSharePatch.kt | `Lcom/soundcloud/android/architecture/screenshots/ScreenshotsController;` | `f` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/settings/Fingerprints.kt | `Lcom/soundcloud/android/settings/main/SettingsScreenKt;` | `None` | `(Lcom/soundcloud/android/settings/main/SettingsState;Lkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function1;Landroidx/compose/runtime/Composer;I)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/settings/Fingerprints.kt | `Lcom/soundcloud/android/settings/basic/BasicSettingsFragment$onCreateView$1$1$1$2$1;` | `invokeSuspend` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/settings/SettingsPatch.kt | `Lcom/soundcloud/android/listeners/navigation/DefaultSettingsFragmentNavigator;` | `E` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/CardSurfacesPatch.kt | `Lcom/soundcloud/android/ui/components/compose/listviews/SwipeCellKt;` | `a` | `(FLandroidx/compose/ui/Modifier;ZLkotlin/jvm/functions/Function0;Landroidx/compose/runtime/internal/ComposableLambdaImpl;Landroidx/compose/runtime/Composer;I)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/ReadMoreLinkPatch.kt | `Lcom/soundcloud/android/ui/components/compose/text/DescriptionWithLinkKt;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/ThemePatch.kt | `Lcom/soundcloud/android/sdui/components/composables/shortcuts/ShortcutActionHeaderKt;` | `<clinit>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/ThemePatch.kt | `Lcom/soundcloud/android/sections/ui/components/ShortcutsKt;` | `<clinit>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/ThemePatch.kt | `Lcom/soundcloud/android/sdui/components/composables/shortcuts/ShortcutActionHeaderKt;` | `None` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/ThemePatch.kt | `Lcom/soundcloud/android/sections/ui/components/ShortcutsKt;` | `None` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/ThemePatch.kt | `Lcom/soundcloud/android/ui/components/compose/toolbars/CollapsableAppBarBackground$Companion;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/WallpaperSurfacesPatch.kt | `Lcom/soundcloud/android/ui/components/compose/listviews/track/CellSmallTrackKt;` | `b` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/WallpaperSurfacesPatch.kt | `Lcom/soundcloud/android/uniflow/android/EmptyAdapter;` | `None` | `(Landroid/view/ViewGroup;I)Landroidx/recyclerview/widget/RecyclerView$ViewHolder;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/WallpaperSurfacesPatch.kt | `Landroidx/fragment/app/Fragment;` | `performViewCreated` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/WallpaperSurfacesPatch.kt | `Lcom/soundcloud/android/ui/components/compose/ThemeKt;` | `None` | `(JLkotlin/jvm/functions/Function2;Landroidx/compose/runtime/Composer;II)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/WallpaperSurfacesPatch.kt | `Lcom/soundcloud/android/ui/components/compose/ScaffoldKt;` | `None` | `(Landroidx/compose/ui/Modifier;Lkotlin/jvm/functions/Function2;Landroidx/compose/runtime/internal/ComposableLambdaImpl;Landroidx/compose/runtime/Composer;II)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/WallpaperSurfacesPatch.kt | `Lcom/soundcloud/android/ui/components/compose/toolbars/CollapsableAppBarKt;` | `None` | `(Ljava/lang/String;Lcom/soundcloud/android/ui/components/compose/toolbars/CollapsableAppBarBackground;FLandroidx/compose/ui/Modifier;Lkotlin/jvm/functions/Function3;Lkotlin/jvm/functions/Function3;Lkotlin/jvm/functions/Function3;Landroidx/compose/ui/text/TextStyle;Landroidx/compose/ui/text/TextStyle;Landroidx/compose/ui/text/TextStyle;JJZLandroidx/compose/runtime/Composer;III)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/WallpaperSurfacesPatch.kt | `Lcom/soundcloud/android/ui/components/compose/toolbars/BlurredHeaderBackgroundKt;` | `None` | `(ILandroidx/compose/runtime/Composer;Landroidx/compose/ui/Modifier;Ljava/lang/String;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/WallpaperSurfacesPatch.kt | `Lcom/soundcloud/android/ui/components/compose/headers/PlaylistDetailsSmallerArtworkHeaderKt;` | `None` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Lcom/soundcloud/android/ui/components/compose/headers/ArtworkHeaderPlayingState;ZLkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function0;Landroidx/compose/ui/Modifier;ZLandroidx/compose/runtime/Composer;II)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/misc/theme/WaveformColourPatch.kt | `Lcom/soundcloud/android/player/progress/waveform/WaveformView;` | `onSizeChanged` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/navbar/BottomTabsPatch.kt | `Lcom/soundcloud/android/listeners/navigation/NavigationTargetsProvider;` | `a` | `()Ljava/util/List;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/navbar/BottomTabsPatch.kt | `Lcom/soundcloud/android/ui/main/MainNavigationPresenter;` | `a` | `(Lcom/soundcloud/android/ui/main/MainActivity;Ljava/util/List;Lkotlin/coroutines/jvm/internal/ContinuationImpl;)Ljava/lang/Object;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/navbar/BottomTabsPatch.kt | `Lcom/soundcloud/android/ui/main/MainNavigationView;` | `setupMenuItems` | `(Lcom/google/android/material/navigation/NavigationBarView;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/navbar/BottomTabsPatch.kt | `Lcom/soundcloud/android/listeners/navigation/MainNavController;` | `None` | `(Lcom/soundcloud/android/ui/main/MainActivity;Landroid/os/Bundle;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/network/NetworkPatch.kt | `Lokhttp3/OkHttpClient;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/network/NetworkPatch.kt | `Lcom/soundcloud/android/utilities/android/network/NetworkConnectionHelper;` | `d` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/DownloadedPlaybackPatch.kt | `None` | `apply` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/DownloadedPlaybackPatch.kt | `Lcom/soundcloud/android/exoplayer/BaseExoPlayer$exoPlayerEventListener$1;` | `onPlayerStateChanged` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/DownloadedPlaybackPatch.kt | `Lcom/soundcloud/android/playback/PlaybackMediaProvider;` | `j` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/FollowingsOfflinePatch.kt | `Lcom/soundcloud/android/profile/data/UserProfileOperations;` | `hotPagedFollowings` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/FollowingsOfflinePatch.kt | `Lcom/soundcloud/android/collections/data/followings/FollowingStateProvider;` | `followingStatuses` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/NativeOfflinePatch.kt | `Lcom/soundcloud/android/offline/DefaultOfflineContentOperations;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/NativeOfflinePatch.kt | `Lcom/soundcloud/android/offline/OfflineContentDownloader;` | `None` | `(Lcom/soundcloud/android/offline/DownloadState$Error;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/OfflinePlaybackGatePatch.kt | `Lcom/soundcloud/android/offline/OfflinePlaybackOperations;` | `None` | `(Lcom/soundcloud/android/foundation/domain/TrackUrn;)Z` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/PlaylistsOfflinePatch.kt | `None` | `apply` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/PlaylistsOfflinePatch.kt | `Lcom/soundcloud/android/collections/data/MyPlaylistOperations;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/TracksOfflinePatch.kt | `Lcom/soundcloud/android/tracks/DefaultTrackItemRepository;` | `hotTracks` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/offline/UsersOfflinePatch.kt | `Lcom/soundcloud/android/user/data/DefaultUserItemRepository;` | `hotUsers` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/CurrentPlayStatePatch.kt | `Lcom/soundcloud/android/playback/DefaultPlaySessionStateProvider;` | `g` | `(Lcom/soundcloud/android/playback/session/PlayStateCompatWrapper;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/CurrentPlayStatePatch.kt | `Lcom/soundcloud/android/playback/ui/TrackPagePresenter;` | `i` | `(Landroid/view/View;Lcom/soundcloud/android/playback/ui/PlayerItem;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/CurrentPlayStatePatch.kt | `None` | `c` | `()Z` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/CurrentPlayStatePatch.kt | `None` | `i` | `()Z` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/CurrentPlayStatePatch.kt | `None` | `p` | `()Lcom/soundcloud/android/foundation/domain/Urn;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/DrmLicenseGuardPatch.kt | `None` | `a` | `(Ljava/lang/String;)[B` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/DrmLicenseGuardPatch.kt | `None` | `b` | `(Ljava/lang/String;)[B` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/EqualizerPatch.kt | `Landroidx/media3/exoplayer/audio/DefaultAudioSink$DefaultAudioProcessorChain;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/FeedMarqueePatch.kt | `Landroidx/compose/foundation/BasicMarqueeKt;` | `basicMarquee-1Mj1MLw` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/FeedMuteIconPatch.kt | `Lcom/soundcloud/android/features/feed/ui/components/FeedDiscoverKt$FeedDiscover$lambda$2$$inlined$ConstraintLayout$5;` | `invoke` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/FeedMuteIconPatch.kt | `Lcom/soundcloud/android/features/feed/ui/components/FeedOverlayKt;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/LyricsPatch.kt | `Lcom/soundcloud/android/playback/players/MediaService;` | `o` | `(Landroid/support/v4/media/MediaMetadataCompat;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/LyricsSearchPatch.kt | `Lcom/soundcloud/android/collections/data/likes/RoomLikesReadStorage;` | `getLikedTracks` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/MixWithOtherAppsPatch.kt | `Lcom/soundcloud/android/playback/players/playback/local/LocalPlayback;` | `None` | `()Z` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/NotificationArtworkPatch.kt | `Lcom/soundcloud/android/image/url/uri/UriToUrlMapperKt;` | `c` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/NotificationPausePatch.kt | `Lcom/soundcloud/android/playback/players/playback/PlaybackManager$MediaSessionCallback;` | `e` | `()V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/OriginIslandPatch.kt | `Lcom/soundcloud/android/playback/PlaybackNotificationProvider;` | `a` | `(Landroid/support/v4/media/session/MediaControllerCompat;)Landroid/app/Notification;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayModePatch.kt | `None` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayModePatch.kt | `None` | `E` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayModePatch.kt | `None` | `C` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayModePatch.kt | `None` | `F` | `()V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayModePatch.kt | `None` | `k` | `()Lcom/soundcloud/android/foundation/playqueue/PlayQueue;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayModePatch.kt | `None` | `i` | `()I` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayNextPatch.kt | `None` | `p` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayerCommentsPatch.kt | `None` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayerFingerprints.kt | `Lcom/soundcloud/android/exoplayer/BaseExoPlayer;` | `None` | `(Lcom/soundcloud/android/playback/core/PlaybackItem;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayerFingerprints.kt | `Lcom/soundcloud/android/playback/players/MediaService;` | `p` | `(Landroid/support/v4/media/session/PlaybackStateCompat;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayerFingerprints.kt | `None` | `i` | `(Landroid/view/View;Lcom/soundcloud/android/playback/ui/PlayerItem;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/PlayerFingerprints.kt | `None` | `l` | `(Landroid/view/View;F)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/ProgressRingPatch.kt | `Lcom/soundcloud/android/features/feed/ui/components/FeedPlayProgressButtonKt;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/QueueSwipePatch.kt | `Lcom/soundcloud/android/nextup/TrackPlayQueueItemRenderer$TrackPlayQueueItemViewHolder;` | `bindItem` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/SmoothSheetPatch.kt | `None` | `a` | `(I)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/SmoothSheetPatch.kt | `None` | `b` | `()V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/SmoothSheetPatch.kt | `None` | `setWrappedImageView` | `(Lcom/google/android/material/imageview/ShapeableImageView;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/StreamCachePatch.kt | `Lcom/soundcloud/android/playback/CountryBasedPlayerCacheSizeProvider;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/StreamCachePatch.kt | `Lcom/soundcloud/android/exoplayer/ExoStreamingCache;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/TrackTransitionsPatch.kt | `Lcom/soundcloud/android/playback/players/playback/local/LocalPlayback;` | `None` | `(Lcom/soundcloud/android/playback/core/event/ProgressChangeEvent;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/TrackTransitionsPatch.kt | `Lcom/soundcloud/android/exoplayer/BaseExoPlayer;` | `getVolume` | `()F` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/TrackTransitionsPatch.kt | `Lcom/soundcloud/android/playback/players/MediaNotificationManager$mediaControllerCallback$1;` | `None` | `(Landroid/support/v4/media/session/PlaybackStateCompat;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/TrackTransitionsPatch.kt | `None` | `e` | `()V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/TrackTransitionsPatch.kt | `None` | `r` | `(ILandroid/app/Notification;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/TrackTransitionsPatch.kt | `None` | `u` | `(Z)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/player/TrackTransitionsPatch.kt | `Lcom/soundcloud/android/exoplayer/BaseExoPlayer;` | `setVolume` | `(F)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/playlist/PlaylistFingerprints.kt | `Lcom/soundcloud/android/playlists/DataSourceProvider$playlistWithExtras$1$2;` | `apply` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/power/PowerSavingPatch.kt | `Lcom/soundcloud/android/messages/inbox/titlebar/TitleBarInboxController$attach$1;` | `onStateChanged` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/power/PowerSavingPatch.kt | `Landroidx/media3/exoplayer/ExoPlayerImpl;` | `None` | `()V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/recommendations/DuplicateFilterPatch.kt | `Lcom/soundcloud/android/sections/ui/models/SectionsViewStateKt;` | `e` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/recommendations/DuplicateFilterPatch.kt | `None` | `apply` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/recommendations/DuplicateFilterPatch.kt | `None` | `b` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/recommendations/DuplicateFilterPatch.kt | `None` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/recommendations/DuplicateFilterPatch.kt | `Lcom/soundcloud/android/features/playqueue/PlayQueueFactory$reapplyAnyItemsExplicitlyAdded$1;` | `apply` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/recommendations/StreamRepostsPatch.kt | `Lcom/soundcloud/android/stream/SoundStreamSyncer;` | `a` | `(Lcom/soundcloud/android/foundation/api/ApiCollection;)Lio/reactivex/rxjava3/core/Completable;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/region/RegionHintPatch.kt | `Lcom/soundcloud/android/ui/components/compose/labels/MetaLabelKt;` | `a` | `(Lcom/soundcloud/android/ui/components/labels/MetaLabel$ViewState;Landroidx/compose/ui/Modifier;ZLkotlin/jvm/functions/Function0;Landroidx/compose/runtime/Composer;II)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/region/RegionHintPatch.kt | `Lcom/soundcloud/android/ui/components/labels/MetaLabel;` | `n` | `(Ljava/util/List;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/region/RegionHintPatch.kt | `Lcom/soundcloud/android/trackpage/renderers/GeoBlockedBannerRendererKt;` | `a` | `(Landroidx/compose/runtime/Composer;I)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/NavigationTabsPatch.kt | `Lcom/soundcloud/android/ui/main/MainNavigationView;` | `setupNavigationModel` | `(Lcom/soundcloud/android/architecture/view/RootActivity;Ljava/util/List;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/NavigationTabsPatch.kt | `Lcom/soundcloud/android/ui/main/MainNavigationView;` | `createOnNavigationItemSelectedListener$lambda$0` | `(Lcom/soundcloud/android/ui/main/MainNavigationView;Lcom/soundcloud/android/architecture/view/RootActivity;Landroid/view/MenuItem;)Z` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/PaywallScreensPatch.kt | `Lcom/soundcloud/android/payments/paywall/SimplePaywallActivity;` | `x` | `()V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/PaywallScreensPatch.kt | `Lcom/soundcloud/android/payments/paywall/SimplePaywallFragment;` | `onCreateView` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/PaywallScreensPatch.kt | `Lcom/soundcloud/android/payments/paywall/SimplePaywallFragment;` | `onViewCreated` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/PaywallScreensPatch.kt | `Lcom/soundcloud/android/listeners/navigation/DestinationIntents;` | `None` | `(Landroid/content/Context;Lcom/soundcloud/android/payments/paywall/PaywallNavArgs;Landroid/net/Uri;)Landroid/content/Intent;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/PaywallScreensPatch.kt | `Lcom/soundcloud/android/listeners/navigation/DestinationIntents;` | `None` | `(Landroid/content/Context;Lcom/soundcloud/android/foundation/actions/models/SelectedPlan;Lcom/soundcloud/android/foundation/domain/upsell/UpsellData$PlanBillingCycle;Ljava/lang/String;)Landroid/content/Intent;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/PaywallScreensPatch.kt | `Lcom/soundcloud/android/navigation/IntentFactoryImpl;` | `c` | `(Landroid/content/Context;)Landroid/content/Intent;` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/PaywallScreensPatch.kt | `None` | `emit` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/PaywallScreensPatch.kt | `Lcom/soundcloud/android/features/library/main/presentation/LibraryToolbarUiState;` | `<init>` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/PaywallScreensPatch.kt | `Lcom/soundcloud/android/features/library/main/ui/LibraryAppBarKt;` | `c` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/UpsellBannersPatch.kt | `Lcom/soundcloud/android/sdui/components/renderers/UpsellPlaceholderRenderer;` | `d` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/UpsellBannersPatch.kt | `Lcom/soundcloud/android/sdui/components/renderers/BannerAdPlaceholderRenderer;` | `d` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/upsell/UpsellBannersPatch.kt | `Lcom/soundcloud/android/upsell/InlineUpsellOperations;` | `canDisplayBanner` | `(Lcom/soundcloud/android/foundation/upsell/UpsellContext;)Z` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/widget/LikesWidgetPatch.kt | `Lcom/soundcloud/android/widget/likedtracks/ui/components/TrackImageKt;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/widget/LikesWidgetPatch.kt | `Lcom/soundcloud/android/widget/likedtracks/ui/components/UserAvatarKt;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/widget/LikesWidgetPatch.kt | `Lcom/soundcloud/android/widget/likedtracks/domain/LikedTracksWidgetRepo;` | `a` | `` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/widget/PlayerWidgetHeartPatch.kt | `None` | `None` | `(Landroid/content/Context;Lcom/soundcloud/android/playback/widget/WidgetIntentFactory;Lcom/soundcloud/android/playback/widget/WidgetResourceProvider;)Lcom/soundcloud/android/playback/widget/PlayerWidgetRemoteViews;` | SKIP no-definingClass |
| patches/src/main/kotlin/app/risound/patches/soundcloud/widget/SquarePlayerWidgetPatch.kt | `Lcom/soundcloud/android/playback/widget/PlayerWidgetPresenter;` | `b` | `(Landroid/widget/RemoteViews;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/widget/WidgetDiagnosticsPatch.kt | `Lcom/soundcloud/android/playback/widget/PlayerWidgetRemoteViews;` | `a` | `(Landroid/content/Context;Z)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/widget/WidgetDiagnosticsPatch.kt | `Lcom/soundcloud/android/playback/widget/HomescreenWidgetBroadcastReceiver;` | `onReceive` | `(Landroid/content/Context;Landroid/content/Intent;)V` | OK |
| patches/src/main/kotlin/app/risound/patches/soundcloud/widget/WidgetDiagnosticsPatch.kt | `Lcom/soundcloud/android/playback/widget/service/PlayerAppWidgetProvider;` | `onReceive` | `(Landroid/content/Context;Landroid/content/Intent;)V` | OK |
