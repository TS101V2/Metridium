package com.metridium.panel;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.MessageDigest;
import java.util.UUID;

/**
 * The Metridium configuration, mirrored from the patched-Instagram extension
 * (com.metridium.extension.Config) key for key, so the exported JSON is exactly
 * what a Metridium-patched Instagram stores. Same defaults, same Admin PIN scheme
 * (salt + salted SHA-256, the PIN itself never kept).
 */
public final class Config {

    public static final String PREFS = "metridium_prefs";

    private static SharedPreferences prefs(Context context) {
        return context == null ? null
                : context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean get(Context context, String key, boolean def) {
        SharedPreferences p = prefs(context);
        return p == null ? def : p.getBoolean(key, def);
    }

    public static void set(Context context, String key, boolean value) {
        SharedPreferences p = prefs(context);
        if (p != null) p.edit().putBoolean(key, value).apply();
    }

    public static String getString(Context context, String key, String def) {
        SharedPreferences p = prefs(context);
        return p == null ? def : p.getString(key, def);
    }

    public static void setString(Context context, String key, String value) {
        SharedPreferences p = prefs(context);
        if (p != null) p.edit().putString(key, value).apply();
    }

    // --- the surfaces, in settings order, with their stock defaults -------------------

    public static final String[] BLOCK_KEYS = {
            "block_feed", "block_explore", "block_reels", "block_friends_lane", "block_stories",
            "block_instants", "block_notes", "block_suggested", "block_ads", "block_meta_ai",
            "block_notifications", "block_comments", "block_endless_scroll", "block_story_swipe_up",
    };

    public static final String[] NAV_KEYS = {
            "nav_show_home", "nav_show_search", "nav_show_reels", "nav_show_create",
            "nav_show_direct", "nav_show_profile",
    };

    public static boolean blockDefault(String key) {
        switch (key) {
            case "block_stories":
            case "block_comments":
            case "block_notifications":
                return false;
            default:
                return true;
        }
    }

    public static boolean navDefault(String key) {
        return !"nav_show_reels".equals(key);
    }

    // --- Admin panel ------------------------------------------------------------------

    private static final String ADMIN_PIN = "admin_pin";

    public static boolean hasAdminPin(Context context) {
        return getString(context, ADMIN_PIN, "").contains("|");
    }

    public static boolean isAdminLockEnabled(Context context) {
        return get(context, "admin_lock", false) && hasAdminPin(context);
    }

    public static void unlockAdminArea() {
        sAdminUnlocked = true;
    }

    public static void lockAdminArea() {
        sAdminUnlocked = false;
    }

    private static volatile boolean sAdminUnlocked;

    public static boolean isAdminAreaUnlocked(Context context) {
        return !isAdminLockEnabled(context) || sAdminUnlocked;
    }

    public static boolean isAdminGated(Context context, String key) {
        if (!isAdminLockEnabled(context) || sAdminUnlocked) return false;
        return "admin_lock".equals(key) || "admin_pin".equals(key)
                || "hardcore_mode".equals(key) || "cooldown_enabled".equals(key)
                || "cooldown_hours".equals(key);
    }

    /** A PIN is 4-8 digits. Plain JVM so tests can run it. */
    public static boolean isValidPin(String pin) {
        return pin != null && pin.matches("\\d{4,8}");
    }

    /** Salted SHA-256 of a PIN over one salt, hex; "" when the digest is unavailable. */
    public static String pinHash(String pin, String salt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest((salt + "|" + pin + "|" + salt)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hashed.length * 2);
            for (byte b : hashed) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    /** Whether a stored "salt|hash" entry answers to this PIN. */
    public static boolean hashMatches(String stored, String pin) {
        if (!isValidPin(pin) || stored == null) return false;
        int sep = stored.indexOf('|');
        if (sep <= 0 || sep + 1 >= stored.length()) return false;
        String candidate = pinHash(pin, stored.substring(0, sep));
        if (candidate.isEmpty()) return false;
        return MessageDigest.isEqual(
                candidate.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                stored.substring(sep + 1).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    public static boolean setAdminPin(Context context, String pin) {
        if (!isValidPin(pin)) return false;
        SharedPreferences p = prefs(context);
        if (p == null) return false;
        String salt = UUID.randomUUID().toString().replace("-", "");
        p.edit().putString(ADMIN_PIN, salt + "|" + pinHash(pin, salt)).apply();
        return true;
    }

    public static boolean verifyAdminPin(Context context, String pin) {
        return hashMatches(getString(context, ADMIN_PIN, null), pin);
    }

    public static void clearAdminPin(Context context) {
        SharedPreferences p = prefs(context);
        if (p == null) return;
        p.edit().remove(ADMIN_PIN).putBoolean("admin_lock", false).apply();
        sAdminUnlocked = false;
    }

    private Config() {}
}
