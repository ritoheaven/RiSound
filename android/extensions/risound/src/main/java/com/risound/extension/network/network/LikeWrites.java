package com.risound.extension.network.network;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.system.debug.SecretRedactor;
import com.risound.extension.system.shared.text.Lang;
import com.risound.extension.system.shared.ui.Toasts;

/**
 * The answers of the server to the likes the app sends ({@code /likes/tracks/create} and its three siblings).
 * <p>
 * SoundCloud writes a like to its own database first and sends it to the server after; when the server refuses, the
 * app quietly takes the heart back a moment later and says nothing, so a phone whose likes "disappear" looks the same
 * as one with a bug in the mod. Here every such answer goes to the log (code, and for a refusal the first words of
 * the body), and a refusal also shows one short toast, so the user sees at once that the server, not the phone, said no.
 * <p>
 * Only the answers of likes written to the server are looked at; reading likes and every other request pass untouched.
 */
final class LikeWrites {
    /** The most characters of the server's body that go to the log. */
    static final int BODY_LOG_CHARS = 300;
    /** The refusal toast is not repeated within this time: a burst of likes would cover the screen. */
    private static final long TOAST_GAP_MS = 15_000;
    private static final AtomicLong lastToast = new AtomicLong();

    private LikeWrites() {
    }

    /** True for a request that likes or un-likes a track or a playlist on the server. */
    static boolean isLikeWrite(String host, String path, String method) {
        if (host == null || path == null || method == null) return false;
        if (!host.equals("soundcloud.com") && !host.endsWith(".soundcloud.com")) return false;
        if (method.equals("GET") || method.equals("HEAD")) return false;
        return path.equals("/likes/tracks/create") || path.equals("/likes/tracks/delete")
                || path.equals("/likes/playlists/create") || path.equals("/likes/playlists/delete");
    }

    /** True when the server turned the request down, as opposed to not answering it (5xx) or accepting it. */
    static boolean isRefusal(int code) {
        return code >= 400 && code < 500;
    }

    /** The line of the log: what was asked, what the server said, with any secret in the body hidden. */
    static String logLine(String path, int code, String body) {
        String text = body == null ? "" : SecretRedactor.redact(body.replaceAll("\\s+", " ").trim());
        if (text.length() > BODY_LOG_CHARS) text = text.substring(0, BODY_LOG_CHARS) + "…";
        return "Like request " + path + " answered " + code + (isRefusal(code) && !text.isEmpty() ? ": " + text : "");
    }

    /** The toast for a refusal. */
    static String toast(int code, boolean russian) {
        if (code == 429) {
            return russian
                    ? "RiSound: SoundCloud не принял лайк (429): слишком много запросов. Лайк не сохранится, подождите."
                    : "RiSound: SoundCloud did not take the like (429): too many requests. It will not be kept, wait a while.";
        }
        if (code == 401 || code == 403) {
            return russian
                    ? "RiSound: SoundCloud не принял лайк (" + code + "): аккаунт или сеть (VPN) закрыты для лайков. Лайк не сохранится."
                    : "RiSound: SoundCloud did not take the like (" + code + "): the account or the network (VPN) is shut out of likes. It will not be kept.";
        }
        return russian
                ? "RiSound: SoundCloud не принял лайк (код " + code + "). Лайк не сохранится."
                : "RiSound: SoundCloud did not take the like (code " + code + "). It will not be kept.";
    }

    /**
     * Looks at the answer to a request that was sent and, when it is a like written to the server, logs it. Never
     * throws: a failure here must not touch the answer the app gets.
     *
     * @param request  The {@code okhttp3.Request}.
     * @param response The {@code okhttp3.Response} the server gave; it is left unread.
     */
    static void watch(String host, String path, Object request, Object response) {
        try {
            String method = requestMethod(request);
            if (!isLikeWrite(host, path, method)) return;
            int code = NetworkPatch.findField(response.getClass(), int.class, "code").getInt(response);
            String body = isRefusal(code) ? peek(response) : null;
            Logger.printInfo(() -> logLine(path, code, body));
            // 429 and 403 are the limit of likes (or a closed account): a notice of its own says it, not a toast, and
            // every like path is paused for a while.
            if (code == 429 || code == 403) com.risound.extension.download.local.likes.LikeLimit.onRefused();
            else if (isRefusal(code)) showToast(code);
            else if (code >= 200 && code < 300) com.risound.extension.download.local.likes.LikeLimit.onAccepted();
        } catch (Exception | LinkageError ex) {
            Logger.printException(() -> "Could not log the answer to a like", ex);
        }
    }

    /**
     * Whether a like about to go out must be held: the server refused likes and the pause has not passed, so another
     * one would only cost the account. Only likes are held; un-liking a track is always let through.
     */
    static boolean mustHold(String host, String path, Object request) {
        try {
            if (host == null || path == null || request == null) return false;
            if (!host.equals("soundcloud.com") && !host.endsWith(".soundcloud.com")) return false;
            if (!path.equals("/likes/tracks/create") && !path.equals("/likes/playlists/create")) return false;
            if (!isLikeWrite(host, path, requestMethod(request))) return false;
            if (!com.risound.extension.download.local.likes.LikeLimit.tryAcquire()) {
                showPaused();
                return true;
            }
            // The daily queue sends its tracks one at a time: their other writes wait, so the 24-hour window is not
            // passed by the app retrying them (or by a second toggle of the same track) behind the queue's back.
            if (!path.equals("/likes/tracks/create")) return false;
            return holdsTrackLike(trackIds(requestText(request)),
                    com.risound.extension.download.local.likes.DailyLikeQueue::isPendingTrackId,
                    com.risound.extension.download.local.likes.DailyLikeQueue::tryAllowSending);
        } catch (Exception | LinkageError ex) {
            // Cannot tell: the request goes as it would have without the hold.
            return false;
        }
    }

    /**
     * Whether a like written to the server for these track ids is held: one of a track that waits in the daily queue,
     * unless it is the one the queue is sending now (its request may go, once).
     */
    static boolean holdsTrackLike(List<String> ids, Predicate<String> pending, Predicate<String> sending) {
        for (String id : ids) if (sending.test(id)) return false;
        for (String id : ids) if (pending.test(id)) return true;
        return false;
    }

    /** The numbers of a request text: the track id is among them, in a form body, a JSON body or the URL. */
    static List<String> trackIds(String text) {
        List<String> ids = new ArrayList<>();
        if (text == null) return ids;
        Matcher numbers = Pattern.compile("\\d+").matcher(text);
        while (numbers.find()) ids.add(numbers.group());
        return ids;
    }

    private static final Object LOOK_LOCK = new Object();
    private static volatile Method urlMethod;
    private static volatile Field urlField;
    private static volatile Field bodyField;
    private static volatile Method writeTo;
    private static volatile Constructor<?> bufferConstructor;
    private static volatile boolean looked;
    private static volatile boolean lookFailed;

    /** The URL and body of a request, for its track id; empty when they cannot be read (the request goes as before). */
    private static String requestText(Object request) {
        try {
            look(request.getClass().getClassLoader());
            if (lookFailed) return "";
            StringBuilder text = new StringBuilder();
            if (urlMethod != null) text.append(urlMethod.invoke(request));
            else if (urlField != null) text.append(urlField.get(request));
            Object body = bodyField.get(request);
            if (body != null) {
                Object buffer = bufferConstructor.newInstance();
                writeTo.invoke(body, buffer);
                text.append(' ').append(buffer);
            }
            return text.toString();
        } catch (Exception | LinkageError ex) {
            return "";
        }
    }

    /** Finds how to read a request once, by structure: the names of OkHttp's members may be obfuscated. */
    private static void look(ClassLoader loader) {
        if (looked || lookFailed) return;
        synchronized (LOOK_LOCK) {
            if (looked || lookFailed) return;
            try {
                Class<?> requestClass = Class.forName("okhttp3.Request", false, loader);
                Class<?> urlClass = Class.forName("okhttp3.HttpUrl", false, loader);
                try {
                    urlMethod = NetworkPatch.findMethod(requestClass, 0, null, urlClass);
                } catch (NoSuchMethodException ex) {
                    urlField = NetworkPatch.findField(requestClass, urlClass, "url");
                }
                Class<?> bodyClass = Class.forName("okhttp3.RequestBody", false, loader);
                bodyField = NetworkPatch.findField(requestClass, bodyClass, "body");
                // writeTo's sink type is not named here: the one void method of a body with one parameter is it.
                for (Method method : bodyClass.getDeclaredMethods()) {
                    if (method.getParameterCount() == 1 && method.getReturnType() == void.class) {
                        method.setAccessible(true);
                        writeTo = method;
                        break;
                    }
                }
                if (writeTo == null) throw new NoSuchMethodException("RequestBody.writeTo");
                Class<?> bufferClass = Class.forName("okio.Buffer", false, loader);
                bufferConstructor = bufferClass.getConstructor();
                looked = true;
            } catch (Exception ex) {
                lookFailed = true;
                Logger.printInfo(() -> "Like request: the request cannot be read, the daily queue cannot hold it: " + ex);
            }
        }
    }

    /** A like written to the server that got no answer at all (no network, a cut connection): the log says so. */
    static void failed(String host, String path, Object request, Exception error) {
        try {
            String method = requestMethod(request);
            if (isLikeWrite(host, path, method)) Logger.printInfo(() -> "Like request " + path + " got no answer: " + error);
        } catch (Exception | LinkageError ex) {
            Logger.printException(() -> "Could not log the failure of a like", ex);
        }
    }

    /**
     * The request's HTTP method. The accessor name is obfuscated in SoundCloud's builds and a String-returning
     * method search would also catch {@code toString()}; the method name is the request's only String field.
     */
    private static String requestMethod(Object request) throws Exception {
        Class<?> requestClass = Class.forName("okhttp3.Request", false, request.getClass().getClassLoader());
        return (String) NetworkPatch.findField(requestClass, String.class, "method").get(request);
    }

    /** The first bytes of the body without taking them from the app ({@code Response.peekBody}). */
    private static String peek(Object response) {
        try {
            Method peekBody = NetworkPatch.findMethod(response.getClass(), 1, long.class, null, null, "peekBody");
            Object body = peekBody.invoke(response, 2048L);
            return (String) NetworkPatch.findMethod(body.getClass(), 0, null, null, String.class, "string").invoke(body);
        } catch (Exception ex) {
            return null;
        }
    }

    private static void showToast(int code) {
        if (!dueToast()) return;
        if (Utils.getContext() == null) return;
        Toasts.showLongOnMainThread(Utils.getContext(), toast(code, Lang.russian()));
    }

    /** One short word that the likes are paused, at most once in {@link #TOAST_GAP_MS}. */
    private static void showPaused() {
        if (!dueToast()) return;
        if (Utils.getContext() == null) return;
        Toasts.showLongOnMainThread(Utils.getContext(), Lang.text(
                "RiSound: лайки на паузе после отказа SoundCloud, попробуйте позже.",
                "RiSound: likes are paused after SoundCloud refused them, try later."));
    }

    /** Whether a toast may be shown now; it is then taken for this moment. */
    private static boolean dueToast() {
        long now = System.currentTimeMillis();
        long before = lastToast.get();
        return now - before >= TOAST_GAP_MS && lastToast.compareAndSet(before, now);
    }
}
