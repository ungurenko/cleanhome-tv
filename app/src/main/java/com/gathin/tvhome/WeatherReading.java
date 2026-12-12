package com.gathin.tvhome;

/** Open-Meteo weather codes and local display policy. */
final class WeatherReading {
    private WeatherReading() {}

    static double rounded(double value) {
        return Math.round(value * 10) / 10.0;
    }

    static int condition(int code) {
        if (code == 0) return R.string.weather_clear;
        if (code == 1 || code == 2) return R.string.weather_part;
        if (code == 3) return R.string.weather_cloud;
        if (code == 45 || code == 48) return R.string.weather_fog;
        if (code >= 71 && code <= 77 || code == 85 || code == 86) return R.string.weather_snow;
        if (code == 95 || code == 96 || code == 99) return R.string.weather_thunder;
        if (code >= 51 && code <= 67 || code >= 80 && code <= 82) return R.string.weather_rain;
        return 0;
    }

    static boolean fresh(long now, long saved) {
        return saved > 0 && now >= saved && now - saved < 3_600_000L;
    }

}
