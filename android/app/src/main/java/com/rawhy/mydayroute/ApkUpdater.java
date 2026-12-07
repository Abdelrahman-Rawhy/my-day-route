package com.rawhy.mydayroute;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Downloads a new APK from the app's GitHub release and opens Android's installer (the user still taps Update). */
@CapacitorPlugin(name = "ApkUpdater")
public class ApkUpdater extends Plugin {
    private File apkFile() {
        File dir = new File(getContext().getCacheDir(), "apk");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "Yawmi.apk");
    }

    @PluginMethod
    public void getInfo(PluginCall call) {
        JSObject r = new JSObject();
        try {
            Context c = getContext();
            PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            long code = Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
            r.put("code", code);
            r.put("name", p.versionName);
            r.put("canInstall", Build.VERSION.SDK_INT < 26 || c.getPackageManager().canRequestPackageInstalls());
            // v249: result of the last install session (e.g. cancelled by Play Protect), so the app can explain it
            r.put("lastStatus", SelfUpdate.prefs(c).getInt("lastStatus", -999));
            r.put("lastMsg", SelfUpdate.prefs(c).getString("lastMsg", ""));
        } catch (Exception e) {
            r.put("code", 0);
        }
        call.resolve(r);
    }

    @PluginMethod
    public void download(PluginCall call) {
        final String url = call.getString("url");
        if (url == null || !url.startsWith("https://github.com/Abdelrahman-Rawhy/")) {
            call.reject("bad url");
            return;
        }
        // v250: one shared, locked downloader (SelfUpdate) — the button and the background job used to write the same file at once
        new Thread(() -> {
            try {
                final int[] last = {-2};
                long got = SelfUpdate.download(getContext(), url, (pct, g) -> {
                    if (pct == last[0]) return;
                    last[0] = pct;
                    JSObject ev = new JSObject();
                    ev.put("pct", pct);
                    ev.put("got", g);
                    notifyListeners("progress", ev);
                });
                JSObject r = new JSObject();
                r.put("size", got);
                call.resolve(r);
            } catch (Exception e) {
                call.reject(e.getMessage() == null ? "download failed" : e.getMessage());
            }
        }).start();
    }

    /** Installs the downloaded APK through PackageInstaller (no prompt on Android 12+ once this app is the installer). */
    @PluginMethod
    public void install(PluginCall call) {
        Context c = getContext();
        JSObject r = new JSObject();
        if (Build.VERSION.SDK_INT >= 26 && !c.getPackageManager().canRequestPackageInstalls()) {
            Intent s = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName()));
            s.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(s);
            r.put("needPermission", true);
            call.resolve(r);
            return;
        }
        new Thread(() -> {
            try {
                SelfUpdate.install(c);
                r.put("started", true);
                call.resolve(r);
            } catch (Exception e) {
                // v250: a broken file was deleted — ask the app to download again instead of opening the installer on it
                if ("bad apk file".equals(e.getMessage()) || "no file".equals(e.getMessage())) { call.reject("bad apk file"); return; }
                // fall back to the classic installer screen
                try {
                    Uri uri = FileProvider.getUriForFile(c, c.getPackageName() + ".fileprovider", apkFile());
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(uri, "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(i);
                    r.put("started", true);
                    call.resolve(r);
                } catch (Exception e2) {
                    call.reject(e2.getMessage() == null ? "install failed" : e2.getMessage());
                }
            }
        }).start();
    }

    /** Background updates on/off (default on); wifiOnly = only download on Wi-Fi. */
    @PluginMethod
    public void setAuto(PluginCall call) {
        boolean on = Boolean.TRUE.equals(call.getBoolean("on", true));
        android.content.SharedPreferences.Editor e = SelfUpdate.prefs(getContext()).edit().putBoolean("auto", on);
        Boolean wifi = call.getBoolean("wifiOnly", null); // v248: «use mobile data for updates» off
        if (wifi != null) e.putBoolean("wifiOnly", wifi);
        e.apply();
        SelfUpdate.schedule(getContext());
        call.resolve();
    }

    /** Run the background check now (used when the app opens). */
    @PluginMethod
    public void checkNow(PluginCall call) {
        final Context c = getContext().getApplicationContext();
        new Thread(() -> SelfUpdate.runCheck(c)).start();
        call.resolve();
    }
}
