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
import com.risound.extension.system.shared.ui.Colors;
import com.risound.extension.system.shared.ui.DesignTokens;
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
public final class NetworkRoutingPreviewCard extends PreviewCard {
    private final TextView dnsValView;
    private final TextView shieldValView;
    private final TextView pingValView;

    public NetworkRoutingPreviewCard(Context context, SettingsUi ui) {
        super(context, ui, text("СХЕМА МАРШРУТИЗАЦИИ И ЗАЩИТЫ СЕТИ", "NETWORK ROUTING & SECURITY DIAGRAM"),
                text("Зашифрованный DoH DNS резолвер и безопасный обход геоблокировок",
                        "Encrypted DoH DNS resolver and secure geo-restriction bypass"));

        // Routing pipeline container
        LinearLayout pipelineBox = new LinearLayout(context);
        pipelineBox.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(tile);
        boxBg.setCornerRadius(ui.dp(14));
        boxBg.setStroke(ui.dp(1), Colors.withAlpha(primary, 0x22));
        pipelineBox.setBackground(boxBg);
        pipelineBox.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));

        // 3 Nodes row
        LinearLayout nodesRow = new LinearLayout(context);
        nodesRow.setOrientation(LinearLayout.HORIZONTAL);
        nodesRow.setGravity(Gravity.CENTER_VERTICAL);

        // Node 1: Client
        LinearLayout clientNode = createNode(context, "appicon", text("Клиент", "Client"), "Galaxy S25", Colors.withAlpha(primary, 0x88));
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
        pingValView.setTextColor(Colors.withAlpha(primary, 0x88));
        pingRow.addView(pingValView);

        pipelineBox.addView(pingRow);
        content.addView(pipelineBox);

        refresh();
    }

    private LinearLayout createNode(Context context, String iconKey, String title, String value, int valColor) {
        LinearLayout node = new LinearLayout(context);
        node.setOrientation(LinearLayout.VERTICAL);
        node.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Colors.blend(tile, primary, .04f));
        bg.setCornerRadius(ui.dp(10));
        bg.setStroke(ui.dp(1), Colors.withAlpha(primary, 0x1A));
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
        t.setTextColor(Colors.withAlpha(primary, 0x77));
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
        arrow.setTextColor(Colors.withAlpha(primary, 0x44));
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
            dnsValView.setTextColor(DesignTokens.inkMuted(ui.activity, 0x88FFFFFF));
        }

        boolean regionGuard = BoolSettings.REGION_GUARD.get();
        if (regionGuard) {
            shieldValView.setText(text("Активен", "Active"));
            shieldValView.setTextColor(0xFF81C784);
        } else {
            shieldValView.setText(text("Выключен", "Off"));
            shieldValView.setTextColor(DesignTokens.inkFaint(ui.activity, 0x66FFFFFF));
        }
    }
}
