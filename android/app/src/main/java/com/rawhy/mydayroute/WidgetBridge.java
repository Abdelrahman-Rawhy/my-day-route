package com.rawhy.mydayroute;

import android.content.Context;
import android.content.SharedPreferences;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Receives the next prayers and steps from the app and refreshes the home screen widgets. */
@CapacitorPlugin(name = "WidgetBridge")
public class WidgetBridge extends Plugin {
    @PluginMethod
    public void setData(PluginCall call) {
        String data = call.getString("data", "{}");
        Context ctx = getContext();
        ctx.getSharedPreferences(RouteWidgetBase.PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(RouteWidgetBase.KEY, data)
            .apply();
        RouteWidgetBase.refreshAll(ctx);
        call.resolve();
    }

    /** Steps checked on the home screen widget while the app was closed. Returns them once, then clears. */
    @PluginMethod
    public void getPending(PluginCall call) {
        SharedPreferences sp = getContext().getSharedPreferences(RouteWidgetBase.PREFS, Context.MODE_PRIVATE);
        String pending = sp.getString(StepWidget.PENDING, "[]");
        sp.edit().putString(StepWidget.PENDING, "[]").apply();
        JSObject ret = new JSObject();
        ret.put("data", pending);
        call.resolve(ret);
    }

    /** Ask the launcher to add one of our widgets to the home screen (Android 8+, if the launcher supports it). */
    @PluginMethod
    public void pin(PluginCall call) {
        JSObject ret = new JSObject();
        boolean ok = false;
        try {
            String t = call.getString("type", "");
            Class<?> cls = "route".equals(t) ? RouteWidget.class : "prayer".equals(t) ? PrayerWidget.class : "step".equals(t) ? StepWidget.class
                : "pday".equals(t) ? PrayerDayWidget.class : "tasks".equals(t) ? TasksWidget.class : "habits".equals(t) ? HabitsWidget.class
                : "cd".equals(t) ? CountdownWidget.class : "faith".equals(t) ? FaithWidget.class : "clock".equals(t) ? ClockWidget.class
                : "clockp".equals(t) ? ClockPrayerWidget.class : "day".equals(t) ? DayWidget.class : "vod".equals(t) ? VerseWidget.class : null;
            if (cls != null && android.os.Build.VERSION.SDK_INT >= 26) {
                android.appwidget.AppWidgetManager mgr = android.appwidget.AppWidgetManager.getInstance(getContext());
                if (mgr.isRequestPinAppWidgetSupported()) ok = mgr.requestPinAppWidget(new android.content.ComponentName(getContext(), cls), null, null);
            }
        } catch (Exception ignored) {
        }
        ret.put("ok", ok);
        call.resolve(ret);
    }
}
