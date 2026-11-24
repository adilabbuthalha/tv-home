package io.home.tv;

import android.content.Context;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

/**
 * Watches the connection. The home screen shows it in the status row; if the
 * internet drops for more than 10 s a small card says so (over any app), and
 * another says when it's back.
 */
public final class NetWatch {
    public interface Listener { void onNet(boolean online, int bars, String ssid); }
    static final long DROP_GRACE_MS = 10_000;

    static boolean started, online = true, alerted;
    static Listener listener;
    static final Handler h = new Handler(Looper.getMainLooper());
    static Context app;

    static final Runnable announceDrop = () -> {
        if (!online) {
            alerted = true;
            PrayerAlerts.card(app, PrayerAlerts.dot(app, Color.rgb(240, 170, 90)),
                    "No internet connection", "Check the router  ·  Back to close", 7000);
        }
    };

    public static void start(Context c) {
        if (started) return;
        started = true;
        app = c.getApplicationContext();
        ConnectivityManager cm = (ConnectivityManager) app.getSystemService(Context.CONNECTIVITY_SERVICE);
        online = isOnline(cm);
        NetworkRequest req = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build();
        cm.registerNetworkCallback(req, new ConnectivityManager.NetworkCallback() {
            @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities nc) { h.post(NetWatch::refresh); }
            @Override public void onLost(Network n) { h.post(NetWatch::refresh); }
            @Override public void onAvailable(Network n) { h.post(NetWatch::refresh); }
        });
    }

    static boolean isOnline(ConnectivityManager cm) {
        Network n = cm.getActiveNetwork();
        if (n == null) return false;
        NetworkCapabilities nc = cm.getNetworkCapabilities(n);
        return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    static void refresh() {
        ConnectivityManager cm = (ConnectivityManager) app.getSystemService(Context.CONNECTIVITY_SERVICE);
        boolean now = isOnline(cm);
        if (now != online) {
            online = now;
            if (!now) h.postDelayed(announceDrop, DROP_GRACE_MS);
            else {
                h.removeCallbacks(announceDrop);
                if (alerted) {
                    alerted = false;
                    PrayerAlerts.card(app, PrayerAlerts.dot(app, Color.rgb(140, 210, 160)),
                            "Back online", ssid() + "  ·  Back to close", 5000);
                }
            }
        }
        notifyListener();
    }

    static void notifyListener() { if (listener != null) listener.onNet(online, bars(), ssid()); }

    @SuppressWarnings("deprecation")
    static int bars() {
        try {
            WifiInfo wi = ((WifiManager) app.getSystemService(Context.WIFI_SERVICE)).getConnectionInfo();
            if (wi == null || wi.getRssi() <= -126) return online ? 4 : 0;
            return WifiManager.calculateSignalLevel(wi.getRssi(), 4) + 1;
        } catch (Exception e) { return 0; }
    }

    @SuppressWarnings("deprecation")
    static String ssid() {
        try {
            WifiInfo wi = ((WifiManager) app.getSystemService(Context.WIFI_SERVICE)).getConnectionInfo();
            String s = wi == null ? "" : wi.getSSID();
            if (s == null || s.contains("unknown")) return "Wi-Fi";
            return s.replace("\"", "");
        } catch (Exception e) { return "Wi-Fi"; }
    }
}
