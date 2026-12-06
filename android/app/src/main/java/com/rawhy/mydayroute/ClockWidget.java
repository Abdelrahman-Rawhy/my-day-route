package com.rawhy.mydayroute;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.RemoteViews;
import org.json.JSONObject;

/** Big clock: hours over minutes in thin numbers, with the date under them. The system keeps the time live. */
public class ClockWidget extends AppWidgetProvider {
    private static final RouteWidgetBase.Variant[] VARIANTS = {
        new RouteWidgetBase.Variant(R.layout.widget_clock, 100f, 100f, 40),
        new RouteWidgetBase.Variant(R.layout.widget_clock, 140f, 200f, 64),
        new RouteWidgetBase.Variant(R.layout.widget_clock, 200f, 300f, 100),
    };

    static int textColor(JSONObject data) {
        try { return Color.parseColor(data.optString("wgc", "#FFFFFF")); } catch (Exception e) { return Color.WHITE; }
    }

    private RemoteViews build(Context ctx, RouteWidgetBase.Variant v, JSONObject data, int wid) {
        int size = v.ids.iterator().next();
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_clock);
        WidgetKit.applyStyle(ctx, rv, R.id.w_root, data, size < 60, wid);
        int c = textColor(data);
        rv.setTextViewTextSize(R.id.wc_h, TypedValue.COMPLEX_UNIT_SP, size);
        rv.setTextViewTextSize(R.id.wc_m, TypedValue.COMPLEX_UNIT_SP, size);
        rv.setTextViewTextSize(R.id.wc_d, TypedValue.COMPLEX_UNIT_SP, size < 60 ? 11 : 14);
        rv.setTextColor(R.id.wc_h, c);
        rv.setTextColor(R.id.wc_m, c);
        rv.setTextColor(R.id.wc_d, (c & 0x00FFFFFF) | 0xCC000000);
        if (data.optBoolean("rtl")) { String pat = WidgetArt.arDatePattern(false); rv.setCharSequence(R.id.wc_d, "setFormat12Hour", pat); rv.setCharSequence(R.id.wc_d, "setFormat24Hour", pat); }
        rv.setOnClickPendingIntent(R.id.w_root, WidgetKit.open(ctx, "today", 2600));
        return rv;
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        JSONObject data = WidgetKit.data(ctx);
        for (int id : ids) { final int wid = id; mgr.updateAppWidget(id, RouteWidgetBase.responsive(VARIANTS, v -> build(ctx, v, data, wid), mgr, id)); }
        DayWidget.scheduleNext(ctx, ClockWidget.class, 2601, WidgetArt.nextMidnight());
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle o) { onUpdate(ctx, mgr, new int[] { id }); }
}
