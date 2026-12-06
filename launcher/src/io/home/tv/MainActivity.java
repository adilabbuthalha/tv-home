package io.home.tv;

import android.app.Activity;
import android.app.Notification;
import android.content.Context;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;
import android.service.notification.StatusBarNotification;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Home screen (960 x 540 dp):
 *   left:  time, Gregorian + Hijri date, weather with 3-day outlook, month calendar
 *   right: prayer sky card (period, time left, sun's arc, today's times)
 *   bottom: dock (YouTube, Live TV, All Apps, Settings)
 */
public class MainActivity extends Activity {
    static final String YOUTUBE = "com.google.android.youtube.tv";
    static final String LIVE_TV = "com.mediatek.wwtv.tvcenter";
    static final String SETTINGS = "com.android.tv.settings";

    static final int GOLD = Color.rgb(232, 211, 162);
    static final int DIM = Color.argb(160, 255, 255, 255);
    static final long WALL_EVERY_MS = 90_000L;
    static final long WEATHER_EVERY_MS = 30 * 60_000L;

    final Handler h = new Handler(Looper.getMainLooper());
    final java.util.concurrent.ExecutorService decoder = java.util.concurrent.Executors.newSingleThreadExecutor();
    float dp;
    FrameLayout root;
    ImageView wallA, wallB;
    int wallIndex = 0;
    final List<Integer> walls = new ArrayList<>();

    TextView clock, ampm, dateLine, hijriLine;
    LinearLayout weatherRow; WeatherIcon wIcon; TextView wTemp, wDesc; LinearLayout wDays;
    MiniArc arc; TextView periodText;
    LinearLayout week; int weekBuiltForDay = -1;
    PrayerRow prayers;
    int accent = GOLD;
    static final int MOON = Color.rgb(198, 210, 236);
    LinearLayout dock;
    FrameLayout appsPanel;      // any full-screen panel: all apps, search, inputs, notifications
    View returnFocus;
    StatusIcon wifiIcon, bellIcon; TextView netLabel;
    View nightDim, nightWarm; int nightState = -1;          // -1 unknown, 0 day, 1 night
    TextView ramadanLine, occasionLine;
    LinearLayout ayahCard; TextView ayahRef, ayahAr, ayahEn; long ayahDay = Long.MIN_VALUE;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        for (int i = 1; i <= 60; i++) {
            int id = getResources().getIdentifier(String.format(Locale.US, "wp_%02d", i), "drawable", getPackageName());
            if (id != 0) walls.add(id);
        }
        Collections.shuffle(walls);
        buildUi();
        Weather.Data cached = Weather.cached(this);
        if (cached != null) showWeather(cached);
        PrayerAlerts.scheduleNext(this);
        NetWatch.start(this);
        NetWatch.listener = this::onNet;
        NetWatch.notifyListener();
        NotifService.listener = () -> h.post(this::refreshBell);
        refreshBell();
    }

    @Override protected void onResume() {
        super.onResume();
        tick.run();
        h.postDelayed(rotate, WALL_EVERY_MS);
        weatherTick.run();
        if (appsPanel == null && dock.getChildCount() > 0) dock.getChildAt(0).requestFocus();
    }

    @Override protected void onPause() {
        super.onPause();
        h.removeCallbacks(tick);
        h.removeCallbacks(rotate);
        h.removeCallbacks(weatherTick);
    }

    @Override public void onBackPressed() { if (appsPanel != null) closeApps(); }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (appsPanel != null) closeApps();
        if (dock.getChildCount() > 0) dock.getChildAt(0).requestFocus();
    }

    // ------------------------------------------------------------------ helpers
    int px(float d) { return Math.round(d * dp); }

    TextView text(float sp, int color, String family) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(family, Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        t.setShadowLayer(px(6), 0, px(1), Color.argb(120, 0, 0, 0));
        return t;
    }

    FrameLayout.LayoutParams lp(int w, int h, int gravity, float l, float t, float r, float b) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, h, gravity);
        p.setMargins(px(l), px(t), px(r), px(b));
        return p;
    }

    // ------------------------------------------------------------------ layout
    void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        wallA = new ImageView(this); wallB = new ImageView(this);
        for (ImageView v : new ImageView[]{wallA, wallB}) {
            v.setScaleType(ImageView.ScaleType.CENTER_CROP);
            root.addView(v, new FrameLayout.LayoutParams(-1, -1));
        }
        wallB.setAlpha(0f);
        if (!walls.isEmpty()) wallA.setImageBitmap(loadWall(walls.get(0)));

        View top = new View(this);
        top.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(165, 0, 0, 0), Color.argb(90, 0, 0, 0), Color.argb(0, 0, 0, 0)}));
        root.addView(top, new FrameLayout.LayoutParams(-1, px(330), Gravity.TOP));
        View bottom = new View(this);
        bottom.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{Color.argb(225, 0, 0, 0), Color.argb(170, 0, 0, 0), Color.argb(0, 0, 0, 0)}));
        root.addView(bottom, new FrameLayout.LayoutParams(-1, px(300), Gravity.BOTTOM));
        // night mode: a dark layer and a warm amber layer over the picture, faded in after 9pm
        nightDim = new View(this); nightDim.setBackgroundColor(Color.rgb(4, 3, 2)); nightDim.setAlpha(0f);
        nightWarm = new View(this); nightWarm.setBackgroundColor(Color.rgb(255, 140, 40)); nightWarm.setAlpha(0f);
        root.addView(nightDim, new FrameLayout.LayoutParams(-1, -1));
        root.addView(nightWarm, new FrameLayout.LayoutParams(-1, -1));

        root.addView(buildClock(), lp(-2, -2, Gravity.TOP | Gravity.START, 56, 26, 0, 0));
        root.addView(buildAyahCard(), lp(px(400), -2, Gravity.TOP | Gravity.END, 0, 152, 56, 0));
        root.addView(buildStatus(), lp(-2, -2, Gravity.TOP | Gravity.END, 0, 26, 50, 0));
        root.addView(weatherRow, lp(-2, -2, Gravity.TOP | Gravity.END, 0, 96, 56, 0));
        prayers = new PrayerRow(this);
        root.addView(prayers, lp(-1, px(76), Gravity.BOTTOM, 40, 0, 40, 130));
        root.addView(buildDock(), lp(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, 0, 0, 2));
        setContentView(root);
    }

    View buildClock() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.BOTTOM);
        clock = text(72, Color.WHITE, "sans-serif-thin");
        clock.setLetterSpacing(-0.02f);
        ampm = text(20, DIM, "sans-serif-light");
        ampm.setPadding(px(8), 0, 0, px(10));
        row.addView(clock); row.addView(ampm);
        dateLine = text(19, Color.WHITE, "sans-serif-light");
        dateLine.setPadding(0, px(4), 0, 0);
        hijriLine = text(16, GOLD, "sans-serif-light");
        hijriLine.setPadding(0, px(5), 0, 0);
        col.addView(row); col.addView(dateLine); col.addView(hijriLine);

        // where we are in the day: tiny sun path + "Duha · 19 min until Dhuhr"
        LinearLayout prow = new LinearLayout(this);
        prow.setGravity(Gravity.CENTER_VERTICAL);
        prow.setPadding(0, px(18), 0, 0);
        arc = new MiniArc(this);
        prow.addView(arc, new LinearLayout.LayoutParams(px(46), px(24)));
        periodText = text(15, Color.WHITE, "sans-serif");
        periodText.setPadding(px(12), 0, 0, 0);
        prow.addView(periodText);
        col.addView(prow);

        // this week, with the Hijri day under each date
        week = new LinearLayout(this);
        week.setPadding(0, px(18), 0, 0);
        col.addView(week);

        // the next Islamic occasion, and (in Ramadan only) the suhoor / iftar countdown
        occasionLine = text(12, DIM, "sans-serif");
        occasionLine.setPadding(0, px(8), 0, 0);
        occasionLine.setSingleLine(true);
        col.addView(occasionLine);
        ramadanLine = text(14, GOLD, "sans-serif-medium");
        ramadanLine.setPadding(0, px(10), 0, 0);
        ramadanLine.setSingleLine(true);
        ramadanLine.setVisibility(View.GONE);
        col.addView(ramadanLine);

        // weather: now + 3-day outlook on one quiet line
        weatherRow = new LinearLayout(this);
        weatherRow.setGravity(Gravity.CENTER_VERTICAL);
        weatherRow.setPadding(0, 0, 0, 0);
        wIcon = new WeatherIcon(this);
        weatherRow.addView(wIcon, new LinearLayout.LayoutParams(px(32), px(32)));
        wTemp = text(30, Color.WHITE, "sans-serif-thin");
        wTemp.setPadding(px(8), 0, px(10), 0);
        weatherRow.addView(wTemp);
        wDesc = text(13, DIM, "sans-serif");
        weatherRow.addView(wDesc);
        View sep = new View(this);
        sep.setBackgroundColor(Color.argb(50, 255, 255, 255));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(Math.max(1, px(0.75f)), px(28));
        sp.setMargins(px(16), 0, px(16), 0);
        weatherRow.addView(sep, sp);
        wDays = new LinearLayout(this);
        weatherRow.addView(wDays);
        weatherRow.setVisibility(View.INVISIBLE);
        return col;
    }

    /** A small card with the day's ayah or dua: Arabic, then the English, then the reference. */
    View buildAyahCard() {
        ayahCard = new LinearLayout(this);
        ayahCard.setOrientation(LinearLayout.VERTICAL);
        ayahCard.setPadding(px(18), px(12), px(18), px(13));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(118, 10, 12, 16)); bg.setCornerRadius(px(18));
        bg.setStroke(Math.max(1, px(0.75f)), Color.argb(34, 255, 255, 255));
        ayahCard.setBackground(bg);
        ayahRef = text(10, GOLD, "sans-serif-medium");
        ayahRef.setLetterSpacing(0.14f);
        ayahAr = text(19, Color.WHITE, "serif");
        ayahAr.setGravity(Gravity.RIGHT);
        ayahAr.setTextDirection(View.TEXT_DIRECTION_RTL);
        ayahAr.setLineSpacing(0, 1.25f);
        ayahAr.setMaxLines(4);
        ayahAr.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ayahAr.setPadding(0, px(7), 0, px(7));
        ayahEn = text(12, Color.argb(205, 255, 255, 255), "sans-serif-light");
        ayahEn.setMaxLines(3);
        ayahEn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        ayahCard.addView(ayahRef); ayahCard.addView(ayahAr); ayahCard.addView(ayahEn);
        return ayahCard;
    }

    void showAyah(LocalDate d) {
        long key = d.toEpochDay();
        if (key == ayahDay) return;
        ayahDay = key;
        String[] a = Ayahs.forDay(d);
        ayahRef.setText("DAILY AYAH  ·  QURAN " + a[0].replace("-", "–"));
        ayahAr.setText(a[1]);
        ayahEn.setText(a[2]);
    }

    void showWeather(Weather.Data d) {
        weatherRow.setVisibility(View.VISIBLE);
        wIcon.set(d.code, d.day);
        wTemp.setText(d.temp + "°");
        wDesc.setText(Weather.describe(d.code) + "\nH " + d.hi + "°   L " + d.lo + "°");
        wDesc.setLineSpacing(px(3), 1f);
        wDays.removeAllViews();
        for (int i = 1; i < Math.min(4, d.dCode.length); i++) {
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            TextView day = text(9.5f, DIM, "sans-serif-medium");
            day.setLetterSpacing(0.14f);
            day.setSingleLine(true);
            day.setText(LocalDate.parse(d.dDate[i]).getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.US).toUpperCase(Locale.US));
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(0, px(4), 0, 0);
            WeatherIcon ic = new WeatherIcon(this); ic.set(d.dCode[i], true);
            TextView hl = text(12, Color.WHITE, "sans-serif-light");
            hl.setSingleLine(true);
            hl.setText(d.dHi[i] + "°  " + d.dLo[i] + "°");
            hl.setPadding(px(5), 0, 0, 0);
            line.addView(ic, new LinearLayout.LayoutParams(px(16), px(16)));
            line.addView(hl);
            c.addView(day); c.addView(line);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
            cp.setMarginStart(px(i == 1 ? 0 : 18));
            wDays.addView(c, cp);
        }
    }

    void fillWeek(Calendar now) {
        int key = now.get(Calendar.YEAR) * 1000 + now.get(Calendar.DAY_OF_YEAR);
        if (key == weekBuiltForDay) return;
        weekBuiltForDay = key;
        week.removeAllViews();
        LocalDate today = LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        LocalDate start = today.minusDays(today.getDayOfWeek().getValue() % 7); // Sunday
        for (int i = 0; i < 7; i++) {
            LocalDate d = start.plusDays(i);
            boolean isToday = d.equals(today), past = d.isBefore(today);
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView wd = text(9.5f, isToday ? Color.WHITE : Color.argb(past ? 90 : 150, 255, 255, 255), "sans-serif-medium");
            wd.setLetterSpacing(0.16f);
            wd.setText(d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.US).toUpperCase(Locale.US));
            TextView num = text(isToday ? 19 : 17, isToday ? Color.WHITE : Color.argb(past ? 110 : 225, 255, 255, 255),
                    isToday ? "sans-serif" : "sans-serif-light");
            num.setPadding(0, px(5), 0, px(3));
            num.setText(String.valueOf(d.getDayOfMonth()));
            String occasion = Occasions.on(d);
            TextView hj = text(10, Color.argb(past ? 90 : 200, Color.red(GOLD), Color.green(GOLD), Color.blue(GOLD)), "sans-serif");
            hj.setText(String.valueOf(Hijri.of(d)[0]));
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL); g.setColor(isToday ? GOLD : Color.TRANSPARENT);
            dot.setBackground(g);
            c.addView(wd); c.addView(num); c.addView(hj);
            LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(px(4), px(4));
            dp2.setMargins(0, px(5), 0, 0);
            c.addView(dot, dp2);
            if (occasion != null) {   // a small gold diamond marks Eid and other Islamic dates
                View star = new View(this);
                GradientDrawable sg = new GradientDrawable();
                sg.setColor(GOLD);
                star.setBackground(sg);
                star.setRotation(45f);
                LinearLayout.LayoutParams sp2 = new LinearLayout.LayoutParams(px(6), px(6));
                sp2.setMargins(0, px(3), 0, 0);
                c.addView(star, sp2);
            }
            week.addView(c, new LinearLayout.LayoutParams(px(42), -2));
        }
    }


    // ------------------------------------------------------------------ status row
    View statusButton(View icon, String label, View.OnClickListener click) {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER_VERTICAL);
        int pad = label == null ? px(8) : px(14);
        b.setPadding(pad, px(8), label == null ? pad : px(18), px(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(20));
        bg.setColor(Color.argb(46, 255, 255, 255));
        b.setBackground(bg);
        b.addView(icon, new LinearLayout.LayoutParams(px(22), px(22)));
        TextView t = null;
        if (label != null) {
            t = text(14, Color.WHITE, "sans-serif-medium");
            t.setShadowLayer(0, 0, 0, 0);
            t.setText(label);
            t.setPadding(px(8), 0, 0, 0);
            b.addView(t);
        }
        final TextView tl = t;
        b.setFocusable(true);
        b.setOnClickListener(v -> { returnFocus = v; click.onClick(v); });
        b.setOnFocusChangeListener((v, f) -> {
            bg.setColor(f ? Color.argb(240, 255, 255, 255) : Color.argb(46, 255, 255, 255));
            if (icon instanceof StatusIcon) ((StatusIcon) icon).setColor(f ? Color.rgb(20, 22, 26) : statusColor(icon));
            if (tl != null) tl.setTextColor(f ? Color.rgb(20, 22, 26) : Color.WHITE);
            v.animate().scaleX(f ? 1.08f : 1f).scaleY(f ? 1.08f : 1f).setDuration(150).start();
        });
        return b;
    }

    int statusColor(View icon) {
        return icon == wifiIcon && !NetWatch.online ? Color.rgb(240, 170, 90) : Color.WHITE;
    }

    View buildStatus() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(-2, -2);
        gap.setMarginStart(px(10));
        row.addView(statusButton(new StatusIcon(this, StatusIcon.SEARCH), "Search", v -> openSearch()));
        row.addView(statusButton(new StatusIcon(this, StatusIcon.INPUT), null, v -> openInputs()), gap);
        wifiIcon = new StatusIcon(this, StatusIcon.WIFI);
        LinearLayout.LayoutParams g2 = new LinearLayout.LayoutParams(-2, -2); g2.setMarginStart(px(10));
        row.addView(statusButton(wifiIcon, null, v -> start(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))), g2);
        bellIcon = new StatusIcon(this, StatusIcon.BELL);
        LinearLayout.LayoutParams g3 = new LinearLayout.LayoutParams(-2, -2); g3.setMarginStart(px(10));
        row.addView(statusButton(bellIcon, null, v -> openNotifications()), g3);
        netLabel = text(13, Color.rgb(240, 170, 90), "sans-serif-medium");
        netLabel.setPadding(px(12), 0, 0, 0);
        netLabel.setVisibility(View.GONE);
        row.addView(netLabel);
        return row;
    }

    void onNet(boolean online, int bars, String ssid) {
        if (wifiIcon == null) return;
        wifiIcon.setWifi(bars, !online);
        if (!((View) wifiIcon.getParent()).isFocused()) wifiIcon.setColor(online ? Color.WHITE : Color.rgb(240, 170, 90));
        netLabel.setText("No internet");
        netLabel.setVisibility(online ? View.GONE : View.VISIBLE);
    }

    void refreshBell() {
        if (bellIcon != null) bellIcon.setDot(!NotifService.visible().isEmpty());
    }

    // ------------------------------------------------------------------ panels
    LinearLayout openSheet(String title) {
        appsPanel = new FrameLayout(this);
        appsPanel.setBackgroundColor(Color.argb(150, 0, 0, 0));
        appsPanel.setElevation(px(40));
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(245, 22, 25, 31));
        bg.setCornerRadii(new float[]{px(26), px(26), 0, 0, 0, 0, px(26), px(26)});
        sheet.setBackground(bg);
        sheet.setPadding(px(28), px(34), px(28), px(28));
        TextView t = text(24, Color.WHITE, "sans-serif-light");
        t.setShadowLayer(0, 0, 0, 0);
        t.setText(title);
        t.setPadding(px(10), 0, 0, px(18));
        sheet.addView(t);
        ScrollView sv = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sv.addView(list);
        sheet.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        appsPanel.addView(sheet, new FrameLayout.LayoutParams(px(400), -1, Gravity.END));
        appsPanel.setAlpha(0f);
        sheet.setTranslationX(px(60));
        root.addView(appsPanel, new FrameLayout.LayoutParams(-1, -1));
        appsPanel.animate().alpha(1f).setDuration(180).start();
        sheet.animate().translationX(0).setDuration(220).setInterpolator(new DecelerateInterpolator(2f)).start();
        return list;
    }

    View sheetRow(String title, String sub, View.OnClickListener click) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(px(16), px(12), px(16), px(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(14)); bg.setColor(Color.TRANSPARENT);
        r.setBackground(bg);
        TextView a = text(16, Color.WHITE, "sans-serif");
        a.setShadowLayer(0, 0, 0, 0); a.setText(title); a.setSingleLine(true);
        r.addView(a);
        TextView b = null;
        if (sub != null && !sub.isEmpty()) {
            b = text(13, DIM, "sans-serif");
            b.setShadowLayer(0, 0, 0, 0); b.setText(sub); b.setMaxLines(2);
            b.setPadding(0, px(3), 0, 0);
            r.addView(b);
        }
        final TextView bb = b;
        r.setFocusable(true);
        r.setOnClickListener(click);
        r.setOnFocusChangeListener((v, f) -> {
            bg.setColor(f ? Color.argb(240, 255, 255, 255) : Color.TRANSPARENT);
            a.setTextColor(f ? Color.rgb(20, 22, 26) : Color.WHITE);
            if (bb != null) bb.setTextColor(f ? Color.argb(170, 20, 22, 26) : DIM);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 0, 0, px(4));
        r.setLayoutParams(lp);
        return r;
    }

    void openInputs() {
        LinearLayout list = openSheet("Inputs");
        TvInputManager tim = (TvInputManager) getSystemService(Context.TV_INPUT_SERVICE);
        View first = null;
        Intent live = launchIntent(LIVE_TV);
        if (live != null) { first = sheetRow("Live TV", "Antenna / cable channels", v -> { closeApps(); start(live); }); list.addView(first); }
        List<TvInputInfo> inputs = new ArrayList<>();
        try { for (TvInputInfo i : tim.getTvInputList()) if (i.getType() == TvInputInfo.TYPE_HDMI && !i.isHidden(this)) inputs.add(i); } catch (Exception ignored) {}
        inputs.sort((a, b) -> a.loadLabel(this).toString().compareTo(b.loadLabel(this).toString()));
        for (TvInputInfo i : inputs) {
            String label = i.loadLabel(this).toString();
            CharSequence custom = i.loadCustomLabel(this);
            int st = TvInputManager.INPUT_STATE_DISCONNECTED;
            try { st = tim.getInputState(i.getId()); } catch (Exception ignored) {}
            String sub = custom != null && custom.length() > 0 && !custom.toString().equals(label) ? custom.toString()
                    : (st == TvInputManager.INPUT_STATE_CONNECTED ? "In use" : null);
            for (String pair : Config.INPUT_NOTES.split(";")) {   // your own names, e.g. "HDMI 3=Cable box"
                int eq = pair.indexOf('=');
                if (eq > 0 && pair.substring(0, eq).trim().equalsIgnoreCase(label.trim())) {
                    String note = pair.substring(eq + 1).trim();
                    sub = st == TvInputManager.INPUT_STATE_CONNECTED ? note + "  ·  In use" : note;
                }
            }
            final Uri uri = TvContract.buildChannelUriForPassthroughInput(i.getId());
            View row = sheetRow(label, sub, v -> {
                closeApps();
                Intent in = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "vnd.android.cursor.item/channel")
                        .setClassName(LIVE_TV, "com.mediatek.wwtv.tvcenter.nav.TurnkeyUiMainActivity")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                start(in);
            });
            list.addView(row);
            if (first == null) first = row;
        }
        if (first != null) first.requestFocus();
    }

    void openNotifications() {
        LinearLayout list = openSheet("Notifications");
        List<StatusBarNotification> ns = NotifService.visible();
        PackageManager pm = getPackageManager();
        View first = null;
        if (ns.isEmpty()) {
            TextView t = text(15, DIM, "sans-serif");
            t.setShadowLayer(0, 0, 0, 0);
            t.setText(NotifService.instance == null ? "Notifications aren't connected yet." : "You're all caught up.");
            t.setPadding(px(10), px(8), 0, 0);
            list.addView(t);
            View close = sheetRow("Close", null, v -> closeApps());
            list.addView(close); first = close;
        } else {
            for (StatusBarNotification n : ns) {
                Bundle ex = n.getNotification().extras;
                CharSequence title = ex.getCharSequence(Notification.EXTRA_TITLE);
                CharSequence body = ex.getCharSequence(Notification.EXTRA_TEXT);
                String app;
                try { app = pm.getApplicationLabel(pm.getApplicationInfo(n.getPackageName(), 0)).toString(); } catch (Exception e) { app = ""; }
                String when = android.text.format.DateUtils.getRelativeTimeSpanString(n.getPostTime()).toString();
                String sub = (body != null ? body + "\n" : "") + app + "  ·  " + when;
                View row = sheetRow(String.valueOf(title), sub, v -> {
                    closeApps();
                    try { if (n.getNotification().contentIntent != null) n.getNotification().contentIntent.send(); } catch (Exception ignored) {}
                    if ((n.getNotification().flags & Notification.FLAG_AUTO_CANCEL) != 0) NotifService.dismiss(n);
                });
                list.addView(row);
                if (first == null) first = row;
            }
            list.addView(sheetRow("Clear all", null, v -> {
                for (StatusBarNotification n : ns) if (n.isClearable()) NotifService.dismiss(n);
                closeApps(); refreshBell();
            }));
        }
        if (first != null) first.requestFocus();
    }

    void openSearch() {
        appsPanel = new FrameLayout(this);
        appsPanel.setBackgroundColor(Color.argb(232, 8, 10, 13));
        appsPanel.setElevation(px(40));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(px(120), px(56), px(120), px(40));

        final EditText field = new EditText(this);
        field.setHint("Search YouTube, Play Store or your apps");
        field.setHintTextColor(Color.argb(120, 255, 255, 255));
        field.setTextColor(Color.WHITE);
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        field.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        field.setSingleLine(true);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        GradientDrawable fb = new GradientDrawable();
        fb.setCornerRadius(px(18)); fb.setColor(Color.argb(40, 255, 255, 255));
        field.setBackground(fb);
        field.setPadding(px(22), px(14), px(22), px(14));
        col.addView(field, new LinearLayout.LayoutParams(-1, -2));

        final LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        results.setPadding(0, px(18), 0, 0);
        col.addView(results);
        appsPanel.addView(col, new FrameLayout.LayoutParams(-1, -1));
        root.addView(appsPanel, new FrameLayout.LayoutParams(-1, -1));

        final PackageManager pm = getPackageManager();
        final List<ResolveInfo> apps = pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), 0);
        final Runnable fill = () -> {
            results.removeAllViews();
            final String q = field.getText().toString().trim();
            if (q.isEmpty()) return;
            results.addView(sheetRow("Search YouTube for “" + q + "”", null, v -> {
                closeApps();
                start(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q)))
                        .setPackage(YOUTUBE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }));
            results.addView(sheetRow("Search Play Store for “" + q + "”", null, v -> {
                closeApps();
                start(new Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=" + Uri.encode(q) + "&c=apps"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }));
            int shown = 0;
            for (ResolveInfo ri : apps) {
                String label = ri.loadLabel(pm).toString();
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || !label.toLowerCase(Locale.US).contains(q.toLowerCase(Locale.US))) continue;
                Intent launch = launchIntent(pkg);
                if (launch == null) continue;
                results.addView(sheetRow("Open " + label, "App", v -> { closeApps(); start(launch); }));
                if (++shown >= 4) break;
            }
        };
        field.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) {}
            public void onTextChanged(CharSequence a, int b, int c, int d) {}
            public void afterTextChanged(Editable e) { fill.run(); }
        });
        field.setOnEditorActionListener((v, id, ev) -> {
            fill.run();
            if (results.getChildCount() > 0) results.getChildAt(0).requestFocus();
            return true;
        });
        field.requestFocus();
        h.postDelayed(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT);
        }, 250);
    }

    // ------------------------------------------------------------------ dock
    View buildDock() {
        dock = new LinearLayout(this);
        dock.setGravity(Gravity.CENTER);
        dock.setClipChildren(false); dock.setClipToPadding(false);
        dock.setPadding(px(20), px(16), px(20), px(14));
        // The order comes from Config.DOCK (set with DOCK=... when you run configure.sh):
        // app package names, plus the words livetv, inputs, apps and settings for the icon tiles.
        for (String raw : Config.DOCK.split(",")) {
            String t = raw.trim();
            if (t.isEmpty()) continue;
            switch (t) {
                case "livetv":   addDockGlyph(LIVE_TV, "Live TV", new Glyph(Glyph.TV)); break;
                case "inputs":   addDockTile("Inputs", new Glyph(Glyph.TV), v -> { returnFocus = v; openInputs(); }); break;
                case "apps":     addDockTile("All Apps", new Glyph(Glyph.APPS), v -> { returnFocus = v; openApps(); }); break;
                case "settings": addDockGlyph(SETTINGS, "Settings", new Glyph(Glyph.GEAR)); break;
                default:
                    String label = t;
                    try { label = getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(t, 0)).toString(); }
                    catch (Exception ignored) {}
                    addDockApp(t, label);
            }
        }
        return dock;
    }

    void addDockApp(String pkg, String label) {
        Intent launch = launchIntent(pkg);
        if (launch == null) return;
        addDockTile(label, banner(pkg), v -> start(launch));
    }

    void addDockGlyph(String pkg, String label, Drawable glyph) {
        Intent launch = launchIntent(pkg);
        if (launch == null) return;
        addDockTile(label, glyph, v -> start(launch));
    }

    void addDockTile(String label, Drawable art, View.OnClickListener click) {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setClipChildren(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setClipChildren(false);

        ImageView tile = new ImageView(this);
        tile.setScaleType(ImageView.ScaleType.CENTER_CROP);
        tile.setImageDrawable(art);
        GradientDrawable tileBg = new GradientDrawable();
        tileBg.setColor(Color.argb(150, 28, 32, 38)); tileBg.setCornerRadius(px(16));
        tile.setBackground(tileBg);
        tile.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(16)); }
        });
        tile.setClipToOutline(true);
        tile.setElevation(px(4));

        TextView name = text(13, Color.WHITE, "sans-serif-medium");
        name.setText(label);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, px(10), 0, 0);
        name.setAlpha(0f);

        int tw = art instanceof Glyph ? 58 : 90;   // icon tiles are narrower than app banners so the whole row fits
        col.addView(tile, new LinearLayout.LayoutParams(px(tw), px(51)));
        col.addView(name, new LinearLayout.LayoutParams(px(Math.max(tw, 70)), -2));
        wrap.addView(col);

        wrap.setFocusable(true);
        wrap.setOnClickListener(click);
        DecelerateInterpolator ease = new DecelerateInterpolator(2f);
        wrap.setOnFocusChangeListener((v, f) -> {
            tile.animate().scaleX(f ? 1.12f : 1f).scaleY(f ? 1.12f : 1f)
                    .translationZ(f ? px(18) : 0).setInterpolator(ease).setDuration(180).start();
            name.animate().alpha(f ? 1f : 0f).translationY(f ? px(5) : 0).setDuration(180).start();
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMargins(px(5), 0, px(5), 0);
        dock.addView(wrap, p);
    }

    Intent launchIntent(String pkg) {
        PackageManager pm = getPackageManager();
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        if (i == null) i = pm.getLaunchIntentForPackage(pkg);
        if (i != null) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }

    Drawable banner(String pkg) {
        PackageManager pm = getPackageManager();
        try {
            Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
            if (i != null && i.getComponent() != null) {
                Drawable d = pm.getActivityBanner(i.getComponent());
                if (d != null) return d;
            }
            Drawable d = pm.getApplicationBanner(pkg);
            if (d != null) return d;
            return pm.getApplicationIcon(pkg);
        } catch (Exception e) { return null; }
    }

    void start(Intent i) {
        try { startActivity(i); } catch (ActivityNotFoundException | SecurityException ignored) {}
    }

    // ------------------------------------------------------------------ all apps
    void openApps() {
        appsPanel = new FrameLayout(this);
        appsPanel.setBackgroundColor(Color.argb(220, 6, 8, 11));
        ScrollView sv = new ScrollView(this);
        sv.setClipToPadding(false);
        sv.setPadding(px(64), px(48), px(64), px(48));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView title = text(26, Color.WHITE, "sans-serif-light");
        title.setText("All Apps");
        title.setPadding(px(12), 0, 0, px(20));
        col.addView(title);
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(5);
        grid.setClipChildren(false);

        PackageManager pm = getPackageManager();
        Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(q, 0);
        Collections.sort(apps, (a, b2) -> a.loadLabel(pm).toString().compareToIgnoreCase(b2.loadLabel(pm).toString()));
        View firstTile = null;
        for (ResolveInfo ri : apps) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            Intent launch = launchIntent(pkg);
            if (launch == null) continue;
            View t = appTile(ri.loadLabel(pm).toString(), banner(pkg), v -> { closeApps(); start(launch); });
            grid.addView(t);
            if (firstTile == null) firstTile = t;
        }
        col.addView(grid);
        sv.addView(col);
        appsPanel.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        appsPanel.setAlpha(0f);
        appsPanel.setElevation(px(40));
        root.addView(appsPanel, new FrameLayout.LayoutParams(-1, -1));
        appsPanel.animate().alpha(1f).setDuration(200).start();
        if (firstTile != null) firstTile.requestFocus();
    }

    View appTile(String label, Drawable art, View.OnClickListener click) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(px(12), px(12), px(12), px(8));
        ImageView tile = new ImageView(this);
        tile.setScaleType(ImageView.ScaleType.CENTER_CROP);
        tile.setImageDrawable(art);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(150, 28, 32, 38)); bg.setCornerRadius(px(12));
        tile.setBackground(bg);
        tile.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(12)); }
        });
        tile.setClipToOutline(true);
        TextView name = text(12, DIM, "sans-serif");
        name.setText(label);
        name.setPadding(0, px(8), 0, 0);
        name.setSingleLine(true);
        col.addView(tile, new LinearLayout.LayoutParams(px(144), px(81)));
        col.addView(name);
        col.setFocusable(true);
        col.setOnClickListener(click);
        col.setOnFocusChangeListener((v, f) -> {
            tile.animate().scaleX(f ? 1.1f : 1f).scaleY(f ? 1.1f : 1f).translationZ(f ? px(12) : 0).setDuration(160).start();
            name.setTextColor(f ? Color.WHITE : DIM);
        });
        return col;
    }

    void closeApps() {
        final View p = appsPanel;
        appsPanel = null;
        if (p == null) return;
        p.animate().alpha(0f).setDuration(160).withEndAction(() -> root.removeView(p)).start();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(root.getWindowToken(), 0);
        View back = returnFocus != null ? returnFocus : (dock.getChildCount() > 2 ? dock.getChildAt(2) : null);
        returnFocus = null;
        if (back != null) back.requestFocus();
    }

    // ------------------------------------------------------------------ ticking
    final Runnable tick = new Runnable() {
        @Override public void run() {
            update();
            long now = System.currentTimeMillis();
            h.postDelayed(this, 1000 - (now % 1000) + 5);
        }
    };

    final Runnable weatherTick = new Runnable() {
        @Override public void run() {
            Weather.refresh(MainActivity.this, MainActivity.this::showWeather);
            h.postDelayed(this, WEATHER_EVERY_MS);
        }
    };

    static String span(long ms) {
        long min = Math.max(1, (ms + 59999) / 60000);
        if (min < 60) return min + " min";
        long hr = min / 60, m = min % 60;
        return m == 0 ? hr + " h" : hr + " h " + m + " min";
    }

    static long debugShiftMs() {
        try {
            Class<?> sp = Class.forName("android.os.SystemProperties");
            String v = (String) sp.getMethod("get", String.class, String.class).invoke(null, "debug.hometv.shift", "0");
            return Long.parseLong(v.trim()) * 60000L;
        } catch (Exception e) { return 0; }
    }

    void update() {
        Calendar now = Calendar.getInstance();
        long shift = debugShiftMs();
        if (shift != 0) now.setTimeInMillis(now.getTimeInMillis() + shift);
        clock.setText(DateFormat.format("h:mm", now));
        ampm.setText(DateFormat.format("a", now));
        dateLine.setText(DateFormat.format("EEEE, MMMM d", now));
        LocalDate ld = LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        hijriLine.setText(Hijri.format(ld));
        fillWeek(now);

        long ms = now.getTimeInMillis();
        long[] t = PrayerTimes.forDay(now);
        Calendar tm = (Calendar) now.clone(); tm.add(Calendar.DAY_OF_MONTH, 1);

        // the period we're in, and what comes next
        String period, until; int nextIdx;
        if (ms < t[0])              { period = "Night";   nextIdx = 0; until = span(t[0] - ms) + " until Fajr"; }
        else if (ms < t[1])         { period = "Fajr";    nextIdx = 2; until = span(t[1] - ms) + " until sunrise"; }
        else if (ms < t[1] + 20 * 60000L) { period = "Sunrise"; nextIdx = 2; until = span(t[2] - ms) + " until Dhuhr"; }
        else if (ms < t[2])         { period = "Duha";    nextIdx = 2; until = span(t[2] - ms) + " until Dhuhr"; }
        else if (ms < t[3])         { period = "Dhuhr";   nextIdx = 3; until = span(t[3] - ms) + " until Asr"; }
        else if (ms < t[4])         { period = "Asr";     nextIdx = 4; until = span(t[4] - ms) + " until Maghrib"; }
        else if (ms < t[5])         { period = "Maghrib"; nextIdx = 5; until = span(t[5] - ms) + " until Isha"; }
        else { period = "Isha"; nextIdx = -1; until = span(PrayerTimes.forDay(tm)[0] - ms) + " until Fajr"; }
        // night mode: warmer and dimmer from NIGHT_FROM_HOUR until Fajr
        boolean nightMode = Config.NIGHT_FROM_HOUR >= 0 && (now.get(Calendar.HOUR_OF_DAY) >= Config.NIGHT_FROM_HOUR || ms < t[0]);
        int ns = nightMode ? 1 : 0;
        if (ns != nightState) {
            nightState = ns;
            nightDim.animate().alpha(nightMode ? 0.38f : 0f).setDuration(2500).start();
            nightWarm.animate().alpha(nightMode ? 0.13f : 0f).setDuration(2500).start();
        }
        showAyah(ld);
        String nextOcc = Occasions.nextLine(ld);
        occasionLine.setText(nextOcc == null ? "" : "Next  ·  " + nextOcc);
        occasionLine.setVisibility(Hijri.of(ld)[1] == 9 ? View.GONE : View.VISIBLE);   // Ramadan: the countdown takes this spot
        if (Hijri.of(ld)[1] == 9) {   // Ramadan: suhoor and iftar countdown
            String r;
            if (ms < t[0])      r = "Suhoor ends in " + span(t[0] - ms) + "   ·   Fajr " + DateFormat.format("h:mm a", t[0]);
            else if (ms < t[4]) r = "Iftar in " + span(t[4] - ms) + "   ·   Maghrib " + DateFormat.format("h:mm a", t[4]);
            else if (ms < t[5]) r = "Iftar time   ·   Isha in " + span(t[5] - ms);
            else { long nf = PrayerTimes.forDay(tm)[0]; r = "Suhoor ends in " + span(nf - ms) + "   ·   Fajr " + DateFormat.format("h:mm a", nf); }
            ramadanLine.setText(r);
            ramadanLine.setVisibility(View.VISIBLE);
        } else ramadanLine.setVisibility(View.GONE);
        boolean night = ms < t[1] || ms >= t[4];
        accent = night ? MOON : GOLD;
        hijriLine.setTextColor(accent);
        arc.set((ms - t[1]) / (float) (t[4] - t[1]), night, accent);
        periodText.setText(period + "   ·   " + until);
        String leftShort = nextIdx >= 0 ? "in " + span(t[nextIdx] - ms) : "";
        prayers.set(t, ms, nextIdx, leftShort, accent);
    }

    // ------------------------------------------------------------------ wallpapers
    Bitmap loadWall(int resId) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        o.inScaled = false;
        return BitmapFactory.decodeResource(getResources(), resId, o);
    }

    final Runnable rotate = new Runnable() {
        @Override public void run() {
            if (walls.size() > 1 && appsPanel == null) {
                // wallB sits above wallA: fade the new image in on B, then hand it to A.
                // decode off the main thread so the fade never stutters
                wallIndex = (wallIndex + 1) % walls.size();
                final int res = walls.get(wallIndex);
                decoder.execute(() -> {
                    final Bitmap next = loadWall(res);
                    if (next == null) return;
                    next.prepareToDraw();
                    h.post(() -> {
                        if (isFinishing()) return;
                        wallB.setImageBitmap(next);
                        wallB.setAlpha(0f);
                        wallB.animate().alpha(1f).setDuration(1600).withEndAction(() -> {
                            wallA.setImageBitmap(next);
                            wallB.setAlpha(0f);
                            wallB.setImageDrawable(null);
                        }).start();
                    });
                });
            }
            h.postDelayed(this, WALL_EVERY_MS);
        }
    };
}
