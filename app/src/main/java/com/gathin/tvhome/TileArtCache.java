package com.gathin.tvhome;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Downsamples oversized TV app banners to the actual zoomed tile size (~420x236 on 1080p) and caches
 * them on disk (opaque as RGB_565 JPEG, transparent as WebP). Cuts banner RAM/VRAM by 2x-4x and avoids
 * re-decoding full-resolution PNGs from third-party APKs on every cold start.
 */
final class TileArtCache {
    private static final String DIR_NAME = "tile_art";
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "tile-art-cache");
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private TileArtCache() {}

    /** Target width in px for a zoomed tile banner on this display. */
    static int targetWidthPx(Context ctx) {
        float density = ctx.getResources().getDisplayMetrics().density;
        return Math.max(240, Math.round(AppAdapter.DESIGN_W_DP * density * AppAdapter.FOCUS_SCALE * 1.05f));
    }

    /** Target height matching 16:9 tile aspect. */
    static int targetHeightPx(int targetW) {
        return Math.max(135, Math.round(targetW * AppAdapter.DESIGN_H_DP / AppAdapter.DESIGN_W_DP));
    }

    private static File cacheDir(Context ctx) {
        return new File(ctx.getCacheDir(), DIR_NAME);
    }

    private static String baseName(ApplicationInfo appInfo, int resId, int targetW) {
        long mod = appInfo.sourceDir != null ? new File(appInfo.sourceDir).lastModified() : 0L;
        String safePkg = appInfo.packageName.replaceAll("[^a-zA-Z0-9._-]", "_");
        return safePkg + "_" + resId + "_" + mod + "_" + targetW;
    }

    /** Returns a cached downsampled banner if present on disk, or null on miss. */
    static Drawable get(Context ctx, ApplicationInfo appInfo, int resId) {
        if (appInfo == null || resId == 0) return null;
        int targetW = targetWidthPx(ctx);
        File dir = cacheDir(ctx);
        String base = baseName(appInfo, resId, targetW);
        File opaque = new File(dir, base + ".jpg");
        if (opaque.isFile() && opaque.length() > 0) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap bmp = BitmapFactory.decodeFile(opaque.getPath(), opts);
            if (bmp != null) return new BitmapDrawable(ctx.getResources(), bmp);
        }
        File alpha = new File(dir, base + ".webp");
        if (alpha.isFile() && alpha.length() > 0) {
            Bitmap bmp = BitmapFactory.decodeFile(alpha.getPath());
            if (bmp != null) return new BitmapDrawable(ctx.getResources(), bmp);
        }
        return null;
    }

    /**
     * Downsamples an oversized BitmapDrawable to zoomed tile dimensions (and converts opaque ones to RGB_565),
     * then asynchronously writes the result to the disk cache for future starts.
     */
    static Drawable optimizeAndCache(Context ctx, ApplicationInfo appInfo, int resId, Drawable source) {
        if (!(source instanceof BitmapDrawable) || appInfo == null || resId == 0) return source;
        Bitmap bmp = ((BitmapDrawable) source).getBitmap();
        if (bmp == null || bmp.isRecycled()) return source;
        int targetW = targetWidthPx(ctx);
        int targetH = targetHeightPx(targetW);
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w <= 0 || h <= 0) return source;

        Bitmap result = bmp;
        boolean resized = false;
        if (w > targetW * 1.25f || h > targetH * 1.25f) {
            float scale = Math.min((float) targetW / w, (float) targetH / h);
            int dstW = Math.max(1, Math.round(w * scale));
            int dstH = Math.max(1, Math.round(h * scale));
            Bitmap scaled = Bitmap.createScaledBitmap(bmp, dstW, dstH, true);
            if (scaled != null) {
                result = scaled;
                resized = scaled != bmp;
            }
        }

        boolean hasAlpha = result.hasAlpha();
        if (!hasAlpha && result.getConfig() != Bitmap.Config.RGB_565) {
            Bitmap rgb565 = result.copy(Bitmap.Config.RGB_565, false);
            if (rgb565 != null) {
                if (resized) result.recycle();
                result = rgb565;
                resized = true;
            }
        }

        final Bitmap toSave = result;
        final File dir = cacheDir(ctx);
        final String base = baseName(appInfo, resId, targetW);
        final boolean saveOpaque = !hasAlpha;
        WRITER.execute(() -> writeAsync(dir, base, toSave, saveOpaque));

        return result == bmp ? source : new BitmapDrawable(ctx.getResources(), result);
    }

    @SuppressWarnings("deprecation")
    private static void writeAsync(File dir, String base, Bitmap bmp, boolean opaque) {
        if (bmp.isRecycled()) return;
        try {
            if (!dir.isDirectory() && !dir.mkdirs()) return;
            File dst = new File(dir, base + (opaque ? ".jpg" : ".webp"));
            if (dst.isFile() && dst.length() > 0) return;
            File tmp = new File(dir, base + ".tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                Bitmap.CompressFormat fmt = opaque ? Bitmap.CompressFormat.JPEG : Bitmap.CompressFormat.WEBP;
                if (bmp.compress(fmt, 90, out)) {
                    out.flush();
                }
            }
            if (tmp.length() > 0 && !tmp.renameTo(dst)) tmp.delete();
        } catch (Throwable ignored) {
            // disk cache is best-effort
        }
    }
}
