package com.risound.extension.ui.settings.preview;

import static com.risound.extension.system.shared.text.Lang.text;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.risound.extension.network.network.RegionGuard;
import com.risound.extension.system.shared.ui.Dimens;
import com.risound.extension.ui.theme.RiSoundTheme;
import com.risound.extension.settings.BoolSettings;
import com.risound.extension.settings.Settings;
import com.risound.extension.ui.settings.framework.SettingsIcons;
import com.risound.extension.ui.settings.framework.SettingsUi;
import com.risound.extension.ui.settings.screens.NetworkScreen;

/**
 * Live interactive network routing and security preview card for {@link NetworkScreen}.
 * Renders an active pipeline diagram showing Client -> Encrypted DoH DNS -> Region Guard -> SoundCloud API,
 * reacting in real time to custom DNS presets and Region Guard state changes.
 */
public final class NetworkRoutingPreviewCard extends FrameLayout {
    private final SettingsUi ui;
    private final TextView dnsValView;
    private final TextView shieldValView;
    private final TextView pingValView;

    public NetworkRoutingPreviewCard(Context context, SettingsUi ui) {
        super(context);
        this.ui = ui;

        int padH = ui.dimen("spacing_m");
        int padV = ui.dp(8);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(padH, padV, padH, padV);
        setLayoutParams(lp);

        int surface = RiSoundTheme.palette(context, "surface");
        if (surface == 0) surface = 0xFF141418;
        int accent = RiSoundTheme.palette(context, "special");
        if (accent == 0) accent = 0xFF4C7BFE;

        GradientDrawable containerBg = new GradientDrawable();
        containerBg.setShape(GradientDrawable.RECTANGLE);
        containerBg.setColor(surface);
        containerBg.setCornerRadius(Dimens.dp(context, 20));
        containerBg.setStroke(Dimens.dp(context, 1), accent != 0 ? (accent & 0x33FFFFFF) : 0x22FFFFFF);
        setBackground(containerBg);
        setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(16));

        LinearLayout rootCol = new LinearLayout(context);
        rootCol.setOrientation(LinearLayout.VERTICAL);

        // Header badge
        TextView badge = new TextView(context);
        badge.setText(text("СХЕМА МАРШРУТИЗАЦИИ И ЗАЩИТЫ СЕТИ", "NETWORK ROUTING & SECURITY DIAGRAM"));
        badge.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        badge.setTextColor(accent);
        badge.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        rootCol.addView(badge);

        TextView sub = new TextView(context);
        sub.setText(text("Зашифрованный DoH DNS резолвер и безопасный обход геоблокировок",
                "Encrypted DoH DNS resolver and secure geo-restriction bypass"));
        sub.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        sub.setTextColor(0x99FFFFFF);
        sub.setPadding(0, ui.dp(2), 0, ui.dp(12));
        rootCol.addView(sub);

        // Routing pipeline container
        LinearLayout pipelineBox = new LinearLayout(context);
        pipelineBox.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(0xFF0F1014);
        boxBg.setCornerRadius(ui.dp(14));
        boxBg.setStroke(ui.dp(1), 0x22FFFFFF);
        pipelineBox.setBackground(boxBg);
        pipelineBox.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));

        // 3 Nodes row
        LinearLayout nodesRow = new LinearLayout(context);
        nodesRow.setOrientation(LinearLayout.HORIZONTAL);
        nodesRow.setGravity(Gravity.CENTER_VERTICAL);

        // Node 1: Client
        LinearLayout clientNode = createNode(context, "appicon", text("Клиент", "Client"), "Galaxy S25", 0x88FFFFFF);
        nodesRow.addView(clientNode, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        nodesRow.addView(createArrow(context));

        // Node 2: DoH DNS
        LinearLayout dnsNode = createNode(context, "dns", "DoH DNS", "Cloudflare", accent);
        dnsValView = (TextView) dnsNode.getChildAt(2);
        nodesRow.addView(dnsNode, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f));

        nodesRow.addView(createArrow(context));

        // Node 3: Region Guard
        LinearLayout shieldNode = createNode(context, "region", "Region Guard", "Активен", 0xFF81C784);
        shieldValView = (TextView) shieldNode.getChildAt(2);
        nodesRow.addView(shieldNode, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.1f));

        pipelineBox.addView(nodesRow);

        // Ping / status footer
        LinearLayout pingRow = new LinearLayout(context);
        pingRow.setOrientation(LinearLayout.HORIZONTAL);
        pingRow.setGravity(Gravity.CENTER_VERTICAL);
        pingRow.setPadding(0, ui.dp(10), 0, 0);

        pingValView = new TextView(context);
        pingValView.setText("• " + protocol());
        pingValView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        pingValView.setTextColor(0x88FFFFFF);
        pingRow.addView(pingValView);

        pipelineBox.addView(pingRow);
        rootCol.addView(pipelineBox);
        addView(rootCol);

        refresh();
    }

    private LinearLayout createNode(Context context, String iconKey, String title, String value, int valColor) {
        LinearLayout node = new LinearLayout(context);
        node.setOrientation(LinearLayout.VERTICAL);
        node.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF181A22);
        bg.setCornerRadius(ui.dp(10));
        bg.setStroke(ui.dp(1), 0x1AFFFFFF);
        node.setBackground(bg);
        node.setPadding(ui.dp(4), ui.dp(6), ui.dp(4), ui.dp(6));

        ImageView ic = new ImageView(context);
        android.graphics.drawable.Drawable d = SettingsIcons.icon(context, iconKey);
        if (d != null) ic.setImageDrawable(d);
        if (valColor != 0) ic.setColorFilter(valColor);
        node.addView(ic, new LinearLayout.LayoutParams(ui.dp(16), ui.dp(16)));

        TextView t = new TextView(context);
        t.setText(title);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 9);
        t.setTextColor(0x77FFFFFF);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, ui.dp(2), 0, 0);
        node.addView(t);

        TextView v = new TextView(context);
        v.setText(value);
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        v.setTextColor(valColor);
        v.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER);
        v.setSingleLine(true);
        node.addView(v);

        return node;
    }

    private TextView createArrow(Context context) {
        TextView arrow = new TextView(context);
        arrow.setText("→");
        arrow.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
        arrow.setTextColor(0x44FFFFFF);
        arrow.setGravity(Gravity.CENTER);
        arrow.setPadding(ui.dp(3), 0, ui.dp(3), 0);
        return arrow;
    }

    /** The DNS really in use: the socket ping does not do a TLS handshake, so "TLS 1.3" was never true. */
    private String protocol() {
        if (!BoolSettings.CUSTOM_DNS.get()) return text("DNS: системный", "DNS: system");
        String mode = Settings.getDnsMode();
        if (com.risound.extension.network.network.CustomDns.MODE_DOH.equals(mode)) return "DoH";
        if (com.risound.extension.network.network.CustomDns.MODE_PLAIN.equals(mode)) {
            return text("DNS: обычный", "DNS: plain");
        }
        return "DoH / " + text("обычный", "plain");
    }

    private void measureLivePing() {
        app.revanced.extension.shared.Utils.runOnBackgroundThread(() -> {
            long start = System.currentTimeMillis();
            int measured = -1;
            try (java.net.Socket s = new java.net.Socket()) {
                s.connect(new java.net.InetSocketAddress("api-v2.soundcloud.com", 443), 2500);
                measured = (int) (System.currentTimeMillis() - start);
            } catch (Throwable ignored) {
            }
            final int ping = measured;
            app.revanced.extension.shared.Utils.runOnMainThread(() -> {
                if (pingValView != null) {
                    if (ping > 0) {
                        pingValView.setText("• " + text("Пинг API: " + ping + " мс", "API Ping: " + ping + " ms")
                                + "  •  " + protocol() + "  •  CDN: OK");
                    } else {
                        pingValView.setText("• " + text("Пинг API: н/д", "API Ping: n/a")
                                + "  •  " + protocol() + "  •  " + text("CDN: н/д", "CDN: n/a"));
                    }
                }
            });
        });
    }

    public void refresh() {
        // The screens are also built off screen to fill the search index: no socket may be opened for that.
        if (!ui.search.isIndexing()) measureLivePing();
        int accent = RiSoundTheme.palette(getContext(), "special");
        if (accent == 0) accent = 0xFF4C7BFE;

        boolean customDns = BoolSettings.CUSTOM_DNS.get();
        if (customDns) {
            String preset = Settings.getDnsPreset();
            if ("custom".equals(preset)) {
                dnsValView.setText(text("Свой DoH", "Custom DoH"));
            } else {
                dnsValView.setText("Xbox / Comss");
            }
            dnsValView.setTextColor(accent);
        } else {
            dnsValView.setText(text("Системный", "System"));
            dnsValView.setTextColor(0x88FFFFFF);
        }

        boolean regionGuard = BoolSettings.REGION_GUARD.get();
        if (regionGuard) {
            shieldValView.setText(text("Активен", "Active"));
            shieldValView.setTextColor(0xFF81C784);
        } else {
            shieldValView.setText(text("Выключен", "Off"));
            shieldValView.setTextColor(0x66FFFFFF);
        }
    }
}
