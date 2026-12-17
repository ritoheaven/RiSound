package com.risound.extension.system.login;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.content.Context;
import android.content.SharedPreferences;

import java.util.List;
import java.util.Map;
import java.util.Set;

import app.revanced.extension.shared.Logger;
import app.revanced.extension.shared.Utils;
import com.risound.extension.download.download.DownloadTrackPatch;

/**
 * The identity of the SoundCloud account in use, for the data kept per account (the wave memory, the dislikes, the
 * like limit, the like queue), and the move of the data of older versions to it.
 * <p>
 * KEY: the name of the account in Android's account manager, "&lt;username&gt;-&lt;user id&gt;" as SoundCloud makes it.
 * It is the name {@link SavedAccount} keeps its copies under and the one the like queue names its files by; the user id
 * in it is stable. A renamed user gets a new name, and the data kept under the old one stays there (nothing is moved
 * between accounts by itself). A store keeps it as {@code <account>/<its key>}.
 * <p>
 * MIGRATION: data an older version kept for every account at once is taken over once, by the account in use when it is
 * first read after the update (or by the first kept account when nobody is signed in). The account chosen is kept in
 * {@link #PREFERENCES}, so all stores take their data to the same account even when the user switches between their
 * first reads; the other accounts start empty. The old values are removed as they are copied, so nothing is taken over
 * twice. CAVEAT: the shared data was the same for every account, so it goes to that one account, not to each of them.
 */
public final class AccountStore {
    /** Which account took over the shared data of older versions. */
    private static final String PREFERENCES = "risound_account_data";
    private static final String MIGRATED_TO = "migrated_to";
    /**
     * Between an account's key and the key of what is kept for it: SoundCloud's account names ("&lt;username&gt;-&lt;user
     * id&gt;") have no '/', and neither do track urns, so one account's keys cannot be read as another's.
     */
    static final char SEPARATOR = '/';
    /** The account manager is a binder call: the account in use is kept this long, as the like queue keeps its owner. */
    private static final long KEEP_MS = 1_000;
    private static volatile String cached;
    private static volatile long cachedAt;
    /** Whether {@link #cached} was read yet: nobody signed in is kept too, as a value. */
    private static volatile boolean hasCache;

    private AccountStore() {
    }

    /** The key of the account in use, or null when nobody is signed in or there is no context yet. */
    public static String currentKey() {
        long now = android.os.SystemClock.uptimeMillis();
        if (hasCache && now - cachedAt >= 0 && now - cachedAt < KEEP_MS) return cached;
        String fresh = readCurrentKey();
        cached = fresh;
        cachedAt = now;
        hasCache = true;
        return fresh;
    }

    /**
     * The signed-in account. Normally it is the only one; when the account manager holds several (a sign-in that added
     * one beside another), the one of the running session is told by its OAuth token, and the one last signed in comes
     * next. The first of the list is taken only when nothing tells them apart.
     */
    private static String readCurrentKey() {
        Context context = Utils.getContext();
        if (context == null) return null;
        try {
            AccountManager manager = AccountManager.get(context);
            Account[] accounts = manager.getAccountsByType(AccountSwitch.accountType(context));
            if (accounts.length == 0) return null;
            if (accounts.length == 1) return accounts[0].name;
            String authorization = DownloadTrackPatch.sessionAuthorization();
            if (authorization != null && authorization.startsWith("OAuth ")) {
                String token = authorization.substring("OAuth ".length());
                for (Account account : accounts) {
                    if (token.equals(manager.peekAuthToken(account, AccountSwitch.ACCESS_TOKEN))) return account.name;
                }
            }
            for (SavedAccount saved : AccountVault.list(context)) {
                for (Account account : accounts) {
                    if (account.name.equals(saved.name)) return account.name;
                }
            }
            return accounts[0].name;
        } catch (RuntimeException ex) {
            Logger.printException(() -> "Account: could not read the account in use", ex);
            return null;
        }
    }

    /** {@code <account>/<name>}: the key under which the data of an account is kept. */
    public static String key(String account, String name) {
        return account + SEPARATOR + name;
    }

    /** Whether {@code key} was kept for {@code account}. */
    public static boolean belongsTo(String key, String account) {
        return key != null && account != null && key.startsWith(account + SEPARATOR);
    }

    /** The name of {@code key}, which was kept for {@code account}. */
    public static String nameOf(String key, String account) {
        return key.substring(account.length() + 1);
    }

    /**
     * Takes over the values an older version kept for every account at once: each key of the file is copied under
     * {@link #key} of the account chosen for the takeover and removed, in one write. Nothing is changed when that
     * account is not the one in use (it takes them on its own first read), or when no account is known yet.
     *
     * @return Whether the file was written.
     */
    public static boolean takeOver(SharedPreferences preferences, String account) {
        if (preferences == null || account == null) return false;
        Map<String, ?> all = preferences.getAll();
        if (all.isEmpty()) return false;
        String target = migrationTarget();
        if (!account.equals(target)) return false;
        SharedPreferences.Editor editor = preferences.edit();
        boolean changed = false;
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            String name = entry.getKey();
            if (belongsTo(name, target)) continue;
            if (put(editor, key(target, name), entry.getValue())) {
                editor.remove(name);
                changed = true;
            }
        }
        return changed && editor.commit();
    }

    /**
     * The account the shared data of older versions goes to: the one in use, else the first kept one; null when no
     * account is known yet (nothing is taken over then).
     */
    public static String migrationTarget() {
        Context context = Utils.getContext();
        if (context == null) return null;
        SharedPreferences preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
        String kept = preferences.getString(MIGRATED_TO, null);
        if (kept != null) return kept;
        String chosen = currentKey();
        if (chosen == null) {
            List<SavedAccount> accounts = AccountVault.list(context);
            chosen = accounts.isEmpty() ? null : accounts.get(0).name;
        }
        if (chosen == null) return null;
        preferences.edit().putString(MIGRATED_TO, chosen).commit();
        return chosen;
    }

    @SuppressWarnings("unchecked")
    private static boolean put(SharedPreferences.Editor editor, String key, Object value) {
        if (value instanceof String) editor.putString(key, (String) value);
        else if (value instanceof Long) editor.putLong(key, (Long) value);
        else if (value instanceof Integer) editor.putInt(key, (Integer) value);
        else if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
        else if (value instanceof Float) editor.putFloat(key, (Float) value);
        else if (value instanceof Set) editor.putStringSet(key, (Set<String>) value);
        else return false;
        return true;
    }
}
