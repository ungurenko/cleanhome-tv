package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Native 16:9 canvas. Artwork is decoded once; only the moving details and hands are painted each frame. */
@android.annotation.SuppressLint("ViewConstructor") // Created only in code with the selected scene.
final class ArtClock extends View {
    private static final int[] ART = {R.drawable.saver_bay, R.drawable.saver_orbit, R.drawable.saver_north, R.drawable.saver_hearth};
    private static final ExecutorService DECODE = Executors.newSingleThreadExecutor();
    private static final Rect STAGE = new Rect(0, 0, 1600, 900);
    private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final float[] random = new float[1024];
    private final int style;
    private final boolean preview, still;
    private final Typeface thin, medium;
    private final DateTimeFormatter timeFormat, dateFormat;
    private final boolean twelve;
    private final long start = SystemClock.elapsedRealtime();
    private long minute = -1;
    private int hour, minutes, symbol;
    private boolean running;
    private String time = "", date = "", period = "", weather = "";
    private Bitmap art;
    private RadialGradient moon, spark;

    ArtClock(Context context, int style, Config config, boolean preview) {
        super(context);
        this.style = style;
        this.preview = preview;
        if (preview) {
            setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View view, android.graphics.Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(),
                            10 * getResources().getDisplayMetrics().density);
                }
            });
            setClipToOutline(true);
        }
        still = preview || config.reducedMotion || !config.animations;
        thin = getResources().getFont(R.font.outfit_extralight);
        medium = getResources().getFont(R.font.manrope_semibold);
        Locale locale = getResources().getConfiguration().getLocales().get(0);
        twelve = !ClockFormat.is24(context, config.clockFormat);
        timeFormat = DateTimeFormatter.ofPattern(twelve ? "h:mm" : "HH:mm", Locale.ROOT);
        dateFormat = DateTimeFormatter.ofPattern(style == 2 ? "EEE d MMM" : "EEEE, d MMMM", locale);
        Random seed = new Random(555);
        for (int i = 0; i < random.length; i++) random[i] = seed.nextFloat();
        if (style == 2) {
            moon = new RadialGradient(.21f, .11f, 1.23f,
                    new int[]{0xff080812, 0xff151635, 0xff72435a, 0xffed9065, 0xffffedc5},
                    new float[]{0f, .68f, .82f, .92f, 1f}, Shader.TileMode.CLAMP);
            spark = new RadialGradient(0, 0, 28,
                    new int[]{0xffffefd2, 0x77ff7b39, 0x00ff5000}, null, Shader.TileMode.CLAMP);
        }
        DECODE.execute(() -> {
            BitmapFactory.Options options = new BitmapFactory.Options();
            if (preview && style != 3) options.inSampleSize = 4;
            Bitmap loaded = BitmapFactory.decodeResource(getResources(), ART[style - 1], options);
            post(() -> { art = loaded; invalidate(); });
        });
    }

    @Override protected void onMeasure(int width, int height) {
        int w = MeasureSpec.getSize(width);
        setMeasuredDimension(w, preview ? w * 9 / 16 : MeasureSpec.getSize(height));
    }

    void setRunning(boolean running) {
        this.running = running;
        if (running) invalidate();
    }

    void setWeather(String weather) {
        this.weather = weather;
        symbol = weather.isEmpty() ? 0 : Weather.symbol(getContext());
        invalidate();
    }

    private void label(Canvas canvas, String text, float x, float y, float size, float width,
                       int color, Typeface font, float spacing, Paint.Align align) {
        brush.setTypeface(font);
        brush.setColor(color);
        brush.setTextAlign(align);
        brush.setLetterSpacing(spacing);
        brush.setTextSize(size);
        float measured = brush.measureText(text);
        if (measured > width) brush.setTextSize(size * width / measured);
        canvas.drawText(text, x, y, brush);
    }

    @Override protected void onDraw(Canvas canvas) {
        // The picker shows just the artwork for the silent room. Only fullscreen starts OpenGL.
        if (style == SaverActivity.HEARTH) {
            if (art != null) {
                canvas.save();
                canvas.scale(getWidth() / 1600f, getHeight() / 900f);
                canvas.drawBitmap(art, null, STAGE, image);
                canvas.restore();
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (minute != now / 60000) {
            minute = now / 60000;
            ZonedDateTime clock = ZonedDateTime.now();
            date = dateFormat.format(clock).toUpperCase(dateFormat.getLocale()).replace(".", "");
            if (style == 2) date = date.replace(",", "");
            time = timeFormat.format(clock);
            period = twelve ? (clock.getHour() < 12 ? "AM" : "PM") : "";
            hour = clock.getHour() % 12;
            minutes = clock.getMinute();
        }
        float t = still ? 0 : (SystemClock.elapsedRealtime() - start) / 1000f;
        canvas.save();
        canvas.scale(getWidth() / 1600f, getHeight() / 900f);
        if (!still) {
            // Drift the entire dial and artwork a few pixels over time without exposing empty edges.
            canvas.translate(-12 + 11 * wave(t / 49), -7 + 6 * wave(t / 67));
            canvas.scale(1.016f, 1.016f);
        }
        if (art != null) canvas.drawBitmap(art, null, STAGE, style == 3 ? null : image);
        brush.setStyle(Paint.Style.FILL);
        if (style == 1) bay(canvas, t);
        else if (style == 2) orbit(canvas, t, now % 60000 / 1000f);
        else winter(canvas, t);
        canvas.restore();
        if (running && isShown() && getWindowVisibility() == VISIBLE) {
            postInvalidateDelayed(still ? (style == 2 ? 1000 : 60000 - now % 60000) : 42);
        }
    }

    private static float wave(float phase) { return (float) Math.sin(phase); }

    private void triangle(Canvas canvas, int color, float a, float b, float x, float y, float u, float v) {
        path.rewind();
        path.moveTo(a, b); path.lineTo(x, y); path.lineTo(u, v); path.close();
        brush.setColor(color);
        canvas.drawPath(path, brush);
    }

    private void bay(Canvas canvas, float t) {
        for (int i = 0; i < 1000; i += 4) {
            float y = random[i] * 282, phase = random[i + 1] * 6.28f;
            float x = 1108 + (random[i + 2] - .5f) * (65 + y * 1.08f) + 10 * wave(t + phase);
            brush.setColor(0xffffef9d);
            brush.setAlpha((int) ((1 + wave(phase + t * (.66f + random[i + 3]))) * (1 - y / 340) * 114));
            canvas.drawRect(x, 567 + y, x + 3 + random[i + 3] * 42, 569 + y, brush);
        }
        canvas.save();
        canvas.translate(774 + 173 * wave(t / 54), 679 + 2 * wave(t * 1.4f));
        canvas.rotate(wave(t * 1.35f));
        for (int i = 0; i < 2; i++) {
            if (i == 1) canvas.scale(1, -.58f);
            brush.setColor(i == 0 ? 0xff21122b : 0x3521122b);
            canvas.drawRect(-3, -102, -.5f, -5, brush);
            path.rewind();
            path.moveTo(-44,-11); path.lineTo(43,-10); path.lineTo(30,0); path.lineTo(-32,0); path.close();
            canvas.drawPath(path, brush);
            triangle(canvas, i == 0 ? 0xff50203b : 0x3850203b, -6,-95,-6,-16,-42,-15);
            triangle(canvas, i == 0 ? 0xffffe0a6 : 0x38ffe0a6, 1,-88,33,-15,1,-17);
            triangle(canvas, i == 0 ? 0xffae293d : 0x38ae293d, -2,-102,-22,-98,-2,-95);
        }
        canvas.restore();
        brush.setColor(0xff4b2339);
        brush.setStyle(Paint.Style.STROKE);
        brush.setStrokeWidth(2);
        for (int i = 0; i < 8; i++) {
            float x = (816 + i * 39 + t * 11) % 1900 - 125;
            float y = 326 - i * 11 + 23 * wave(i * 2.8f + t * .22f)
                    - 248 * Math.min(1, Math.max(0, (790 - x) / 180));
            float h = wave(i * 1.8f + t * 2.7f) * 6, w = 7 + 4 * wave(4 * i);
            path.rewind(); path.moveTo(x-w, y-h); path.quadTo(x-w*.4f,y-h,x,y+3);
            path.quadTo(x+w*.4f,y-h,x+w,y-h);
            canvas.drawPath(path, brush);
        }
        brush.setStyle(Paint.Style.FILL);
        canvas.translate(130 + 12 * wave(t / 47), 107 + 9 * wave(t / 53));
        label(canvas,date,7,21,24,598,0xffffe3cc,medium,.15f,Paint.Align.LEFT);
        label(canvas,time,-4,210,212,598,0xfffff4dc,thin,-.035f,Paint.Align.LEFT);
        float end = brush.measureText(time);
        label(canvas,period,end + 14,208,32,72,0xffffe3cc,medium,0,Paint.Align.LEFT);
        if (symbol != 0) weatherIcon(canvas);
        label(canvas,weather,symbol == 0 ? 9 : 70,282,35,540,0xfffff1d9,medium,0,Paint.Align.LEFT);
    }

    private void weatherIcon(Canvas canvas) {
        canvas.save();
        canvas.translate(28, 269);
        brush.setColor(0xffffe3bd);
        brush.setStrokeWidth(3);
        brush.setStrokeCap(Paint.Cap.ROUND);
        brush.setStyle(Paint.Style.STROKE);
        if (symbol == R.string.weather_snow) {
            for (int i = 0; i < 6; i++) {
                canvas.rotate(60);
                canvas.drawLine(0,0,0,-21,brush);
                canvas.drawLine(-6,-15,0,-10,brush);
                canvas.drawLine(6,-15,0,-10,brush);
            }
        } else if (symbol == R.string.weather_clear) {
            canvas.drawCircle(0,0,11,brush);
            for (int i = 0; i < 8; i++) {
                canvas.rotate(45);
                canvas.drawLine(0,-16,0,-21,brush);
            }
        } else {
            if (symbol == R.string.weather_part) canvas.drawArc(1,-23,21,-3,180,228,false,brush);
            if (symbol == R.string.weather_rain || symbol == R.string.weather_thunder) {
                canvas.translate(0,-5);
                for (int i = -10; i <= 10; i += 10) canvas.drawLine(i,17,i-3,23,brush);
            }
            path.rewind();
            path.moveTo(-13,12);
            path.cubicTo(-24,12,-26,-5,-14,-6);
            path.cubicTo(-11,-20,9,-19,11,-4);
            path.cubicTo(24,-6,26,12,13,12);
            path.close();
            canvas.drawPath(path,brush);
        }
        brush.setStyle(Paint.Style.FILL);
        canvas.restore();
    }

    private void planet(Canvas canvas, float x, float y, float size) {
        canvas.save(); canvas.translate(x, y); canvas.scale(size, size);
        brush.setShader(moon);
        canvas.drawCircle(0,0,1,brush);
        brush.setShader(null);
        canvas.restore();
    }

    private void hand(Canvas canvas, float degrees, int length, int width) {
        canvas.save(); canvas.rotate(degrees);
        brush.setStrokeWidth(width); brush.setStrokeCap(Paint.Cap.ROUND); brush.setColor(0xffe6f4ff);
        canvas.drawLine(0,17,0,-length,brush);
        canvas.restore();
    }

    private void orbit(Canvas canvas, float t, float second) {
        for (int i = 0; i < 224; i += 4) {
            float x = random[i] * 1600, y = random[i+1] * 900;
            if (Math.abs(x - 800) < 315) continue;
            brush.setColor(0xffd9efff);
            brush.setAlpha((int)(111 + 104 * wave(t + random[i+2] * 6.28f)));
            canvas.drawCircle(x,y,1 + random[i+3] * 1.4f,brush);
        }
        brush.setAlpha(255);
        float u = wave(t / 85);
        planet(canvas,301+78*u,207-50*u,-35);
        planet(canvas,1324-95*u,665+44*u,61);
        planet(canvas,1421-44*u,600-34*u,12);
        canvas.translate(800,450);
        label(canvas,date,0,132,21,270,0xffa6c8ef,medium,.1f,Paint.Align.CENTER);
        label(canvas,weather,0,-103,24,272,0xffd1e4ff,medium,.02f,Paint.Align.CENTER);
        float m = minutes + second / 60;
        hand(canvas, 30 * hour + m / 2,138,13);
        hand(canvas, 6 * m,202,7);
        canvas.rotate(6 * second);
        brush.setColor(0xffff9d65); brush.setStrokeWidth(2.4f);
        canvas.drawLine(0,42,0,-268,brush);
        brush.setColor(0xffffc496); canvas.drawCircle(0,0,12,brush);
        brush.setColor(0xff241e2d); canvas.drawCircle(0,0,5,brush);
        canvas.translate(0,-270);
        brush.setShader(spark); canvas.drawCircle(0,0,28,brush); brush.setShader(null);
        brush.setColor(0xfffff6dc); canvas.drawCircle(0,0,6,brush);
    }

    // Seven five-bit rows per numeral, matching the size of the snow pixels.
    private static final int[][] PIXELS = {
        {14,17,19,21,25,17,14}, {4,12,4,4,4,4,14}, {14,17,1,6,8,16,31},
        {30,1,1,14,1,1,30}, {2,6,10,18,31,2,2}, {31,16,16,30,1,1,30},
        {14,16,16,30,17,17,14}, {31,1,2,4,8,8,8}, {14,17,17,14,17,17,14},
        {14,17,17,15,1,1,14}, {0,0,1,0,1,0,0}
    };

    private void winter(Canvas canvas, float t) {
        canvas.scale(1600f / 480,900f / 270);
        brush.setAntiAlias(false);
        for (int i = 0; i < 16; i++) {
            float age = (i / 16f + t * .104f) % 1;
            int x = (int) (273 - 33 * age + 6 * wave(10 * age));
            int y = (int) (100 - age * 57);
            brush.setColor(0xffc4c9f3); brush.setAlpha((int) (78 * (1 - age)));
            canvas.drawRect(x - age * 12,y-6,x+6,y,brush);
        }
        for (int i = 0; i < random.length; i += 4) {
            float speed = random[i+2];
            int x = (int) ((random[i] * 480 + 10 * wave(t*.6f + random[i+3]*6) + 480 + t*2) % 480);
            int y = (int) ((random[i+1] * 270 + t * (5 + speed * 14)) % 270);
            int s = speed > .86f ? 2 : 1;
            brush.setColor(0xffeefaff); brush.setAlpha((int) (70 + speed * 161));
            canvas.drawRect(x,y,x+s,y+s,brush);
        }
        canvas.translate(45 + Math.round(4 * wave(t / 47)), 29 + Math.round(3 * wave(t / 53)));
        int x = 0;
        for (int index = 0; index < time.length(); index++) {
            int glyph = time.charAt(index) - '0';
            int columns = glyph == 10 ? 1 : 5;
            for (int row = 0; row < 7; row++) {
                for (int col = 0; col < columns; col++) {
                    if ((PIXELS[glyph][row] & 1 << (columns-col-1)) == 0) continue;
                    brush.setColor(0xff0f1b46);
                    canvas.drawRect(x+col*6,row*6+2,x+col*6+6,row*6+8,brush);
                    brush.setColor(0xfffff5ce);
                    canvas.drawRect(x+col*6,row*6,x+col*6+6,row*6+6,brush);
                }
            }
            x += (columns + 1) * 6;
        }
        brush.setAntiAlias(true);
        label(canvas,period,x,41,9,20,0xfffff5ce,medium,.04f,Paint.Align.LEFT);
        brush.setShadowLayer(2,0,1,0xff0e1743);
        label(canvas,date,0,58,8,175,0xffeffaff,medium,.11f,Paint.Align.LEFT);
        label(canvas,weather,0,75,10,172,0xffffe1ac,medium,.02f,Paint.Align.LEFT);
        brush.clearShadowLayer();
    }
}
