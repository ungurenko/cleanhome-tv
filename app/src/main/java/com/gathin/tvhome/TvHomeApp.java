package com.gathin.tvhome;

import android.app.Application;
import android.os.UserManager;

/**
 * Starts the cold-start warmup as early as the process comes up (before MainActivity.onCreate),
 * so fonts, preferences, saved order, and tile artwork load in parallel with Activity/Window creation.
 */
public final class TvHomeApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // Direct-boot services (HomeKeyService, GuardRevival) can start the process before user unlock;
        // credential-protected storage is not readable until unlocked.
        UserManager users = getSystemService(UserManager.class);
        if (users == null || users.isUserUnlocked()) {
            StartupWarmup.start(this);
        }
    }
}
