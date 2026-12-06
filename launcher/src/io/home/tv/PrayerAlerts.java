package io.home.tv;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Calendar;

/**
 * Small pop-up cards (prayer times, connection changes). Top right, closes on
 * Back/OK, fades out by itself. Prayer cards come 10 minutes before and at the time.
 */
public class PrayerAlerts extends BroadcastReceiver {
    static final String ACTION = "io.home.tv.PRAYER_ALERT";
    static final String JUMUAH = "Jumuah";
    static final long LEAD_MS = Config.ALERT_LEAD_MIN * 60000L;
    static final long SHOW_MS = 8000L;
    static final long STALE_MS = 2 * 60000L;
    static View showing;

    /** Set one exact alarm for the next prayer alert. */
    public static void scheduleNext(Context ctx) {
        long now = System.currentTimeMillis();
        long bestAt = Long.MAX_VALUE, bestPrayer = 0; String bestName = null; boolean bestLead = false;
        for (int dayOffset = 0; dayOffset <= 1; dayOffset++) {
            Calendar day = Calendar.getInstance();
            day.add(Calendar.DAY_OF_MONTH, dayOffset);
            if (Config.JUMUAH_REMIND_MIN >= 0 && day.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) {
                Calendar j = (Calendar) day.clone();
                j.set(Calendar.HOUR_OF_DAY, Config.JUMUAH_REMIND_MIN / 60);
                j.set(Calendar.MINUTE, Config.JUMUAH_REMIND_MIN % 60);
                j.set(Calendar.SECOND, 0); j.set(Calendar.MILLISECOND, 0);
                long jt = j.getTimeInMillis();
                if (jt > now + 1000 && jt < bestAt) { bestAt = jt; bestName = JUMUAH; bestLead = false; bestPrayer = jt; }
            }
            long[] t = PrayerTimes.forDay(day);
            for (int idx : PrayerTimes.PRAYERS) {
                long lead = t[idx] - LEAD_MS;
                if (Config.ALERT_LEAD_MIN > 0 && lead > now + 1000 && lead < bestAt) { bestAt = lead; bestName = PrayerTimes.NAMES[idx]; bestLead = true; bestPrayer = t[idx]; }
                if (t[idx] > now + 1000 && t[idx] < bestAt) { bestAt = t[idx]; bestName = PrayerTimes.NAMES[idx]; bestLead = false; bestPrayer = t[idx]; }
            }
        }
        if (bestName == null) return;
        Intent i = new Intent(ctx, PrayerAlerts.class).setAction(ACTION)
                .putExtra("name", bestName).putExtra("lead", bestLead)
                .putExtra("at", bestAt).putExtra("prayer", bestPrayer);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 1, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        ((AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE))
                .setExactAndAllowWhileIdle(AlarmManager.RTC, bestAt, pi);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        Context app = ctx.getApplicationContext();
        NetWatch.start(app);
        if (ACTION.equals(intent.getAction())) {
            long at = intent.getLongExtra("at", 0);
            boolean fresh = System.currentTimeMillis() - at < STALE_MS;
            PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
            if (fresh && pm.isInteractive()) {
                final PendingResult pr = goAsync();
                String name = intent.getStringExtra("name");
                boolean lead = intent.getBooleanExtra("lead", false);
                long prayerAt = intent.getLongExtra("prayer", at);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (JUMUAH.equals(name)) {
                        card(app, dot(app, MainActivity.GOLD), "Jumu'ah today",
                                (Config.JUMUAH_LABEL.isEmpty() ? "Friday prayer" : "Friday prayer at " + Config.JUMUAH_LABEL) + "  ·  Back to close", SHOW_MS, pr::finish);
                        Chime.play();
                        return;
                    }
                    boolean iftar = "Maghrib".equals(name) && Hijri.of(java.time.LocalDate.now())[1] == 9;
                    RingView ring = new RingView(app);
                    ring.setProgress(lead ? 0f : 1f);
                    ring.setCenter(lead ? String.valueOf(Config.ALERT_LEAD_MIN) : "", lead ? "min" : "");
                    if (lead) ring.animateTo(1f, SHOW_MS);
                    String title = lead ? (iftar ? "Iftar" : name) + " in " + Config.ALERT_LEAD_MIN + " minutes"
                            : (iftar ? "Iftar time  ·  Maghrib" : "It's time for " + name);
                    card(app, ring, title, DateFormat.format("h:mm a", prayerAt) + "  ·  Back to close", SHOW_MS, pr::finish);
                    // a soft chime at prayer time, but never at Fajr (people are asleep)
                    if (!lead && !"Fajr".equals(name)) Chime.play();
                });
            }
        }
        scheduleNext(app);
    }

    /** A small coloured dot to lead a card. */
    static View dot(Context ctx, int color) {
        float dp = ctx.getResources().getDisplayMetrics().density;
        FrameLayout f = new FrameLayout(ctx);
        View d = new View(ctx);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL); g.setColor(color);
        d.setBackground(g);
        f.addView(d, new FrameLayout.LayoutParams((int) (12 * dp), (int) (12 * dp), Gravity.CENTER));
        return f;
    }

    static void card(Context ctx, View leading, String title, String sub, long showMs) {
        card(ctx, leading, title, sub, showMs, () -> {});
    }

    static void card(Context ctx, View leading, String title, String sub, long showMs, Runnable done) {
        if (!Settings.canDrawOverlays(ctx)) { done.run(); return; }
        final WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
        final Handler h = new Handler(Looper.getMainLooper());
        h.post(() -> {
            if (showing != null) { try { wm.removeView(showing); } catch (Exception ignored) {} showing = null; }
            final float dp = ctx.getResources().getDisplayMetrics().density;

            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding((int) (18 * dp), (int) (14 * dp), (int) (24 * dp), (int) (14 * dp));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.argb(232, 20, 22, 27));
            bg.setCornerRadius(22 * dp);
            bg.setStroke(Math.max(1, (int) (0.75f * dp)), Color.argb(40, 255, 255, 255));
            card.setBackground(bg);

            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams((int) (46 * dp), (int) (46 * dp));
            rp.setMarginEnd((int) (16 * dp));
            card.addView(leading, rp);

            LinearLayout txt = new LinearLayout(ctx);
            txt.setOrientation(LinearLayout.VERTICAL);
            TextView tv = new TextView(ctx);
            tv.setText(title);
            tv.setTextColor(Color.WHITE);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
            tv.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            TextView sv = new TextView(ctx);
            sv.setText(sub);
            sv.setTextColor(Color.argb(150, 255, 255, 255));
            sv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            sv.setPadding(0, (int) (3 * dp), 0, 0);
            txt.addView(tv); txt.addView(sv);
            card.addView(txt);

            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.END;
            lp.x = (int) (40 * dp); lp.y = (int) (36 * dp);

            final boolean[] gone = {false};
            final Runnable dismiss = () -> {
                if (gone[0]) return; gone[0] = true;
                card.animate().alpha(0f).translationX(24 * dp).setDuration(260)
                        .withEndAction(() -> {
                            try { wm.removeView(card); } catch (Exception ignored) {}
                            if (showing == card) showing = null;
                            done.run();
                        }).start();
            };
            card.setFocusable(true);
            card.setFocusableInTouchMode(true);
            card.setOnKeyListener((v, code, ev) -> {
                if (ev.getAction() == KeyEvent.ACTION_UP) dismiss.run();
                return true;
            });

            card.setAlpha(0f); card.setTranslationX(24 * dp);
            wm.addView(card, lp);
            showing = card;
            card.requestFocus();
            card.animate().alpha(1f).translationX(0).setDuration(320).start();
            // This TV's screenshot tool can't see overlay windows; keep a picture of the card for checking.
            card.postDelayed(() -> snapshot(ctx, card), 700);
            h.postDelayed(dismiss, showMs);
        });
    }

    static void snapshot(Context ctx, View v) {
        try {
            if (v.getWidth() == 0) return;
            Bitmap bmp = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
            v.draw(new Canvas(bmp));
            File f = new File(ctx.getExternalFilesDir(null), "last-alert.png");
            try (FileOutputStream o = new FileOutputStream(f)) { bmp.compress(Bitmap.CompressFormat.PNG, 100, o); }
        } catch (Exception ignored) {}
    }
}
