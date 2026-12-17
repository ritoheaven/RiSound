package com.risound.extension.ui.settings.framework;

import static com.risound.extension.system.shared.text.Lang.text;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.PathShape;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.CompoundButton;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.ResourceType;
import app.revanced.extension.shared.Utils;
import com.risound.extension.system.shared.ui.AppResources;
import com.risound.extension.system.shared.ui.RiSoundDialog;
import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.system.shared.ui.DesignTokens;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.settings.search.SearchEntry;
import com.risound.extension.system.shared.ui.HelpBadge;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.ui.wallpaper.WallpaperStore;
import com.risound.extension.settings.BoolSettings;
import com.risound.extension.settings.BoolSetting;
import com.risound.extension.settings.Settings;
import com.risound.extension.ui.settings.ReVancedSettingsActivity;
import com.risound.extension.ui.settings.controls.M3ExpressiveCheckBox;
import com.risound.extension.ui.settings.controls.M3ExpressiveSlider;
import com.risound.extension.ui.settings.controls.M3ExpressiveSwitch;

/**
 * The views the settings screens are made of: rows, sliders, buttons, the toolbar. Every look is taken from the
 * SoundCloud resources by name, so the screens follow the app, including the dark theme. It holds the Activity (not the
 * application) because styles and theme attributes are read through its context.
 */
public final class SettingsUi {
    public final ReVancedSettingsActivity activity;
    public final ScreenDecor decor = new ScreenDecor(this);
    public final SearchRecorder search = new SearchRecorder();

    public SettingsUi(ReVancedSettingsActivity activity) {
        this.activity = activity;
    }

    // region Search

    /**
     * Tells the search about a row, while the screens are built to fill its index. Returns the entry so the row can
     * add words to it, or null when nothing is being collected.
     */
    public SearchEntry recordForSearch(String title, String description) {
        return search.record(title, description);
    }

    /** Work that fills the screen with numbers; it has no use while the screens are only read for the search. */
    public void fillInBackground(Runnable task) {
        if (!search.isIndexing()) Utils.runOnBackgroundThread(task);
    }

    /** The intent that opens one screen of the settings. */
    public Intent screenIntent(String screenId) {
        return new Intent(activity, ReVancedSettingsActivity.class).putExtra(ReVancedSettingsActivity.EXTRA_SCREEN, screenId);
    }

    /** A row that opens another screen; on the main screen it is a section of its own in the search. */
    public ActionRow openScreenRow(String title, String description, String screenId) {
        search.beginSectionRow(screenId, title, description);
        try {
            ActionRow row = createActionRow(title, description, v -> activity.startActivity(screenIntent(screenId)));
            row.chevron();
            return row;
        } finally {
            search.endSectionRow();
        }
    }

    /**
     * The row of a section on the main screen: its icon, name, a live one-line summary and an arrow. In the search it
     * is a section of its own.
     */
    public ActionRow createSectionRow(SectionScreen section) {
        search.beginSectionRow(section.id(), section.title(), section.description());
        try {
            ActionRow row = new ActionRow(this, section.title(), section.summary(), null);
            row.setSearchEntry(recordForSearch(section.title(), section.description()));
            row.keywords(section.keywords());
            row.icon(section.iconKey());
            row.chevron();
            row.description().setMaxLines(2);
            row.description().setEllipsize(TextUtils.TruncateAt.END);
            row.setOnClickListener(v -> activity.startActivity(screenIntent(section.id())));
            if (!search.isIndexing()) section.loadSummary(row.description());
            return row;
        } finally {
            search.endSectionRow();
        }
    }

    // endregion

    // region Layout

    /** The wallpaper if one is shown, else the theme's surface colour. */
    public Drawable screenBackground() {
        Drawable wallpaper = WallpaperStore.background(activity);
        return wallpaper != null ? wallpaper : new ColorDrawable(themeColor("themeColorSurface"));
    }

    /** The root of a screen: the background and room for the system bars. */
    public LinearLayout createRoot() {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(screenBackground());

        // targetSdk 35+ draws activities edge to edge, so keep the content out of the system bars.
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(
                    insets.getSystemWindowInsetLeft(),
                    insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),
                    insets.getSystemWindowInsetBottom()
            );
            return insets.consumeSystemWindowInsets();
        });
        return root;
    }

    public View createToolbar() {
        LinearLayout toolbar = new LinearLayout(activity);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setMinimumHeight(dp(56));
        toolbar.setPadding(dp(20), 0, dp(20), 0);

        ImageButton back = new ImageButton(activity);
        back.setImageResource(Utils.getResourceIdentifier(ResourceType.DRAWABLE, "ic_actions_back_primary"));
        // The arrow is SoundCloud's white one: in the light look it is tinted with the palette's ink.
        if (DesignTokens.isLight(activity)) back.setImageTintList(ColorStateList.valueOf(DesignTokens.ink(activity)));
        back.setBackground(ripple(pillRadius()));
        back.setPadding(dp(8), dp(8), dp(8), dp(8));
        back.setContentDescription(text("Назад", "Back"));
        back.setOnClickListener(v -> activity.onBackPressed());
        int size = dp(40);
        toolbar.addView(back, new LinearLayout.LayoutParams(size, size));

        return toolbar;
    }

    /** A thin gap that ends the card before it: the rows after it start a new card without a heading. */
    public View createGroupBreak() {
        View gap = new View(activity);
        gap.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));
        return gap;
    }

    /** The accent title of a group of rows; the page puts the rows after it into a card. */
    public View createSubHeading(String label) {
        return new GroupHeading(this, label);
    }

    /**
     * The top of a section screen: its icon in an accent tile, the title and a one-line description.
     *
     * @param iconKey See {@link SettingsIcons}.
     */
    public View createSectionHeader(String iconKey, String title, String summary) {
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(4), dp(20), dp(12));
        Drawable icon = search.isIndexing() ? null : SettingsIcons.icon(activity, iconKey);
        if (icon != null) {
            ImageView tile = new ImageView(activity);
            tile.setImageDrawable(icon);
            tile.setImageTintList(ColorStateList.valueOf(accent()));
            tile.setScaleType(ImageView.ScaleType.FIT_CENTER);
            tile.setPadding(dp(10), dp(10), dp(10), dp(10));
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(dp(14));
            shape.setColor(Colors.withAlpha(accent(), 0x2E));
            tile.setBackground(shape);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(44), dp(44));
            params.rightMargin = dp(14);
            header.addView(tile, params);
        }
        LinearLayout texts = createColumn();
        texts.addView(createText("H1.Primary", title));
        if (summary != null && !summary.isEmpty()) {
            TextView line = createText("Body.Secondary", summary);
            line.setPadding(0, dp(2), 0, 0);
            texts.addView(line);
        }
        header.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return header;
    }

    // endregion

    // region Look

    /** The accent colour of the theme. */
    public int accent() {
        return RiSoundTheme.palette(activity, "special");
    }

    /** The main ink: the palette's primary in the light look, SoundCloud's own primary otherwise. */
    public int ink() {
        return DesignTokens.ink(activity, themeColor("themeColorPrimary"));
    }

    /** The dimmer ink: the palette's secondary in the light look, SoundCloud's own secondary otherwise. */
    public int inkMuted() {
        return DesignTokens.inkMuted(activity, themeColor("themeColorSecondary"));
    }

    /** The colour of secondary text and icons. */
    public int secondary() {
        return RiSoundTheme.palette(activity, "secondary");
    }

    /** The colour of errors and of what deletes something. */
    int error() {
        int color = RiSoundTheme.palette(activity, "error");
        return color == 0 ? 0xFFE5484D : color;
    }

    /** The fill of a card: the colour of the search field, a little see-through over a wallpaper. */
    int cardFill() {
        return CardSurface.fill(activity);
    }

    /** The thin outline of a card: the accent at 14%, unless the cards follow the app's own look. */
    int cardStroke() {
        return CardSurface.stroke(activity);
    }

    /** The corner radius of a card in pixels. */
    public int cardRadius() {
        return RiSoundDialog.cardRadius(activity);
    }

    /** The colour of the lines between rows of a card. */
    int dividerColor() {
        return Colors.withAlpha(ink(), 0x1A);
    }

    /** The one divider of the settings: a hairline in the divider colour. */
    public View createDivider() {
        View divider = new View(activity);
        divider.setBackgroundColor(dividerColor());
        divider.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2)));
        return divider;
    }

    /** The corner of a panel nested in a card: max(12, R - 8), see {@link DesignTokens#nestedRadiusDp}. */
    public int nestedRadius() {
        return Math.max(dp(12), cardRadius() - dp(8));
    }

    /** The corner of anything shaped as a pill: only its height limits it. */
    float pillRadius() {
        return Dimens.dpExact(activity, DesignTokens.PILL_RADIUS_DP);
    }

    /** The tap feedback of a row or a button: the accent at 12%, cut to the shape it is drawn in. */
    public RippleDrawable ripple(float radiusPx) {
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(Colors.withAlpha(accent(), 0x1F)), null, mask);
    }

    /** Gives a text view one of SoundCloud's text styles by name; without the style it is just in the primary colour. */
    void style(TextView view, String styleName) {
        int style = Utils.getResourceIdentifier(ResourceType.STYLE, styleName);
        if (style != 0) {
            view.setTextAppearance(style);
            // SoundCloud's text styles carry the dark look's ink; the light look takes its ink from the palette.
            if (DesignTokens.isLight(activity)) {
                if (styleName.endsWith(".Secondary")) view.setTextColor(DesignTokens.inkMuted(activity));
                else if (styleName.endsWith(".Primary")) view.setTextColor(DesignTokens.ink(activity));
            }
        } else {
            view.setTextColor(ink());
        }
    }

    /** An empty vertical list of views. */
    public LinearLayout createColumn() {
        LinearLayout group = new LinearLayout(activity);
        group.setOrientation(LinearLayout.VERTICAL);
        return group;
    }

    public TextView createText(String styleName, String value) {
        TextView view = new TextView(activity);
        style(view, styleName);
        view.setText(value);
        return view;
    }

    public int themeColor(String attributeName) {
        return AppResources.themeColor(activity, Utils.getResourceIdentifier(ResourceType.ATTR, attributeName), 0);
    }

    public int themeAttribute(int attribute) {
        TypedValue value = new TypedValue();
        activity.getTheme().resolveAttribute(attribute, value, true);
        return value.resourceId;
    }

    public int dimen(String name) {
        int id = Utils.getResourceIdentifier(ResourceType.DIMEN, name);
        return id == 0 ? dp(16) : activity.getResources().getDimensionPixelSize(id);
    }

    public int dp(int value) {
        return Dimens.dp(activity, value);
    }

    /** A small line icon (an arrow, a tick) from points in a unit square. */
    public Drawable lineIcon(float[] points, int color) {
        Path path = new Path();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) path.lineTo(points[i], points[i + 1]);
        ShapeDrawable icon = new ShapeDrawable(
                new PathShape(path, 1, 1));
        Paint paint = icon.getPaint();
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(.09f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setAntiAlias(true);
        icon.setIntrinsicWidth(dp(24));
        icon.setIntrinsicHeight(dp(24));
        return icon;
    }

    /** Unfolds or folds a drop-down list: the height slides, the arrow turns, the rows appear one after another. */
    public void foldOptions(LinearLayout options, View chevron, boolean open) {
        if (options.getTag() instanceof Animator) ((Animator) options.getTag()).cancel();
        int width = ((View) options.getParent()).getWidth();
        options.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int full = options.getMeasuredHeight();
        int from = options.getVisibility() == View.VISIBLE ? options.getHeight() : 0;
        int to = open ? full : 0;
        ViewGroup.LayoutParams params = options.getLayoutParams();
        params.height = from;
        options.setLayoutParams(params);
        options.setVisibility(View.VISIBLE);

        ValueAnimator animator = ValueAnimator.ofInt(from, to);
        animator.setDuration(open ? 320 : 220);
        animator.setInterpolator(new DecelerateInterpolator(open ? 2f : 1.5f));
        animator.addUpdateListener(a -> {
            params.height = (int) a.getAnimatedValue();
            options.setLayoutParams(params);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                options.setTag(null);
                if (cancelled) return;
                if (!open) options.setVisibility(View.GONE);
                params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                options.setLayoutParams(params);
            }
        });
        options.setTag(animator);
        animator.start();
        if (chevron != null) {
            chevron.animate().rotation(open ? 180 : 0).setDuration(open ? 320 : 220)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }

        // The rows after the divider fade and slide in with a small step between them.
        for (int i = 0; i < options.getChildCount(); i++) {
            View row = options.getChildAt(i);
            // A hairline divider is not a row: it stays while the rows move.
            if (row.getLayoutParams() != null && row.getLayoutParams().height == 1) continue;
            row.animate().cancel();
            if (open) {
                row.setAlpha(0f);
                row.setTranslationY(-dp(10));
                row.animate().alpha(1f).translationY(0).setStartDelay(40L * i).setDuration(240)
                        .setInterpolator(new DecelerateInterpolator()).start();
            } else {
                row.animate().alpha(0f).setStartDelay(0).setDuration(150).start();
            }
        }
    }

    // endregion

    // region Rows

    public ActionRow createActionRow(String title, String description, View.OnClickListener listener) {
        return createActionRow(title, description, null, listener);
    }

    /** @param help A {@link HelpBadge} shown right after the title, or null. */
    public ActionRow createActionRow(String title, String description, View help, View.OnClickListener listener) {
        SettingText parts = SettingText.split(description);
        ActionRow row = new ActionRow(this, title, parts.summary, help);
        row.remember(description);
        row.setSearchEntry(recordForSearch(title, description));
        if (parts.details != null) row.details(parts.details);
        row.setOnClickListener(listener);
        return row;
    }

    /**
     * A row that picks one of several values of a long setting. The chosen value stands at the end of the row, the
     * explanation under the title.
     *
     * @param explanation Shown under the title, may be null.
     */
    public ActionRow createChoiceRow(String title, String explanation, String key, long defaultValue,
                              long[] values, String[] labels, Runnable onChange) {
        ActionRow[] row = new ActionRow[1];
        row[0] = createActionRow(title, explanation == null ? "" : explanation, v -> new RiSoundDialog(activity)
                .setTitle(title)
                .setSingleChoiceItems(labels, indexOf(values, Settings.getLong(key, defaultValue)), (dialog, which) -> {
                    Settings.putLong(key, values[which]);
                    row[0].value(choiceLabel(key, defaultValue, values, labels));
                    dialog.dismiss();
                    if (onChange != null) onChange.run();
                })
                .show());
        row[0].value(choiceLabel(key, defaultValue, values, labels));
        return row[0];
    }

    private static String choiceLabel(String key, long defaultValue, long[] values, String[] labels) {
        int index = indexOf(values, Settings.getLong(key, defaultValue));
        return index >= 0 ? labels[index] : String.valueOf(Settings.getLong(key, defaultValue));
    }

    private static int indexOf(long[] values, long value) {
        for (int i = 0; i < values.length; i++) if (values[i] == value) return i;
        return -1;
    }

    /** A toggle row showing {@code checked}; every change goes to the listener, nothing is stored here. */
    public ToggleRow createToggleRow(String title, String description, boolean checked,
                              CompoundButton.OnCheckedChangeListener listener) {
        SettingText parts = SettingText.split(description);
        ToggleRow row = new ToggleRow(this, title, parts.summary);
        row.remember(description);
        row.setSearchEntry(recordForSearch(title, description));
        if (parts.details != null) row.details(parts.details);
        // Every toggle row has the same view id in SoundCloud's layout, so after recreate() Android would restore one
        // saved state into all of them and fire their listeners: turning on "Theme animation" switched it straight
        // back off. The state always comes from the settings, so the switch keeps none of its own (see bind).
        CompoundButton toggle = createSwitch();
        row.addTrailing(toggle, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row.bind(toggle, checked, listener);
        return row;
    }

    /** A row bound to a setting: it shows the stored value and stores what the user chooses. */
    public ToggleRow createToggleRow(String title, String description, BoolSetting setting) {
        return createToggleRow(title, description, setting, (CompoundButton.OnCheckedChangeListener) null);
    }

    /** As above; {@code then} hears the change after it was stored. May be null. */
    public ToggleRow createToggleRow(String title, String description, BoolSetting setting,
                              CompoundButton.OnCheckedChangeListener then) {
        return createToggleRow(title, description, setting.get(), (button, checked) -> {
            setting.set(checked);
            if (then != null) then.onCheckedChanged(button, checked);
        });
    }

    /** A row bound to a setting that shows {@code group} while it is on; the group takes the state of the setting. */
    public ToggleRow createToggleRow(String title, String description, BoolSetting setting, View group) {
        return createToggleRow(title, description, setting, group, null);
    }

    /** As above; {@code then} hears the change after it was stored and the group followed. May be null. */
    public ToggleRow createToggleRow(String title, String description, BoolSetting setting, View group,
                              CompoundButton.OnCheckedChangeListener then) {
        group.setVisibility(setting.get() ? View.VISIBLE : View.GONE);
        return createToggleRow(title, description, setting, (button, checked) -> {
            revealGroup(group, checked);
            if (then != null) then.onCheckedChanged(button, checked);
        });
    }

    /**
     * Opens or folds the options of a feature with the same slide as a drop-down. Before the first layout (or for a
     * group that is not a plain column) there is nothing to slide, so it is shown or hidden at once.
     */
    private void revealGroup(View group, boolean open) {
        if (!(group instanceof LinearLayout) || !(group.getParent() instanceof View) ||
                ((View) group.getParent()).getWidth() <= 0) {
            group.setVisibility(open ? View.VISIBLE : View.GONE);
            // The rows may be left faded by an earlier fold that never reopened.
            if (open && group instanceof ViewGroup) {
                ViewGroup rows = (ViewGroup) group;
                for (int i = 0; i < rows.getChildCount(); i++) {
                    rows.getChildAt(i).setAlpha(1f);
                    rows.getChildAt(i).setTranslationY(0);
                }
            }
            return;
        }
        foldOptions((LinearLayout) group, null, open);
    }

    /** The options of a feature: indented rows that show only while the feature's switch is on. */
    public SubRows createSubRows() {
        return new SubRows(this);
    }

    /** Tonal surface container color for Material 3 Expressive. */
    int surfaceContainer() {
        int color = RiSoundTheme.palette(activity, "dialog");
        return color == 0 ? 0xFF2A2A2A : color;
    }

    /** M3ExpressiveSwitch: the settings always use RiSound's own control, never the platform's. */
    private CompoundButton createSwitch() {
        return new M3ExpressiveSwitch(activity, accent(), secondary(), surfaceContainer());
    }

    /** A compact row with a tick on the right, for picking several items of a list. */
    public ToggleRow createCheckRow(String title, boolean checked, CompoundButton.OnCheckedChangeListener listener) {
        ToggleRow row = new ToggleRow(this, title, "");
        row.setMinimumHeight(dp(48));
        row.setSearchEntry(recordForSearch(title, ""));
        CompoundButton box = new M3ExpressiveCheckBox(activity, accent(), secondary());
        row.addTrailing(box, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row.bind(box, checked, listener);
        return row;
    }

    /**
     * A row with a title, the value at its end and a slider in the accent under it; the description follows the
     * title. Every change of the value is told to {@code onChange}.
     *
     * @param label Writes the value shown at the end of the title line.
     * @param onRelease Told the value when the finger leaves the slider, or null.
     * @param set Gets (as its first item) a function that moves the slider and its value from outside, without telling
     *            {@code onChange}; or null.
     */
    public SettingRow createSliderRow(String title, String description, int max, int progress,
                               IntFunction<String> label, IntConsumer onChange,
                               IntConsumer onRelease, IntConsumer[] set) {
        SettingText parts = SettingText.split(description);
        SettingRow row = new SettingRow(this, title, parts.summary);
        row.remember(description);
        row.setSearchEntry(recordForSearch(title, description));
        if (parts.details != null) row.details(parts.details);
        int accent = accent();
        TextView value = row.plainValue(label.apply(progress));

        M3ExpressiveSlider slider = new M3ExpressiveSlider(activity, accent);
        slider.setParams(max, progress, label,
                newVal -> {
                    value.setText(label.apply(newVal));
                    onChange.accept(newVal);
                },
                onRelease);
        row.addBelow(slider);
        if (set != null) {
            set[0] = newValue -> {
                slider.setProgress(newValue);
                value.setText(label.apply(newValue));
            };
        }
        return row;
    }

    /** A button in the look of the dialogs' buttons: the main one filled with the accent. */
    public View createPillButton(String label, boolean main, View.OnClickListener listener) {
        int accent = RiSoundTheme.palette(activity, "special");
        TextView button = createText("H4.Primary", label);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(44));
        button.setPadding(dp(24), dp(10), dp(24), dp(10));
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(pillRadius());
        if (main) {
            shape.setColor(accent);
            button.setTextColor(Colors.contrast(accent));
            if (BoolSettings.MATERIAL_EXPRESSIVE.get()) {
                button.setElevation(dp(2));
            }
            button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), shape, null));
        } else {
            shape.setColor(Colors.withAlpha(accent, BoolSettings.MATERIAL_EXPRESSIVE.get() ? 0x24 : 0x1A));
            button.setTextColor(accent);
            if (BoolSettings.MATERIAL_EXPRESSIVE.get()) {
                shape.setStroke(dp(1), Colors.withAlpha(accent, 0x4D));
            }
            button.setBackground(new RippleDrawable(ColorStateList.valueOf(Colors.withAlpha(accent, 0x33)), shape, null));
        }
        button.setOnClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            if (listener != null) listener.onClick(v);
        });
        DesignTokens.press(button);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.leftMargin = dp(8);
        button.setLayoutParams(params);
        return button;
    }

    // endregion
}
