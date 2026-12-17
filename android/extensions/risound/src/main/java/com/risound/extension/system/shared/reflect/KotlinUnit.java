package com.risound.extension.system.shared.reflect;

import kotlin.Unit;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * The {@link Unit} singleton. SoundCloud's build shrinks {@code kotlin.Unit} and renames its INSTANCE field
 * (2026.12.04: just {@code a}), so a literal {@code Unit.INSTANCE} reference throws NoSuchFieldError at runtime.
 * Read the single static Unit field by type instead; null only if the build has none (callers ignore the result).
 */
public final class KotlinUnit {
    public static final Unit VALUE = find();

    private KotlinUnit() {
    }

    private static Unit find() {
        try {
            for (Field field : Unit.class.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && field.getType() == Unit.class) {
                    field.setAccessible(true);
                    return (Unit) field.get(null);
                }
            }
        } catch (Exception ignored) {
            // Nothing to hand out; Compose discards the result of a Unit-returning lambda.
        }
        return null;
    }
}
