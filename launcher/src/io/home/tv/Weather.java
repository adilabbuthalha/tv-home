package io.home.tv;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Local weather from Open-Meteo (free, no account, no key). Only the
 * city-level coordinates from Config.java are sent. Last result is cached so the
 * screen still shows something when the internet is down.
 */
public final class Weather {
    public static final class Data {
        public int temp, code, hi, lo; public boolean day = true;
        public int[] dCode = new int[0], dHi = new int[0], dLo = new int[0];
        public String[] dDate = new String[0];
        public long fetchedAt;
    }

    public interface Listener { void onWeather(Data d); }

    static final String URL_STR = "https://api.open-meteo.com/v1/forecast"
            + "?latitude=" + PrayerTimes.LAT + "&longitude=" + PrayerTimes.LNG
            + "&current=temperature_2m,weather_code,is_day"
            + "&daily=weather_code,temperature_2m_max,temperature_2m_min"
            + "&temperature_unit=" + Config.TEMP_UNIT + "&timezone=auto&forecast_days=4";

    public static Data cached(Context c) {
        String s = prefs(c).getString("json", null);
        if (s == null) return null;
        try { return parse(new JSONObject(s), prefs(c).getLong("at", 0)); } catch (Exception e) { return null; }
    }

    public static void refresh(Context c, Listener l) {
        final Context app = c.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            HttpURLConnection con = null;
            try {
                con = (HttpURLConnection) new URL(URL_STR).openConnection();
                con.setConnectTimeout(8000); con.setReadTimeout(8000);
                con.setRequestProperty("User-Agent", "home-tv-launcher");
                if (con.getResponseCode() != 200) return;
                InputStream in = con.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                String body = out.toString("UTF-8");
                long now = System.currentTimeMillis();
                Data d = parse(new JSONObject(body), now);
                prefs(app).edit().putString("json", body).putLong("at", now).apply();
                main.post(() -> l.onWeather(d));
            } catch (Exception ignored) {
            } finally { if (con != null) con.disconnect(); }
        }, "weather").start();
    }

    static Data parse(JSONObject j, long at) throws Exception {
        Data d = new Data();
        JSONObject cur = j.getJSONObject("current");
        d.temp = (int) Math.round(cur.getDouble("temperature_2m"));
        d.code = cur.getInt("weather_code");
        d.day = cur.optInt("is_day", 1) == 1;
        JSONObject daily = j.getJSONObject("daily");
        JSONArray codes = daily.getJSONArray("weather_code"), hi = daily.getJSONArray("temperature_2m_max"),
                lo = daily.getJSONArray("temperature_2m_min"), dates = daily.getJSONArray("time");
        int n = codes.length();
        d.dCode = new int[n]; d.dHi = new int[n]; d.dLo = new int[n]; d.dDate = new String[n];
        for (int i = 0; i < n; i++) {
            d.dCode[i] = codes.getInt(i);
            d.dHi[i] = (int) Math.round(hi.getDouble(i));
            d.dLo[i] = (int) Math.round(lo.getDouble(i));
            d.dDate[i] = dates.getString(i);
        }
        if (n > 0) { d.hi = d.dHi[0]; d.lo = d.dLo[0]; }
        d.fetchedAt = at;
        return d;
    }

    public static String describe(int code) {
        if (code == 0) return "Clear";
        if (code <= 2) return "Partly cloudy";
        if (code == 3) return "Cloudy";
        if (code == 45 || code == 48) return "Fog";
        if (code >= 51 && code <= 57) return "Drizzle";
        if ((code >= 61 && code <= 67) || (code >= 80 && code <= 82)) return "Rain";
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return "Snow";
        if (code >= 95) return "Thunderstorms";
        return "—";
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("weather", Context.MODE_PRIVATE); }
}
