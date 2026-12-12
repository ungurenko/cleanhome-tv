package com.gathin.tvhome;

/**
 * The numbers behind the "Scene" home screen (config.xml, scene_home), kept apart from the views so they can be
 * checked without a device: where the row of cards scrolls to, and how dark an unfocused card is.
 */
final class SceneHome {
    /** An unfocused card is drawn at this share of its brightness; the focused one at full. */
    static final float REST_BRIGHTNESS = 0.6f;

    private SceneHome() {
    }

    /** Scroll to the leading edge while there are enough cards to fill the rest of the screen. */
    static int shelfDx(int cellLeft, int anchorPx, int right, int cellWidth, int remaining) {
        int distance = anchorDx(cellLeft, anchorPx);
        if (distance <= 0 || cellWidth <= 0) return distance;
        int gap = endSpacePx(right, remaining * cellWidth, anchorPx);
        return Math.max(0, distance - gap);
    }

    static int anchorDx(int cellLeft, int anchorPx) {
        return cellLeft - anchorPx;
    }

    /** Empty space that would follow the remaining cells if the focused cell moved to the anchor. */
    static int endSpacePx(int viewWidthPx, int contentWidthPx, int anchorPx) {
        return Math.max(0, viewWidthPx - contentWidthPx - anchorPx);
    }

    /**
     * The colour the scene's flood is tinted with: the app's colour with its brightness capped, and capped lower the
     * greyer it is. A vivid colour keeps most of its glow (up to 75% brightness); a white or grey banner (YouTube's
     * white, a monochrome logo) would flood the screen with white, so it is held to 45%. Hue and saturation stay.
     */
    static int floodTint(int color) {
        int r = (color >> 16) & 0xFF, g = (color >> 8) & 0xFF, b = color & 0xFF;
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        if (max == 0) return color | 0xFF000000;
        float saturation = (max - min) / (float) max;
        float cap = 0.45f + 0.30f * saturation;
        float value = max / 255f;
        float scale = Math.min(1f, cap / value);
        return 0xFF000000 | Math.round(r * scale) << 16 | Math.round(g * scale) << 8 | Math.round(b * scale);
    }

    /**
     * The alpha of a black layer over the card that draws it at the given brightness: 1 is untouched (no layer), 0 is
     * black. Black over a picture at alpha a is the picture times (1 - a), which is exactly what multiplying by a grey
     * did. Unlike a colour filter, changing a layer's alpha redraws nothing: the card's own drawing is left alone.
     */
    static float dimAlpha(float brightness) {
        return 1f - Math.max(0f, Math.min(1f, brightness));
    }
}
