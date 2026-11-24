package io.home.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Thin-line weather glyphs drawn in code (sun, moon, cloud, rain, snow, fog, storm). */
public class WeatherIcon extends View {
    final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), sunFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    int code = -1; boolean day = true;

    public WeatherIcon(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setColor(Color.WHITE);
        sunFill.setColor(Color.rgb(232, 211, 162));
    }

    public void set(int code, boolean day) { this.code = code; this.day = day; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        if (code < 0) return;
        float s = Math.min(getWidth(), getHeight()), u = s / 8f;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        line.setStrokeWidth(Math.max(1.5f, u * 0.32f));
        boolean clear = code == 0, partly = code == 1 || code == 2;
        if (clear) { celestial(c, cx, cy, u * 1.55f, u); return; }
        if (code == 45 || code == 48) {
            for (int i = -1; i <= 1; i++) c.drawLine(cx - 2.6f * u + (i == 0 ? u * .5f : 0), cy + i * 1.3f * u,
                    cx + 2.6f * u - (i == 0 ? 0 : u * .5f), cy + i * 1.3f * u, line);
            return;
        }
        float cloudCy = cy - (code >= 51 ? 0.9f * u : 0);
        if (partly) celestial(c, cx - 1.2f * u, cloudCy - 1.2f * u, u * 1.05f, u * 0.75f);
        cloud(c, cx + (partly ? 0.5f * u : 0), cloudCy + (partly ? 0.5f * u : 0), u);
        if ((code >= 51 && code <= 67) || (code >= 80 && code <= 82)) {
            for (int i = -1; i <= 1; i++)
                c.drawLine(cx + i * 1.2f * u + 0.3f * u, cloudCy + 1.9f * u, cx + i * 1.2f * u - 0.2f * u, cloudCy + 3.0f * u, line);
        } else if ((code >= 71 && code <= 77) || code == 85 || code == 86) {
            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG); dot.setColor(Color.WHITE);
            for (int i = -1; i <= 1; i++) c.drawCircle(cx + i * 1.2f * u, cloudCy + 2.5f * u + (i == 0 ? 0.4f * u : 0), u * 0.28f, dot);
        } else if (code >= 95) {
            Path bolt = new Path();
            bolt.moveTo(cx + 0.3f * u, cloudCy + 1.6f * u);
            bolt.lineTo(cx - 0.5f * u, cloudCy + 2.7f * u);
            bolt.lineTo(cx + 0.3f * u, cloudCy + 2.7f * u);
            bolt.lineTo(cx - 0.4f * u, cloudCy + 3.8f * u);
            c.drawPath(bolt, line);
        }
    }

    void celestial(Canvas c, float cx, float cy, float r, float u) {
        if (day) {
            c.drawCircle(cx, cy, r * 0.62f, sunFill);
            for (int k = 0; k < 8; k++) {
                double a = Math.PI * 2 * k / 8;
                c.drawLine(cx + (float) Math.cos(a) * r * 0.95f, cy + (float) Math.sin(a) * r * 0.95f,
                        cx + (float) Math.cos(a) * r * 1.35f, cy + (float) Math.sin(a) * r * 1.35f, line);
            }
        } else {
            Path moon = new Path();
            moon.addCircle(cx, cy, r, Path.Direction.CW);
            Path cut = new Path();
            cut.addCircle(cx + r * 0.55f, cy - r * 0.35f, r * 0.85f, Path.Direction.CW);
            moon.op(cut, Path.Op.DIFFERENCE);
            c.drawPath(moon, sunFill);
        }
    }

    void cloud(Canvas c, float cx, float cy, float u) {
        float base = cy + 1.2f * u;
        Path p = new Path();
        RectF left = new RectF(cx - 2.7f * u, cy - 0.5f * u, cx - 1.0f * u, base);
        RectF top = new RectF(cx - 1.6f * u, cy - 1.9f * u, cx + 1.0f * u, cy + 0.7f * u);
        RectF right = new RectF(cx + 0.1f * u, cy - 0.9f * u, cx + 2.6f * u, base);
        p.moveTo(cx - 1.85f * u, base);
        p.arcTo(left, 90, 160);
        p.arcTo(top, 200, 150);
        p.arcTo(right, 290, 160);
        p.close();
        c.drawPath(p, line);
    }
}
