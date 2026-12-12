package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * A translucent glass slab: soft sheen fill, bright top specular, crisp rim and a faint outer glow.
 * One instance floats over the grid and is moved with spring animations between tiles.
 */
public class GlassView extends View {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint specular = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint keyline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowBlit = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF rect = new RectF();
    private final float density;
    private float radius;
    /** Cached white 12-ring glow mask for the current size & radius, tinted on accent change without redrawing 12 rings. */
    private Bitmap glowMask;
    private int maskW, maskH;
    private float maskRadius = -1f;
    /** Glow colour as 0xRRGGBB: white normally, a festival's accent (diya gold) while a festive skin is on. */
    private int glowRgb = 0xFFFFFF;
    /** Glow strength: the white glow stays faint, a coloured one needs more alpha to read as warm light. */
    private int glowAlpha = 0x30;
    /** glass_style rim or halo: no sheen and no fill, only the crisp rim (and, for halo, a lighter outer glow). */
    private boolean flat;
    private boolean halo;

    public GlassView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        radius = 20f * density;
        keyline.setStyle(Paint.Style.STROKE);
        keyline.setStrokeWidth(5f * density);
        keyline.setColor(0xB3061122);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(2.5f * density);
        rim.setColor(0xFFFFFFFF);
        glow.setStyle(Paint.Style.STROKE);
        updateGlowTint();
        // Cache the slab as a texture. The spring only changes translation, so the GPU can
        // move it without replaying clipPath and the glow on every frame. That path is
        // software-rendered on the MT5895 and is what makes the highlight crawl.
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    private void updateGlowTint() {
        int alpha = flat ? glowAlpha / 2 : glowAlpha;
        // For ALPHA_8 bitmaps, Paint color supplies RGB and alpha directly with zero ColorFilter allocation.
        glowBlit.setColor((alpha << 24) | glowRgb);
    }

    /** Tints the rim and the outer glow; 0 restores the plain white glass. */
    void setAccent(int argb) {
        if (argb == 0) {
            glowRgb = 0xFFFFFF;
            glowAlpha = 0x30;
            rim.setColor(0xFFFFFFFF);
        } else {
            glowRgb = argb & 0xFFFFFF;
            glowAlpha = 0x70;
            // The rim is the accent lifted towards white, so the edge still reads as glass, not paint.
            int r = (((glowRgb >> 16) & 0xFF) + 255 * 2) / 3, g = (((glowRgb >> 8) & 0xFF) + 255 * 2) / 3,
                    b = ((glowRgb & 0xFF) + 255 * 2) / 3;
            rim.setColor(0xE6000000 | (r << 16) | (g << 8) | b);
        }
        updateGlowTint();
        invalidate();
    }

    /** One of Config's GLASS_* styles. */
    void setStyle(String style) {
        flat = Config.GLASS_RIM.equals(style) || Config.GLASS_HALO.equals(style);
        halo = Config.GLASS_HALO.equals(style);
        rim.setStrokeWidth((flat ? 3f : 2.5f) * density);
        updateGlowTint();
        invalidate();
    }

    void setRadius(float px) {
        if (radius == px) return;
        radius = px;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fill.setShader(new LinearGradient(0, 0, 0, h, 0x1CFFFFFF, 0x07FFFFFF, Shader.TileMode.CLAMP));
        specular.setShader(new LinearGradient(0, 0, 0, h * 0.45f, 0x30FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    private void ensureGlowMask(int w, int h, float inset) {
        if (glowMask != null && maskW == w && maskH == h && maskRadius == radius) return;
        if (glowMask != null) glowMask.recycle();
        glowMask = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
        maskW = w;
        maskH = h;
        maskRadius = radius;
        Canvas c = new Canvas(glowMask);
        int rings = 12;
        float step = inset / rings;
        glow.setStrokeWidth(step + 0.5f);
        for (int i = 0; i < rings; i++) {
            float o = step * (i + 0.5f);
            float t = 1f - (float) i / rings;
            glow.setColor(Math.round(255 * t) << 24 | 0xFFFFFF);
            c.drawRoundRect(rect.left - o, rect.top - o, rect.right + o, rect.bottom + o, radius + o, radius + o, glow);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float inset = 6f * density;   // room for the glow
        rect.set(inset, inset, w - inset, h - inset);

        // Outer glow: pre-rendered 12-ring alpha mask, tinted in one drawBitmap call on accent changes.
        if (!flat || halo) {
            ensureGlowMask(w, h, inset);
            canvas.drawBitmap(glowMask, 0f, 0f, glowBlit);
        }
        // A dark gap separates the white focus outline even from an all-white banner.
        rect.inset(-2f * density, -2f * density);
        float edge = radius + 2f * density;
        canvas.drawRoundRect(rect, edge, edge, keyline);
        if (flat) {
            canvas.drawRoundRect(rect, edge, edge, rim);
            return;
        }

        canvas.drawRoundRect(rect, radius, radius, fill);

        // Sheen across the top 45%: clipRect stays on the GPU (clipPath did not on the MT5895) and
        // the round rect under it keeps the top corners rounded with a flat bottom edge.
        canvas.save();
        canvas.clipRect(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.45f);
        canvas.drawRoundRect(rect, radius, radius, specular);
        canvas.restore();

        canvas.drawRoundRect(rect, edge, edge, rim);
    }
}
