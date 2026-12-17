package com.risound.extension.ui.settings.screens;

import static com.risound.extension.system.shared.text.Lang.text;

import android.widget.LinearLayout;
import android.widget.Toast;
import com.risound.extension.settings.BoolSettings;
import com.risound.extension.ui.settings.framework.SectionScreen;
import com.risound.extension.ui.settings.framework.SettingsUi;

/** Battery saving and telemetry. */
public final class PrivacyScreen extends SectionScreen {
    public static final String ID = "privacy";

    public PrivacyScreen(SettingsUi ui) {
        super(ui);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String title() {
        return text("Батарея и конфиденциальность", "Battery and privacy");
    }

    @Override
    public String description() {
        return text("Экономия батареи, телеметрия", "Battery saving, telemetry");
    }

    @Override
    public String summary() {
        return text("Экономия батареи: ", "Battery saving: ") + onOff(BoolSettings.POWER_SAVING.get())
                + text(" · телеметрия: ", " · telemetry: ") + onOff(BoolSettings.TELEMETRY_ENABLED.get());
    }

    @Override
    public String iconKey() {
        return "privacy";
    }

    private static String onOff(boolean on) {
        return on ? text("вкл", "on") : text("выкл", "off");
    }

    @Override
    public void fill(LinearLayout list) {
        list.addView(ui.createSubHeading(text("Батарея", "Battery")));
        list.addView(ui.createToggleRow(
                text("Экономия батареи", "Battery saving"),
                text("Приложение реже выходит в сеть в фоне: новые сообщения проверяются раз в 5 минут вместо "
                                + "каждых 30 секунд, встроенные сервисы аналитики не отправляют отчёты. "
                                + "Применится после перезапуска.",
                        "The app goes online less in the background: new messages are checked every 5 minutes "
                                + "instead of every 30 seconds, built-in analytics services send no reports. Applies after a restart."),
                BoolSettings.POWER_SAVING
        ).icon("battery").brief(text("Реже выходит в сеть в фоне и не шлёт отчёты аналитики.",
                "Goes online less in the background and sends no analytics.")));

        list.addView(ui.createSubHeading(text("Приватность", "Privacy")));
        list.addView(ui.createToggleRow(
                text("Телеметрия", "Telemetry"),
                text("Отправка статистики использования в SoundCloud. Применится после перезапуска.",
                        "Sends usage statistics to SoundCloud. Applies after a restart."),
                BoolSettings.TELEMETRY_ENABLED,
                (button, checked) -> {
                    Toast.makeText(activity,
                            text("Перезапустите SoundCloud, чтобы применить", "Restart SoundCloud to apply"),
                            Toast.LENGTH_SHORT).show();
                }
        ).icon("privacy"));
    }
}
