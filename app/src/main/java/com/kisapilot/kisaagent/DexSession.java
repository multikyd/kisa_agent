package com.kisapilot.kisaagent;

/** One launch per connected display. Focus and size changes are not reconnects. */
final class DexSession {
    private int launched = -1;

    static int split(int width, int height) {
        return width <= height ? 0 : Math.min(Math.round(width * .34f), Math.round(height * .68f));
    }

    static boolean eligible(int id, boolean valid, boolean privateDisplay, String actual, String registered) {
        return id > 0 && valid && !privateDisplay && actual != null && !actual.trim().isEmpty()
                && (registered == null || registered.equals(actual));
    }

    boolean ready(int id, boolean awake, boolean unlocked) {
        return id > 0 && id != launched && awake && unlocked;
    }

    void launched(int id) { launched = id; }

    void removed(int id) {
        if (id == launched) launched = -1;
    }
}
