package com.risound.extension.network.network;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.InetAddress;
import java.net.ProxySelector;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.List;

import app.revanced.extension.shared.Logger;
import com.risound.extension.system.power.PowerSavingPatch;
import com.risound.extension.settings.Settings;

/**
 * Entry point injected into {@code OkHttpClient.Builder.build()}, so it reaches every OkHttp client
 * of SoundCloud: API, streaming, images and downloads.
 * <p>
 * It adds the developer option that slows down every request, to reproduce a poor connection on a
 * fast network, the region guard, the custom DNS, and one shared download per cover ({@link SharedArtwork}).
 */
@SuppressWarnings("unused")
public final class NetworkPatch {
    private static final String INTERCEPTOR_NAME = "RiSoundNetworkInterceptor";
    private static final String DNS_NAME = "RiSoundDns";

    private NetworkPatch() {
    }

    /**
     * Wraps the resolver of the client. The custom server is checked on every lookup, so the option
     * applies without a restart; while it is off, or fails, the original resolver answers.
     */
    private static void installDns(Object builder, ClassLoader loader) throws Exception {
        Class<?> dnsClass = Class.forName("okhttp3.Dns", false, loader);
        Object original = findField(builder.getClass(), dnsClass, "dns").get(builder);
        if (ReflectiveProxy.isNamed(original, DNS_NAME)) return;
        Object fallback = original != null ? original : findField(dnsClass, dnsClass, "SYSTEM").get(null);

        Object dns = ReflectiveProxy.create(loader, dnsClass, DNS_NAME, (method, args) -> {
            List<InetAddress> custom = CustomDns.lookup((String) args[0]);
            if (custom != null) return custom;
            try {
                return method.invoke(fallback, args);
            } catch (InvocationTargetException ex) {
                Throwable cause = ex.getCause();
                // The obfuscated Dns declares no throws UnknownHostException, so through the proxy it would
                // arrive as UndeclaredThrowableException and kill OkHttp's thread. An empty list makes
                // OkHttp raise its own UnknownHostException where it expects one.
                if (cause instanceof UnknownHostException) return Collections.emptyList();
                throw cause;
            }
        });
        findField(builder.getClass(), dnsClass, "dns").set(builder, dns);
    }

    /**
     * Wraps the proxy selector of the client, so a broken system proxy (host with port 0, #195) cannot send
     * every request to {@code 127.0.0.1:443}. See {@link SanitizingProxySelector}.
     */
    private static void installProxySelector(Object builder) throws Exception {
        Field proxyField = null;
        for (Field field : builder.getClass().getDeclaredFields()) {
            if (field.getType() == ProxySelector.class && !Modifier.isStatic(field.getModifiers())) {
                field.setAccessible(true);
                proxyField = field;
                break;
            }
        }
        if (proxyField == null) throw new NoSuchFieldException("OkHttpClient.Builder.proxySelector");
        ProxySelector current = (ProxySelector) proxyField.get(builder);
        // A fresh Builder leaves the field null, and OkHttp itself would then fall back to the system
        // selector: wrap that one instead of turning every request into a direct one.
        if (current == null) current = ProxySelector.getDefault();
        if (current instanceof SanitizingProxySelector) return;
        proxyField.set(builder, new SanitizingProxySelector(
                current, SanitizingProxySelector::systemProxyFromProperties,
                message -> Logger.printInfo(() -> message)));
    }

    /**
     * Injection point: the start of the app. Also protects {@code HttpURLConnection}, which does not go
     * through OkHttp (the update check), from the same broken system proxy.
     */
    public static void onApplicationCreate() {
        SanitizingProxySelector.installDefault(message -> Logger.printInfo(() -> message));
    }

    /**
     * A method of an OkHttp class by shape, not by name: SoundCloud's build obfuscates OkHttp (no {@code dns()},
     * {@code interceptors()} or {@code addInterceptor()} names left), but the parameter and return types stay.
     */
    public static Method findMethod(Class<?> owner, int params, Class<?> paramType, Class<?> returnType) throws Exception {
        return findMethod(owner, params, paramType, null, returnType, null);
    }

    /**
     * The method of the given shape ({@code params} parameters of types {@code p1}/{@code p2}, this return type),
     * preferring {@code preferredName} when the build kept the name. SoundCloud's 2026.12 builds obfuscate OkHttp.
     */
    public static Method findMethod(Class<?> owner, int params, Class<?> p1, Class<?> p2, Class<?> returnType, String preferredName)
            throws Exception {
        Method first = null;
        for (Method method : owner.getDeclaredMethods()) {
            if (method.getParameterCount() != params) continue;
            if (params >= 1 && method.getParameterTypes()[0] != p1) continue;
            if (params >= 2 && method.getParameterTypes()[1] != p2) continue;
            if (returnType != null && method.getReturnType() != returnType) continue;
            if (preferredName != null && preferredName.equals(method.getName())) {
                method.setAccessible(true);
                return method;
            }
            if (first == null) first = method;
        }
        if (first != null) {
            first.setAccessible(true);
            return first;
        }
        throw new NoSuchMethodException(owner.getName() + " (" + params + " params)");
    }

    /** The field of the given type, preferring {@code preferredName} when the build kept the name. */
    public static Field findField(Class<?> owner, Class<?> type, String preferredName) throws Exception {
        Field first = null;
        for (Field field : owner.getDeclaredFields()) {
            if (field.getType() != type) continue;
            if (preferredName != null && preferredName.equals(field.getName())) {
                field.setAccessible(true);
                return field;
            }
            if (first == null) first = field;
        }
        if (first != null) {
            first.setAccessible(true);
            return first;
        }
        throw new NoSuchFieldException(owner.getName());
    }

    /** The exception an OkHttp interceptor may throw: IOException and unchecked ones as they are, others wrapped. */
    private static Throwable unwrap(Throwable ex) {
        while (ex instanceof InvocationTargetException && ex.getCause() != null) ex = ex.getCause();
        if (ex instanceof IOException || ex instanceof RuntimeException || ex instanceof Error) return ex;
        return new IOException(ex);
    }

    public static void onBuild(Object builder) {
        try {
            ClassLoader loader = builder.getClass().getClassLoader();
            Class<?> interceptorClass = Class.forName("okhttp3.Interceptor", false, loader);

            // Builders copied with newBuilder() already carry the interceptor; do not stack delays.
            // SoundCloud's build obfuscates OkHttp, so scan the builder's interceptor lists by field type.
            for (Field field : builder.getClass().getDeclaredFields()) {
                if (!List.class.isAssignableFrom(field.getType())) continue;
                field.setAccessible(true);
                Object value = field.get(builder);
                if (!(value instanceof List)) continue;
                for (Object existing : (List<?>) value) {
                    if (ReflectiveProxy.isNamed(existing, INTERCEPTOR_NAME)) return;
                }
            }

            RequestGate gate = new RequestGate(loader);
            Object interceptor = ReflectiveProxy.create(loader, interceptorClass, INTERCEPTOR_NAME,
                    (method, args) -> gate.intercept(args[0]));
            findMethod(builder.getClass(), 1, interceptorClass, null).invoke(builder, interceptor);
            installDns(builder, loader);
            installProxySelector(builder);
        } catch (Exception ex) {
            Logger.printException(() -> "Could not configure OkHttp client", ex);
        }
    }

    /**
     * What happens to each request on its way out, in this order: the developer delay, then for covers the region
     * guard, the shared download and the kept copy when there is no network, for the rest the region guard and the
     * power saving block of background reports.
     */
    private static final class RequestGate {
        // Looked up once per client: the interceptor runs for every request, reflection lookups there cost battery.
        private final Method requestMethod;
        private final Method proceedMethod;
        private final Method urlMethod;
        private final Field urlField;

        RequestGate(ClassLoader loader) throws Exception {
            Class<?> chainClass = Class.forName("okhttp3.Interceptor$Chain", false, loader);
            Class<?> requestClass = Class.forName("okhttp3.Request", false, loader);
            Class<?> responseClass = Class.forName("okhttp3.Response", false, loader);
            Class<?> urlClass = Class.forName("okhttp3.HttpUrl", false, loader);
            // By shape, not by name: the build obfuscates these (request/proceed/url are renamed).
            requestMethod = findMethod(chainClass, 0, null, requestClass);
            proceedMethod = findMethod(chainClass, 1, requestClass, responseClass);
            Method urlAccessor = null;
            Field urlHolder = null;
            try {
                urlAccessor = findMethod(requestClass, 0, null, urlClass);
            } catch (NoSuchMethodException ignored) {
                // This build has no url() accessor: the HttpUrl is a plain field of Request. Take it by type.
                for (Field field : requestClass.getDeclaredFields()) {
                    if (field.getType() == urlClass) {
                        field.setAccessible(true);
                        urlHolder = field;
                        break;
                    }
                }
                if (urlHolder == null) throw new NoSuchMethodException("okhttp3.Request url");
            }
            urlMethod = urlAccessor;
            urlField = urlHolder;
        }

        /**
         * A synthetic empty 503 answer for a request that cannot go out (blocked, or no route to the server):
         * the obfuscated Interceptor declares no {@code throws IOException}, so an IOException thrown through the
         * proxy would arrive wrapped as UndeclaredThrowableException and kill OkHttp's Dispatcher thread.
         */
        private Object blockedResponse(Object request) throws Throwable {
            ClassLoader loader = request.getClass().getClassLoader();
            Class<?> requestClass = Class.forName("okhttp3.Request", false, loader);
            Class<?> responseClass = Class.forName("okhttp3.Response", false, loader);
            Class<?> builderClass = Class.forName("okhttp3.Response$Builder", false, loader);
            Class<?> protocolClass = Class.forName("okhttp3.Protocol", false, loader);
            Class<?> bodyClass = Class.forName("okhttp3.ResponseBody", false, loader);
            Class<?> mediaTypeClass = Class.forName("okhttp3.MediaType", false, loader);
            Class<?> companionClass = Class.forName("okhttp3.MediaType$Companion", false, loader);
            Object mediaType = findMethod(companionClass, 1, String.class, null, mediaTypeClass, "parse")
                    .invoke(null, "text/plain");
            Object body;
            try {
                body = findMethod(bodyClass, 2, byte[].class, mediaTypeClass, null, "create")
                        .invoke(null, new byte[0], mediaType);
            } catch (NoSuchMethodException ex) {
                body = findMethod(bodyClass, 2, mediaTypeClass, byte[].class, null, "create")
                        .invoke(null, mediaType, new byte[0]);
            }
            Object builder = builderClass.getConstructor().newInstance();
            findField(builderClass, requestClass, "request").set(builder, request);
            findField(builderClass, protocolClass, "protocol")
                    .set(builder, findField(protocolClass, protocolClass, "HTTP_1_1").get(null));
            findField(builderClass, int.class, "code").setInt(builder, 503);
            findField(builderClass, String.class, "message").set(builder, "RiSound blocked");
            findField(builderClass, bodyClass, "body").set(builder, body);
            return findMethod(builderClass, 0, null, null, responseClass, "build").invoke(builder);
        }

        /** @param chain The {@code okhttp3.Interceptor.Chain}. @return The {@code okhttp3.Response}. */
        Object intercept(Object chain) throws Throwable {
            // OkHttp's Interceptor may only throw IOException. Any other checked exception, such as the wrapper
            // reflection puts around a cancelled download, became UndeclaredThrowableException on OkHttp's thread
            // and closed the app (a cover cancelled while a track was downloaded or a list was scrolled).
            Object request = null;
            try {
                request = requestMethod.invoke(chain);
                final Object proceedRequest = request;
                delay(request);

                Object url = urlField != null ? urlField.get(request) : urlMethod.invoke(request);
                String host = hostOf(url.toString());
                String path = pathOf(url.toString());
                SharedArtwork.Call call = () -> {
                    try {
                        return proceedMethod.invoke(chain, proceedRequest);
                    } catch (InvocationTargetException ex) {
                        // Rethrow the original IOException, OkHttp handles it.
                        throw ex.getCause();
                    }
                };
                if (SharedArtwork.applies(host, path)) {
                    try {
                        RegionGuard.throwIfBlocked(host);
                        return SharedArtwork.load(url.toString(), path, request, call);
                    } catch (IOException ex) {
                        // No network, or SoundCloud switched off: a cover kept from an earlier download.
                        Object kept = OfflineArtwork.answer(path, request);
                        if (kept != null) return kept;
                        throw ex;
                    }
                }

                RegionGuard.throwIfBlocked(host);
                if (PowerSavingPatch.isBackgroundReportBlocked(host, path)) {
                    throw new IOException("RiSound: background report blocked to save power");
                }
                // The server refused likes: the like is not sent until the pause passes, so the account is not
                // charged for one that would not be kept.
                if (LikeWrites.mustHold(host, path, request)) {
                    Logger.printInfo(() -> "Like request held: likes are paused");
                    return blockedResponse(request);
                }
                Object response;
                try {
                    response = call.proceed();
                } catch (IOException ex) {
                    LikeWrites.failed(host, path, request, ex);
                    throw ex;
                }
                LikeWrites.watch(host, path, request, response);
                return response;
            } catch (InvocationTargetException ex) {
                Throwable cause = unwrap(ex.getCause());
                if (cause instanceof IOException && request != null) return blockedResponse(request);
                throw cause;
            } catch (IOException ex) {
                // Through the proxy this would become UndeclaredThrowableException and kill the Dispatcher thread.
                if (request != null) return blockedResponse(request);
                throw ex;
            } catch (RuntimeException | Error ex) {
                throw ex;
            } catch (Throwable ex) {
                throw unwrap(ex);
            }
        }

        /** The host of a URL text: the authority without userinfo and port (an IPv6 literal keeps its brackets). */
        private static String hostOf(String url) {
            String authority = authorityOf(url);
            int at = authority.lastIndexOf('@');
            if (at >= 0) authority = authority.substring(at + 1);
            if (authority.startsWith("[")) {
                int end = authority.indexOf(']');
                return end >= 0 ? authority.substring(0, end + 1) : authority;
            }
            int colon = authority.indexOf(':');
            return colon >= 0 ? authority.substring(0, colon) : authority;
        }

        /** The encoded path of a URL text: from the first slash after the authority to the query or fragment. */
        private static String pathOf(String url) {
            int start = url.indexOf('/', authorityEnd(url));
            if (start < 0) return "/";
            int end = url.length();
            int query = url.indexOf('?', start);
            if (query >= 0) end = Math.min(end, query);
            int fragment = url.indexOf('#', start);
            if (fragment >= 0) end = Math.min(end, fragment);
            return url.substring(start, end);
        }

        private static String authorityOf(String url) {
            int from = authorityStart(url);
            int to = authorityEnd(url);
            return url.substring(from, to);
        }

        private static int authorityStart(String url) {
            int scheme = url.indexOf("://");
            return scheme >= 0 ? scheme + 3 : 0;
        }

        private static int authorityEnd(String url) {
            int from = authorityStart(url);
            int end = url.length();
            for (char delimiter : new char[]{'/', '?', '#'}) {
                int at = url.indexOf(delimiter, from);
                if (at >= 0) end = Math.min(end, at);
            }
            return end;
        }

        /** The developer option that slows every request down. */
        private static void delay(Object request) {
            int seconds = Settings.getDeveloperNetworkDelaySeconds();
            if (seconds <= 0) return;
            Logger.printInfo(() -> "Delaying request by " + seconds + " s: " + request);
            try {
                Thread.sleep(seconds * 1000L);
            } catch (InterruptedException ex) {
                // OkHttp interrupts calls that were cancelled; let the chain report it.
                Thread.currentThread().interrupt();
            }
        }
    }
}
