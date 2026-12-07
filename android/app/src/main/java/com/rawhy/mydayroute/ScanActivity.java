package com.rawhy.mydayroute;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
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
import com.google.zxing.ResultPoint;
import com.journeyapps.barcodescanner.BarcodeCallback;
import com.journeyapps.barcodescanner.BarcodeResult;
import com.journeyapps.barcodescanner.DecoratedBarcodeView;
import java.util.List;

/**
 * v247: scan a QR code or barcode to register it for the Fajr mission (AlarmBridge.scan). Returns "text" and "format".
 * Uses the same scanner (zxing) as the alarm screen, so a code read here is read the same way at Fajr.
 */
public class ScanActivity extends Activity {
    private static final int REQ_CAM = 6;
    private DecoratedBarcodeView scan;
    private FrameLayout box;
    private TextView msg;
    private boolean ar, done;

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle st) {
        super.onCreate(st);
        ar = AlarmKit.isAr(this);
        String title = getIntent().getStringExtra("title");
        String cancel = getIntent().getStringExtra("cancel");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(24), dp(32), dp(24), dp(32));
        root.setBackgroundColor(Color.parseColor("#141018"));
        root.setLayoutDirection(ar ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        TextView t = new TextView(this);
        t.setText(title != null ? title : (ar ? "وجّه الكاميرا على الكود" : "Point the camera at the code"));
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
        lp.topMargin = dp(18);
        root.addView(box, lp);

        msg = new TextView(this);
        msg.setTextSize(15);
        msg.setTextColor(Color.parseColor("#CFC6DA"));
        msg.setGravity(Gravity.CENTER);
        msg.setPadding(0, dp(12), 0, 0);
        root.addView(msg);

        Button c = new Button(this);
        c.setText(cancel != null ? cancel : (ar ? "إلغاء" : "Cancel"));
        c.setAllCaps(false);
        c.setTextSize(18);
        c.setTextColor(Color.WHITE);
        GradientDrawable cb = new GradientDrawable();
        cb.setColor(Color.parseColor("#3A3046"));
        cb.setCornerRadius(dp(20));
        c.setBackground(cb);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(60));
        clp.topMargin = dp(14);
        root.addView(c, clp);
        c.setOnClickListener(v -> { setResult(RESULT_CANCELED); finish(); });

        setContentView(root);
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAM);
        else openCamera();
    }

    private void openCamera() {
        try {
            scan = new DecoratedBarcodeView(this);
            scan.setStatusText("");
            box.addView(scan, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            scan.decodeContinuous(new BarcodeCallback() {
                @Override
                public void barcodeResult(BarcodeResult r) {
                    if (done || r == null || r.getText() == null || r.getText().trim().isEmpty()) return;
                    done = true;
                    Intent out = new Intent();
                    out.putExtra("text", r.getText().trim());
                    out.putExtra("format", r.getBarcodeFormat() == null ? "" : r.getBarcodeFormat().toString());
                    setResult(RESULT_OK, out);
                    finish();
                }

                @Override
                public void possibleResultPoints(List<ResultPoint> pts) {}
            });
            scan.resume();
        } catch (Throwable e) {
            msg.setText(ar ? "الكاميرا مش شغالة" : "The camera did not start");
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code != REQ_CAM) return;
        if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) openCamera();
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
        if (scan != null) try { scan.resume(); } catch (Throwable ignored) {}
    }

    @Override
    protected void onPause() {
        if (scan != null) try { scan.pause(); } catch (Throwable ignored) {}
        super.onPause();
    }
}
