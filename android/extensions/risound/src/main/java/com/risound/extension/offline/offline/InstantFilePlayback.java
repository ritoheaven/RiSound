package com.risound.extension.offline.offline;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.function.Function;

import app.revanced.extension.shared.Logger;
import com.risound.extension.media.Downloads;
import com.risound.extension.media.Media;
import com.risound.extension.system.shared.reflect.Reflect;

/**
 * Starts downloaded tracks from their file without waiting for SoundCloud.
 */
@SuppressWarnings("unused")
public final class InstantFilePlayback {
    private InstantFilePlayback() {
    }

    /** The path of the downloaded file of the track, or the address of its media store row; null if none can be opened. */
    private static String downloadedSource(Object trackUrn) {
        if (trackUrn == null) return null;
        Downloads downloads = Media.downloads();
        return downloads.playableSource(downloads.parseTrackId(trackUrn));
    }

    /**
     * Injection point. Builds the replacement only when SoundCloud subscribes for playback.
     * The same chain is also subscribed to for notification metadata, where its playback item is discarded.
     *
     * @param maybe           {@code Maybe<PlaybackItem>} built by SoundCloud.
     * @param trackSourceInfo The {@code TrackSourceInfo} of the queue item.
     * @param position        The start position in milliseconds.
     * @param trackUrn        The {@code TrackUrn}.
     * @return A {@code Maybe} with a file playback item, or the original one.
     */
    public static Object deferredPlaybackItem(Object maybe, Object trackSourceInfo, long position, Object trackUrn) {
        if (maybe == null) return maybe;
        try {
            ClassLoader loader = maybe.getClass().getClassLoader();
            // The deferred wrapper is the static one-argument factory of the resolved io.reactivex.rxjava3.core.Maybe
            // API: it builds a Maybe from the functional supplier that starts with Supplier.get() the item. Its shrunk
            // name is never assumed, and neither is the operator class name that created it.
            Class<?> maybeClass = deferredMaybeApi(loader);
            Method factory = deferredFactory(maybeClass);
            if (factory == null) {
                throw new IllegalStateException("The deferred Maybe factory of " + maybeClass.getName()
                        + " was not found by its shape.");
            }
            // The proxy is built on the functional parameter that the discovered factory takes: its get() is the only
            // entry point where item construction happens.
            Object supplier = supplierProxy(loader, factory.getParameterTypes()[0], maybe,
                    trackSourceInfo, position, trackUrn);
            return factory.invoke(null, supplier);
        } catch (Exception ex) {
            Logger.printException(() -> "Could not defer the playback item", ex);
            return maybe;
        }
    }

    /** The already-resolved {@code io.reactivex.rxjava3.core.Maybe} API class, located through the loader it lives in. */
    private static Class<?> deferredMaybeApi(ClassLoader loader) throws ClassNotFoundException {
        return Reflect.type(loader, "io.reactivex.rxjava3.core.Maybe");
    }

    private static Object playbackItem(Object maybe, Object trackSourceInfo, long position, Object trackUrn) {
        String source = downloadedSource(trackUrn);
        if (source == null) return maybe;
        try {
            // The smooth transition already plays its beginning in a second player: it goes on from there.
            position = com.risound.extension.audio.player.CrossfadeOverlap.startPosition(
                    Media.downloads().parseTrackId(trackUrn), position);
            ClassLoader loader = maybe.getClass().getClassLoader();
            Class<?> streamClass = Reflect.type(loader, "com.soundcloud.android.playback.core.stream.Stream");
            Class<?> fileStreamClass = Reflect.type(loader, "com.soundcloud.android.playback.core.stream.Stream$FileStream");
            Class<?> knownClass = Reflect.type(loader, "com.soundcloud.android.playback.core.stream.Metadata$Known");
            Class<?> streamsClass = Reflect.type(loader, "com.soundcloud.android.playback.core.stream.Streams");
            Class<?> itemClass = Reflect.type(loader, "com.soundcloud.android.playback.AudioPlaybackItem");

            // Same arguments as SoundCloud uses for imported files: no metadata, default flags.
            Object fileStream = fileStreamClass.getConstructor(String.class, knownClass, int.class)
                    .newInstance(source, null, 14);
            Object none = Reflect.type(loader, "com.soundcloud.android.playback.core.stream.Stream$None")
                    .getConstructor().newInstance();
            Object streams = streamsClass.getConstructor(streamClass, streamClass).newInstance(fileStream, none);
            Object item = itemClass.getConstructor(streamsClass, long.class, long.class,
                            Reflect.type(loader, "com.soundcloud.android.playback.core.PlaybackItem$FadeOut"),
                            Reflect.type(loader, "com.soundcloud.android.foundation.attribution.TrackSourceInfo"),
                            Reflect.type(loader, "com.soundcloud.android.foundation.domain.TrackUrn"))
                    .newInstance(streams, position, 0L, null, trackSourceInfo, trackUrn);

            Class<?> maybeClass = Reflect.type(loader, "io.reactivex.rxjava3.core.Maybe");
            Method just = justFactory(maybeClass);
            if (just != null) {
                Logger.printInfo(() -> "Playing downloaded file right away: " + trackUrn + " via "
                        + DownloadedPlaybackPatch.route(source));
                return just.invoke(null, item);
            }
            throw new IllegalStateException("Maybe.just not found");
        } catch (Exception ex) {
            Logger.printException(() -> "Could not play downloaded file right away", ex);
            return maybe;
        }
    }

    /**
     * The static one-argument factory of {@code maybeClass} that builds the deferred {@code Maybe}: its single
     * argument is the functional supplier (the interface exposing its no-arg get()) that starts item construction,
     * and the factory returns a {@code Maybe}. The shrinker (R8) renames this factory and hides the operator that
     * creates it, so it is never located by literal names — only the shape of the class hierarchy is ever looked at:
     * methods declared by maybeClass and of its own superclasses only, so a public helper of an unrelated part of
     * the hierarchy can never masquerade as the deferred factory.
     */
    static Method deferredFactory(Class<?> maybeClass) {
        for (Class<?> type = maybeClass; type != null; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                if (method.getParameterCount() == 1
                        && Modifier.isStatic(method.getModifiers())
                        && deferredArgumentIsFunctional(method.getParameterTypes()[0])
                        && maybeClass.isAssignableFrom(method.getReturnType())) {
                    method.setAccessible(true);
                    return method;
                }
            }
        }
        return null;
    }

    /**
     * The argument of the deferred factory is the functional interface that starts the item through its no-arg
     * get() call: an interface exposing get() with no parameters, as {@code Supplier} does.
     */
    static boolean deferredArgumentIsFunctional(Class<?> parameterType) {
        if (parameterType == null || !parameterType.isInterface()) return false;
        for (Class<?> iface = parameterType; iface != null; iface = iface.getSuperclass()) {
            for (Method method : iface.getDeclaredMethods()) {
                if ("get".equals(method.getName()) && method.getParameterCount() == 0) return true;
            }
        }
        return false;
    }

    /**
     * The static one-argument factory of {@code maybeClass} that puts a plain Object into a {@code Maybe}: the
     * shrinking R8 renames it, so the literal name is never assumed. Declared methods of maybeClass and its own
     * superclasses only; one Object parameter and a Maybe-compatible return type shape the match.
     */
    static Method justFactory(Class<?> maybeClass) {
        for (Class<?> type = maybeClass; type != null; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                if (Modifier.isStatic(method.getModifiers())
                        && method.getParameterCount() == 1
                        && method.getParameterTypes()[0] == Object.class
                        && maybeClass.isAssignableFrom(method.getReturnType())) {
                    method.setAccessible(true);
                    return method;
                }
            }
        }
        return null;
    }

    /** The functional argument that the deferred factory wraps: its no-arg get() is the only entry point that
     * starts item construction, answered through the package-private dispatch below. */
    static Object supplierProxy(ClassLoader loader, Class<?> supplierClass, Object maybe,
            Object trackSourceInfo, long position, Object trackUrn) {
        return supplierProxy(loader, supplierClass, maybe, trackSourceInfo, position, trackUrn, null);
    }

    /** Same proxy as {@link #supplierProxy}, but the answer of the deferred supplier's no-arg {@code get()} is
     * supplied as a functional item callback for isolated tests (production passes null, so {@link
     * #playbackItem} builds the item through Media and Downloads as before). A test answering with a known
     * sentinel asserts the exact dispatch via supplierProxy.get(). */
    static Object supplierProxy(ClassLoader loader, Class<?> supplierClass, Object maybe,
            Object trackSourceInfo, long position, Object trackUrn,
            Function<Object, Object> itemFactory) {
        return Proxy.newProxyInstance(loader, new Class<?>[]{supplierClass}, (proxy, method, args) ->
                isSupplierGet(supplierClass, method)
                        ? deferredDispatch(maybe, trackSourceInfo, position, trackUrn, itemFactory)
                        : objectMethod(proxy, method, args));
    }

    /** Dispatch for the deferred supplier's no-arg {@code get()}: production routes the item construction
     * machinery ({@link #playbackItem}, whose source is resolved through Media and Downloads), while a supplied
     * test item factory is applied directly against {@code trackUrn}; its result is what {@code get()} returns.
     */
    private static Object deferredDispatch(Object maybe, Object trackSourceInfo, long position, Object trackUrn,
            Function<Object, Object> itemFactory) {
        if (itemFactory == null) {
            return playbackItem(maybe, trackSourceInfo, position, trackUrn);
        }
        return itemFactory.apply(trackUrn);
    }

    /**
     * A supplier method is only the deferred functional get(): methods declared by Object itself
     * (equals, hashCode, toString) or by sibling interfaces in the functional hierarchy are plain proxy
     * methods and never start item construction.
     */
    static boolean isSupplierGet(Class<?> supplierClass, Method method) {
        return method.getDeclaringClass() == supplierClass && "get".equals(method.getName())
                && method.getParameterCount() == 0;
    }

    private static Object objectMethod(Object proxy, Method method, Object[] args) {
        switch (method.getName()) {
            case "equals": return proxy == args[0];
            case "hashCode": return System.identityHashCode(proxy);
            default: return "RiSound" + method.getDeclaringClass().getSimpleName();
        }
    }
}
