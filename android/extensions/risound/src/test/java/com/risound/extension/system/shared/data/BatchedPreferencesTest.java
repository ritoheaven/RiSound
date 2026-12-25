package com.risound.extension.system.shared.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;

import android.content.SharedPreferences;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Values read out of the disk file are copies: changing them must not change the settings in memory. */
public class BatchedPreferencesTest {
    @Test
    public void getAllCopiesSetsFromTheDisk() {
        MemoryPreferences disk = new MemoryPreferences();
        Set<String> stored = new HashSet<>(Arrays.asList("a", "b"));
        disk.values.put("key", stored);
        SharedPreferences wrapper = BatchedPreferences.of(disk);

        @SuppressWarnings("unchecked")
        Set<String> read = (Set<String>) wrapper.getAll().get("key");

        assertEquals(stored, read);
        assertNotSame("SharedPreferences' own set was handed out", stored, read);
        read.add("c");
        assertFalse(stored.contains("c"));
    }

    @Test
    public void getStringSetCopiesTheDiskSet() {
        MemoryPreferences disk = new MemoryPreferences();
        Set<String> stored = new HashSet<>(Arrays.asList("a", "b"));
        disk.values.put("key", stored);
        SharedPreferences wrapper = BatchedPreferences.of(disk);

        Set<String> read = wrapper.getStringSet("key", null);

        assertEquals(stored, read);
        assertNotSame(stored, read);
        read.add("c");
        assertFalse(stored.contains("c"));
    }

    /** A preferences file in memory, as Android would hand it out (the same set objects). */
    private static final class MemoryPreferences implements SharedPreferences {
        final Map<String, Object> values = new HashMap<>();

        @Override
        public Map<String, ?> getAll() {
            return values;
        }

        @Override
        public String getString(String key, String defValue) {
            return values.get(key) instanceof String ? (String) values.get(key) : defValue;
        }

        @Override
        @SuppressWarnings("unchecked")
        public Set<String> getStringSet(String key, Set<String> defValues) {
            return values.get(key) instanceof Set ? (Set<String>) values.get(key) : defValues;
        }

        @Override
        public int getInt(String key, int defValue) {
            return values.get(key) instanceof Integer ? (Integer) values.get(key) : defValue;
        }

        @Override
        public long getLong(String key, long defValue) {
            return values.get(key) instanceof Long ? (Long) values.get(key) : defValue;
        }

        @Override
        public float getFloat(String key, float defValue) {
            return values.get(key) instanceof Float ? (Float) values.get(key) : defValue;
        }

        @Override
        public boolean getBoolean(String key, boolean defValue) {
            return values.get(key) instanceof Boolean ? (Boolean) values.get(key) : defValue;
        }

        @Override
        public boolean contains(String key) {
            return values.containsKey(key);
        }

        @Override
        public Editor edit() {
            throw new UnsupportedOperationException("not used by these tests");
        }

        @Override
        public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        }

        @Override
        public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        }
    }
}
