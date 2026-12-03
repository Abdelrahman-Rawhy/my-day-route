package com.rawhy.mydayroute;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.Matrix;

/** v181: small drawings for the widgets (progress rings with an emoji or a check in the middle). Bitmaps are kept small for RemoteViews limits. */
public final class WidgetArt {
    private WidgetArt() {}

    /** A progress ring: frac 0..1, a glyph in the middle (emoji or text), green filled check when done. */
    static Bitmap ring(Context ctx, int sizeDp, float frac, int color, String glyph, boolean done) {
        float d = Math.min(3f, ctx.getResources().getDisplayMetrics().density);
        int s = Math.max(24, Math.round(sizeDp * d));
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float sw = s * 0.11f, r = (s - sw) / 2f, cx = s / 2f;
        RectF o = new RectF(cx - r, cx - r, cx + r, cx + r);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (done) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x3334D399);
            c.drawCircle(cx, cx, r + sw / 2f, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(sw);
            p.setColor(0xFF34D399);
            c.drawCircle(cx, cx, r, p);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(sw * 1.05f);
            android.graphics.Path k = new android.graphics.Path();
            k.moveTo(cx - r * 0.42f, cx + r * 0.02f);
            k.lineTo(cx - r * 0.1f, cx + r * 0.34f);
            k.lineTo(cx + r * 0.46f, cx - r * 0.3f);
            c.drawPath(k, p);
            return b;
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x14FFFFFF);
        c.drawCircle(cx, cx, r + sw / 2f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(sw);
        p.setColor(0x26FFFFFF);
        c.drawCircle(cx, cx, r, p);
        float f = Math.max(0f, Math.min(1f, frac));
        if (f > 0f) {
            int light = blend(color, Color.WHITE, 0.35f);
            SweepGradient g = new SweepGradient(cx, cx, new int[] { light, color, color }, new float[] { 0f, Math.max(0.05f, f), 1f });
            Matrix m = new Matrix();
            m.setRotate(-90, cx, cx);
            g.setLocalMatrix(m);
            p.setShader(g);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawArc(o, -90, Math.max(6f, 360f * f), false, p);
            p.setShader(null);
        }
        if (glyph != null && glyph.length() > 0) {
            Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
            t.setTextAlign(Paint.Align.CENTER);
            t.setTextSize(s * 0.40f);
            t.setColor(Color.WHITE);
            Paint.FontMetrics fm = t.getFontMetrics();
            c.drawText(glyph, cx, cx - (fm.ascent + fm.descent) / 2f, t);
        }
        return b;
    }

    static int blend(int a, int b, float t) {
        int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }

    static final String[] AR_DAYS = { "الأحد", "الاتنين", "التلات", "الأربع", "الخميس", "الجمعة", "السبت" };
    static final String[] AR_DAYS_FULL = { "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت" };
    static final String[] AR_MONTHS = { "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر" };

    /** TextClock pattern with the Arabic day and month as literal text (the device may be in English), e.g. 'الخميس، 'd' ديسمبر'. */
    static String arDatePattern(boolean full) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        String day = (full ? AR_DAYS_FULL : AR_DAYS_FULL)[c.get(java.util.Calendar.DAY_OF_WEEK) - 1];
        return "'" + day + "، 'd' " + AR_MONTHS[c.get(java.util.Calendar.MONTH)] + "'";
    }

    static long nextMidnight() {
        java.util.Calendar m = java.util.Calendar.getInstance();
        m.add(java.util.Calendar.DAY_OF_MONTH, 1);
        m.set(java.util.Calendar.HOUR_OF_DAY, 0); m.set(java.util.Calendar.MINUTE, 0); m.set(java.util.Calendar.SECOND, 20); m.set(java.util.Calendar.MILLISECOND, 0);
        return m.getTimeInMillis();
    }
}
