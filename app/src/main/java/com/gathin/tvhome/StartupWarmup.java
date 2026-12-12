package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Cold start used to be one thread doing everything in a row. This runs beside Activity creation and layout
 * inflate: background threads load each TV app's name and banner, build the fonts, read the saved tile order,
 * and cache the leanback ResolveInfo query so MainActivity does not repeat the same PackageManager IPC.
 */
final class StartupWarmup {
    private static final int[] FONTS = {R.string.font_body, R.string.font_regular, R.string.font_light,
            R.string.font_extralight, R.string.font_medium};

    /** One app's name, banner and pre-sampled ambient glow colour, loaded off the main thread. */
    static final class Warm {
        final String label;
        final Drawable banner;
        final int ambient;

        Warm(String label, Drawable banner, int ambient) {
            this.label = label;
            this.banner = banner;
            this.ambient = ambient;
        }
    }

    private static final ConcurrentHashMap<String, Warm> WARM = new ConcurrentHashMap<>();
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);
    private static volatile boolean released = true;
    private static volatile boolean orderLoaded;
    private static volatile Order warmOrder;
    private static volatile List<ResolveInfo> warmLeanback;

    private StartupWarmup() {}

    static void start(Context context) {
        if (!STARTED.compareAndSet(false, true)) return;
        Context app = context.getApplicationContext();
        WARM.clear();
        orderLoaded = false;
        warmOrder = null;
        warmLeanback = null;
        released = false;
        // Each preferences file reads itself from disk on its own thread once asked for; ask now, not when it is needed.
        try {
            app.getSharedPreferences("wallpaper_rotation", Context.MODE_PRIVATE);
            app.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
        } catch (Throwable ignored) {
            // direct-boot or locked storage: MainActivity will read them normally
        }
        int threads = Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() - 1));
        ExecutorService pool = Executors.newFixedThreadPool(threads, runnable -> new Thread(runnable, "home-warmup"));
        pool.execute(() -> {
            fonts(app);
            try {
                warmOrder = Order.load(Order.file(app));
                orderLoaded = true;
            } catch (Throwable ignored) {
            }
        });
        pool.execute(() -> {
            try {
                PackageManager pm = app.getPackageManager();
                List<ResolveInfo> apps = pm.queryIntentActivities(
                        new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0);
                if (!released) warmLeanback = apps;
                for (ResolveInfo ri : apps) {
                    if (ri.activityInfo == null || ri.activityInfo.packageName.equals(app.getPackageName())) continue;
                    pool.execute(() -> load(app, pm, ri));
                }
            } catch (Throwable ignored) {
                // the main thread builds the same tiles itself
            } finally {
                pool.shutdown();
            }
        });
    }

    /** What the warm-up loaded for this app, if it got there first. Each entry is handed out once. */
    static Warm take(ResolveInfo ri) {
        return WARM.remove(key(ri));
    }

    /** Saved tile order if warmup already read it from disk, or reads it now as fallback. */
    static Order takeOrder(Context context) {
        if (orderLoaded) {
            Order o = warmOrder;
            warmOrder = null;
            orderLoaded = false;
            return o;
        }
        return Order.load(Order.file(context));
    }

    /** Leanback activities if warmup already queried PackageManager, handed out once. */
    static List<ResolveInfo> takeLeanback() {
        List<ResolveInfo> list = warmLeanback;
        warmLeanback = null;
        return list;
    }

    /** Called after Home's first tile build: the adapter holds the artwork now. */
    static void release() {
        released = true;
        WARM.clear();
        warmLeanback = null;
        warmOrder = null;
        orderLoaded = false;
        STARTED.set(false);
    }

    private static String key(ResolveInfo ri) {
        return ri.activityInfo.packageName + "/" + ri.activityInfo.name;
    }

    private static void fonts(Context app) {
        try {
            for (int font : FONTS) UiFont.get(app, font);
            // font_display (unbounded.ttf, ~760 KB variable font) is only used by scene_home.
            boolean sceneHome = app.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE)
                    .getBoolean(Config.SCENE_HOME_KEY, app.getResources().getBoolean(R.bool.scene_home));
            if (sceneHome) UiFont.get(app, R.string.font_display);
        } catch (Throwable ignored) {
            // the layout builds them itself
        }
    }

    private static void load(Context app, PackageManager pm, ResolveInfo ri) {
        try {
            String label = String.valueOf(ri.loadLabel(pm));
            Drawable banner = AppAdapter.loadBanner(app, pm, ri);
            int ambient = banner != null ? AppAdapter.vividColor(banner) : 0;
            if (!released) WARM.put(key(ri), new Warm(label, banner, ambient));
        } catch (Throwable ignored) {
            // the main thread loads this one itself
        }
    }
}
