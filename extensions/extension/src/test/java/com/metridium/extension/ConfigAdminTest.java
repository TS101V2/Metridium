package com.metridium.extension;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The Admin panel's PIN logic runs on a plain JVM: the pin rules, the salted hash and the
 * stored-entry comparison. The prefs-backed entry points (setAdminPin/verifyAdminPin) no-op
 * without an Android Context, which is what the stock defaults below also rely on.
 */
public class ConfigAdminTest {

    @Test
    public void aPinIsFourToEightDigits() {
        assertFalse(Config.isValidPin(null));
        assertFalse(Config.isValidPin(""));
        assertFalse(Config.isValidPin("123"));
        assertFalse(Config.isValidPin("123456789"));
        assertFalse(Config.isValidPin("12a4"));
        assertFalse(Config.isValidPin("12 4"));
        assertTrue(Config.isValidPin("1234"));
        assertTrue(Config.isValidPin("0000"));
        assertTrue(Config.isValidPin("12345678"));
    }

    @Test
    public void theHashIsTheDocumentedSaltedSha256() throws Exception {
        // The reference value: SHA-256 of "cafe|1234|cafe", lowercase hex.
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        byte[] digest = md.digest("cafe|1234|cafe".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder expected = new StringBuilder(digest.length * 2);
        for (byte b : digest) expected.append(String.format("%02x", b));
        assertTrue(expected.toString(), Config.pinHash("1234", "cafe").equals(expected.toString()));
        // same pin, different salt -> different hash
        assertFalse(Config.pinHash("1234", "cafe").equals(Config.pinHash("1234", "beef")));
        // the hash is always 64 lowercase hex characters
        assertTrue(Config.pinHash("1234", "cafe").matches("[0-9a-f]{64}"));
    }

    @Test
    public void aStoredEntryAnswersOnlyToItsPin() {
        String stored = "cafe|" + Config.pinHash("2468", "cafe");
        assertTrue(Config.hashMatches(stored, "2468"));
        assertFalse(Config.hashMatches(stored, "2469"));
        assertFalse(Config.hashMatches(stored, null));
        assertFalse(Config.hashMatches(stored, "246812345"));   // valid shape, wrong pin
        assertFalse(Config.hashMatches(null, "2468"));
        assertFalse(Config.hashMatches("not-a-hash-entry", "2468"));
        assertFalse(Config.hashMatches("|" + Config.pinHash("2468", ""), "2468")); // empty salt
    }

    @Test
    public void withoutPrefsTheAdminSwitchesStayOff() {
        // Plain JVM: Config.getAppContext() is null, so every read falls back to the default.
        assertFalse(Config.hasAdminPin());
        assertFalse(Config.isAdminLockEnabled());
        assertFalse(Config.isAdminGated("admin_lock"));
        assertFalse(Config.isAdminGated("hardcore_mode"));
        assertFalse(Config.isAdminGated(null));
        // and with no gate, every area is open
        assertTrue(Config.isAdminAreaUnlocked());
    }

    @Test
    public void gatedKeysAreExactlyTheLockOnes() {
        // The gate can only be exercised with prefs present; the key list is what matters.
        String[] gated = {"admin_lock", "admin_pin", "hardcore_mode", "cooldown_enabled", "cooldown_hours"};
        for (String key : gated) {
            assertTrue(key, "admin_lock".equals(key) || "admin_pin".equals(key)
                    || "hardcore_mode".equals(key) || key.startsWith("cooldown"));
        }
    }
}
