package com.rawhy.mydayroute;

import android.Manifest;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.zxing.ResultPoint;
import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;
import java.lang.ref.WeakReference;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Full-screen alarm screen (over the lock screen): big clock, title, Snooze and Stop. Built in code, no layout XML.
 * v247 Fajr missions: when the alarm JSON has mission "qr" or "math" there is no Snooze and no Stop. The alarm only
 * stops after scanning one of the registered codes (a.codes) or solving a.mn math questions (the backup, always offered).
 */
public class AlarmActivity extends Activity {
    static WeakReference<AlarmActivity> cur;
    private static final int REQ_CAM = 5;
    private JSONObject a = new JSONObject();
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private TextView clock, msg, watch;
    private long rangAt;
    private FrameLayout box;
    private Button alt, act, torchB;
    private DecoratedBarcodeView scan;
    private CamView cam;
    private MediaPlayer mp;
    private AudioManager am;
    private int origVol = -1, keepVol = 0;
    private boolean ar, done, mathMode, photoMode, mission;
    private int ans, solved, need;
    private String lastBad = "";

    static void closeIfShowing(int id) {
        AlarmActivity x = cur == null ? null : cur.get();
        if (x != null && x.a.optInt("id") == id) x.runOnUiThread(x::finish);
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private String s(String k, String arT, String enT) { return a.optString(k, ar ? arT : enT); }

    private Button btn(String t, int bg, int fg) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(20);
        b.setTextColor(fg);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(dp(22));
        b.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(68));
        lp.topMargin = dp(14);
        b.setLayoutParams(lp);
        return b;
    }

    @Override
    protected void onCreate(Bundle st) {
        super.onCreate(st);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        a = AlarmKit.parse(getIntent());
        cur = new WeakReference<>(this);
        ar = AlarmKit.isAr(this);
        mission = AlarmKit.isMission(a);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(mission ? 28 : 40), dp(28), dp(mission ? 28 : 40));
        root.setBackgroundColor(Color.parseColor("#1E1610"));
        root.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        clock = new TextView(this);
        clock.setTextSize(mission ? 56 : 72);
        clock.setTextColor(Color.parseColor("#F6EFE2"));
        clock.setTypeface(Typeface.DEFAULT_BOLD);
        clock.setGravity(Gravity.CENTER);
        root.addView(clock);
        if (mission) {
            // v251 wake-up stopwatch: counts from when the alarm rang until the mission is solved
            long at = a.optLong("at", 0), now = System.currentTimeMillis();
            rangAt = (at > 0 && at <= now && now - at < AlarmKit.MISSION_MS) ? at : now;
            watch = new TextView(this);
            watch.setTextSize(18);
            watch.setTextColor(Color.parseColor("#E8C98A"));
            watch.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            watch.setGravity(Gravity.CENTER);
            watch.setTextDirection(View.TEXT_DIRECTION_LTR);
            root.addView(watch);
        }

        TextView t = new TextView(this);
        t.setText(a.optString("title", "⏰"));
        t.setTextSize(mission ? 22 : 26);
        t.setTextColor(Color.WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(mission ? 10 : 18), 0, dp(8));
        root.addView(t);

        TextView b = new TextView(this);
        b.setText(a.optString("body", ""));
        b.setTextSize(mission ? 15 : 17);
        b.setTextColor(Color.parseColor("#E8D9C2"));
        b.setGravity(Gravity.CENTER);
        b.setLineSpacing(0, 1.25f);
        root.addView(b);

        if (mission) {
            buildMission(root);
            loud();
        } else {
            View gap = new View(this);
            root.addView(gap, new LinearLayout.LayoutParams(1, dp(56)));
            Button stop = btn(a.optString("stop", ar ? "إيقاف" : "Stop"), Color.parseColor("#C9963F"), Color.parseColor("#1E1610"));
            if (!a.optBoolean("nosnz", false)) {
                Button snz = btn(a.optString("snooze", ar ? "غفوة 5 دقايق" : "Snooze 5 min"), Color.parseColor("#3A2C1F"), Color.parseColor("#F6EFE2"));
                root.addView(snz);
                snz.setOnClickListener(v -> { AlarmKit.snooze(this, a); finish(); });
            }
            root.addView(stop);
            stop.setOnClickListener(v -> { AlarmKit.stop(this, a); openApp(); finish(); });
            h.postDelayed(this::finish, AlarmKit.RING_MS);
        }

        setContentView(root);
        tick();
    }

    // ---------- mission mode ----------

    private void buildMission(LinearLayout root) {
        need = Math.max(1, Math.min(10, a.optInt("mn", 3)));
        box = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#2A1F15"));
        bg.setCornerRadius(dp(24));
        box.setBackground(bg);
        box.setClipToOutline(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(300));
        lp.topMargin = dp(18);
        root.addView(box, lp);

        msg = new TextView(this);
        msg.setTextSize(15);
        msg.setTextColor(Color.parseColor("#E8C98A"));
        msg.setGravity(Gravity.CENTER);
        msg.setPadding(0, dp(10), 0, 0);
        root.addView(msg);

        act = btn(s("photoB", "📸 صوّر المصلية", "📸 Take the photo"), Color.parseColor("#C9963F"), Color.parseColor("#1E1610"));
        act.setVisibility(View.GONE);
        root.addView(act);
        torchB = btn(s("torchB", "🔦 الكشاف", "🔦 Flashlight"), Color.parseColor("#3A2C1F"), Color.parseColor("#F6EFE2"));
        torchB.setTextSize(15);
        torchB.setVisibility(View.GONE);
        root.addView(torchB);
        alt = btn("", Color.parseColor("#3A2C1F"), Color.parseColor("#F6EFE2"));
        alt.setTextSize(17);
        root.addView(alt);

        if (!"qr".equals(a.optString("mission"))) startMath();
        else if (hasScan()) startScan();
        else if (hasPhoto()) startPhoto();
        else startMath();
    }

    private boolean hasScan() {
        JSONArray c = codes();
        for (int i = 0; i < c.length(); i++) if (!PhotoMatch.isPhoto(c.optString(i, ""))) return true;
        return false;
    }

    private boolean hasPhoto() {
        JSONArray c = codes();
        for (int i = 0; i < c.length(); i++) if (PhotoMatch.isPhoto(c.optString(i, ""))) return true;
        return false;
    }

    /** The «other way» button under the scanner / camera: photo ↔ scan, then math. */
    private void otherWay(boolean fromPhoto) {
        if (!fromPhoto && hasPhoto()) {
            alt.setText(s("photoAlt", "صوّر المصلية بدل كده", "Take a photo of the mat instead"));
            alt.setOnClickListener(v -> startPhoto());
        } else if (fromPhoto && hasScan()) {
            alt.setText(s("scanAlt", "امسح الكود بدل كده", "Scan the code instead"));
            alt.setOnClickListener(v -> startScan());
        } else {
            alt.setText(s("mathB", "مش لاقي الكود؟ حل مسائل بدل كده", "Can’t find the code? Solve math instead"));
            alt.setOnClickListener(v -> startMath());
        }
    }

    // ---------- photo mode (v251) ----------

    private void startPhoto() {
        mathMode = false;
        photoMode = true;
        stopCamera();
        box.removeAllViews();
        alt.setVisibility(View.VISIBLE);
        otherWay(true);
        act.setVisibility(View.VISIBLE);
        torchB.setVisibility(View.VISIBLE);
        msg.setText(s("photoT", "روح للمصلية وصوّرها زي ما سجّلتها", "Go to your prayer mat and take a photo like the one you saved"));
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAM);
            return;
        }
        openPhotoCam();
    }

    private void openPhotoCam() {
        box.removeAllViews();
        cam = new CamView(this);
        cam.onError = () -> { if (!done && photoMode) { msg.setText(s("camErr", "الكاميرا مش شغالة. حل مسائل بدل كده.", "The camera didn’t start. Solve math instead.")); startMath(); } };
        box.addView(cam, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        cam.start();
        act.setOnClickListener(v -> checkPhoto());
        torchB.setOnClickListener(v -> { if (cam != null) cam.setTorch(!cam.torchOn()); });
    }

    private void checkPhoto() {
        if (done || cam == null) return;
        Bitmap b = cam.frame();
        if (b == null) { msg.setText(s("camWait", "استنى الكاميرا تفتح", "Wait for the camera to open")); return; }
        float[] f = PhotoMatch.features(b);
        float best = 0;
        JSONArray c = codes();
        for (int i = 0; i < c.length(); i++) {
            float[] r = PhotoMatch.decode(c.optString(i, ""));
            if (r != null) best = Math.max(best, PhotoMatch.score(f, r));
        }
        float need = PhotoMatch.need(a.optInt("plvl", 2));
        int pct = Math.round(best * 100), npct = Math.round(need * 100);
        if (best >= need) { win("photo"); return; }
        msg.setText(s("photoNo", "مش شبهها كفاية", "Not close enough") + "  (" + pct + "% / " + npct + "%) · "
            + s("photoHint", "قرّب من المصلية وصوّرها من نفس الزاوية", "Get closer and use the same angle"));
    }

    private JSONArray codes() {
        JSONArray c = a.optJSONArray("codes");
        return c == null ? new JSONArray() : c;
    }

    private boolean known(String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return false;
        JSONArray c = codes();
        for (int i = 0; i < c.length(); i++) if (t.equals(c.optString(i, "").trim())) return true;
        return false;
    }

    private void startScan() {
        mathMode = false;
        photoMode = false;
        stopCamera();
        act.setVisibility(View.GONE);
        torchB.setVisibility(View.GONE);
        alt.setVisibility(View.VISIBLE);
        otherWay(false);
        msg.setText(s("scanT", "روح امسح كود سجادة الصلاة عشان المنبّه يقف", "Go scan your prayer-mat code to stop the alarm"));
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAM);
            return;
        }
        openCamera();
    }

    private void openCamera() {
        box.removeAllViews();
        try {
            scan = new DecoratedBarcodeView(this);
            scan.setStatusText("");
            box.addView(scan, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            scan.decodeContinuous(new BarcodeCallback() {
                @Override
                public void barcodeResult(BarcodeResult r) { onCode(r == null ? "" : r.getText()); }

                @Override
                public void possibleResultPoints(List<ResultPoint> pts) {}
            });
            scan.resume();
        } catch (Throwable e) {
            scan = null;
            startMath();
        }
    }

    private void onCode(String text) {
        if (done || mathMode) return;
        if (!PhotoMatch.isPhoto(text) && known(text)) { win("qr"); return; }
        String tt = text == null ? "" : text;
        if (tt.equals(lastBad)) return;
        lastBad = tt;
        msg.setText(s("badCode", "الكود ده مش من الأكواد المسجّلة. امسح كود سجادتك.", "That code isn’t one of yours. Scan your mat’s code."));
        h.postDelayed(() -> lastBad = "", 2500);
    }

    private void stopCamera() {
        if (scan != null) {
            try { scan.pause(); } catch (Throwable ignored) {}
            scan = null;
        }
        if (cam != null) {
            try { cam.stop(); } catch (Throwable ignored) {}
            cam = null;
        }
    }

    private void startMath() {
        mathMode = true;
        photoMode = false;
        stopCamera();
        box.removeAllViews();
        act.setVisibility(View.GONE);
        torchB.setVisibility(View.GONE);
        boolean qm = "qr".equals(a.optString("mission"));
        if (qm && hasScan()) {
            alt.setVisibility(View.VISIBLE);
            alt.setText(s("scanB", "ارجع لمسح الكود", "Back to scanning"));
            alt.setOnClickListener(v -> startScan());
        } else if (qm && hasPhoto()) {
            alt.setVisibility(View.VISIBLE);
            alt.setText(s("photoBack", "ارجع لتصوير المصلية", "Back to the photo"));
            alt.setOnClickListener(v -> startPhoto());
        } else alt.setVisibility(View.GONE);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(20), dp(16), dp(20), dp(16));
        box.addView(col, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        TextView q = new TextView(this);
        q.setTextSize(40);
        q.setTypeface(Typeface.DEFAULT_BOLD);
        q.setTextColor(Color.WHITE);
        q.setGravity(Gravity.CENTER);
        q.setTextDirection(View.TEXT_DIRECTION_LTR);
        col.addView(q);

        EditText in = new EditText(this);
        in.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        in.setTextSize(30);
        in.setTextColor(Color.WHITE);
        in.setGravity(Gravity.CENTER);
        in.setTextDirection(View.TEXT_DIRECTION_LTR);
        in.setImeOptions(EditorInfo.IME_ACTION_DONE);
        GradientDrawable ib = new GradientDrawable();
        ib.setColor(Color.parseColor("#3A2C1F"));
        ib.setCornerRadius(dp(16));
        in.setBackground(ib);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(64));
        ilp.topMargin = dp(12);
        col.addView(in, ilp);

        Button ok = btn(s("okB", "تأكيد", "Check"), Color.parseColor("#C9963F"), Color.parseColor("#1E1610"));
        col.addView(ok);

        Runnable check = () -> {
            String v = in.getText().toString().trim();
            int n;
            try { n = Integer.parseInt(v); } catch (Exception e) { n = Integer.MIN_VALUE; }
            if (n == ans) {
                solved++;
                if (solved >= need) { win("math"); return; }
                msg.setText(s("goodT", "صح! كمان واحدة", "Right! One more") + "  (" + solved + "/" + need + ")");
            } else {
                msg.setText(s("wrongT", "مش صح، جرّب دي", "Not right, try this one") + "  (" + solved + "/" + need + ")");
            }
            in.setText("");
            q.setText(newQuestion());
        };
        ok.setOnClickListener(v -> check.run());
        in.setOnEditorActionListener((v, id, e) -> { check.run(); return true; });
        q.setText(newQuestion());
        msg.setText(s("mathT", "حل المسائل عشان المنبّه يقف", "Solve the questions to stop the alarm") + "  (" + solved + "/" + need + ")");
        in.requestFocus();
        h.postDelayed(() -> {
            InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null) try { im.showSoftInput(in, InputMethodManager.SHOW_IMPLICIT); } catch (Exception ignored) {}
        }, 300);
    }

    /** Two-digit sums/differences or a times table, hard enough to wake the brain. */
    private String newQuestion() {
        int k = rnd.nextInt(3);
        if (k == 0) {
            int x = 12 + rnd.nextInt(78), y = 12 + rnd.nextInt(78);
            ans = x + y;
            return x + " + " + y + " = ?";
        } else if (k == 1) {
            int x = 40 + rnd.nextInt(60), y = 11 + rnd.nextInt(28);
            ans = x - y;
            return x + " − " + y + " = ?";
        }
        int x = 3 + rnd.nextInt(7), y = 6 + rnd.nextInt(8);
        ans = x * y;
        return x + " × " + y + " = ?";
    }

    private void win(String how) {
        if (done) return;
        done = true;
        stopCamera();
        quiet();
        long took = Math.max(1, (System.currentTimeMillis() - rangAt) / 1000);
        try { a.put("took", took); } catch (Exception ignored) {}
        if (watch != null) watch.setText("⏱ " + mmss(took));
        AlarmKit.missionDone(this, a, how);
        act.setVisibility(View.GONE);
        torchB.setVisibility(View.GONE);
        box.removeAllViews();
        TextView ok = new TextView(this);
        ok.setText("✓");
        ok.setTextSize(96);
        ok.setTextColor(Color.parseColor("#7BD389"));
        ok.setGravity(Gravity.CENTER);
        box.addView(ok, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        msg.setText(s("tookT", "صحيت في", "You woke up in") + " " + mmss(took) + "\n" + s("winT", "صباح الخير! قوم اتوضّى وصلّي الفجر", "Good morning! Go make wudu and pray Fajr"));
        alt.setVisibility(View.GONE);
        h.postDelayed(() -> { openApp(); finish(); }, 3500);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != REQ_CAM || done) return;
        boolean ok = res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
        if (ok && photoMode) openPhotoCam();
        else if (ok && !mathMode) openCamera();
        else startMath();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (scan != null) try { scan.resume(); } catch (Throwable ignored) {}
        if (cam != null) try { cam.start(); } catch (Throwable ignored) {}
    }

    @Override
    protected void onPause() {
        if (scan != null) try { scan.pause(); } catch (Throwable ignored) {}
        if (cam != null) try { cam.stop(); } catch (Throwable ignored) {}
        super.onPause();
    }

    // ---------- v251: mission sound that the volume keys can't stop ----------

    /** Plays the alarm sound from this screen (looping, alarm stream), keeps the alarm volume at least 80%,
     *  and re-posts the notification without sound (the notification's sound could be silenced by a volume key). */
    private void loud() {
        try {
            am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                int max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                origVol = am.getStreamVolume(AudioManager.STREAM_ALARM);
                keepVol = Math.max(origVol, (int) Math.ceil(max * 0.8));
                am.setStreamVolume(AudioManager.STREAM_ALARM, keepVol, 0);
                h.postDelayed(this::holdVolume, 1500);
            }
            Uri u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            mp.setDataSource(this, u);
            mp.setLooping(true);
            mp.prepare();
            mp.start();
            AlarmKit.ring(this, a, true); // same notification, silent now: this screen makes the sound
        } catch (Exception e) {
            mp = null; // keep the notification's own sound
        }
    }

    private void holdVolume() {
        if (done || am == null || keepVol <= 0) return;
        try { if (am.getStreamVolume(AudioManager.STREAM_ALARM) < keepVol) am.setStreamVolume(AudioManager.STREAM_ALARM, keepVol, 0); } catch (Exception ignored) {}
        h.postDelayed(this::holdVolume, 1500);
    }

    private void quiet() {
        if (mp != null) {
            try { mp.stop(); } catch (Exception ignored) {}
            try { mp.release(); } catch (Exception ignored) {}
            mp = null;
        }
        if (am != null && origVol >= 0) try { am.setStreamVolume(AudioManager.STREAM_ALARM, origVol, 0); } catch (Exception ignored) {}
        origVol = -1;
        keepVol = 0;
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        if (mission && !done && (code == KeyEvent.KEYCODE_VOLUME_DOWN || code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_MUTE))
            return true; // the alarm keeps ringing until the mission is solved
        return super.onKeyDown(code, e);
    }

    private void tick() {
        clock.setText(new SimpleDateFormat("h:mm", Locale.US).format(new Date()));
        h.postDelayed(this::tick, 15000);
        if (watch != null) watchTick();
    }

    static String mmss(long sec) {
        return sec >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", sec / 3600, (sec / 60) % 60, sec % 60) : String.format(Locale.US, "%d:%02d", sec / 60, sec % 60);
    }

    private void watchTick() {
        if (done || watch == null) return;
        watch.setText("⏱ " + mmss((System.currentTimeMillis() - rangAt) / 1000));
        h.postDelayed(this::watchTick, 1000);
    }

    /** After Stop: open Yawmi on the right screen, but only when the phone is unlocked (no unlock prompt at 5 am). */
    private void openApp() {
        String link = a.optString("link", "");
        if (link.isEmpty()) return;
        KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        if (km != null && km.isKeyguardLocked()) return;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(link), this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception ignored) {}
    }

    @Override
    public void onBackPressed() { /* Back does nothing: choose Stop or Snooze (or solve the mission). */ }

    @Override
    protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        stopCamera();
        boolean wasLoud = mp != null;
        quiet();
        // closed before solving (swiped away / killed): ring again with sound
        if (mission && !done && wasLoud) try { AlarmKit.ring(getApplicationContext(), a); } catch (Exception ignored) {}
        if (cur != null && cur.get() == this) cur = null;
        super.onDestroy();
    }
}
