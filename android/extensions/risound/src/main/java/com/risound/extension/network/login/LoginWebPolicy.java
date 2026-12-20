package com.risound.extension.network.login;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * Host allow-list for the WebView sign-in pages. Plain Java, no Android classes, so the JVM tests can cover
 * what a bare suffix check gets wrong: {@code evilvk.ru}, {@code evilyoutube.com}, {@code youtube.com.evil.com}.
 */
public final class LoginWebPolicy {
    /** Where the VK page may navigate, and where its session may be taken. */
    public static final String[] VK_DOMAINS = {"vk.ru", "vk.com"};
    /** Where the Google sign-in may navigate: Google's pages and YouTube's own. */
    public static final String[] YOUTUBE_DOMAINS = {"google.com", "youtube.com"};
    /** Where the YouTube session may be taken: its cookies live on youtube.com, not on Google's pages. */
    public static final String[] YOUTUBE_SESSION_DOMAINS = {"youtube.com"};
    /** Where the Yandex sign-in may navigate. */
    public static final String[] YANDEX_DOMAINS = {"yandex.ru", "yandex.com"};
    /** The only page that may hand over Yandex's token or error, carried in its fragment. */
    private static final String YANDEX_CALLBACK_HOST = "music.yandex.ru";

    private LoginWebPolicy() {
    }

    /**
     * @return True if the address is HTTPS and its host is one of the domains or a subdomain of one. The host
     *         and the domains are compared case-insensitively and by whole labels, so {@code evilvk.ru} and
     *         {@code vk.ru.evil.com} do not pass for {@code vk.ru}.
     */
    public static boolean isAllowed(String url, String... domains) {
        Address address = Address.parse(url);
        if (address == null || !"https".equals(address.scheme)) return false;
        for (String domain : domains) {
            String suffix = normalizeHost(domain);
            if (suffix.isEmpty()) continue;
            if (address.host.equals(suffix) || address.host.endsWith("." + suffix)) return true;
        }
        return false;
    }

    /** @return True only for the HTTPS page {@code music.yandex.ru}, the one Yandex sends the token to. */
    public static boolean isYandexCallback(String url) {
        Address address = Address.parse(url);
        return address != null && "https".equals(address.scheme)
                && YANDEX_CALLBACK_HOST.equals(address.host);
    }

    private static String normalizeHost(String host) {
        if (host == null) return "";
        host = host.toLowerCase(Locale.ROOT);
        while (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        return host;
    }

    private static final class Address {
        final String scheme;
        final String host;

        private Address(String scheme, String host) {
            this.scheme = scheme;
            this.host = host;
        }

        /** @return The lowercased scheme and host, or null if the address is missing or malformed. */
        static Address parse(String url) {
            if (url == null) return null;
            URI uri;
            try {
                uri = new URI(url);
            } catch (URISyntaxException ex) {
                return null;
            }
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null) return null;
            host = normalizeHost(host);
            if (!isHostName(host)) return null;
            return new Address(scheme.toLowerCase(Locale.ROOT), host);
        }

        /** Rejects empty labels, IP literals and anything that is not a plain DNS name. */
        private static boolean isHostName(String host) {
            if (host.isEmpty()) return false;
            for (String label : host.split("\\.", -1)) {
                if (label.isEmpty()) return false;
                for (int i = 0; i < label.length(); i++) {
                    char c = label.charAt(i);
                    boolean valid = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '-';
                    if (!valid) return false;
                }
            }
            return true;
        }
    }
}
