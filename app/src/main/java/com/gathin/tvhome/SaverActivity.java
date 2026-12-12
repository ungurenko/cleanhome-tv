package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Choose a scene for both the system dream and the Home idle clock. */
public final class SaverActivity extends Activity {
    // Saved styles are stable: 0 classic, 1 bay, 2 orbit, 3 north, 4 hearth.
    static final int HEARTH = 4;
    static final String STYLE = "saver_style";
    static final String IDLE = "saver_idle_minutes";
    private static final int[] INTERVALS = {0, 1, 5, 10, 15, 30};
    private static final int[] NAMES = {R.string.saver_bay, R.string.saver_orbit, R.string.saver_north, R.string.saver_hearth};
    private final View[] cards = new View[NAMES.length];
    private final ArtClock[] miniatures = new ArtClock[NAMES.length];
    private SharedPreferences choices;
    private TextView plain, idle, weather;
    private int minutes;

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_saver);
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        Config config = Config.load(this);
        minutes = config.homeIdleClockMinutes;
        LinearLayout row = findViewById(R.id.saverCards);
        for (int i = 0; i < cards.length; i++) {
            int style = i + 1;
            LinearLayout card = (LinearLayout) getLayoutInflater().inflate(R.layout.item_look, row, false);
            if (i > 0) ((LinearLayout.LayoutParams) card.getLayoutParams())
                    .setMarginStart(Math.round(16 * getResources().getDisplayMetrics().density));
            View placeholder = card.findViewById(R.id.lookScreen);
            card.removeView(placeholder);
            miniatures[i] = new ArtClock(this, style, config, true);
            card.addView(miniatures[i], 0, placeholder.getLayoutParams());
            TextView title = card.findViewById(R.id.lookName);
            title.setAutoSizeTextTypeUniformWithConfiguration(14, 17, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            title.setText(NAMES[i]);
            card.setOnClickListener(v -> choose(style));
            cards[i] = card;
            row.addView(card);
        }
        plain = findViewById(R.id.plain);
        plain.setOnClickListener(v -> choose(0));
        idle = findViewById(R.id.idle);
        idle.setOnClickListener(v -> {
            int next = 0;
            for (int interval : INTERVALS) {
                if (interval > minutes) { next = interval; break; }
            }
            minutes = next;
            choices.edit().putInt(IDLE, minutes).putLong(Config.SETTINGS_REVISION_KEY,
                    choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
            refresh();
        });
        findViewById(R.id.preview).setOnClickListener(v -> startActivity(new Intent(this, ClockActivity.class)));
        weather = findViewById(R.id.weather);
        weather.setOnClickListener(v -> startActivity(new Intent(this, WeatherActivity.class)));
        int style = choices.getInt(STYLE, 0);
        cards[style > 0 && style <= cards.length ? style - 1 : 0].requestFocus();
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }

    private void choose(int style) {
        choices.edit().putInt(STYLE, style).apply();
        refresh();
    }

    private void refresh() {
        int selected = choices.getInt(STYLE, 0);
        String report = Weather.current(this);
        for (int i = 0; i < cards.length; i++) {
            miniatures[i].setWeather(report);
            cards[i].setSelected(i + 1 == selected);
            cards[i].findViewById(R.id.lookCheck).setVisibility(i + 1 == selected ? View.VISIBLE : View.INVISIBLE);
        }
        String mark = selected == 0 ? getString(R.string.wallpaper_picker_check) + "  " : "";
        plain.setText(getString(R.string.saver_original, mark));
        idle.setText(minutes == 0 ? getString(R.string.saver_idle_off) : getString(R.string.saver_idle, minutes));
        weather.setText(getString(R.string.saver_weather, Weather.summary(this)));
        ((TextView) findViewById(R.id.saverInfo)).setText(selected == HEARTH
                ? R.string.saver_hearth_info : R.string.saver_info);
    }
}
