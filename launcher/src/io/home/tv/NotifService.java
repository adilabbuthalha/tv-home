package io.home.tv;

import android.app.Notification;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.ArrayList;
import java.util.List;

/**
 * Lets the home screen show the TV's notifications (the stock launcher that
 * used to show them is disabled). Read-only: nothing leaves the TV.
 */
public class NotifService extends NotificationListenerService {
    public interface Listener { void onChanged(); }
    static NotifService instance;
    static Listener listener;

    @Override public void onListenerConnected() { instance = this; changed(); }
    @Override public void onListenerDisconnected() { instance = null; changed(); }
    @Override public void onNotificationPosted(StatusBarNotification sbn) { changed(); }
    @Override public void onNotificationRemoved(StatusBarNotification sbn) { changed(); }

    static void changed() { if (listener != null) listener.onChanged(); }

    /** Notifications worth showing: not ongoing, with a title, not our own. */
    public static List<StatusBarNotification> visible() {
        List<StatusBarNotification> out = new ArrayList<>();
        NotifService s = instance;
        if (s == null) return out;
        try {
            for (StatusBarNotification n : s.getActiveNotifications()) {
                if (n.isOngoing() || "io.home.tv".equals(n.getPackageName())) continue;
                CharSequence t = n.getNotification().extras.getCharSequence(Notification.EXTRA_TITLE);
                if (t == null || t.length() == 0) continue;
                if ((n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) != 0) continue;
                out.add(n);
            }
        } catch (Exception ignored) {}
        out.sort((a, b) -> Long.compare(b.getPostTime(), a.getPostTime()));
        return out;
    }

    public static void dismiss(StatusBarNotification n) {
        NotifService s = instance;
        if (s != null) try { s.cancelNotification(n.getKey()); } catch (Exception ignored) {}
    }
}
