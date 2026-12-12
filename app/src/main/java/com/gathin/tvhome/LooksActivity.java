package com.gathin.tvhome;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The first settings screen: three ready-made looks of Home as live miniatures, applied with one OK, and a row
 * of chips for the wallpaper, the clock, motion, the fine-tuning screen (LauncherSettingsActivity) and the TV's
 * own settings. Every choice is saved at once and counted in Config.SETTINGS_REVISION_KEY, so Home rebuilds
 * however this screen is left.
 */
public final class LooksActivity extends Activity {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    private static final int FINE_TUNE_REQUEST = 1;
    private static final String[] CLOCK_FORMATS = {"system", "24", "12"};
    private static final int[] CLOCK_LABELS = {
            R.string.looks_clock_auto, R.string.looks_clock_24, R.string.looks_clock_12};
    private static final int[] MOTION_LABELS = {R.string.motion_calm, R.string.motion_smooth, R.string.motion_live};

    private SharedPreferences choices;
    private final View[] cards = new View[Looks.ALL.length];
    private final TextView[] checks = new TextView[Looks.ALL.length];
    private final HomePreview[] minis = new HomePreview[Looks.ALL.length];
    private TextView chipWallpaper, chipClock, chipMotion;
    private Bitmap wallpaper;
    private java.io.File previewFile;
    /** Config.animations as of the last refresh: the focus zoom follows it without reading the config per key. */
    private boolean animate;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_looks);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);

        LinearLayout row = findViewById(R.id.lookCards);
        LayoutInflater inflater = LayoutInflater.from(this);
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < Looks.ALL.length; i++) {
            final int index = i;
            View card = inflater.inflate(R.layout.item_look, row, false);
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) card.getLayoutParams();
            if (i > 0) params.setMarginStart((int) (16 * d));
            row.addView(card, params);
            ((TextView) card.findViewById(R.id.lookName)).setText(Looks.ALL[i].name);
            checks[i] = card.findViewById(R.id.lookCheck);
            minis[i] = card.findViewById(R.id.lookScreen);
            card.setOnClickListener(v -> apply(index));
            card.setOnFocusChangeListener((v, focused) -> {
                float scale = focused ? 1.04f : 1f;
                if (animate) v.animate().scaleX(scale).scaleY(scale).setDuration(180).start();
                else { v.setScaleX(scale); v.setScaleY(scale); }
            });
            cards[i] = card;
        }

        chipWallpaper = findViewById(R.id.chipWallpaper);
        chipClock = findViewById(R.id.chipClock);
        chipMotion = findViewById(R.id.chipMotion);
        chipWallpaper.setOnClickListener(v -> open(new Intent(this, WallpaperPickerActivity.class)));
        chipClock.setOnClickListener(v -> nextClock());
        chipMotion.setOnClickListener(v -> nextMotion());
        findViewById(R.id.chipFineTune).setOnClickListener(v -> {
            try {
                startActivityForResult(new Intent(this, LauncherSettingsActivity.class).putExtras(getIntent()), FINE_TUNE_REQUEST);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
            }
        });
        findViewById(R.id.chipSaver).setOnClickListener(v -> open(new Intent(this, SaverActivity.class)));
        findViewById(R.id.chipTv).setOnClickListener(v ->
                open(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));
        // Spatial navigation keeps the same column between presets and quick choices.
        int current = currentLook(Config.load(this));
        cards[Math.max(0, current)].requestFocus();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (choices != null) refresh();
    }

    /** Fine-tuning asked to reorder apps on Home: pass that on and leave, Home enters reorder mode. */
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != FINE_TUNE_REQUEST || resultCode != RESULT_OK) return;
        setResult(RESULT_OK, data);
        if (data != null && data.getBooleanExtra(LauncherSettingsActivity.EXTRA_REORDER, false)) finish();
    }

    private void apply(int index) {
        Looks.Look look = Looks.ALL[index];
        SharedPreferences.Editor editor = choices.edit();
        look.apply(editor);
        editor.apply();
        changed();
        refresh();
        Toast.makeText(this, getString(R.string.look_applied, getString(look.name)), Toast.LENGTH_SHORT).show();
    }

    private void nextClock() {
        String current = Config.load(this).clockFormat;
        int i = 0;
        while (i < CLOCK_FORMATS.length && !CLOCK_FORMATS[i].equals(current)) i++;
        choices.edit().putString(Config.CLOCK_FORMAT_KEY, CLOCK_FORMATS[(i + 1) % CLOCK_FORMATS.length]).apply();
        changed();
        refresh();
    }

    private void nextMotion() {
        Config config = Config.load(this);
        int motion = (Looks.motion(config.animations, config.advancedEffects) + 1) % MOTION_LABELS.length;
        choices.edit().putBoolean("animations", Looks.animations(motion))
                .putBoolean("advanced_effects", Looks.advanced(motion)).apply();
        changed();
        refresh();
        if (motion == Looks.MOTION_LIVE) {
            Toast.makeText(this, R.string.advanced_effects_warning, Toast.LENGTH_LONG).show();
        }
    }

    /** Same as in LauncherSettingsActivity: count the change so Home rebuilds on its next resume. */
    private void changed() {
        setResult(RESULT_OK);
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
    }

    private int currentLook(Config config) {
        return Looks.match(config.sceneHome, config.columns, config.rowsBelowDock,
                choices.getString(Config.WALLPAPER_CHOICE_KEY, null), config.animations, config.advancedEffects);
    }

    private void refresh() {
        Config config = Config.load(this);
        animate = config.animations && !config.reducedMotion;
        int current = currentLook(config);
        for (int i = 0; i < checks.length; i++) {
            cards[i].setSelected(i == current);
            checks[i].setVisibility(i == current ? View.VISIBLE : View.INVISIBLE);
        }
        chipWallpaper.setText(wallpaperChip());
        int clock = 0;
        while (clock < CLOCK_FORMATS.length - 1 && !CLOCK_FORMATS[clock].equals(config.clockFormat)) clock++;
        if (!CLOCK_FORMATS[clock].equals(config.clockFormat)) clock = 0;
        chipClock.setText(getString(R.string.looks_clock, getString(CLOCK_LABELS[clock])));
        chipMotion.setText(getString(R.string.looks_motion,
                getString(MOTION_LABELS[Looks.motion(config.animations, config.advancedEffects)])));
        java.io.File file = LauncherSettingsActivity.rotationImage(this);
        if (!java.util.Objects.equals(file, previewFile)) {
            previewFile = file;
            wallpaper = LauncherSettingsActivity.decode(file, 480);
        }
        for (int i = 0; i < minis.length; i++) {
            Looks.Look look = Looks.ALL[i];
            minis[i].bind(getIntent(), look.wallpaper == null ? wallpaper : null, config.wallpaperDim, look.scene,
                    look.columns, look.rows, config.dockOpacity, config.clockFormat);
        }
    }

    /** The wallpaper in a few words for its chip: rotating, off, or which picture. */
    private CharSequence wallpaperChip() {
        String current = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        if (current == null) return getString(R.string.looks_wallpaper_rotation);
        if ("none".equals(current)) return getString(R.string.looks_wallpaper_none);
        java.io.File dir = Config.dir(this);
        java.util.List<java.io.File> images = dir == null ? java.util.Collections.emptyList()
                : WallpaperRotation.images(new java.io.File(dir, "wallpapers"));
        for (int i = 0; i < images.size(); i++) {
            if (images.get(i).getName().equals(current)) return getString(R.string.looks_wallpaper_picture, i + 1);
        }
        return LauncherSettingsActivity.wallpaperState(this, choices);
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}
