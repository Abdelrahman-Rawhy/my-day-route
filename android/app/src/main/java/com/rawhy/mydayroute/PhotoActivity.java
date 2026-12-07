package com.rawhy.mydayroute;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** v251: take a photo of the prayer mat to register it for the Fajr photo mission (AlarmBridge.photo). Returns "code". */
public class PhotoActivity extends Activity {
    private static final int REQ_CAM = 7;
    private CamView cam;
    private FrameLayout box;
    private TextView msg;
    private boolean ar;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private Button btn(String t, String bg) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextSize(18);
        b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(bg));
        d.setCornerRadius(dp(20));
        b.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(60));
        lp.topMargin = dp(12);
        b.setLayoutParams(lp);
        return b;
    }

    private String ex(String k, String arT, String enT) {
        String v = getIntent().getStringExtra(k);
        return v != null ? v : (ar ? arT : enT);
    }

    @Override
    protected void onCreate(Bundle st) {
        super.onCreate(st);
        ar = AlarmKit.isAr(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(24), dp(28), dp(24), dp(28));
        root.setBackgroundColor(Color.parseColor("#141018"));
        root.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        TextView t = new TextView(this);
        t.setText(ex("title", "صوّر المصلية", "Take a photo of your prayer mat"));
        t.setTextSize(20);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        root.addView(t);

        box = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#221B2A"));
        bg.setCornerRadius(dp(24));
        box.setBackground(bg);
        box.setClipToOutline(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        lp.topMargin = dp(16);
        root.addView(box, lp);

        msg = new TextView(this);
        msg.setText(ex("hint", "صوّرها من المكان اللي هتقف فيه الفجر، والنور شغال زي وقت الفجر", "Take it from where you’ll stand at Fajr, with the light like at Fajr time"));
        msg.setTextSize(14);
        msg.setTextColor(Color.parseColor("#CFC6DA"));
        msg.setGravity(Gravity.CENTER);
        msg.setPadding(0, dp(10), 0, 0);
        root.addView(msg);

        Button shot = btn(ex("shot", "📸 صوّر", "📸 Take photo"), "#7C5CFF");
        root.addView(shot);
        Button torch = btn(ex("torch", "🔦 الكشاف", "🔦 Flashlight"), "#3A3046");
        root.addView(torch);
        Button cancel = btn(ex("cancel", "إلغاء", "Cancel"), "#3A3046");
        root.addView(cancel);
        setContentView(root);

        shot.setOnClickListener(v -> take());
        torch.setOnClickListener(v -> { if (cam != null) cam.setTorch(!cam.torchOn()); });
        cancel.setOnClickListener(v -> { setResult(RESULT_CANCELED); finish(); });

        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAM);
        else openCam();
    }

    private void openCam() {
        cam = new CamView(this);
        cam.onError = () -> msg.setText(ar ? "الكاميرا مش شغالة" : "The camera did not start");
        box.addView(cam, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        cam.start();
    }

    private void take() {
        if (cam == null) return;
        Bitmap b = cam.frame();
        if (b == null) { msg.setText(ar ? "استنى الكاميرا تفتح" : "Wait for the camera to open"); return; }
        // too dark to recognise later?
        int[] px = new int[b.getWidth() * b.getHeight()];
        b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
        long sum = 0;
        for (int p : px) sum += (Color.red(p) + Color.green(p) + Color.blue(p)) / 3;
        if (px.length > 0 && sum / px.length < 22) {
            msg.setText(ar ? "الصورة ضلمة أوي. ولّع النور أو الكشاف وصوّر تاني." : "Too dark. Turn on the light or the flashlight and try again.");
            return;
        }
        Intent out = new Intent();
        out.putExtra("code", PhotoMatch.encode(PhotoMatch.features(b)));
        setResult(RESULT_OK, out);
        finish();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != REQ_CAM) return;
        if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) openCam();
        else {
            Intent out = new Intent();
            out.putExtra("denied", true);
            setResult(RESULT_CANCELED, out);
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (cam != null) cam.start();
    }

    @Override
    protected void onPause() {
        if (cam != null) cam.stop();
        super.onPause();
    }
}
