package com.risound.extension.system.shared.text;

import android.net.Uri;
import java.util.Locale;
import java.util.Set;

public final class CleanLinks {
    private CleanLinks() {
    }

    /**
     * Sanitizes a SoundCloud link by removing tracking parameters such as:
     * si, ref, utm_source, utm_medium, utm_campaign, utm_term, utm_content.
     */
    public static String cleanUrl(String url) {
        if (url == null || !url.contains("soundcloud.com")) return url;
        try {
            Uri uri = Uri.parse(url);
            if (!uri.isHierarchical()) return url;
            Set<String> queryNames = uri.getQueryParameterNames();
            if (queryNames == null || queryNames.isEmpty()) return url;

            Uri.Builder builder = uri.buildUpon().clearQuery();
            for (String param : queryNames) {
                if (param.equalsIgnoreCase("si")
                        || param.equalsIgnoreCase("ref")
                        || param.toLowerCase(Locale.ROOT).startsWith("utm_")
                        || param.equalsIgnoreCase("p")
                        || param.equalsIgnoreCase("c")) {
                    continue; // Skip tracking parameters
                }
                for (String val : uri.getQueryParameters(param)) {
                    builder.appendQueryParameter(param, val);
                }
            }
            return builder.build().toString();
        } catch (Throwable ignored) {
            return url;
        }
    }

    /**
     * Cleans text that may contain one or more links.
     */
    public static String cleanText(String text) {
        if (text == null || !text.contains("soundcloud.com")) return text;
        String[] words = text.split("\\s+");
        boolean modified = false;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String word = words[i];
            if (word.contains("soundcloud.com")) {
                String cleaned = cleanUrl(word);
                if (!cleaned.equals(word)) modified = true;
                sb.append(cleaned);
            } else {
                sb.append(word);
            }
            if (i < words.length - 1) sb.append(" ");
        }
        return modified ? sb.toString() : text;
    }
}
