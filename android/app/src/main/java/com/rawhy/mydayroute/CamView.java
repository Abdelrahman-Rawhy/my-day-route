package com.rawhy.mydayroute;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Size;
import android.view.Surface;
import android.view.TextureView;
import android.widget.FrameLayout;
import java.util.Collections;

/**
 * v251 photo mission: a tiny back-camera preview (Camera2 + TextureView). frame() grabs the current preview picture,
 * which is all the matcher needs. Used by the alarm screen and by PhotoActivity (registering the prayer mat).
 */
public class CamView extends FrameLayout implements TextureView.SurfaceTextureListener {
    private final TextureView tv;
    private CameraDevice dev;
    private CameraCaptureSession ses;
    private CaptureRequest.Builder req;
    private HandlerThread th;
    private Handler bg;
    private boolean torch, want;
    Runnable onError;

    public CamView(Context c) {
        super(c);
        tv = new TextureView(c);
        addView(tv, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        tv.setSurfaceTextureListener(this);
    }

    /** Call from onResume (and after the camera permission is granted). */
    void start() {
        want = true;
        if (tv.isAvailable()) open();
    }

    /** Call from onPause / onDestroy. */
    void stop() {
        want = false;
        try { if (ses != null) ses.close(); } catch (Exception ignored) {}
        try { if (dev != null) dev.close(); } catch (Exception ignored) {}
        ses = null;
        dev = null;
        if (th != null) { th.quitSafely(); th = null; bg = null; }
    }

    boolean torchOn() { return torch; }

    void setTorch(boolean on) {
        torch = on;
        try {
            if (req != null && ses != null) {
                req.set(CaptureRequest.FLASH_MODE, on ? CaptureRequest.FLASH_MODE_TORCH : CaptureRequest.FLASH_MODE_OFF);
                ses.setRepeatingRequest(req.build(), null, bg);
            }
        } catch (Exception ignored) {}
    }

    /** The current preview picture, small (enough for matching), or null if the camera isn't running. */
    Bitmap frame() {
        if (!tv.isAvailable() || ses == null) return null;
        try { return tv.getBitmap(160, 160); } catch (Exception e) { return null; }
    }

    private void fail() {
        if (onError != null) post(onError);
    }

    private void open() {
        if (dev != null || !want) return;
        try {
            CameraManager cm = (CameraManager) getContext().getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) { fail(); return; }
            String id = null;
            for (String x : cm.getCameraIdList()) {
                Integer f = cm.getCameraCharacteristics(x).get(CameraCharacteristics.LENS_FACING);
                if (f != null && f == CameraCharacteristics.LENS_FACING_BACK) { id = x; break; }
            }
            if (id == null) { String[] all = cm.getCameraIdList(); if (all.length == 0) { fail(); return; } id = all[0]; }
            StreamConfigurationMap map = cm.getCameraCharacteristics(id).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            Size best = new Size(1280, 720);
            if (map != null) {
                Size[] sz = map.getOutputSizes(SurfaceTexture.class);
                long bestD = Long.MAX_VALUE;
                if (sz != null) for (Size s : sz) {
                    long d = Math.abs((long) s.getWidth() * s.getHeight() - 1280L * 720L);
                    if (s.getWidth() <= 1920 && d < bestD) { bestD = d; best = s; }
                }
            }
            final Size size = best;
            th = new HandlerThread("yawmi-cam");
            th.start();
            bg = new Handler(th.getLooper());
            cm.openCamera(id, new CameraDevice.StateCallback() {
                @Override public void onOpened(CameraDevice d) {
                    if (!want) { d.close(); return; }
                    dev = d;
                    preview(size);
                }
                @Override public void onDisconnected(CameraDevice d) { d.close(); dev = null; }
                @Override public void onError(CameraDevice d, int e) { d.close(); dev = null; fail(); }
            }, bg);
        } catch (SecurityException e) {
            fail();
        } catch (Exception e) {
            fail();
        }
    }

    private void preview(Size size) {
        try {
            SurfaceTexture st = tv.getSurfaceTexture();
            if (st == null || dev == null) return;
            st.setDefaultBufferSize(size.getWidth(), size.getHeight());
            Surface sf = new Surface(st);
            req = dev.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            req.addTarget(sf);
            req.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            req.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON);
            if (torch) req.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH);
            dev.createCaptureSession(Collections.singletonList(sf), new CameraCaptureSession.StateCallback() {
                @Override public void onConfigured(CameraCaptureSession s) {
                    if (dev == null) return;
                    ses = s;
                    try { s.setRepeatingRequest(req.build(), null, bg); } catch (Exception e) { fail(); }
                }
                @Override public void onConfigureFailed(CameraCaptureSession s) { fail(); }
            }, bg);
        } catch (Exception e) {
            fail();
        }
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { if (want) open(); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { stop(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture st) {}
}
