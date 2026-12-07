package com.rawhy.mydayroute;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import androidx.activity.result.ActivityResult;
import org.json.JSONArray;
import org.json.JSONObject;

/** JS side of the real alarms. sync({alarms}) replaces the whole set; status(); openSettings({which}); test({sec}); last(); scan(); fjLog(). */
@CapacitorPlugin(name = "AlarmBridge")
public class AlarmBridge extends Plugin {

    @PluginMethod
    public void sync(PluginCall call) {
        try {
            JSArray in = call.getArray("alarms", new JSArray());
            int n = AlarmKit.replaceAll(getContext(), new JSONArray(in.toString()));
            JSObject r = new JSObject();
            r.put("armed", n);
            call.resolve(r);
        } catch (Exception e) {
            call.reject("sync failed: " + e.getMessage());
        }
    }

    @PluginMethod
    public void status(PluginCall call) {
        JSObject r = new JSObject();
        r.put("exact", AlarmKit.canExact(getContext()));
        r.put("full", AlarmKit.canFullScreen(getContext()));
        boolean notif = true;
        try {
            android.app.NotificationManager nm = (android.app.NotificationManager) getContext().getSystemService(android.content.Context.NOTIFICATION_SERVICE);
            if (nm != null && Build.VERSION.SDK_INT >= 24) notif = nm.areNotificationsEnabled();
        } catch (Exception ignored) {}
        r.put("notif", notif);
        r.put("count", AlarmKit.load(getContext()).length());
        call.resolve(r);
    }

    @PluginMethod
    public void openSettings(PluginCall call) {
        String w = call.getString("which", "exact");
        String pkg = getContext().getPackageName();
        Intent i = null;
        if ("exact".equals(w) && Build.VERSION.SDK_INT >= 31) i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + pkg));
        else if ("full".equals(w) && Build.VERSION.SDK_INT >= 34) i = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + pkg));
        else if (Build.VERSION.SDK_INT >= 26) i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
        if (i == null) i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { getContext().startActivity(i); call.resolve(); } catch (Exception e) {
            try {
                Intent d = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(d);
                call.resolve();
            } catch (Exception e2) { call.reject("no settings screen"); }
        }
    }

    /** A test alarm in N seconds (id 99), separate from the synced set. */
    @PluginMethod
    public void test(PluginCall call) {
        try {
            JSONObject a = new JSONObject();
            a.put("id", 99);
            a.put("at", System.currentTimeMillis() + Math.max(5, call.getInt("sec", 10)) * 1000L);
            a.put("title", call.getString("title", "⏰"));
            a.put("body", call.getString("body", ""));
            a.put("stop", call.getString("stop", "Stop"));
            a.put("snooze", call.getString("snooze", "Snooze"));
            a.put("snz", 5);
            a.put("link", "");
            // v247: extra fields (e.g. a Fajr mission test: mission, codes, mn and its labels)
            JSObject ex = call.getObject("extra", null);
            if (ex != null) {
                java.util.Iterator<String> it = ex.keys();
                while (it.hasNext()) { String k = it.next(); if (!"id".equals(k) && !"at".equals(k)) a.put(k, ex.get(k)); }
            }
            AlarmKit.put(getContext(), a);
            call.resolve();
        } catch (Exception e) { call.reject("test failed"); }
    }

    /** v247 Fajr missions: register a code. Opens ScanActivity, resolves {text, format} or {cancel:true[, denied:true]}. */
    @PluginMethod
    public void scan(PluginCall call) {
        Intent i = new Intent(getContext(), ScanActivity.class);
        i.putExtra("title", call.getString("title", null));
        i.putExtra("cancel", call.getString("cancel", null));
        startActivityForResult(call, i, "scanDone");
    }

    @ActivityCallback
    private void scanDone(PluginCall call, ActivityResult res) {
        if (call == null) return;
        JSObject r = new JSObject();
        Intent d = res.getData();
        if (res.getResultCode() == android.app.Activity.RESULT_OK && d != null && d.getStringExtra("text") != null) {
            r.put("text", d.getStringExtra("text"));
            r.put("format", d.getStringExtra("format"));
        } else {
            r.put("cancel", true);
            if (d != null && d.getBooleanExtra("denied", false)) r.put("denied", true);
        }
        call.resolve(r);
    }

    /** v251: register the prayer mat by photo. Opens PhotoActivity, resolves {code:"ph1:…"} or {cancel:true[, denied:true]}. */
    @PluginMethod
    public void photo(PluginCall call) {
        Intent i = new Intent(getContext(), PhotoActivity.class);
        for (String k : new String[]{"title", "hint", "shot", "torch", "cancel"}) i.putExtra(k, call.getString(k, null));
        startActivityForResult(call, i, "photoDone");
    }

    @ActivityCallback
    private void photoDone(PluginCall call, ActivityResult res) {
        if (call == null) return;
        JSObject r = new JSObject();
        Intent d = res.getData();
        if (res.getResultCode() == android.app.Activity.RESULT_OK && d != null && d.getStringExtra("code") != null) r.put("code", d.getStringExtra("code"));
        else {
            r.put("cancel", true);
            if (d != null && d.getBooleanExtra("denied", false)) r.put("denied", true);
        }
        call.resolve(r);
    }

    /** v247: days the Fajr mission was solved, {log:{"YYYY-MM-DD": ms}}, plus how the last one was solved (qr/math). */
    @PluginMethod
    public void fjLog(PluginCall call) {
        JSObject r = new JSObject();
        try { r.put("log", new JSObject(AlarmKit.sp(getContext()).getString("fjlog", "{}"))); } catch (Exception e) { r.put("log", new JSObject()); }
        r.put("how", AlarmKit.sp(getContext()).getString("fjhow", ""));
        try { r.put("dur", new JSObject(AlarmKit.sp(getContext()).getString("fjdur", "{}"))); } catch (Exception e) { r.put("dur", new JSObject()); }
        r.put("took", AlarmKit.sp(getContext()).getLong("fjtook", 0));
        call.resolve(r);
    }

    /** The link of the alarm stopped last and when, so the app can react (e.g. ask «صحيت؟»). */
    @PluginMethod
    public void last(PluginCall call) {
        JSObject r = new JSObject();
        r.put("link", AlarmKit.sp(getContext()).getString("last", ""));
        r.put("at", AlarmKit.sp(getContext()).getLong("lastAt", 0));
        call.resolve(r);
    }
}
