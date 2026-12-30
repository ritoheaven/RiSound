# RiSound v3.7.6 — Release Notes

**RiSound** — Android mod for the SoundCloud app.

All entries target **SoundCloud 2026.12.04-release** (versionCode 384070), arm64,
Android 11 (API 30) and newer, patched package `com.risound.app`.

**Status:** v3.7.6 is the proposed/prepared patch release, pending publication. The version files, `VERSION_CODE`
and the manifest are synchronized to 3.7.6 / 30706 / 410706
(`android/version.properties`: MAJOR=3, MINOR=7, PATCH=6, VERSION_NAME=3.7.6,
VERSION_CODE=30706; manifest versionCode `380000 + VERSION_CODE` = 410706).
v3.7.5 is the published release; v3.7.6 adds stability packet v3 on top and remains proposed/prepared pending publication. Limited device checks completed for this sync on Galaxy S25 SM-S931B: equal-size/different-content SAF WAV imports passed; WatchFolder enabled with the Music path preserved across force-stop; the current 2×2 widget rendered cover, title and transport controls; the custom cover was set from a synthetic image then removed and reverted; test files and track were deleted and no matching RiSound/AndroidRuntime errors appeared. No adaptive widget resize or `PlayerSheet` timing, ENOSPC, mid-copy process kill, or WatchFolder A→B device verification has been completed.

This document covers the stability packet v3 applied on top of the published
v3.7.5; no intermediate 3.7.x release was skipped. Desktop-only changes under
`../desktop/` are a separate Tauri v2 code base and are not part of this Android
release.

---

## English

### What's new (stability packet v3 — patch fixes, cumulative since v3.6.0)

- **Downloads & storage (ENOSPC):** the system's own `ENOSPC (No space left on
  device)` message is recognised for download and HLS write failures
  (`HlsDownloaderSpaceTest`); bounded caches (`BoundedFileMetadataCache`,
  `LocalTrackCache`) and capped logs (`BoundedLogFiles`; playback log retained two
  days, detailed mod log at most 2 MB) keep repeated work and logging from
  exhausting storage.
- **Covers & import identity:** `CoverCommitGuard` commits a cover file only after
  verification; `LocalCovers` and `LocalFileIdentity` keep imported cover
  identities consistent across reinstalls.
- **Local/manual import and cache:** `ImportActivity`, `LocalTrackCache`,
  `LocalTrackLoader`, `WatchImportParts` and `LocalMusic` harden import so import files are staged safely and a killed process mid-copy cannot publish a partial import; damaged, foreign, newer or oversized import files are refused. Stale leftover parts are subject only to age-based cleanup (completion-time removal is not claimed); device behavior when a process is killed mid-copy during an import on Galaxy S25 (SM-S931B) remains unverified.
- **Watch folder:** the watched folder is followed across an A→B switch
  (`WatchFolder`, `WatchFolderJobs`; covered by `WatchFolderJobsTest` and
  `WatchImportPartsTest`); files imported earlier by hand with the same name and
  size are still not copied twice.
- **Player UI & widgets:** `PlayerSheet` adjustments plus adaptive widgets
  (`1×2`, `1×4`, `2×2`, `2×4`) and the `SquarePlayerWidget` are bounded by
  `WidgetRenderBudget`, `WidgetRenderRequests` and `WidgetViewDelivery`, with
  `WidgetLog` recording widget activity.
- **Lyrics & deferred UI work:** `DeferredUiWork` and `LyricsLayer` keep lyrics
  UI work off the main path as before.
- **Unit tests added by the packet:** `CoverCommitGuardTest`,
  `BoundedFileMetadataCacheTest`, `LocalFileIdentityTest`,
  `LocalTrackCacheTest`, `WatchFolderJobsTest`, `WatchImportPartsTest`,
  `DeferredUiWorkTest`, `WidgetLogTest`, `WidgetRenderBudgetTest`,
  `WidgetViewDeliveryTest`. The shared debug-library tests `BoundedLogFilesTest`
  and `LogFileTest` are also included in verification.

### Verification status

- The packet changes are unit-covered as listed; the previously recorded v3.7.5
  build pipeline evidence (Gradle tests, lint and `:patches:buildAndroid`) is
  unchanged and remains passing evidence for that published release.
- Device checks completed for this sync on Galaxy S25 SM-S931B: equal-size/different-content SAF WAV imports passed; WatchFolder enabled with the Music path preserved across force-stop; the current 2×2 widget rendered cover, title and transport controls; the custom cover was set from a synthetic image then removed and reverted; test files and track were deleted and no matching RiSound/AndroidRuntime errors appeared. The former basic widget rendering pass is confirmed by the current 2×2 cover/title/controls rendering; adaptive widget resize and `PlayerSheet` timing are not device-verified.
- Historical v3.7.5 device records, preserved verbatim here: the signed APK was
  installed as an in-place update (`adb install -r`) on the Galaxy S25 (SM-S931B)
  without uninstalling the app or clearing its data; the Instant downloaded-file
  handoff device check passed — a downloaded track was started and remained in
  the PLAYING state and the filtered logcat check found no matching
  `InstantFilePlayback` runtime error.
- The completed limited device checks for this sync are enumerated in the Verification status above; adaptive widget resizing, `PlayerSheet` timing, ENOSPC handling, mid-copy process kill during import and WatchFolder A→B remain unverified device checks.

### Open device checks — do not claim these as verified

1. **Crossfade** (unchanged from the v3.7.5 record): smooth transition between
   tracks, Settings → RiSound → Playback, off by default — previous track fades
   out, next fades in over 2–12 s (6 s default), only on the player's volume only
   when a track plays to the end; the handover uses the player's own position and
   unit tests pass (`CrossfadeOverlapTest`). A temporary S25 trial enabled it and
   played from Downloads; the media-session position later reset, but that does
   not prove a track change or audible overlap. There was no crossfade-specific
   log or reliable overlap measurement; playback UI updates prevented a safe
   UIAutomator read during the transition. Crossfade was restored to its original
   Off state. Device timing/parity remains unverified.
2. **Instant Playback** (unchanged from the v3.7.5 record): the downloaded-file
   handoff resolves the R8-renamed `Maybe` factories by shape
   (`InstantFilePlayback` resolves the static one-argument `Maybe.just` factory
   and the deferred factory by the shape of the class hierarchy, never by
   literal names). The signed APK was installed as an in-place update on the
   Galaxy S25 (SM-S931B); a downloaded track started and remained in PLAYING and
   no matching `InstantFilePlayback` error appeared in the filtered logcat check
   — that device check passed. The next-network pre-load ("Load the next track
   ahead" / `NextTrackPreload`: Wi-Fi after 8 s of the current track, mobile
   data within the last 90 s, Wi-Fi only / Never selectable) is ported and
   unit-tested, but its timing has not been specifically verified on device —
   device check pending.
3. **Origin Island** (unchanged from the v3.7.5 record): static review only —
   `OriginIslandPatch` mirrors SoundCloud's own media notification extras
   (cover, title, progress, template 8 mirroring the first three media actions
   with a template 2 fallback, and the paused-state copy behaviour), toggled
   under Settings → RiSound → Playback → "Origin Island (Vivo)" with AUTO =
   Vivo/iQOO only, On, Off. No compatible Vivo/iQOO OriginOS SuperX device was
   tested for this release and there is no confirmed defect, so it does not
   block publication — device validation outstanding.
4. **UI** — adaptive widget resizing and `PlayerSheet` timing have no device timing or rendering check on the Galaxy S25 (SM-S931B); device check pending and not claimed.
5. **ENOSPC** — system ENOSPC handling in downloads/HLS assembly
   (`HlsDownloaderSpaceTest` detects the system ENOSPC message; `OwnPictureTest`
   covers `OwnPicture.isNoSpace` on an ENOSPC write failure) is unit-covered
   only; no device verification completed.
6. **Process-kill during import** — device behavior when a process is killed mid-copy during an import on Galaxy S25 (SM-S931B) remains unverified; import files are staged safely so a killed process mid-copy cannot publish a partial import, and stale leftover parts are subject only to age-based cleanup (see **Local/manual import and cache** above).
7. **WatchFolder A→B** — switching the watched folder while imports run
   (`WatchFolder`, `WatchFolderJobs`) has not been tested on a device.

---

## Русский

### Что нового (стабильность-пакет v3 — патч-исправления, накопительно с v3.6.0)

- **Скачивание и хранилище (ENOSPC):** системное сообщение `ENOSPC (No space left
  on device)` отличается от нехватки места при записях HLS и треков
  (`HlsDownloaderSpaceTest`); ограниченные кэши (`BoundedFileMetadataCache`,
  `LocalTrackCache`) и ограниченные логи (`BoundedLogFiles`: журнал воспроизведения
  хранится два дня, подробный мод-лог не более 2 МБ) предотвращают истощение
  хранилища.
- **Обложки и идентичность импорта:** `CoverCommitGuard` сохраняет файл обложки
  только после проверки; `LocalCovers` и `LocalFileIdentity` держат идентичность
  обложек импортированных треков после переустановки.
- **Локальный/ручной импорт и кэш:** `ImportActivity`, `LocalTrackCache`,
  `LocalTrackLoader`, `WatchImportParts`, `LocalMusic` ставят импорт безопасно и не публикуют часть убийством процесса: повреждённые, чужие, более новые или
  слишком большие файлы импорта отклоняются; устаревшие остатки регулируются только
  возрастом, удаление «при завершении» не утверждается;
  поведение приложения на Galaxy S25 (SM-S931B) при убийстве процесса посередине
  копии остаётся непроверенным.
- **Папка-наблюдатель:** папка следует за сменой папки из А в Б
  (`WatchFolder`, `WatchFolderJobs`; тесты `WatchFolderJobsTest`,
  `WatchImportPartsTest`); файлы, импортированные ранее вручную с тем же именем
  и размером, не копируются повторно.
- **Плеер и виджеты:** правки строки плеера (`PlayerSheet`); адаптивные виджеты
  (`1×2`, `1×4`, `2×2`, `2×4`) и `SquarePlayerWidget` ограничены
  `WidgetRenderBudget`, `WidgetRenderRequests`, `WidgetViewDelivery`; `WidgetLog`
  фиксирует активность виджетов.
- **Локализация и отложенная работа UI:** `DeferredUiWork` и `LyricsLayer` как
  раньше.
- **Тесты пакета:** `CoverCommitGuardTest`,
  `BoundedFileMetadataCacheTest`, `LocalFileIdentityTest`, `LocalTrackCacheTest`,
  `WatchFolderJobsTest`, `WatchImportPartsTest`, `DeferredUiWorkTest`,
  `WidgetLogTest`, `WidgetRenderBudgetTest`, `WidgetViewDeliveryTest`. Тесты
  общей debug-библиотеки `BoundedLogFilesTest` и `LogFileTest` также входят в
  проверку.

### Статус проверки

- Данные юнит-тесты для изменений пакета перечислены выше; сборка и линт для
  опубликованного синка 3.7.5 остались без изменений и остаются доказательством
  того выпуска.
- Исторические записи устройства выпуска v3.7.5 сохранены без изменений: подписанный
  APK установлен через `adb install -r` обновлением на Galaxy S25 (SM-S931B) без
  удаления приложения или очистки данных; проверка мгновенной передачи скачанного
  файла пройдена — скачанный трек запустился и остался в PLAYING, в проверенном
  фильтре logcat соответствующей ошибки InstantFilePlayback нет.
- Ограниченные проверки на Galaxy S25 (SM-S931B) для этого пакета пройдены:
  SAF-импорт WAV-файлов одинакового размера с разным содержимым; сохранение
  включённого WatchFolder с папкой Music после force-stop; отображение текущего
  виджета 2×2 с обложкой, названием и кнопками; установка и удаление тестовой
  обложки с возвратом исходной; тестовые файлы удалены, соответствующих ошибок
  RiSound/AndroidRuntime в проверенном logcat нет. Изменение размера виджета,
  тайминг PlayerSheet, ENOSPC, убийство процесса посередине импорта и A→B
  остаются непроверенными на устройстве.

### Непроверенные проверки на устройстве (не утверждать результат)

1. **Кроссфейд (плавный переход)** — как зафиксировано в v3.7.5: «Плавный переход
   между треками» в Настройках → RiSound → Воспроизведение выключен по умолчанию:
   предыдущий трек затухает, следующий плавно заходит за 2–12 с (6 с по
   умолчанию), только при естественном завершении трека и на громкости плеера;
   юнит-тесты проходят (`CrossfadeOverlapTest`). На S25 настройка временно
   включалась при воспроизведении из «Загрузок»; позиция media session затем
   сбросилась, но это не доказывает ни смену трека, ни crossfade. Записи Crossfade
   в logcat и надёжного измерения перекрытия нет. Исходное состояние Off
   восстановлено; тайминг и паритет с upstream не подтверждены.
2. **Мгновенная загрузка (Instant Playback)** — как зафиксировано в v3.7.5:
   передача скачанного файла теперь находит фабрику `Maybe` по структуре, без
   имени, переименованного R8: `InstantFilePlayback` находит статическую
   однопараметрическую фабрику `Maybe.just` и deferred-фабрику по форме класса.
   На Galaxy S25 финальный APK установлен обновлением через `adb install -r`;
   скачанный трек запустился и остался в состоянии PLAYING, в проверенном
   фильтре logcat соответствующей ошибки InstantFilePlayback нет — проверка на
   устройстве пройдена. Время старта следующего сетевого трека отдельно не
   проверялось на устройстве: сетевой трек не загружался для этой проверки.
   Требуется проверка на устройстве.
3. **Остров Origin (Origin Island)** — как зафиксировано в v3.7.5: только статический
   обзор; совместимого Vivo/iQOO с OriginOS SuperX для проверки на устройстве не было;
   подтверждённой проблемы нет — не блокирует выпуск; тесты обновятся после проверки на Vivo-устройстве.
4. **UI** — правки строки плеера (`PlayerSheet`) и отрисовка виджетов
   (`SquarePlayerWidget`, `WidgetRenderBudget`, `WidgetViewDelivery`) не
   проверены на устройстве Galaxy S25 (SM-S931B); проверка на устройстве предстоит и не утверждается.
5. **ENOSPC** — обработка системного ENOSPC при загрузках/сборке HLS
   (`HlsDownloaderSpaceTest` обнаруживает системное сообщение ENOSPC;
   `OwnPictureTest` покрывает `OwnPicture.isNoSpace` на ошибке записи ENOSPC)
   покрыта юнит-тестами; проверка на устройстве не выполнена.
6. **Процесс-убийство во время импорта** — убийство процесса посередине копии не проверено на устройстве Galaxy S25 (SM-S931B); см. **Локальный/ручной импорт и кэш**.
7. **WatchFolder A→B** — смена папки-наблюдателя во время импортов
   (`WatchFolder`, `WatchFolderJobs`) не проверена на устройстве.
