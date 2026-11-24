package io.home.tv;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Drawn dock tiles (frosted dark tile + thin white glyph), so they all match. */
public class Glyph extends Drawable {
    static final int TV = 0, APPS = 1, GEAR = 2;
    final int kind;
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);

    Glyph(int kind) {
        this.kind = kind;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setColor(Color.argb(240, 255, 255, 255));
        fill.setColor(Color.argb(240, 255, 255, 255));
    }

    @Override public void draw(Canvas c) {
        Rect r = getBounds();
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setShader(new LinearGradient(0, r.top, 0, r.bottom,
                Color.rgb(58, 64, 74), Color.rgb(28, 31, 37), Shader.TileMode.CLAMP));
        c.drawRect(r, bg);

        float u = r.height() / 10f; // glyph unit
        float cx = r.exactCenterX(), cy = r.exactCenterY();
        line.setStrokeWidth(u * 0.42f);
        switch (kind) {
            case TV: {
                RectF screen = new RectF(cx - 2.9f * u, cy - 2.2f * u, cx + 2.9f * u, cy + 1.6f * u);
                c.drawRoundRect(screen, u * 0.6f, u * 0.6f, line);
                c.drawLine(cx - 1.3f * u, cy + 2.7f * u, cx + 1.3f * u, cy + 2.7f * u, line);
                break;
            }
            case APPS: {
                float s = u * 0.62f, gap = u * 1.75f;
                for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++)
                    c.drawRoundRect(cx + i * gap - s, cy + j * gap - s, cx + i * gap + s, cy + j * gap + s,
                            s * 0.5f, s * 0.5f, fill);
                break;
            }
            case GEAR: {
                float ro = 2.45f * u, ri = 1.75f * u;
                line.setStrokeWidth(u * 0.42f);
                c.drawCircle(cx, cy, ri, line);
                c.drawCircle(cx, cy, 0.7f * u, line);
                Paint tooth = new Paint(line);
                tooth.setStrokeWidth(u * 0.75f);
                tooth.setStrokeCap(Paint.Cap.ROUND);
                for (int k = 0; k < 8; k++) {
                    double a = Math.PI * 2 * k / 8;
                    float x1 = cx + (float) Math.cos(a) * (ri + 0.15f * u), y1 = cy + (float) Math.sin(a) * (ri + 0.15f * u);
                    float x2 = cx + (float) Math.cos(a) * ro, y2 = cy + (float) Math.sin(a) * ro;
                    c.drawLine(x1, y1, x2, y2, tooth);
                }
                break;
            }
        }
    }

    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter f) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
