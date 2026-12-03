package com.rawhy.mydayroute;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.RemoteViews;
import java.util.Calendar;
import java.util.Locale;
import org.json.JSONObject;

/** Today's name in Arabic calligraphy (Aref Ruqaa, OFL) with the Gregorian and Hijri dates. Drawn as a picture, refreshed after midnight. */
public class DayWidget extends AppWidgetProvider {
    private static final RouteWidgetBase.Variant[] VARIANTS = {
        new RouteWidgetBase.Variant(R.layout.widget_day, 150f, 100f, 0),
        new RouteWidgetBase.Variant(R.layout.widget_day, 250f, 150f, 1),
        new RouteWidgetBase.Variant(R.layout.widget_day, 300f, 250f, 2),
    };
    private static final String[] DAYS_AR = { "الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت" };
    private static final String[] DAYS_EN = { "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday" };
    private static final String[] MON_AR = { "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر" };
    private static final String[] MON_EN = { "January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December" };
    private static final String[] HM_AR = { "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة" };
    private static final String[] HM_EN = { "Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Akhir", "Jumada al-Ula", "Jumada al-Akhirah", "Rajab", "Shaban", "Ramadan", "Shawwal", "Dhu al-Qadah", "Dhu al-Hijjah" };
    private static Typeface ruqaa;

    static String hijri(JSONObject data, boolean ar) {
        try {
            Calendar g = Calendar.getInstance();
            g.add(Calendar.DAY_OF_MONTH, data.optInt("hadj", 0));
            android.icu.util.IslamicCalendar h = new android.icu.util.IslamicCalendar();
            h.setCalculationType(android.icu.util.IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
            h.setTimeInMillis(g.getTimeInMillis());
            int d = h.get(android.icu.util.Calendar.DAY_OF_MONTH), m = h.get(android.icu.util.Calendar.MONTH), y = h.get(android.icu.util.Calendar.YEAR);
            return d + " " + (ar ? HM_AR[m] : HM_EN[m]) + " " + y + (ar ? " هـ" : " AH");
        } catch (Throwable t) {
            return "";
        }
    }

    private Bitmap draw(Context ctx, JSONObject data, int wDp, int hDp) {
        float dens = ctx.getResources().getDisplayMetrics().density;
        int w = Math.min(900, Math.round(wDp * dens)), h = Math.min(700, Math.round(hDp * dens));
        Bitmap b = Bitmap.createBitmap(Math.max(w, 10), Math.max(h, 10), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        boolean ar = data.optBoolean("rtl", true);
        if (ruqaa == null) { try { ruqaa = Typeface.createFromAsset(ctx.getAssets(), "fonts/ArefRuqaa-Bold.ttf"); } catch (Throwable t) { ruqaa = Typeface.SERIF; } }
        Calendar c = Calendar.getInstance();
        String day = ar ? DAYS_AR[c.get(Calendar.DAY_OF_WEEK) - 1] : DAYS_EN[c.get(Calendar.DAY_OF_WEEK) - 1];
        String greg = c.get(Calendar.DAY_OF_MONTH) + " " + (ar ? MON_AR[c.get(Calendar.MONTH)] : MON_EN[c.get(Calendar.MONTH)]) + " " + c.get(Calendar.YEAR);
        String hij = hijri(data, ar);
        int col = ClockWidget.textColor(data), soft = (col & 0x00FFFFFF) | 0xCC000000;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(ar ? ruqaa : Typeface.create(Typeface.SERIF, Typeface.BOLD));
        p.setColor(col);
        float big = h * 0.42f;
        p.setTextSize(big);
        float tw = p.measureText(day);
        if (tw > w * 0.9f) { big = big * w * 0.9f / tw; p.setTextSize(big); }
        Paint.FontMetrics fm = p.getFontMetrics();
        float small = Math.max(11 * dens, Math.min(h * 0.11f, 18 * dens));
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setTextAlign(Paint.Align.CENTER);
        q.setTextSize(small);
        q.setColor(soft);
        float blockH = (fm.descent - fm.ascent) + small * 2.6f;
        float top = (h - blockH) / 2f - fm.ascent;
        cv.drawText(day, w / 2f, top, p);
        float y = top + fm.descent + small * 1.25f;
        cv.drawText(greg, w / 2f, y, q);
        if (hij.length() > 0) cv.drawText(hij, w / 2f, y + small * 1.35f, q);
        return b;
    }

    private RemoteViews build(Context ctx, RouteWidgetBase.Variant v, JSONObject data, int wid, int wDp, int hDp) {
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_day);
        WidgetKit.applyStyle(ctx, rv, R.id.w_root, data, false, wid);
        int W = wDp > 0 ? wDp : Math.round(v.w), H = hDp > 0 ? hDp : Math.round(v.h);
        if (android.os.Build.VERSION.SDK_INT >= 31) { W = Math.round(v.w); H = Math.round(v.h); }
        rv.setImageViewBitmap(R.id.wd_img, draw(ctx, data, Math.max(120, W - 24), Math.max(80, H - 24)));
        rv.setOnClickPendingIntent(R.id.w_root, WidgetKit.open(ctx, "today", 2620));
        return rv;
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        JSONObject data = WidgetKit.data(ctx);
        for (int id : ids) {
            final int wid = id;
            Bundle o = mgr.getAppWidgetOptions(id);
            final int wDp = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), hDp = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
            mgr.updateAppWidget(id, RouteWidgetBase.responsive(VARIANTS, v -> build(ctx, v, data, wid, wDp, hDp), mgr, id));
        }
        Calendar m = Calendar.getInstance();
        m.add(Calendar.DAY_OF_MONTH, 1);
        m.set(Calendar.HOUR_OF_DAY, 0); m.set(Calendar.MINUTE, 0); m.set(Calendar.SECOND, 20); m.set(Calendar.MILLISECOND, 0);
        scheduleNext(ctx, DayWidget.class, 2621, m.getTimeInMillis());
    }

    /** Ask Android to refresh a widget class at a time (inexact, no special permission). */
    static void scheduleNext(Context ctx, Class<?> cls, int req, long at) {
        if (at <= System.currentTimeMillis()) return;
        try {
            int[] ids = AppWidgetManager.getInstance(ctx).getAppWidgetIds(new ComponentName(ctx, cls));
            if (ids == null || ids.length == 0) return;
            Intent i = new Intent(ctx, cls);
            i.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
            i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
            PendingIntent pi = PendingIntent.getBroadcast(ctx, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am != null) am.set(AlarmManager.RTC, at, pi);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle o) { onUpdate(ctx, mgr, new int[] { id }); }
}
