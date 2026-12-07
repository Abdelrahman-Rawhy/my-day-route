package com.rawhy.mydayroute;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.util.Base64;
import java.nio.ByteBuffer;

/**
 * v251 photo mission: compares a camera picture with the registered photos of the prayer mat. On-device and simple:
 *  - color histogram (8 hues × 3 saturations × 3 brightness levels), compared by intersection,
 *  - edge directions in a 4×4 grid (a small HOG), compared by centered cosine,
 *  - a 16×16 gray picture (brightness-normalized), compared by correlation.
 * score() is 0..1. Codes are stored as "ph1:" + base64 of the floats (no picture is kept).
 */
final class PhotoMatch {
    static final String PREFIX = "ph1:";
    private static final int N = 72 + 128 + 256;

    private PhotoMatch() {}

    static boolean isPhoto(String code) { return code != null && code.startsWith(PREFIX); }

    static float[] features(Bitmap src) {
        Bitmap b = Bitmap.createScaledBitmap(src, 64, 64, true);
        int[] px = new int[64 * 64];
        b.getPixels(px, 0, 64, 0, 0, 64, 64);
        float[] f = new float[N];
        float[] hsv = new float[3];
        float[] g = new float[64 * 64];
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            Color.colorToHSV(p, hsv);
            int hb = ((int) (hsv[0] / 45f)) % 8, sb = Math.min(2, (int) (hsv[1] * 3)), vb = Math.min(2, (int) (hsv[2] * 3));
            f[hb * 9 + sb * 3 + vb] += 1f / px.length;
            g[i] = 0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p);
        }
        // HOG: 4×4 cells of 16×16 px, 8 directions, weighted by edge strength
        for (int y = 1; y < 63; y++) for (int x = 1; x < 63; x++) {
            float gx = g[y * 64 + x + 1] - g[y * 64 + x - 1], gy = g[(y + 1) * 64 + x] - g[(y - 1) * 64 + x];
            float m = (float) Math.sqrt(gx * gx + gy * gy);
            if (m < 1f) continue;
            double a = Math.atan2(gy, gx);
            if (a < 0) a += Math.PI; // unsigned direction
            int ob = Math.min(7, (int) (a / Math.PI * 8));
            int cell = (y / 16) * 4 + (x / 16);
            f[72 + cell * 8 + ob] += m;
        }
        unit(f, 72, 128);
        // 16×16 gray, zero mean
        for (int cy = 0; cy < 16; cy++) for (int cx = 0; cx < 16; cx++) {
            float s = 0;
            for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) s += g[(cy * 4 + y) * 64 + cx * 4 + x];
            f[200 + cy * 16 + cx] = s / 16f;
        }
        center(f, 200, 256);
        unit(f, 200, 256);
        return f;
    }

    private static void center(float[] f, int o, int n) {
        float m = 0;
        for (int i = 0; i < n; i++) m += f[o + i];
        m /= n;
        for (int i = 0; i < n; i++) f[o + i] -= m;
    }

    private static void unit(float[] f, int o, int n) {
        double s = 0;
        for (int i = 0; i < n; i++) s += f[o + i] * f[o + i];
        s = Math.sqrt(s);
        if (s < 1e-6) return;
        for (int i = 0; i < n; i++) f[o + i] /= (float) s;
    }

    /** 0..1: how much picture a looks like registered picture b. */
    static float score(float[] a, float[] b) {
        if (a == null || b == null || a.length != N || b.length != N) return 0;
        float hi = 0;
        for (int i = 0; i < 72; i++) hi += Math.min(a[i], b[i]);
        // centered cosine for HOG (plain HOG vectors are all positive, so plain cosine is always high)
        float ma = 0, mb = 0;
        for (int i = 72; i < 200; i++) { ma += a[i]; mb += b[i]; }
        ma /= 128; mb /= 128;
        double dot = 0, na = 0, nb = 0;
        for (int i = 72; i < 200; i++) { double x = a[i] - ma, y = b[i] - mb; dot += x * y; na += x * x; nb += y * y; }
        float hog = (na < 1e-9 || nb < 1e-9) ? 0 : (float) (dot / Math.sqrt(na * nb));
        float gc = 0;
        for (int i = 200; i < N; i++) gc += a[i] * b[i];
        return 0.3f * hi + 0.4f * Math.max(0, hog) + 0.3f * Math.max(0, gc);
    }

    static String encode(float[] f) {
        ByteBuffer bb = ByteBuffer.allocate(f.length * 4);
        for (float v : f) bb.putFloat(v);
        return PREFIX + Base64.encodeToString(bb.array(), Base64.NO_WRAP);
    }

    static float[] decode(String code) {
        try {
            if (!isPhoto(code)) return null;
            byte[] by = Base64.decode(code.substring(PREFIX.length()), Base64.NO_WRAP);
            if (by.length != N * 4) return null;
            ByteBuffer bb = ByteBuffer.wrap(by);
            float[] f = new float[N];
            for (int i = 0; i < N; i++) f[i] = bb.getFloat();
            return f;
        } catch (Exception e) {
            return null;
        }
    }

    /** Pass threshold for a strictness level: 1 easy, 2 normal, 3 strict. */
    static float need(int level) {
        return level <= 1 ? 0.52f : level >= 3 ? 0.70f : 0.60f;
    }
}
