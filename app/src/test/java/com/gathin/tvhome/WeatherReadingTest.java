package com.gathin.tvhome;

import static org.junit.Assert.*;
import org.junit.Test;

public class WeatherReadingTest {
    @Test public void keepsOnlyTenthsOfADegree() {
        assertEquals(55.8, WeatherReading.rounded(55.755), 0.00001);
        assertEquals(-73.9, WeatherReading.rounded(-73.941), 0.00001);
    }

    @Test public void hidesOldReadingsAndFutureTimestamps() {
        long now = 12_000_000;
        assertTrue(WeatherReading.fresh(now, now - 3_599_999));
        assertFalse(WeatherReading.fresh(now, now - 3_600_000));
        assertFalse(WeatherReading.fresh(now, now + 1));
        assertFalse(WeatherReading.fresh(now, 0));
    }

    @Test public void distinguishesSnowShowersRainAndFog() {
        assertEquals(R.string.weather_snow, WeatherReading.condition(71));
        assertEquals(R.string.weather_snow, WeatherReading.condition(86));
        assertEquals(R.string.weather_rain, WeatherReading.condition(81));
        assertEquals(R.string.weather_fog, WeatherReading.condition(45));
        assertEquals(R.string.weather_thunder, WeatherReading.condition(99));
        assertEquals(0, WeatherReading.condition(-1));
    }
}
