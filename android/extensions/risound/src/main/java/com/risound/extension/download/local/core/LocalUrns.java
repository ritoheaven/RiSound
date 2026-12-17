package com.risound.extension.download.local.core;

import app.revanced.extension.shared.Logger;
import java.io.File;


/**
 * SoundCloud's {@code Urn} objects: finding and making them by name, as the classes are shrunk but their names
 * and methods that are named here stay.
 */
public final class LocalUrns {
    private static final String URN_CLASS = "com.soundcloud.android.foundation.domain.Urn";
    private static final String LOCAL_TRACK_URN_CLASS = "com.soundcloud.android.foundation.domain.LocalTrackUrn";
    private static final String LOCAL_TRACK_URN_SUFFIX = ".LocalTrackUrn";

    private LocalUrns() {
    }

    /** The urn of an item such as a playlist or a track item ({@code getUrn()}), as SoundCloud's object. */
    public static Object of(Object item) throws Exception {
        return com.risound.extension.system.shared.reflect.Getters.get(item, "getUrn");
    }

    /** The urn of an item as text, e.g. {@code soundcloud:playlists:123}, or null if it has none. */
    public static String textOf(Object item) throws Exception {
        Object urn = of(item);
        return urn == null ? null : String.valueOf(urn);
    }

    /** The same, or null if the item has no readable urn. */
    public static String textOrNull(Object item) {
        try {
            return textOf(item);
        } catch (Exception ex) {
            return null;
        }
    }

    public static Class<?> urnClass(ClassLoader loader) throws ClassNotFoundException {
        return Class.forName(URN_CLASS, false, loader);
    }

    /** The factories of urns, looked up once: a list of a thousand files made a lookup per file. */
    private static volatile java.lang.reflect.Method forTrackMethod, fromFileMethod;
    private static volatile Object localUrnCompanion;

    public static Object forTrack(ClassLoader loader, String id) throws Exception {
        java.lang.reflect.Method method = forTrackMethod;
        if (method == null) forTrackMethod = method = urnClass(loader).getMethod("forTrack", String.class);
        return method.invoke(null, id);
    }

    public static Object forPlaylist(ClassLoader loader, String id) throws Exception {
        return urnClass(loader).getMethod("forPlaylist", String.class).invoke(null, id);
    }

    /** The urn of an imported file, which SoundCloud's player resolves with metadata read from the file. */
    static Object forFile(ClassLoader loader, File file) throws Exception {
        java.lang.reflect.Method method = fromFileMethod;
        Object companion = localUrnCompanion;
        if (method == null || companion == null) {
            Class<?> localUrn = Class.forName(LOCAL_TRACK_URN_CLASS, false, loader);
            companion = localUrn.getField("Companion").get(null);
            method = companion.getClass().getMethod("fromFile", File.class);
            localUrnCompanion = companion;
            fromFileMethod = method;
        }
        return method.invoke(companion, file);
    }

    /** True for the urn of an imported file. */
    public static boolean isLocalFile(Object urn) {
        return urn != null && urn.getClass().getName().endsWith(LOCAL_TRACK_URN_SUFFIX);
    }

    /** The imported file of a local file urn. */
    public static File fileOf(Object localFileUrn) throws Exception {
        return (File) localFileUrn.getClass().getMethod("getFile").invoke(localFileUrn);
    }

    /**
     * The track menu gets an imported file as a plain urn, "sc-local:tracks:local_" and the path in Base64.
     *
     * @return The file of an imported track, or null for any other urn.
     */
    public static File menuFileOf(Object trackUrn) {
        String urn = String.valueOf(trackUrn);
        int start = urn.indexOf(":local_");
        if (!urn.startsWith("sc-local:") || start < 0) return null;
        try {
            byte[] path = java.util.Base64.getUrlDecoder().decode(urn.substring(start + ":local_".length()));
            return new File(new String(path, java.nio.charset.StandardCharsets.UTF_8));
        } catch (IllegalArgumentException ex) {
            Logger.printException(() -> "Not a local track urn: " + urn, ex);
            return null;
        }
    }

    /** The id after the last colon of an urn text: {@code soundcloud:playlists:123} gives {@code 123}. */
    public static String idOf(String urnText) {
        return urnText.substring(urnText.lastIndexOf(':') + 1);
    }
}
