package com.risound.extension.audio.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** The timer's settings reads: a file from another phone can hold another type under a key, and that must not throw. */
public class SleepTimerSchedulerTest {
    @Test
    public void aStoredBooleanIsRead() {
        MemoryPreferences preferences = new MemoryPreferences();
        preferences.values.put("fade_out", false);

        assertFalse(SleepTimerScheduler.StoredPreferences.getBoolean(preferences, "fade_out", true));
    }

    @Test
    public void aMissingBooleanFallsBack() {
        assertTrue(SleepTimerScheduler.StoredPreferences.getBoolean(new MemoryPreferences(), "fade_out", true));
    }

    @Test
    public void aBooleanOfAnotherTypeFallsBack() {
        MemoryPreferences preferences = new MemoryPreferences();
        preferences.values.put("fade_out", "off");

        assertTrue(SleepTimerScheduler.StoredPreferences.getBoolean(preferences, "fade_out", true));
    }

    @Test
    public void aStoredTimeIsRead() {
        MemoryPreferences preferences = new MemoryPreferences();
        preferences.values.put("stop_at", 1234L);

        assertEquals(1234L, SleepTimerScheduler.StoredPreferences.getLong(preferences, "stop_at", 0));
    }

    @Test
    public void aMissingTimeFallsBack() {
        assertEquals(0L, SleepTimerScheduler.StoredPreferences.getLong(new MemoryPreferences(), "stop_at", 0));
    }

    @Test
    public void aTimeOfAnotherTypeFallsBackAndIsDropped() {
        MemoryPreferences preferences = new MemoryPreferences();
        preferences.values.put("stop_at", "tomorrow");

        assertEquals(0L, SleepTimerScheduler.StoredPreferences.getLong(preferences, "stop_at", 0));
        assertFalse("the unreadable time stayed in the file", preferences.values.containsKey("stop_at"));
    }

    /** A preferences file in memory: typed reads cast like Android, so a value of another type throws. */
    private static final class MemoryPreferences implements SharedPreferences {
        final Map<String, Object> values = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return values;
        }

        @Override
        public String getString(String key, String defValue) {
            return values.containsKey(key) ? (String) values.get(key) : defValue;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key, Set<String> defValues) {
            return values.containsKey(key) ? (Set<String>) values.get(key) : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            return values.containsKey(key) ? (Integer) values.get(key) : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            return values.containsKey(key) ? (Long) values.get(key) : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            return values.containsKey(key) ? (Float) values.get(key) : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            return values.containsKey(key) ? (Boolean) values.get(key) : defValue;
        }

        @Override
        public boolean contains(String key) {
            return values.containsKey(key);
        }

        @Override
        public SharedPreferences.Editor edit() {
            return new MemoryEditor(values);
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        }
    }

    /** Applies at once: the tests do not wait for a disk. */
    private static final class MemoryEditor implements SharedPreferences.Editor {
        private final Map<String, Object> values;

        MemoryEditor(Map<String, Object> values) {
            this.values = values;
        }

        @Override
        public SharedPreferences.Editor putString(String key, String value) {
            values.put(key, value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putStringSet(String key, Set<String> value) {
            values.put(key, value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putInt(String key, int value) {
            values.put(key, value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putLong(String key, long value) {
            values.put(key, value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putFloat(String key, float value) {
            values.put(key, value);
            return this;
        }

        @Override
        public SharedPreferences.Editor putBoolean(String key, boolean value) {
            values.put(key, value);
            return this;
        }

        @Override
        public SharedPreferences.Editor remove(String key) {
            values.remove(key);
            return this;
        }

        @Override
        public SharedPreferences.Editor clear() {
            values.clear();
            return this;
        }

        @Override
        public boolean commit() {
            return true;
        }

        @Override
        public void apply() {
        }
    }
}
