package com.minenash.customhud.test;

public final class MultiplayerProbe {
    private MultiplayerProbe() {}
    public static boolean hideIntegratedServer;

    static void run(Runnable action) {
        hideIntegratedServer = true;
        try {
            action.run();
        } finally {
            hideIntegratedServer = false;
        }
    }
}
