package com.rawhy.mydayroute;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;

/** Wide clock: the time, the date and the next prayer with a live countdown. */
public class ClockPrayerWidget extends AppWidgetProvider {
    private static final RouteWidgetBase.Variant[] VARIANTS = {
        new RouteWidgetBase.Variant(R.layout.widget_clockp, 250f, 80f, 0),
        new RouteWidgetBase.Variant(R.layout.widget_clockp, 250f, 150f, 1),
    };

    private RemoteViews build(Context ctx, RouteWidgetBase.Variant v, JSONObject data, int wid) {
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_clockp);
        WidgetKit.applyStyle(ctx, rv, R.id.w_root, data, false, wid);
        int c = ClockWidget.textColor(data), soft = (c & 0x00FFFFFF) | 0xCC000000;
        rv.setTextColor(R.id.wcp_t, c);
        rv.setTextColor(R.id.wcp_d, soft);
        rv.setTextColor(R.id.wcp_n, c);
        rv.setTextColor(R.id.wcp_c, soft);
        rv.setTextViewTextSize(R.id.wcp_t, android.util.TypedValue.COMPLEX_UNIT_SP, v.ids.contains(1) ? 64 : 44);
        if (data.optBoolean("rtl")) { String pat = WidgetArt.arDatePattern(true); rv.setCharSequence(R.id.wcp_d, "setFormat12Hour", pat); rv.setCharSequence(R.id.wcp_d, "setFormat24Hour", pat); }
        rv.setOnClickPendingIntent(R.id.w_root, WidgetKit.open(ctx, "prayers", 2610));
        long now = System.currentTimeMillis(), at = 0;
        String name = "", tt = "";
        JSONArray pd = WidgetKit.todayKey().equals(data.optString("day")) ? data.optJSONArray("pday") : null;
        if (pd != null) for (int i = 0; i < pd.length(); i++) {
            JSONObject p = pd.optJSONObject(i);
            if (p != null && p.optLong("t") > now) { at = p.optLong("t"); name = p.optString("n"); tt = p.optString("tt"); break; }
        }
        if (at == 0 && data.optLong("fajrTom") > now) { at = data.optLong("fajrTom"); name = RouteWidgetBase.L(data, "fajr", "Fajr"); tt = data.optString("fajrTomTT"); }
        if (at > 0) {
            rv.setViewVisibility(R.id.wcp_p, View.VISIBLE);
            rv.setTextViewText(R.id.wcp_n, name + "  " + tt);
            rv.setChronometer(R.id.wcp_c, SystemClock.elapsedRealtime() + (at - now), null, true);
            rv.setChronometerCountDown(R.id.wcp_c, true);
        } else {
            rv.setViewVisibility(R.id.wcp_p, View.GONE);
        }
        return rv;
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        JSONObject data = WidgetKit.data(ctx);
        for (int id : ids) { final int wid = id; mgr.updateAppWidget(id, RouteWidgetBase.responsive(VARIANTS, v -> build(ctx, v, data, wid), mgr, id)); }
        long np = nextPrayerAt(data), mid = WidgetArt.nextMidnight();
        DayWidget.scheduleNext(ctx, ClockPrayerWidget.class, 2611, np > 0 ? Math.min(np, mid) : mid);
    }

    static long nextPrayerAt(JSONObject data) {
        long now = System.currentTimeMillis();
        JSONArray pd = data.optJSONArray("pday");
        if (pd != null) for (int i = 0; i < pd.length(); i++) { JSONObject p = pd.optJSONObject(i); if (p != null && p.optLong("t") > now) return p.optLong("t") + 2000; }
        return 0;
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle o) { onUpdate(ctx, mgr, new int[] { id }); }
}
