package com.risound.extension.system.shared.reflect;

import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Finding the parts of SoundCloud's classes by what they are, never by name: the names are shrunk and change from
 * version to version, the types and shapes stay. A part that is found is already accessible.
 */
public final class Reflect {
    private Reflect() {
    }

    /** The class with this name from the app's class loader, without initialising it. */
    public static Class<?> type(ClassLoader loader, String name) throws ClassNotFoundException {
        return Class.forName(name, false, loader);
    }

    /** The first field the class itself declares that matches, made accessible; null if there is none. */
    public static Field field(Class<?> owner, Predicate<Field> matches) {
        for (Field field : owner.getDeclaredFields()) {
            if (matches.test(field)) {
                field.setAccessible(true);
                return field;
            }
        }
        return null;
    }

    /** The first method the class itself declares that matches, made accessible; null if there is none. */
    public static Method method(Class<?> owner, Predicate<Method> matches) {
        for (Method method : owner.getDeclaredMethods()) {
            if (matches.test(method)) {
                method.setAccessible(true);
                return method;
            }
        }
        return null;
    }

    /**
     * The values of all instance fields the class itself declares, in declaration order (a field that holds null
     * gives null). For an object whose fields are told apart by what they hold, not by their shrunk names.
     */
    public static List<Object> instanceFieldValues(Object target) throws IllegalAccessException {
        List<Object> values = new ArrayList<>();
        for (Field field : target.getClass().getDeclaredFields()) {
            if (isStatic(field)) continue;
            field.setAccessible(true);
            values.add(field.get(target));
        }
        return values;
    }

    /** True for a static field or method. */
    public static boolean isStatic(Member member) {
        return Modifier.isStatic(member.getModifiers());
    }

    /** Matches a field of exactly this type. */
    public static Predicate<Field> typeIs(Class<?> type) {
        return field -> field.getType() == type;
    }

    /** Matches a field whose type has exactly this class name. */
    public static Predicate<Field> typeNamed(String className) {
        return field -> field.getType().getName().equals(className);
    }

    /** Matches a field whose type's class name ends with this text. */
    public static Predicate<Field> typeNameEndsWith(String suffix) {
        return field -> field.getType().getName().endsWith(suffix);
    }

    /** The first declared method in the class hierarchy (then any public one) that matches, made accessible; null if none. */
    public static Method methodInHierarchy(Class<?> owner, Predicate<Method> matches) {
        for (Class<?> type = owner; type != null; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                if (matches.test(method)) {
                    method.setAccessible(true);
                    return method;
                }
            }
        }
        for (Method method : owner.getMethods()) {
            if (matches.test(method)) {
                method.setAccessible(true);
                return method;
            }
        }
        return null;
    }

    /** The first declared field in the class hierarchy that matches, made accessible; null if none. */
    public static Field fieldInHierarchy(Class<?> owner, Predicate<Field> matches) {
        for (Class<?> type = owner; type != null; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (matches.test(field)) {
                    field.setAccessible(true);
                    return field;
                }
            }
        }
        return null;
    }

    private static final ConcurrentHashMap<String, Method> METHOD_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Field> FIELD_CACHE = new ConcurrentHashMap<>();

    /**
     * The named method with the given parameters if it exists today, otherwise the first method of the
     * given shape anywhere in the hierarchy: the name is a preference, the shape is the fallback, so a
     * rename in a future release degrades to the shape instead of failing outright. Null if neither matches.
     */
    public static Method findMethod(Class<?> owner, String preferredName, Predicate<Method> shape,
                                    Class<?>... preferredParams) {
        String key = owner.getName() + '#' + preferredName + '#' + Arrays.toString(preferredParams)
                + '#' + (shape == null ? "" : shape.getClass().getName());
        Method cached = METHOD_CACHE.get(key);
        if (cached != null) return cached;
        Method result = null;
        if (preferredName != null) {
            try {
                result = owner.getMethod(preferredName, preferredParams);
            } catch (Throwable ignored) {
            }
            if (result == null) {
                result = methodInHierarchy(owner, method -> preferredName.equals(method.getName())
                        && Arrays.equals(method.getParameterTypes(), preferredParams));
            }
        }
        if (result == null && shape != null) result = methodInHierarchy(owner, shape);
        if (result != null) {
            if (METHOD_CACHE.size() > 4096) METHOD_CACHE.clear();
            METHOD_CACHE.put(key, result);
        }
        return result;
    }

    /** The named field if it exists today, otherwise the first field of the given shape in the hierarchy. Null if neither matches. */
    public static Field findField(Class<?> owner, String preferredName, Predicate<Field> shape) {
        String key = owner.getName() + '#' + preferredName
                + '#' + (shape == null ? "" : shape.getClass().getName());
        Field cached = FIELD_CACHE.get(key);
        if (cached != null) return cached;
        Field result = null;
        if (preferredName != null) {
            try {
                result = owner.getDeclaredField(preferredName);
                result.setAccessible(true);
            } catch (Throwable ignored) {
                result = null;
            }
            if (result == null) {
                result = fieldInHierarchy(owner, field -> preferredName.equals(field.getName()));
            }
        }
        if (result == null && shape != null) result = fieldInHierarchy(owner, shape);
        if (result != null) {
            if (FIELD_CACHE.size() > 4096) FIELD_CACHE.clear();
            FIELD_CACHE.put(key, result);
        }
        return result;
    }
}
