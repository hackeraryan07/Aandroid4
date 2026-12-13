package com.mycompany.myapp.hardware;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fetches live local weather using free, zero-API-key, zero-GPS endpoints.
 * Falls back gracefully when offline.
 */
public class WeatherHelper {

    public interface Callback {
        void onWeatherUpdated(String summaryText, boolean isRainy, boolean isCold);
    }

    private final Context appContext;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public WeatherHelper(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public void fetchWeather(final Callback callback) {
        executor.execute(new Runnable() {
            @Override
            public void run() {
                String result = tryWttrIn();
                if (result == null) {
                    result = tryOpenMeteoViaIp();
                }
                if (result != null && callback != null) {
                    final String summary = result;
                    String lower = summary.toLowerCase();
                    final boolean rainy = lower.contains("rain") || lower.contains("drizzle")
                            || lower.contains("shower") || lower.contains("storm");
                    final boolean cold = isColdTemp(summary);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onWeatherUpdated(summary, rainy, cold);
                        }
                    });
                }
            }
        });
    }

    private String tryWttrIn() {
        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://wttr.in/?format=%t|%C");
            conn = (HttpURLConnection) url.openConnection();
            TlsHelper.configureConnection(appContext, conn);
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("User-Agent", "curl/8.0");
            if (conn.getResponseCode() != 200) {
                return null;
            }
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                String line = br.readLine();
                if (line == null) return null;
                String[] parts = line.trim().split("\\|");
                if (parts.length >= 2) {
                    String temp = parts[0].trim().replace("+", "");
                    String cond = parts[1].trim();
                    if (!temp.isEmpty() && !cond.isEmpty() && temp.length() <= 12) {
                        return temp + " • " + cond;
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    private String tryOpenMeteoViaIp() {
        try {
            JSONObject geo = fetchJson("https://ipwho.is/");
            if (geo == null || !geo.optBoolean("success", false)) {
                return null;
            }
            double lat = geo.optDouble("latitude", Double.NaN);
            double lon = geo.optDouble("longitude", Double.NaN);
            if (Double.isNaN(lat) || Double.isNaN(lon)) {
                return null;
            }
            JSONObject weather = fetchJson("https://api.open-meteo.com/v1/forecast?latitude="
                    + lat + "&longitude=" + lon + "&current_weather=true");
            if (weather == null) return null;
            JSONObject cur = weather.optJSONObject("current_weather");
            if (cur == null) return null;
            int tempC = (int) Math.round(cur.optDouble("temperature", 0.0));
            int code = cur.optInt("weathercode", 0);
            return tempC + "°C • " + describeWmoCode(code);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private JSONObject fetchJson(String endpoint) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            TlsHelper.configureConnection(appContext, conn);
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("User-Agent", "DeskBuddy-Android");
            if (conn.getResponseCode() != 200) return null;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
            }
            return new JSONObject(sb.toString());
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String describeWmoCode(int code) {
        if (code == 0) return "Clear";
        if (code <= 3) return "Cloudy";
        if (code <= 48) return "Foggy";
        if (code <= 67) return "Rain";
        if (code <= 77) return "Snow";
        if (code <= 82) return "Showers";
        return "Storm";
    }

    private static boolean isColdTemp(String summary) {
        try {
            String digits = summary.split("°")[0].replaceAll("[^0-9-]", "");
            if (!digits.isEmpty()) {
                return Integer.parseInt(digits) <= 18;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public void release() {
        executor.shutdownNow();
    }
}
