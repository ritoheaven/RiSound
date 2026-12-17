package com.risound.extension.ui.upsell;

import static com.risound.extension.system.shared.ui.Dimens.dp;
import static com.risound.extension.system.shared.text.Lang.text;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.ResourceType;
import app.revanced.extension.shared.Utils;
import com.risound.extension.settings.Settings;
import com.risound.extension.system.shared.ui.AppResources;
import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.system.shared.ui.DesignTokens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.wallpaper.WallpaperStore;

/**
 * The Upgrade tab. SoundCloud draws its subscription shop there, which sells only through Google Play: in the
 * mod, installed from elsewhere, it ends in "Oops" every time. The tab shows instead why a subscription cannot
 * be taken here and how to hide the tab.
 */
@SuppressWarnings("unused")
public final class UpgradeTabPage {
    /** Marks the page, so the shop does not start loading its offers under it. */
    private static final String TAG = "risound_upgrade_tab";

    private UpgradeTabPage() {
    }

    /**
     * Injection point. The start of the shop fragment's {@code onCreateView}.
     *
     * @return The page that replaces the shop, or null to draw the shop if the page could not be built.
     */
    public static View createView(LayoutInflater inflater, ViewGroup container) {
        try {
            return build(inflater.getContext());
        } catch (Exception ex) {
            Logger.printException(() -> "Could not build the Upgrade tab page", ex);
            return null;
        }
    }

    /** Injection point. After {@code super.onViewCreated} of the shop fragment: true skips loading the offers. */
    public static boolean isPage(View view) {
        return view != null && TAG.equals(view.getTag());
    }

    private static View build(Context context) {
        int primary = DesignTokens.ink(context, themeColor(context, "themeColorPrimary", 0xffffffff));
        int secondary = DesignTokens.inkMuted(context, themeColor(context, "themeColorSecondary", 0xff999999));
        int surface = DesignTokens.surface(context, themeColor(context, "themeColorSurface", 0xff121212));
        int accent = RiSoundTheme.palette(context, "special");

        ScrollView scroll = new ScrollView(context);
        scroll.setTag(TAG);
        scroll.setFillViewport(true);
        // The wallpaper is the window's: the page leaves it uncovered, like every main screen.
        scroll.setBackgroundColor(WallpaperStore.isActive() ? android.graphics.Color.TRANSPARENT : surface);

        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_VERTICAL);
        int side = dp(context, 28);
        column.setPadding(side, dp(context, 48), side, dp(context, 48));
        scroll.addView(column, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        TextView title = label(context, text("Поддержка RiSound & Heaven Rito", "Support RiSound & Heaven Rito"), 24, primary);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        column.addView(title);

        column.addView(paragraph(context, text(
                "RiSound — бесплатная модификация клиента SoundCloud от Heaven Rito. В мод уже встроены "
                        + "отключение рекламы, разблокировка звука высокого качества (HQ Audio), скачивание треков "
                        + "и новый дизайн Material 3 Expressive.",
                "RiSound is a free SoundCloud client modification by Heaven Rito. It comes packed with "
                        + "ad removal, high-quality audio streaming unlock, track downloads, "
                        + "and the new Material 3 Expressive design."), secondary, 16));

        column.addView(paragraph(context, text(
                "Если вы хотите поддержать разработку RiSound, быть в курсе обновлений и слушать авторские музыкальные релизы, "
                        + "переходите в официальный Telegram-канал @ritoheaven.",
                "If you would like to support RiSound development, stay updated with new builds, and listen to original music releases, "
                        + "visit the official Telegram channel @ritoheaven."), primary, 24));

        TextView donate = label(context, text("Открыть канал @ritoheaven", "Open @ritoheaven"), 16, Colors.ink(accent, 0.6, 0xFF000000, 0xFFFFFFFF));
        donate.setTypeface(Typeface.DEFAULT_BOLD);
        donate.setGravity(Gravity.CENTER);
        int vertical = dp(context, 14);
        donate.setPadding(side, vertical, side, vertical);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(accent);
        shape.setCornerRadius(dp(context, 28));
        donate.setBackground(shape);
        donate.setOnClickListener(view -> {
            Context viewContext = view.getContext();
            Activity activity = viewContext instanceof Activity ? (Activity) viewContext
                    : com.risound.extension.system.update.UpdateChecker.resumedActivity();
            com.risound.extension.system.shared.ui.DonateDialog.show(activity);
        });
        LinearLayout.LayoutParams donateParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        donateParams.topMargin = dp(context, 24);
        donateParams.gravity = Gravity.START;
        column.addView(donate, donateParams);

        column.addView(paragraph(context, text(
                "Эту вкладку можно скрыть в любой момент (или вернуть обратно в Настройки → RiSound → Нижняя панель).",
                "You can hide this tab at any time (or bring it back in Settings → RiSound → Bottom bar)."),
                secondary, 20));

        TextView hide = label(context, text("Скрыть вкладку", "Hide the tab"), 15, accent);
        hide.setTypeface(Typeface.DEFAULT_BOLD);
        hide.setGravity(Gravity.CENTER);
        hide.setPadding(side, vertical, side, vertical);
        GradientDrawable outline = new GradientDrawable();
        outline.setColor(android.graphics.Color.TRANSPARENT);
        outline.setStroke(dp(context, 1), accent);
        outline.setCornerRadius(dp(context, 28));
        hide.setBackground(outline);
        hide.setOnClickListener(view -> {
            Settings.setHideUpgradeTabEnabled(true);
            Context viewContext = view.getContext();
            Activity activity = viewContext instanceof Activity ? (Activity) viewContext
                    : com.risound.extension.system.update.UpdateChecker.resumedActivity();
            if (activity == null) {
                Utils.showToastShort(text("Вкладка скрыта после перезапуска SoundCloud", "The tab is hidden once SoundCloud restarts"));
                return;
            }
            Utils.showToastShort(text("Вкладка скрыта", "Tab hidden"));
            View home = homeTab(activity);
            if (home != null) home.performClick();
            view.postDelayed(() -> {
                if (!activity.isDestroyed()) activity.recreate();
            }, home == null ? 0 : SWITCH_MS);
        });
        LinearLayout.LayoutParams hideParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hideParams.topMargin = dp(context, 12);
        hideParams.gravity = Gravity.START;
        column.addView(hide, hideParams);
        return scroll;
    }

    /** The time the switch to the home tab is given before the screen is made again. */
    private static final long SWITCH_MS = 300;

    /** The first tab of SoundCloud's bar, "Home", or null when the bar cannot be found. */
    private static View homeTab(Activity activity) {
        int id = Utils.getResourceIdentifier(app.revanced.extension.shared.ResourceType.ID, "navigation_control_view");
        View bar = id == 0 ? null : activity.findViewById(id);
        return bar == null ? null : firstTab(bar, 0);
    }

    private static View firstTab(View view, int depth) {
        String name = view.getClass().getName();
        if (name.endsWith("NavigationBarItemView") || name.endsWith("BottomNavigationItemView")) return view;
        if (depth >= 6 || !(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View found = firstTab(group.getChildAt(i), depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    private static TextView paragraph(Context context, String value, int color, int topMarginDp) {
        TextView view = label(context, value, 15, color);
        view.setLineSpacing(0, 1.2f);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(context, topMarginDp);
        view.setLayoutParams(params);
        return view;
    }

    private static TextView label(Context context, String value, float sizeSp, int color) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        return view;
    }

    /** A colour of the app theme by the name of its attribute, or the fallback if the app has no such attribute. */
    private static int themeColor(Context context, String attribute, int fallback) {
        int id = Utils.getResourceIdentifier(ResourceType.ATTR, attribute);
        if (id == 0) return fallback;
        return AppResources.themeColor(context, id, fallback);
    }
}
