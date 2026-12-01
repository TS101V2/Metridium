package com.metridium.extension;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The Metridium chat toggles' stock defaults on a plain JVM (no prefs: every read is the
 * declared default, and the ghost hooks must fail open to stock behaviour).
 */
public class ConfigChatTest {

    @Test
    public void newChatTogglesDefaultOff() {
        assertFalse(Config.isInboxBoldKept());       // read chats show as read, like Oxbow
        assertFalse(Config.isSecureWindowLifted());  // FLAG_SECURE untouched by default
    }

    @Test
    public void theScreenshotStandInsFailOpenToStock() {
        assertFalse(Config.isScreenshotHidden());
        assertFalse(Config.liftScreenshotBlock());
        // null-safe: the ghost hooks pass what they found in the patched code
        assertFalse(Config.isItemSeen(null));
        assertFalse(Config.isItemSeen(""));
    }

    @Test
    public void ghostDefaultKeysAreUnchangedFromOxbow() {
        assertFalse(Config.isStorySeenHidden());
        assertFalse(Config.isDmSeenHidden());
        assertFalse(Config.isTypingHidden());
        assertTrue(Config.isGhostShortcut());
        assertTrue(Config.isDownloadEnabled());
        assertTrue(Config.isCleanLinks());
    }
}
