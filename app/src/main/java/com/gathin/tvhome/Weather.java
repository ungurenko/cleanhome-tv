package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import javax.net.ssl.HttpsURLConnection;

/** Opt-in Open-Meteo weather. Only the settings screen can choose a place. */
final class Weather {
    static final ExecutorService IO = Executors.newSingleThreadExecutor();
    static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final long MINUTE = 60_000L;
    private static final String PLACE = "place", LAT = "lat", LON = "lon", AT = "at", TRIED = "tried";
    private static final String TEMP = "temperature", CODE = "weather_code";
    private static int generation;

    static final class Place {
        final String name;
        final double lat, lon;
        Place(String name, double lat, double lon) {
            if (!(Math.abs(lat) <= 90 && Math.abs(lon) <= 180)) throw new IllegalArgumentException();
            this.name = name;
            this.lat = WeatherReading.rounded(lat);
            this.lon = WeatherReading.rounded(lon);
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("saver_weather", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context context) {
        return prefs(context).contains(PLACE);
    }

    static int symbol(Context context) {
        return WeatherReading.condition(prefs(context).getInt(CODE, -1));
    }

    static String current(Context context) {
        SharedPreferences p = prefs(context);
        if (!p.contains(PLACE) || !WeatherReading.fresh(System.currentTimeMillis(), p.getLong(AT, 0))) return "";
        int temperature = p.getInt(TEMP, 0);
        int description = symbol(context);
        return (temperature > 0 ? "+" : temperature < 0 ? "−" : "") + Math.abs(temperature) + "°"
                + (description == 0 ? "" : "  " + context.getString(description));
    }

    static String summary(Context context) {
        if (!enabled(context)) return context.getString(R.string.weather_off);
        String name = prefs(context).getString(PLACE, "");
        String report = current(context);
        return report.isEmpty() ? name : name + "   " + report;
    }

    static void forget(Context context) {
        generation++;
        prefs(context).edit().clear().apply();
    }

    static void select(Context context, Place place) {
        generation++;
        prefs(context).edit().clear().putString(PLACE, place.name)
                .putInt(LAT, (int) Math.round(place.lat * 10)).putInt(LON, (int) Math.round(place.lon * 10)).apply();
    }

    /** Called on the main thread while viewing a scene. Failed requests back off for five minutes. */
    static void update(Context context, Runnable done) {
        SharedPreferences p = prefs(context);
        long now = System.currentTimeMillis();
        if (!p.contains(PLACE) || recent(now, p.getLong(AT, 0), 30) || recent(now, p.getLong(TRIED, 0), 5)) {
            done.run();
            return;
        }
        p.edit().putLong(TRIED, now).apply();
        int request = generation;
        String url = "https://api.open-meteo.com/v1/forecast?latitude=" + p.getInt(LAT, 0) / 10.0
                + "&longitude=" + p.getInt(LON, 0) / 10.0 + "&current=temperature_2m,weather_code";
        IO.execute(() -> {
            try {
                JSONObject current = get(url).getJSONObject("current");
                double degrees = current.getDouble("temperature_2m");
                if (!(degrees >= -100 && degrees <= 70)) throw new IOException("Temperature out of range");
                int code = current.getInt(CODE);
                MAIN.post(() -> {
                    if (generation != request) return;
                    p.edit().putInt(TEMP, (int) Math.round(degrees)).putInt(CODE, code)
                            .putLong(AT, System.currentTimeMillis()).apply();
                    done.run();
                });
            } catch (Exception unavailable) {
                MAIN.post(() -> { if (generation == request) done.run(); });
            }
        });
    }

    private static boolean recent(long now, long at, int minutes) {
        return at > 0 && now >= at && now - at < minutes * MINUTE;
    }

    static void search(String city, String language, Consumer<List<Place>> done) {
        IO.execute(() -> {
            List<Place> places = new ArrayList<>();
            try {
                JSONObject response = get("https://geocoding-api.open-meteo.com/v1/search?count=5&language="
                        + Uri.encode(language) + "&name=" + Uri.encode(city));
                JSONArray results = response.optJSONArray("results");
                for (int i = 0; results != null && i < results.length(); i++) {
                    JSONObject row = results.getJSONObject(i);
                    String name = row.getString("name");
                    String area = row.optString("admin1");
                    if (!area.isEmpty() && !area.equals(name)) name += ", " + area;
                    if (row.has("country")) name += ", " + row.getString("country");
                    places.add(new Place(name, row.getDouble("latitude"), row.getDouble("longitude")));
                }
                MAIN.post(() -> done.accept(places));
            } catch (Exception unavailable) {
                MAIN.post(() -> done.accept(null));
            }
        });
    }

    private static JSONObject get(String address) throws Exception {
        HttpsURLConnection conn = (HttpsURLConnection) new URL(address).openConnection();
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(7000);
        conn.setInstanceFollowRedirects(false);
        try {
            if (conn.getResponseCode() != 200) throw new IOException("Open-Meteo unavailable");
            try (BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder body = new StringBuilder();
                char[] buffer = new char[2048];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    if (body.length() + n > 65536) throw new IOException("Oversized response");
                    body.append(buffer, 0, n);
                }
                return new JSONObject(body.toString());
            }
        } finally {
            conn.disconnect();
        }
    }
}
