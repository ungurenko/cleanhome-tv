package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The same 16:9 miniature in the preset gallery and detailed settings. Coordinates are in TV dp. */
public final class HomePreview extends View {
    private static final String ART = "preview.art", NAME = "preview.name";
    private static final int WIDTH = 80, HEIGHT = 45;
    private final TextPaint paint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect source = new Rect();
    private final Path clip = new Path();
    private final RectF target = new RectF();
    private Bitmap art, wallpaper;
    private int columns, rows, opacity, wallpaperShade;
    private boolean scene;
    private String clock, date, title;

    public HomePreview(Context context, AttributeSet attrs) {
        super(context, attrs);
        setBackgroundResource(R.drawable.preview_card_bg);
        setClipToOutline(true);
    }

    /** Pass only a small strip of the already loaded artwork, never the launcher or its full-size banners. */
    static Intent looks(Context context, AppAdapter apps) {
        Intent intent = new Intent(context, LooksActivity.class);
        int count = Math.min(7, apps.appCount());
        if (count == 0) return intent;
        Bitmap strip = Bitmap.createBitmap(WIDTH * count, HEIGHT, Bitmap.Config.ARGB_8888);
        strip.eraseColor(0xFF29394B);
        Canvas canvas = new Canvas(strip);
        for (int i = 0; i < count; i++) {
            Drawable art = apps.artworkAt(i);
            if (art == null || art.getConstantState() == null) continue;
            Drawable copy = art.getConstantState().newDrawable(context.getResources()).mutate();
            int left = i * WIDTH;
            if (copy.getIntrinsicWidth() > copy.getIntrinsicHeight()) copy.setBounds(left, 0, left + WIDTH, HEIGHT);
            else copy.setBounds(left + 24, 6, left + 56, 38);
            copy.draw(canvas);
        }
        return intent.putExtra(ART, strip).putExtra(NAME, apps.labelAt(0));
    }

    void bind(Intent intent, Bitmap wallpaper, int dimPercent, boolean scene, int columns, int rows, int opacity, String format) {
        this.wallpaper = wallpaper;
        wallpaperShade = (dimPercent * 255 / 100) << 24;
        this.scene = scene;
        this.columns = columns;
        this.rows = scene ? 0 : rows;
        this.opacity = opacity;
        art = intent.getParcelableExtra(ART);
        Date now = new Date();
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        String pattern = ClockFormat.is24(getContext(), format) ? "HH:mm" : "h:mm a";
        clock = new SimpleDateFormat(pattern, locale).format(now);
        date = new SimpleDateFormat("d MMMM", locale).format(now);
        paint.setTypeface(UiFont.get(getContext(), R.string.font_display));
        paint.setTextSize(46);
        String name = intent.getStringExtra(NAME);
        title = name == null ? "" : TextUtils.ellipsize(name, paint, 830, TextUtils.TruncateAt.END).toString();
        invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(width, width * 9 / 16);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (columns == 0) return;
        canvas.scale(getWidth() / 960f, getHeight() / 540f);
        if (wallpaper != null) {
            int w = wallpaper.getWidth(), h = wallpaper.getHeight();
            int cropW = Math.min(w, h * 16 / 9), cropH = Math.min(h, w * 9 / 16);
            source.set((w - cropW) / 2, (h - cropH) / 2, (w + cropW) / 2, (h + cropH) / 2);
            target.set(0, 0, 960, 540);
            paint.setColor(0xFFFFFFFF);
            canvas.drawBitmap(wallpaper, source, target, paint);
            canvas.drawColor(wallpaperShade);
        }
        paint.setColor(0xFFFFFFFF);
        paint.setTypeface(UiFont.get(getContext(), R.string.font_medium));
        paint.setTextSize(58);
        canvas.drawText(clock, 56, 86, paint);
        paint.setTextSize(30);
        canvas.drawText(date, 58, 124, paint);
        float gap = 20, w = (848 - gap * (columns - 1)) / columns;
        float h = Math.min(w * 9 / 16, (322 - rows * 24f) / (rows + 1));
        float y = 480 - h - rows * (h + 24);
        if (scene) {
            paint.setTypeface(UiFont.get(getContext(), R.string.font_display));
            paint.setTextSize(46);
            canvas.drawText(title, 56, y - 54, paint);
        } else {
            paint.setColor((Math.round(opacity * 2.55f) << 24) | 0x101C2D);
            canvas.drawRoundRect(40, y - 16, 920, y + h + 16, 28, 28, paint);
        }
        for (int row = 0; row <= rows; row++) {
            for (int i = 0; i < columns; i++) {
                float x = 56 + i * (w + gap);
                target.set(x, y, x + w, y + h);
                paint.setColor(row == 0 ? 0xFF445D78 : 0x55C6D9EB);
                canvas.drawRoundRect(target, 14, 14, paint);
                if (row == 0 && art != null && (i + 1) * WIDTH <= art.getWidth()) {
                    source.set(i * WIDTH, 0, (i + 1) * WIDTH, HEIGHT);
                    paint.setAlpha(scene && i > 0 ? 170 : 255);
                    clip.rewind();
                    clip.addRoundRect(target, 14, 14, Path.Direction.CW);
                    canvas.save();
                    canvas.clipPath(clip);
                    canvas.drawBitmap(art, source, target, paint);
                    canvas.restore();
                }
                if (row == 0 && i == 0) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(7);
                    paint.setColor(0xFFFFFFFF);
                    target.inset(-7, -7);
                    canvas.drawRoundRect(target, 18, 18, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
            }
            y += h + 24;
        }
    }
}
