# RiSound v3.7.5 — Release Notes (proposed patch, not yet published)

**RiSound** — Android mod for the SoundCloud app.

All entries target **SoundCloud 2026.12.04-release** (versionCode 384070), arm64,
Android 11 (API 30) and newer, patched package `com.risound.app`.

**Status:** v3.7.5 is the proposed patch release and is not published. The version
files, `VERSION_CODE` and the manifest are synchronized to 3.7.5 / 30705 / 410705
(`android/version.properties`: MAJOR=3, MINOR=7, PATCH=5, VERSION_NAME=3.7.5,
VERSION_CODE=30705; manifest versionCode `380000 + VERSION_CODE` = 410705). The
Gradle unit tests, lint and patch-bundle compilation completed for the proposed
3.7.5 sync; a patched APK was built, verified and installed as an in-place update
on a Galaxy S25. This is not approved for publication.

This document covers the cumulative Android changes since the public v3.6.0
release; intermediate 3.7.x releases were not published separately. Desktop-only
changes are excluded from these release notes; no Desktop artifacts are part of
this Android release (`../desktop/` is a separate Tauri v2 code base with Rust and
JavaScript/CSS WebView injections).

---

## English

### What's new

- **Downloads** — pacing of API requests, Retry-After and answer caps; the download
  pill counts failures instead of reporting everything as done; a track the
  server could not answer about (rate limit, network or server error) is listed as
  "could not be checked" and is not remembered (unavailable tracks remembered 12 h);
  region-blocked tracks are reported as "unavailable"; Go+ and region-blocked tracks
  explain themselves instead of being offered; "Delete downloaded tracks" removes
  protected tracks from SoundCloud's offline library in one pass.
- **Playlist check & downloads** — counts tracks added on the phone (even in bulk);
  a playlist longer than 500 keeps the added tracks on the phone only, explained by a
  themed dialog with a "Do not show again" option; tracks go the phone only on a
  playlist change, and longer playlists may lose a track or reorder without anything
  moving.
- **Library** — opens fully offline (server answers follow); cover files stored per
  playlist/album and imported covers cached up to 150 MB; phone-added playlist tracks
  survive SoundCloud's scheduled database cleanup; "Downloads" in the Library opens
  without a subscription, with both old and new Download screens, search/filter/sort;
  deleting downloads also removes protected tracks in one go.
- **Player** — "Load the next track ahead" is on by default (Wi-Fi: after 8 s of the
  current track; mobile data: in the last 90 s; Wi-Fi only / Never also selectable);
  the next network track starts right away at 0:00, without the notification cover;
  track versions on the fly (Slowed 90–65 %, Speed up 110–140 %, Reverb, Bass Boost
  weak/medium/strong, Pitch Lock), per-track fixed speeds saved in the backup;
  Sleep timer with fade-out over the last 45 s; play modes cycle repeat-queue →
  repeat-track → shuffle; left swipe on queue rows plays the track, long swipe saves
  the queue to the phone-only "Saved queue"; hiding pop-up comments; Preamp and
  equalizer presets.
- **My Wave** — bottom-bar tab right after Home, dual pulsing ring visualizer, ring
  Play/Pause button, tracks with per-track Download and "⋮" menus, sources as three
  chips (SoundCloud, Last.fm, Deezer; at least one stays on), "Add all the tracks to
  a playlist" and "Like all in the list" ("In likes: N of M"), seeds from your likes
  plus tracks heard ≥ 45 s, old hand-added or previous-wave tracks cleared at start,
  six-track auto-fill without pauses; the tab can be removed from the Bottom bar
  screen; wave learns from listening whether or not listening statistics are on;
  short tracks counted fully (real track length used).
- **Widgets** — adaptive 1×2 / 1×4 / 2×2 / 2×4 widgets with live "Next up" queue and
  working like heart, capsule layouts and the 2×4 live queue; the "Your likes" widget
  shows covers instead of "Error".
- **Themes & settings** — real dark/light/system mode; premium settings design pass
  (own controls, one modal spec, preview base, wave hero, animated subrows, nested
  radii); palette-driven ink helpers in light mode; Settings search finds settings by
  name, section or description word, forgives typos, word endings, wrong keyboard
  layouts and misspelt words, with a line naming the match, coloured by the theme;
  Settings backup export/import via Android's file picker (`risound-settings-*.json`)
  — all settings, no sign-ins, tokens, keys or phone-bound data; damaged, foreign,
  too-new or too-big files are refused with no changes; telemetry off; broken system
  proxies no longer break every request; long tokens without a digit masked;
  batched preferences flushed before restart; GitHub answer capped in update checking.

### Open device checks — do not claim these as verified

1. **Crossfade** — Smooth transition between tracks (Settings → RiSound → Playback)
   is **off by default**: the previous track fades out and the next fades in over
   2–12 s (6 s default), only on the player's volume and only when a track plays
   to its end. Implemented with the player's own position for the handover; its
   unit tests pass. A temporary S25 trial enabled Crossfade and played from
   Downloads; the media-session position later reset, but that does not prove a
   track change or crossfade. No crossfade-specific log or reliable overlap
   measurement was available. Crossfade was
   restored to its original Off state; upstream parity and real-player timing
   remain unverified.
2. **Instant Playback** — Pre-loading the next track ("Load the next track ahead",
   on by default) is ported and unit-tested; its next-network-track timing was not
   specifically validated on device. The downloaded-file handoff now finds the
   R8-renamed `Maybe` factories by shape (`InstantFilePlayback` resolves the static
   one-argument `Maybe.just` factory and the deferred factory by the shape of the
   class hierarchy, never by literal names). The final patched APK was installed as
   an in-place update on the Galaxy S25 (SM-S931B); a downloaded track started and
   remained in PLAYING and no matching `InstantFilePlayback` error appeared in the
   filtered logcat check — the device check passed.
3. **Origin Island** — Vivo OriginOS SuperX island: metadata, cover and progress
   mirrored into the notification extras, template-8 buttons mirroring SoundCloud's
   first three media actions with a template-2 fallback, and the paused-state copy
   behaviour; toggled via "Origin Island (Vivo)" (Auto = Vivo/iQOO only, On, Off)
   under Settings → RiSound → Playback. Static review only: no compatible
   Vivo/iQOO OriginOS SuperX device was tested for this release and there is no
   confirmed defect, so it does not block publication — device validation
   outstanding, tests to be updated after a Vivo device test.

### Verification status (recorded; the proposed 3.7.5 release is not published)

- The forced unit-test rerun after the Instant Playback fix passed (50 actionable
  tasks). The latest combined `test lint :patches:buildAndroid` run passed with
  235 actionable tasks (6 executed, 229 up-to-date); the patch CLI
  completed successfully against SoundCloud 2026.12.04-release (versionCode 384070).
- Unit tests were added or updated for the sync changes: `InstantFilePlaybackTest`
  locates the R8-renamed `Maybe` factories by shape (the one-argument static
  `Maybe.just` factory and the deferred factory taking the no-arg functional
  supplier), `CrossfadeOverlapTest` and `NextTrackPreloadTest` cover the transition
  and pre-load logic, and tests for the ported review changes were added
  (`AudioFocusGuardTest`, `SanitizingProxySelectorTest`, `BatchedPreferencesTest`,
  `ManualOrderTest`, `LyricsSearchTest`, `SecretRedactorTest`, `ReleaseVersionTest`,
  etc.).
- The signed APK was installed with `adb install -r` as an in-place update on the
  Galaxy S25 (SM-S931B) without uninstalling the app or clearing its data.
- Instant Playback device check: a downloaded track was started after the
  downloaded-file handoff fix and remained in PLAYING; the filtered logcat check
  found no matching `InstantFilePlayback` runtime error.
- **Crossfade** — unit tests pass (`CrossfadeOverlapTest`). A temporary S25 trial
  enabled the setting and played from Downloads; the media-session position later
  reset, but that does not prove a track change or crossfade overlap. No
  crossfade-specific log or reliable measurement was available. The switch was
  restored to Off. Real-player
  timing and upstream parity remain unverified.
- **Next-network pre-load** — "Load the next track ahead" (`NextTrackPreload`) is
  ported and unit-tested (`shouldCheck` covers the Wi-Fi-after-8-s and
  mobile-data-within-last-90-s thresholds, with Wi-Fi only / Never selectable), but
  its timing on device has not been specifically verified; device check pending.
- **Origin Island** — static review only (`OriginIslandPatch` in the patches,
  mirrored extras via `OriginIslandBridge`/`VivoMusicCard`, toggled under Settings
  → RiSound → Playback → "Origin Island (Vivo)"). No compatible Vivo/iQOO
  OriginOS SuperX device was run for this release and there is no confirmed defect,
  so it does not block publication; a Vivo/iQOO device test is outstanding and
  tests will be updated after it.

---

## Русский

### Что нового

- **Скачивание** — монотонное построение запросов API, лимиты Retry-After и количества
  ответов; счётчик загрузок теперь считает неудачи вместо «выполнено»; трек, про который
  сервер не ответил (лимит частоты, сеть или ошибка сервера), показан как «не удалось
  проверить» и не запоминается; недоступные из-за региона треки попадают в «недоступно»
  вместо «можно скачать»; треки Go+ и закрытые в регионе объясняют себя, просьбу не
  давать скачивать; удаление скачанных треков трогает защищённые треки SoundCloud в
  один проход.
- **Проверка плейлиста** — учитывает треки, добавленные на телефоне (в том числе пакетом);
  плейлист длиннее 500 треков переносит только добавленные треки на телефон, объясняется
  тематическим диалогом с галочкой «Больше не показывать»; треки уходят на телефон только
  при правке, плейлист длиннее 500 может потерять трек или поменять порядок без переноса.
- **Библиотека** — открывается полностью без интернета (ответ сервера идёт следом);
  обложки плейлистов и альбомов хранятся на телефоне, кэш импортированных обложек до
  150 МБ; треки, добавленные в плейлист на телефоне, выживают в плановой чистке базы
  SoundCloud; строка Downloads в библиотеке открывается без подписки и показывает старое
  и новое окна загрузок с поиском, фильтром и сортировкой; удаление скачанных треков
  убирает защищённые треки SoundCloud за один проход.
- **Плеер** — «Загрузить следующий трек вперёд» включён по умолчанию (Wi-Fi: через 8
  секунд текущего трека; мобильные данные: в последние 90 секунд; можно «Только Wi-Fi» /
  «Никогда»); следующий сетевой трек сразу начинается в 0:00, не дожидаясь обложки
  уведомления; версии трека в реальном времени (Slowed 90–65 %, Speed up 110–140 %, Reverb,
  Bass Boost слабый/средний/сильный, Pitch Lock); таймер сна с затуханием за последние
  45 секунд; режимы воспроизведения циклируют очередь → повтор трека → перемешивание;
  свайп влево в очереди играет трек, долгий свайп сохраняет очередь в телефонный плейлист
  «Saved queue»; скрытие всплывающих комментариев; Preamp и пресеты эквалайзера.
- **Моя волна** — вкладка нижней панели сразу после Главной, двойное колеблющееся кольцо,
  круглая кнопка Играть/Пауза, треки со своим «Скачать» и «⋮», источники как три чипа
  (SoundCloud, Last.fm, Deezer; хотя бы один включён), «Добавить все треки в плейлист»
  и «Лайкнуть все в списке» («В лайках: N из M»), образцы — лайки и треки, дослушанные
  ≥ 45 секунд, старые вручную добавленные или прошлые волны убираются при старте,
  автозаполнение при шести треках оставшихся без пауз; вкладку можно убрать со
  «Нижней панели»; волна учится на прослушивании независимо от того, включена ли статистика;
  короткие треки считаются полностью (используется реальная длина трека).
- **Виджеты** — адаптивные виджеты 1×2 / 1×4 / 2×2 / 2×4 со «Следующими» в реальном
  времени и рабочим сердечком лайка, компактный капсюл, 2×4 с живой очередью; виджет
  лайков показывает обложки вместо ошибки.
- **Темы и настройки** — реальный тёмный/светлый/системный режим; премиальная доработка
  настроек (собственные контролы, один специальный модальный спец, база предпросмотра,
  волна-герой, анимированные подстроки, вложенные скругления); вспомогательные цвета
  акцента в светлой теме; поиск по настройкам находит по названию, разделу и слову из
  описания, прощает опечатки, окончания слов, опечатку клавиатуры («gfvznm») и
  «привет/приветствие», под результатом написано, по какому слову найдено; резервная
  копия настроек через системный выбор файла (`risound-settings-*.json`), без входов,
  токенов и ключей; повреждённые, чужие, более новые или слишком большие файлы
  отклоняются без изменений; телеметрия выключена; повреждённый системный прокси больше
  не ломает все запросы; длинные токены без цифр маскируются; настройки сбрасываются
  на диск перед перезапуском; ограничение ответа GitHub в проверке обновлений.

### Непроверенные проверки на устройстве (не утверждать результат)

1. **Кроссфейд (плавный переход)** — «Плавный переход между треками» в Настройках →
   RiSound → Воспроизведение выключен по умолчанию: предыдущий трек затухает,
   следующий плавно заходит за 2–12 с (6 с по умолчанию), только при естественном
   завершении трека и на громкости плеера. Юнит-тесты проходят. На S25 настройка
   временно включалась при воспроизведении из «Загрузок»; позиция media session
   затем сбросилась, но это не доказывает ни смену трека, ни crossfade. Записи
   Crossfade в logcat и надёжного измерения перекрытия нет. Исходное состояние Off
   восстановлено; точность и время перехода остаются непроверенными.
2. **Мгновенная загрузка (Instant Playback)** — «Загрузить следующий трек вперёд» включён
   по умолчанию и реализован в `NextTrackPreload` (покрыт тестом `NextTrackPreloadTest`
   порогов Wi-Fi через 8 секунд текущего трека и мобильных данных в последние 90
   секунд, опции «Только Wi-Fi» / «Никогда»), но время старта следующего сетевого
    трека отдельно не проверялось на устройстве: сетевой трек не загружался для этой
    проверки. Передача скачанного файла теперь находит фабрику `Maybe` по структуре,
    без имени, переименованного R8: `InstantFilePlayback` находит статическую
    однопараметрическую фабрику `Maybe.just` и deferred-фабрику по форме класса. На Galaxy S25
   финальный APK установлен обновлением через `adb install -r`; скачанный трек запустился
   и остался в состоянии PLAYING, в проверенном фильтре logcat соответствующей ошибки
   InstantFilePlayback нет — проверка на устройстве пройдена.
3. **Остров Origin (Origin Island)** — остров OriginOS Vivo (SuperX): метаданные,
   обложка и прогресс копируются в дополнения уведомления, кнопки шаблона 8 зеркальны
   первым трём действиями медиа с запасным шаблоном 2, состояние паузы через копию
   конструктора; включается через «Origin Island (Vivo)» (Авто — только Vivo/iQOO,
   Вкл, Выкл) в Настройках → RiSound → Воспроизведение. Только статический обзор:
   совместимого Vivo/iQOO с OriginOS SuperX для теста на устройстве не было;
   подтверждённой проблемы нет — не блокирует выпуск; тесты обновятся после проверки на Vivo-устройстве.

### Статус проверки (предложенный выпуск 3.7.5 не опубликован)

- Повторный запуск unit-тестов после исправления Instant Playback прошёл (50
  задач). Последний объединённый запуск `test lint :patches:buildAndroid` прошёл:
  235 actionable tasks (6 выполнено, 229 актуальны); патчи скомпилированы.
- Юнит-тесты были добавлены или обновлены для изменений синка: `InstantFilePlaybackTest`
  резолвит фабрики `Maybe` по форме (однопараметрическая статическая фабрика
  `Maybe.just` и deferred-фабрика с no-arg функциональным поставщиком), `CrossfadeOverlapTest`
  и `NextTrackPreloadTest` охватывают переход и предзагрузку, добавлены тесты для
  перенесённых изменений (`AudioFocusGuardTest`, `SanitizingProxySelectorTest`,
  `BatchedPreferencesTest`, `ManualOrderTest`, `LyricsSearchTest`, `SecretRedactorTest`,
  `ReleaseVersionTest` и др.).
- APK подписан и установлен через `adb install -r` обновлением на Galaxy S25 (SM-S931B)
  без удаления приложения или очистки данных.
- Проверка Instant Playback на устройстве: скачанный трек после исправления запустился
  и остался в PLAYING; в проверенном фильтре logcat соответствующей ошибки
  InstantFilePlayback нет — проверка на устройстве пройдена.
- Кроссфейд: тесты проходят (`CrossfadeOverlapTest`). На S25 настройка временно
  включалась при воспроизведении из «Загрузок»; позиция media session сбросилась,
  но это не доказывает смену трека или плавное перекрытие. Записи Crossfade в
  logcat и надёжного измерения нет. Настройка возвращена в исходное Off; тайминг
  и паритет с upstream не подтверждены.
- Предзагрузка следующего сетевого трека (`Load the next track ahead` / `NextTrackPreload`)
  перенесена и покрыта тестом `NextTrackPreloadTest`; время старта следующего сетевого
  трека не проверено на устройстве — требуется проверка на устройстве.
- Остров Origin: только статический обзор; совместимого Vivo/iQOO с OriginOS SuperX
  для проверки на устройстве не было и подтверждённой проблемы нет, поэтому не
  блокирует выпуск; проверка Vivo-устройством предстоит, тесты обновятся после неё.
