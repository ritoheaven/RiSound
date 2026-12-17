package com.risound.extension.system.login;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import app.revanced.extension.shared.Logger;

/**
 * Encrypts what {@link AccountVault} keeps on disk: AES-GCM with a key of the Android Keystore, which never leaves it.
 * A value written here starts with {@link #PREFIX}; a value without it is the plain text of an older version, read as
 * it is and written back encrypted.
 */
final class VaultCipher {
    private VaultCipher() {
    }

    /** The version of the format: the IV and the encrypted text, as Base64, follow it. */
    private static final String PREFIX = "v1:";
    private static final String KEY_ALIAS = "risound_account_vault";
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int TAG_BITS = 128;

    private static volatile SecretKey cached;

    /** Whether the value was written by this class (and not by an older version, as plain text). */
    static boolean isEncrypted(String stored) {
        return stored != null && stored.startsWith(PREFIX);
    }

    /** The encrypted value, or null when it cannot be encrypted: the caller then writes nothing. */
    static String encrypt(String text) {
        if (text == null) return null;
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            // The IV is made by the Keystore (it refuses a caller's for a key that requires random
            // encryption), and kept in front of the text to decrypt it.
            cipher.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
            // The length of the IV, then the IV, then the text: what the Keystore makes is read back, not assumed.
            byte[] out = new byte[1 + iv.length + encrypted.length];
            out[0] = (byte) iv.length;
            System.arraycopy(iv, 0, out, 1, iv.length);
            System.arraycopy(encrypted, 0, out, 1 + iv.length, encrypted.length);
            return PREFIX + Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (Exception ex) {
            Logger.printException(() -> "Account vault: could not encrypt", ex);
            return null;
        }
    }

    /** The plain text: a value of an older version (no prefix) is returned as it is. Null when it cannot be decrypted. */
    static String decrypt(String stored) {
        if (!isEncrypted(stored)) return stored;
        try {
            byte[] all = Base64.decode(stored.substring(PREFIX.length()), Base64.NO_WRAP);
            if (all.length < 2) return null;
            int ivLength = all[0] & 0xFF;
            if (ivLength <= 0 || all.length <= 1 + ivLength) return null;
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, all, 1, ivLength));
            return new String(cipher.doFinal(all, 1 + ivLength, all.length - 1 - ivLength), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            // Never the value itself: it holds the accounts' tokens.
            Logger.printException(() -> "Account vault: could not decrypt (" + ex.getClass().getSimpleName() + ")");
            return null;
        }
    }

    /** The key of this app in the Android Keystore, made on first use. */
    private static SecretKey key() throws Exception {
        SecretKey known = cached;
        if (known != null) return known;
        synchronized (VaultCipher.class) {
            if (cached != null) return cached;
            KeyStore keyStore = KeyStore.getInstance(KEYSTORE);
            keyStore.load(null);
            Key existing = keyStore.getKey(KEY_ALIAS, null);
            if (existing instanceof SecretKey) {
                cached = (SecretKey) existing;
                return cached;
            }
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
            generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            cached = generator.generateKey();
            return cached;
        }
    }
}
