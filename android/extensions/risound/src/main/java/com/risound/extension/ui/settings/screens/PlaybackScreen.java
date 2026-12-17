package com.risound.extension.ui.settings.screens;

import static com.risound.extension.system.shared.text.Lang.text;

import android.widget.LinearLayout;
import android.widget.TextView;

import app.revanced.extension.shared.Utils;
import com.risound.extension.audio.player.MixWithOtherApps;
import com.risound.extension.audio.player.NextTrackPreload;
import com.risound.extension.audio.player.OriginIslandBridge;
import com.risound.extension.audio.player.PlayerComments;
import com.risound.extension.settings.BoolSettings;
import com.risound.extension.settings.Settings;
import com.risound.extension.ui.settings.framework.SectionScreen;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.framework.SubRows;
import com.risound.extension.ui.settings.preview.CrossfadeCurveGraph;
import com.risound.extension.ui.settings.preview.PlayerButtonsPreviewBar;
import com.risound.extension.ui.settings.rows.VersionRows;

/**
 * Transitions between tracks, loading the next track ahead, the comments in the player, retrying, mixing with other
 * apps, the lyrics, playing offline.
 */
public final class PlaybackScreen extends SectionScreen {
    static final String ID = "playback";

    public PlaybackScreen(SettingsUi ui) {
        super(ui);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String description() {
        return text("Плавный переход между треками, загрузка следующего трека, комментарии в плеере, тексты песен, офлайн",
                "Smooth transitions, loading the next track, comments in the player, lyrics, offline");
    }

    @Override
    public String title() {
        return text("Воспроизведение", "Playback");
    }

    @Override
    public String iconKey() {
        return "playback";
    }

    @Override
    public String keywords() {
        return text("плеер музыка играть тексты песен офлайн переход затухание кроссфейд комментарии предзагрузка vivo origin island superx",
                "player music play lyrics offline transition fade crossfade comments preload vivo origin island superx");
    }

    @Override
    public String summary() {
        return text("Плавный переход: ", "Smooth transition: ") + (BoolSettings.CROSSFADE.get() ? text("вкл", "on") : text("выкл", "off"))
                + text(" · тексты: ", " · lyrics: ") + (BoolSettings.LYRICS_ENABLED.get() ? text("вкл", "on") : text("выкл", "off"));
    }

    @Override
    public void fill(LinearLayout list) {
        addTransitionRows(list);
        addPlayerRows(list);
        new VersionRows(ui).addTo(list);

        list.addView(ui.createSubHeading(text("Воспроизведение", "Playback")));
        list.addView(ui.createToggleRow(
                text("Повторять при обрыве связи", "Retry on dropped connection"),
                text("Если трек из сети оборвался, плеер сам попробует ещё до трёх раз вместо ошибки "
                                + "«Track cannot be streamed».",
                        "If a streamed track stops, the player tries up to three more times instead of showing "
                                + "\"Track cannot be streamed\"."),
                BoolSettings.PLAYBACK_RETRY
        ).icon("retry"));
        list.addView(ui.createToggleRow(
                text("Играть вместе с другими приложениями", "Play along with other apps"),
                text("Музыка не встаёт на паузу и не становится тише, когда звук включает другое приложение: видео, "
                                + "голосовое сообщение, игра или другой плеер. Звучат оба. Учтите: музыка не "
                                + "остановится и во время записи голосового или видео. При звонке пауза остаётся, "
                                + "после звонка музыка продолжится.",
                        "Music does not pause or get quieter when another app plays sound: a video, a voice message, "
                                + "a game or another player. Both play. Note that music also keeps playing while you "
                                + "record a voice message or a video. Calls still pause it, and it resumes after the call."),
                BoolSettings.MIX_WITH_OTHER_APPS,
                (button, checked) -> MixWithOtherApps.onSettingChanged(checked)
        ).icon("mix").brief(text("Музыка не встаёт на паузу, когда звук включает другое приложение.",
                "Music does not pause when another app plays sound.")));
        list.addView(ui.createToggleRow(
                text("Игнорировать звуки уведомлений", "Ignore notification sounds"),
                text("Воспроизведение не прерывается и не приглушается короткими звуками входящих уведомлений.",
                        "Playback does not pause or duck on short incoming notification chimes."),
                BoolSettings.AUDIO_FOCUS_IGNORE_NOTIF
        ).icon("volume"));
        list.addView(ui.createToggleRow(
                text("Чистые ссылки при копировании", "Clean share links"),
                text("Автоматически очищать ссылки на треки и плейлисты от меток отслеживания (?si=..., ref=..., utm_*).",
                        "Automatically strip tracking parameters (?si=..., ref=..., utm_*) when copying or sharing links."),
                BoolSettings.CLEAN_SHARE_LINKS
        ).icon("link"));

        addLyricsOptions(list);

        list.addView(ui.createSubHeading(text("Офлайн", "Offline")));
        TextView note = ui.createText("Body.Secondary", text(
                "Скачанные треки всегда играют из файла на телефоне — сразу, без интернета и без трафика.",
                "Downloaded tracks always play from the file on the phone: right away, without a connection or data."));
        note.setPadding(ui.dp(20), 0, ui.dp(20), ui.dp(10));
        list.addView(note);
        list.addView(ui.createToggleRow(
                text("Сохранять плейлисты заранее", "Save playlists ahead"),
                text("В фоне сохраняет списки треков всех плейлистов и альбомов из библиотеки: названия, исполнителей, "
                                + "длительность, и обложки самих плейлистов. Без музыки, места почти не занимает. Нужно, "
                                + "чтобы плейлисты открывались без интернета и с обложками.",
                        "Saves the track lists of every playlist and album in the library in the background: titles, "
                                + "artists, durations, and the covers of the playlists themselves. No audio, takes almost "
                                + "no space. Lets playlists open offline, with their covers."),
                BoolSettings.PLAYLIST_PRELOAD
        ).icon("offline").brief(text("Списки треков и обложки плейлистов — для работы без интернета.",
                "Track lists and playlist covers, for working offline.")));
        list.addView(ui.createToggleRow(
                text("Открывать плейлисты сразу", "Open playlists right away"),
                text("Плейлист показывается из памяти телефона, не дожидаясь SoundCloud, а обновляется в фоне.",
                        "A playlist is shown from the phone without waiting for SoundCloud and refreshes in the background."),
                BoolSettings.OFFLINE_FIRST
        ).icon("playback"));
    }

    /** How one track goes over into the next: the fades, and the next track loaded ahead. */
    private void addTransitionRows(LinearLayout list) {
        list.addView(ui.createSubHeading(text("Между треками", "Between tracks")));
        SubRows fadeOptions = ui.createSubRows();
        int curSec = (int) Settings.getLong(Settings.CROSSFADE_SECONDS, 6);
        CrossfadeCurveGraph crossfadeGraph = new CrossfadeCurveGraph(activity, ui, curSec);
        fadeOptions.addView(crossfadeGraph);

        list.addView(ui.createToggleRow(
                text("Плавный переход между треками", "Smooth transition between tracks"),
                text("Конец трека плавно затихает, а следующий трек начинается тихо и плавно набирает громкость. "
                                + "Срабатывает, когда трек доиграл сам; трек, который вы включили или переключили сами, "
                                + "начинается сразу на полной громкости. Меняется громкость плеера, а не телефона.",
                        "The end of a track fades out, and the next track starts quietly and fades in. It works when a "
                                + "track played to its end; a track you picked or skipped to starts at full volume at "
                                + "once. The player's volume changes, not the phone's."),
                BoolSettings.CROSSFADE,
                fadeOptions
        ).icon("volume").brief(text("Трек затихает в конце, следующий плавно нарастает.",
                "A track fades out at its end, the next one fades in.")));
        fadeOptions.addView(ui.createChoiceRow(text("Длительность затухания", "Fade length"), null,
                Settings.CROSSFADE_SECONDS, 6, new long[]{2, 4, 6, 8, 10, 12},
                new String[]{text("2 с", "2 s"), text("4 с", "4 s"), text("6 с", "6 s"), text("8 с", "8 s"),
                        text("10 с", "10 s"), text("12 с", "12 s")},
                () -> crossfadeGraph.setSeconds((int) Settings.getLong(Settings.CROSSFADE_SECONDS, 6))));
        list.addView(fadeOptions);
        list.addView(ui.createChoiceRow(text("Загружать следующий трек заранее", "Load the next track ahead"),
                text("Пока играет трек, следующий из облака скачивается целиком во временную папку, поэтому "
                                + "начинается сразу и не прерывается на слабой сети. Скачанные и свои треки "
                                + "уже на телефоне, их это не касается. По мобильной сети следующий трек грузится "
                                + "за полторы минуты до конца текущего, чтобы не тратить трафик на пропущенные треки. "
                                + "Временные копии удаляются сами и не видны среди скачанных.",
                        "While a track plays, the next one from the cloud is fetched whole into a temporary folder, "
                                + "so it starts at once and does not stop on a weak network. Downloaded and imported "
                                + "tracks are already on the phone and are left alone. On mobile data the next track "
                                + "is fetched a minute and a half before the current one ends, so skipped tracks cost "
                                + "no data. The temporary copies delete themselves and are not shown as downloads."),
                Settings.PRELOAD_NEXT, NextTrackPreload.ALWAYS,
                new long[]{NextTrackPreload.OFF, NextTrackPreload.UNMETERED, NextTrackPreload.ALWAYS},
                new String[]{text("Никогда", "Never"), text("Только по Wi-Fi", "Wi-Fi only"),
                        text("Wi-Fi и мобильная сеть", "Wi-Fi and mobile data")},
                () -> {
                    // Switched off: the copies made ahead are not needed any more and go now.
                    if (NextTrackPreload.mode() != NextTrackPreload.OFF) return;
                    android.content.Context context = activity.getApplicationContext();
                    Utils.runOnBackgroundThread(() -> com.risound.extension.download.download.PrefetchedTracks
                            .keepOnly(context, java.util.Collections.emptyList()));
                }).icon("offline").brief(text("Следующий трек из облака скачивается, пока играет текущий.",
                "The next track from the cloud is fetched while the current one plays.")));
        list.addView(ui.createChoiceRow(text("Origin Island (Vivo)", "Origin Island (Vivo)"),
                text("Островок OriginOS над шторкой: обложка, название и прогресс трека — в самом уведомлении плеера, без второй карточки. «Авто» включает его только на Vivo/iQOO.",
                        "The OriginOS island above the shade: the track cover, title and progress inside the player notification itself, no second card. \"Auto\" enables it only on Vivo/iQOO."),
                Settings.ORIGIN_ISLAND_MODE, OriginIslandBridge.AUTO,
                new long[]{OriginIslandBridge.AUTO, OriginIslandBridge.ON, OriginIslandBridge.OFF},
                new String[]{text("Авто", "Auto"), text("Вкл", "On"), text("Выкл", "Off")},
                OriginIslandBridge::onSettingChanged)
                .icon("playback").brief(text("Прогресс трека — островком OriginOS в уведомлении.",
                        "Track progress as an OriginOS island in the notification.")));
    }

    /** What the full screen player shows besides the track. */
    private void addPlayerRows(LinearLayout list) {
        list.addView(ui.createSubHeading(text("Плеер", "Player")));
        PlayerButtonsPreviewBar buttonsBar = new PlayerButtonsPreviewBar(activity, ui);
        list.addView(buttonsBar);

        list.addView(ui.createToggleRow(
                text("Кнопка скорости в плеере", "Playback speed button in player"),
                text("Кнопка переключения скорости и эффектов (Slowed, Speed Up) в нижней панели плеера. Короткий тап циклично меняет скорость, долгий тап открывает детальные настройки эффектов.",
                        "Speed and pitch button in the bottom panel of the player. Short tap cycles speed, long tap opens detailed effect controls."),
                BoolSettings.PLAYER_SHOW_SPEED_BUTTON,
                (button, checked) -> updateButtonsBar(buttonsBar)
        ).icon("speed"));
        list.addView(ui.createToggleRow(
                text("Кнопка перемешивания в плеере", "Shuffle button in player"),
                text("Кнопка включения и отключения перемешивания (Shuffle) очереди в нижней панели плеера с подсветкой активного состояния.",
                        "Toggle shuffle mode for the current play queue in the bottom panel of the player with active accent highlight."),
                BoolSettings.PLAYER_SHOW_SHUFFLE_BUTTON,
                (button, checked) -> updateButtonsBar(buttonsBar)
        ).icon("shuffle"));
        list.addView(ui.createToggleRow(
                text("Кнопка дизлайка в плеере", "Dislike button in player"),
                text("Кнопка «Не нравится» в нижней панели плеера: исключает трек из рекомендаций и мгновенно переключает на следующий.",
                        "Dislike button in the bottom panel: blocks the track from recommendations and skips to the next one immediately."),
                BoolSettings.PLAYER_DISLIKE_BUTTON,
                (button, checked) -> updateButtonsBar(buttonsBar)
        ).icon("dislike"));
        list.addView(ui.createToggleRow(
                text("Кнопка повтора в плеере", "Repeat button in player"),
                text("3-позиционная кнопка повтора (Без повтора / Повтор очереди / Повтор трека) с понятной векторной индикацией.",
                        "3-mode repeat toggle (No repeat / Repeat queue / Repeat track) with clear vector indication."),
                BoolSettings.PLAYER_REPEAT_BUTTON,
                (button, checked) -> updateButtonsBar(buttonsBar)
        ).icon("repeat"));
        list.addView(ui.createToggleRow(
                text("Обводка кнопок плеера", "Player button outlines"),
                text("Отображать тонкую аккуратную рамку вокруг дополнительных кнопок нижней панели.",
                        "Draw thin outlines around secondary control buttons in the bottom row."),
                BoolSettings.PLAYER_BUTTON_OUTLINE,
                (button, checked) -> updateButtonsBar(buttonsBar)
        ).icon("appearance"));
        list.addView(ui.createToggleRow(
                text("Скрыть всплывающие комментарии", "Hide pop-up comments"),
                text("Комментарии слушателей больше не всплывают поверх обложки, пока играет трек, и не отмечаются "
                                + "на волне. Писать и читать комментарии по-прежнему можно: кнопка комментариев под "
                                + "плеером остаётся.",
                        "Listeners' comments no longer pop up over the artwork while a track plays and are not marked "
                                + "on the waveform. You can still read and write comments: the comments button under "
                                + "the player stays."),
                BoolSettings.HIDE_PLAYER_COMMENTS,
                (button, checked) -> PlayerComments.onSettingChanged(checked)
        ).icon("log").brief(text("Комментарии не всплывают над обложкой во время трека.",
                "Comments do not pop up over the artwork while a track plays.")));

        list.addView(ui.createSubHeading(text("Жесты и очередь", "Gestures & queue")));
        list.addView(ui.createChoiceRow(
                text("Свайп влево в очереди", "Queue left swipe"),
                text("Действие при коротком свайпе влево по треку в очереди.",
                        "Action on a short left swipe on a queue track."),
                Settings.QUEUE_SWIPE_LEFT, 0L,
                new long[]{0L, 1L},
                new String[]{
                        text("Играть следующим", "Play next"),
                        text("Удалить из очереди", "Remove from queue")
                }, null).icon("queue"));
        list.addView(ui.createChoiceRow(
                text("Мёртвая зона по краям", "Edge gesture dead zone"),
                text("Ширина зоны у краёв экрана, где свайпы не перехватываются, чтобы не мешать системному жесту «Назад».",
                        "Width at screen edges where app swipes are ignored so system Back gesture works cleanly."),
                Settings.EDGE_DEAD_ZONE_DP, 24L,
                new long[]{0L, 16L, 24L, 36L, 48L},
                new String[]{
                        text("Выкл (0 dp)", "Off (0 dp)"),
                        "16 dp", "24 dp", "36 dp", "48 dp"
                }, null).icon("swipe"));
        list.addView(ui.createChoiceRow(
                text("Двойной тап по обложке", "Double tap on cover"),
                text("Действие при двойном нажатии на обложку трека в большом плеере.",
                        "Action on double-tapping the track cover in the full-screen player."),
                Settings.COVER_DOUBLE_TAP, 0L,
                new long[]{0L, 1L, 2L},
                new String[]{
                        text("Выкл", "Off"),
                        text("Поставить / убрать лайк", "Like / unlike track"),
                        text("Открыть текст песни", "Open lyrics")
                }, null).icon("heart"));
        list.addView(ui.createChoiceRow(
                text("Долгое нажатие на обложку", "Long press on cover"),
                text("Действие при удержании обложки трека в большом плеере.",
                        "Action on long-pressing the track cover in the full-screen player."),
                Settings.COVER_LONG_PRESS, 0L,
                new long[]{0L, 1L},
                new String[]{
                        text("Выкл", "Off"),
                        text("Открыть меню скорости и эффектов", "Open speed & effects menu")
                }, null).icon("speed"));
    }

    private void updateButtonsBar(PlayerButtonsPreviewBar bar) {
        if (bar != null) {
            bar.update(
                    BoolSettings.PLAYER_SHOW_SPEED_BUTTON.get(),
                    BoolSettings.PLAYER_SHOW_SHUFFLE_BUTTON.get(),
                    BoolSettings.PLAYER_DISLIKE_BUTTON.get(),
                    BoolSettings.PLAYER_REPEAT_BUTTON.get(),
                    BoolSettings.PLAYER_BUTTON_OUTLINE.get()
            );
        }
    }

    /** The lyrics button of the player. The cache of the lyrics is cleared on the storage screen. */
    private void addLyricsOptions(LinearLayout list) {
        list.addView(ui.createSubHeading(text("Тексты песен", "Lyrics")));
        list.addView(ui.createToggleRow(
                text("Кнопка текста в плеере", "Lyrics button in the player"),
                text("В большом плеере под кнопкой подписки появляется кнопка с текстом песни. Пока её не нажали, "
                                + "ничего не ищется. После нажатия название и исполнитель играющего трека отправляются "
                                + "на lrclib.net, найденный текст сохраняется на телефоне.",
                        "A lyrics button appears under the follow button in the full-screen player. Nothing is looked "
                                + "up until you tap it. After that the title and the artist of the playing track are sent "
                                + "to lrclib.net, and the text it finds is kept on the phone."),
                BoolSettings.LYRICS_ENABLED
        ).icon("lyrics").brief(text("Кнопка с текстом песни в большом плеере.", "A lyrics button in the full-screen player.")));
    }
}
