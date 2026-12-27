package com.kisapilot.kisaagent;

import org.junit.Test;
import static org.junit.Assert.*;

public class DexSessionTest {
    @Test public void onlyRegisteredDisplay() {
        assertTrue(DexSession.eligible(2, true, false, "AutoPro X", "AutoPro X"));
        assertFalse(DexSession.eligible(0, true, false, "AutoPro X", "AutoPro X"));
        assertFalse(DexSession.eligible(2, true, true, "AutoPro X", "AutoPro X"));
        assertFalse(DexSession.eligible(2, false, false, "AutoPro X", "AutoPro X"));
        assertFalse(DexSession.eligible(2, true, false, "TV", "AutoPro X"));
        assertFalse(DexSession.eligible(2, true, false, "", null));
    }

    @Test public void waitForPowerAndUnlock() {
        DexSession s = new DexSession();
        assertFalse(s.ready(0, true, true));
        assertFalse(s.ready(2, false, true));
        assertFalse(s.ready(2, true, false));
        assertTrue(s.ready(2, true, true));
    }

    @Test public void oneLaunchPerConnection() {
        DexSession s = new DexSession();
        s.launched(7);
        s.removed(8);
        assertFalse(s.ready(7, true, true));
        s.removed(7);
        assertTrue(s.ready(7, true, true));
        s.launched(7);
        s.removed(7);
        assertTrue(s.ready(12, true, true));
    }

    @Test public void portraitMapOnWideDisplays() {
        assertEquals(653, DexSession.split(1920, 1080));
        assertEquals(490, DexSession.split(2560, 720));
        assertEquals(0, DexSession.split(720, 1280));
    }
}
