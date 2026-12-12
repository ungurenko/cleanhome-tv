package com.gathin.tvhome;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.location.LocationManagerCompat;
import androidx.core.os.CancellationSignal;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** One foreground location fix, never background tracking. Manual search works without permission. */
public final class WeatherActivity extends Activity {
    private static final int REQUEST_LOCATION = 5;
    private TextView report;
    private EditText city;
    private LinearLayout results;
    private View forget;
    private CancellationSignal signal;
    private int generation;
    private final Runnable timeout = () -> located(null);

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_weather);
        report = findViewById(R.id.report);
        results = findViewById(R.id.results);
        city = findViewById(R.id.city);
        forget = findViewById(R.id.forget);
        View locate = findViewById(R.id.locate);
        locate.setOnClickListener(v -> locate());
        forget.setOnClickListener(v -> {
            cancel();
            Weather.forget(this);
            city.setText("");
            results.removeAllViews();
            locate.requestFocus();
            display();
        });
        city.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH && action != EditorInfo.IME_ACTION_DONE) return false;
            search();
            return true;
        });
        findViewById(R.id.search).setOnClickListener(v -> search());
        locate.requestFocus();
        display();
    }

    private void display() {
        forget.setVisibility(Weather.enabled(this) ? View.VISIBLE : View.GONE);
        report.setText(getString(R.string.saver_weather, Weather.summary(this)));
    }

    private void cancel() {
        generation++;
        Weather.MAIN.removeCallbacks(timeout);
        if (signal != null) signal.cancel();
        signal = null;
    }

    @Override protected void onStop() {
        cancel();
        super.onStop();
    }

    private void search() {
        cancel();
        results.removeAllViews();
        String query = city.getText().toString().trim();
        if (query.length() < 2) {
            report.setText(R.string.weather_short);
            city.requestFocus();
            return;
        }
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(city.getWindowToken(), 0);
        int request = generation;
        report.setText(R.string.weather_searching);
        Weather.search(query, Locale.getDefault().getLanguage(), places -> {
            if (request != generation) return;
            if (places == null || places.isEmpty()) {
                report.setText(places == null ? R.string.weather_error : R.string.weather_missing);
                return;
            }
            display();
            for (Weather.Place place : places) {
                TextView item = (TextView) getLayoutInflater().inflate(R.layout.item_city, results, false);
                item.setText(place.name);
                item.setOnClickListener(v -> select(place));
                results.addView(item);
            }
            results.getChildAt(0).requestFocus();
        });
    }

    private void select(Weather.Place place) {
        cancel();
        int request = generation;
        Weather.select(this, place);
        results.removeAllViews();
        findViewById(R.id.locate).requestFocus();
        forget.setVisibility(View.VISIBLE);
        report.setText(R.string.weather_loading);
        Weather.update(this, () -> {
            if (request != generation) return;
            if (Weather.current(this).isEmpty()) report.setText(R.string.weather_error);
            else display();
        });
    }

    private void locate() {
        cancel();
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_LOCATION);
            return;
        }
        report.setText(R.string.weather_locating);
        results.removeAllViews();
        LocationManager manager = getSystemService(LocationManager.class);
        try {
            String provider = manager.isProviderEnabled("fused") ? "fused" : LocationManager.NETWORK_PROVIDER;
            if (!manager.isProviderEnabled(provider)) { located(null); return; }
            signal = new CancellationSignal();
            int request = generation;
            Weather.MAIN.postDelayed(timeout, 12_000);
            LocationManagerCompat.getCurrentLocation(manager, provider, signal, Weather.MAIN::post,
                    fix -> { if (generation == request) located(fix); });
        } catch (RuntimeException unavailable) {
            located(null);
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(code, permissions, grants);
        if (code != REQUEST_LOCATION) return;
        if (grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) locate();
        else located(null);
    }

    @SuppressWarnings("deprecation")
    private void located(Location fix) {
        cancel();
        if (fix == null) {
            report.setText(R.string.weather_no_location);
            city.requestFocus();
            return;
        }
        double lat = WeatherReading.rounded(fix.getLatitude()), lon = WeatherReading.rounded(fix.getLongitude());
        int request = generation;
        String fallback = getString(R.string.weather_here);
        // Some TV builds ship without a geocoder. Coordinates suffice for weather.
        Weather.MAIN.postDelayed(() -> {
            if (request == generation) select(new Weather.Place(fallback, lat, lon));
        }, 2200);
        new Thread(() -> {
            String name = fallback;
            try {
                if (Geocoder.isPresent()) {
                    List<Address> matches = new Geocoder(getApplicationContext()).getFromLocation(lat, lon, 1);
                    if (matches != null && !matches.isEmpty() && matches.get(0).getLocality() != null)
                        name = matches.get(0).getLocality();
                }
            } catch (IOException | RuntimeException ignored) { }
            Weather.Place place = new Weather.Place(name, lat, lon);
            Weather.MAIN.post(() -> { if (request == generation) select(place); });
        }, "Weather city").start();
    }
}
