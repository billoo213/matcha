package com.matcha.launcher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Open-Meteo : gratuit, sans clé API. */
final class WeatherApi {
    static final ExecutorService EXEC = Executors.newFixedThreadPool(2);

    private WeatherApi() {}

    static final class City {
        String name, admin, country;
        double lat, lon;

        String label() {
            StringBuilder sb = new StringBuilder(name);
            if (admin != null && !admin.isEmpty() && !admin.equals(name)) sb.append(", ").append(admin);
            if (country != null && !country.isEmpty()) sb.append(", ").append(country);
            return sb.toString();
        }
    }

    static String get(String u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setRequestProperty("User-Agent", "LauncherMatcha/1.0");
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream bo = new ByteArrayOutputStream()) {
            byte[] b = new byte[4096];
            int n;
            while ((n = in.read(b)) > 0) bo.write(b, 0, n);
            return bo.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    static List<City> searchCities(String q) throws Exception {
        String url = "https://geocoding-api.open-meteo.com/v1/search?name="
                + URLEncoder.encode(q, "UTF-8") + "&count=8&language=fr&format=json";
        JSONObject o = new JSONObject(get(url));
        List<City> out = new ArrayList<>();
        JSONArray arr = o.optJSONArray("results");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject r = arr.getJSONObject(i);
            City c = new City();
            c.name = r.optString("name");
            c.admin = r.optString("admin1", "");
            c.country = r.optString("country", "");
            c.lat = r.getDouble("latitude");
            c.lon = r.getDouble("longitude");
            out.add(c);
        }
        return out;
    }

    static String forecast(String lat, String lon) throws IOException {
        String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                + "&current=temperature_2m,apparent_temperature,relative_humidity_2m,is_day,weather_code,wind_speed_10m"
                + "&daily=weather_code,temperature_2m_max,temperature_2m_min"
                + "&timezone=auto&forecast_days=5";
        return get(url);
    }

    static String fmt(double v) {
        return String.format(Locale.US, "%.4f", v);
    }
}
