package io.home.tv;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Thin-line status icons: search, input, wifi (with bars), bell (with dot). */
public class StatusIcon extends View {
    static final int SEARCH = 0, INPUT = 1, WIFI = 2, BELL = 3;
    final int kind;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF r = new RectF();
    int color = Color.WHITE, bars = 4; boolean alert, dot;

    public StatusIcon(Context c, int kind) {
        super(c);
        this.kind = kind;
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setColor(int c) { color = c; invalidate(); }
    public void setWifi(int bars, boolean alert) { this.bars = bars; this.alert = alert; invalidate(); }
    public void setDot(boolean d) { dot = d; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), s = Math.min(w, h), u = s / 10f, cx = w / 2, cy = h / 2;
        p.setStrokeWidth(Math.max(1.6f, u * 0.75f));
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        switch (kind) {
            case SEARCH:
                c.drawCircle(cx - u * 0.8f, cy - u * 0.8f, u * 2.6f, p);
                c.drawLine(cx + u * 1.1f, cy + u * 1.1f, cx + u * 3.2f, cy + u * 3.2f, p);
                break;
            case INPUT: {
                r.set(cx - u * 3.4f, cy - u * 2.6f, cx + u * 3.4f, cy + u * 2.6f);
                Path box = new Path();
                box.moveTo(cx - u * 1.0f, r.top); box.lineTo(r.right, r.top); box.lineTo(r.right, r.bottom); box.lineTo(cx - u * 1.0f, r.bottom);
                c.drawPath(box, p);
                c.drawLine(r.left - u * 0.4f, cy, cx + u * 1.4f, cy, p);
                c.drawLine(cx + u * 0.1f, cy - u * 1.3f, cx + u * 1.4f, cy, p);
                c.drawLine(cx + u * 0.1f, cy + u * 1.3f, cx + u * 1.4f, cy, p);
                break;
            }
            case WIFI: {
                float baseY = cy + u * 2.6f;
                for (int i = 1; i <= 3; i++) {
                    float rad = u * (1.6f + i * 1.45f);
                    r.set(cx - rad, baseY - rad, cx + rad, baseY + rad);
                    p.setColor(alert ? color : (i < bars ? color : Color.argb(70, Color.red(color), Color.green(color), Color.blue(color))));
                    c.drawArc(r, 225, 90, false, p);
                }
                p.setStyle(Paint.Style.FILL);
                p.setColor(bars > 0 || alert ? color : Color.argb(70, 255, 255, 255));
                c.drawCircle(cx, baseY - u * 0.6f, u * 0.85f, p);
                if (alert) { // small exclamation
                    p.setStyle(Paint.Style.STROKE); p.setColor(color);
                    c.drawLine(cx + u * 3.6f, cy - u * 2.6f, cx + u * 3.6f, cy + u * 0.2f, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(cx + u * 3.6f, cy + u * 1.6f, u * 0.5f, p);
                }
                break;
            }
            case BELL: {
                Path b = new Path();
                b.moveTo(cx - u * 2.8f, cy + u * 2.0f);
                b.lineTo(cx - u * 2.2f, cy + u * 1.0f);
                b.lineTo(cx - u * 2.2f, cy - u * 0.6f);
                b.cubicTo(cx - u * 2.2f, cy - u * 3.6f, cx + u * 2.2f, cy - u * 3.6f, cx + u * 2.2f, cy - u * 0.6f);
                b.lineTo(cx + u * 2.2f, cy + u * 1.0f);
                b.lineTo(cx + u * 2.8f, cy + u * 2.0f);
                b.close();
                c.drawPath(b, p);
                c.drawLine(cx - u * 0.9f, cy + u * 3.2f, cx + u * 0.9f, cy + u * 3.2f, p);
                if (dot) {
                    p.setStyle(Paint.Style.FILL); p.setColor(Color.rgb(232, 211, 162));
                    c.drawCircle(cx + u * 2.6f, cy - u * 2.6f, u * 1.3f, p);
                }
                break;
            }
        }
    }
}
