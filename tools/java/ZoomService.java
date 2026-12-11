package com.demo.zoomwin;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Matrix;
import android.graphics.PixelFormat;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;

public class ZoomService extends Service implements TextureView.SurfaceTextureListener {
    public static boolean running = false;
    public static ZoomService instance;

    private interface Moved {
        void by(float dx, float dy);
    }

    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private SharedPreferences sp;
    private MediaProjection mp;
    private VirtualDisplay vd;
    private SurfaceTexture st;
    private Surface surface;
    private int sw, sh, dpi;
    private FrameLayout viewer;
    private TextureView tv;
    private TextView zoomLabel;
    private WindowManager.LayoutParams vlp;
    private View lensFrame;
    private WindowManager.LayoutParams flp;
    private TextView lensHandle;
    private WindowManager.LayoutParams hlp;
    private float zoom = 2f;
    private int lcx, lcy;

    private int dp(int v) {
        return Ui.dp(this, v);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private int overlayType() {
        return Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }

    private int flags() {
        return WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
    }

    private void readScreen() {
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        sw = dm.widthPixels;
        sh = dm.heightPixels;
        dpi = dm.densityDpi;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if ("stop".equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (viewer != null) {
            return START_NOT_STICKY;
        }
        startAsForeground();
        int code = intent.getIntExtra("code", 0);
        Intent data = intent.getParcelableExtra("data");
        if (data == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        mp = mpm.getMediaProjection(code, data);
        mp.registerCallback(new MediaProjection.Callback() {
            @Override
            public void onStop() {
                h.post(() -> stopSelf());
            }
        }, h);
        instance = this;
        buildWindows();
        running = true;
        return START_NOT_STICKY;
    }

    private void startAsForeground() {
        String ch = "zw_ch";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel(ch, "Zoom Window", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, ch);
        } else {
            b = new Notification.Builder(this);
        }
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        b.setContentTitle("Zoom Window aktif")
                .setContentText("Ketuk untuk membuka pengaturan")
                .setSmallIcon(android.R.drawable.ic_menu_search)
                .setContentIntent(open)
                .setOngoing(true);
        if (Build.VERSION.SDK_INT >= 23) {
            Intent stop = new Intent(this, ZoomService.class);
            stop.setAction("stop");
            PendingIntent sp2 = PendingIntent.getService(this, 1, stop, PendingIntent.FLAG_IMMUTABLE);
            b.addAction(new Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                    "Berhenti", sp2).build());
        }
        Notification n = b.build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(1, n);
        }
    }

    private TextView btn(String s, int size) {
        TextView t = Ui.text(this, s, 14, Ui.TX, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.oval(this, 0x22FFFFFF, 0, false));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(size), dp(size));
        p.setMargins(dp(3), 0, dp(3), 0);
        t.setLayoutParams(p);
        return t;
    }

    private void attachDrag(View v, final Moved m, final Runnable done) {
        v.setOnTouchListener(new View.OnTouchListener() {
            float lx, ly;

            @Override
            public boolean onTouch(View view, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        lx = e.getRawX();
                        ly = e.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        m.by(e.getRawX() - lx, e.getRawY() - ly);
                        lx = e.getRawX();
                        ly = e.getRawY();
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (done != null) {
                            done.run();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void buildWindows() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        sp = getSharedPreferences("zw", MODE_PRIVATE);
        readScreen();
        zoom = Math.max(1f, Math.min(8f, sp.getLong("zoom10", 20) / 10f));

        int vw = sp.getInt("vw", Math.min(sw - dp(32), dp(300)));
        int vh = sp.getInt("vh", dp(220));
        vw = Math.max(dp(140), Math.min(sw, vw));
        vh = Math.max(dp(120), Math.min(sh, vh));

        viewer = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0B0D12);
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(4), Ui.A1);
        viewer.setBackground(bg);
        viewer.setPadding(dp(4), dp(4), dp(4), dp(4));
        tv = new TextureView(this);
        tv.setSurfaceTextureListener(this);
        viewer.addView(tv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(0x99000000);
        bar.setPadding(dp(6), 0, dp(6), 0);
        TextView minus = btn("\u2212", 30);
        zoomLabel = Ui.text(this, "", 12, Ui.TX, true);
        zoomLabel.setGravity(Gravity.CENTER);
        TextView plus = btn("+", 30);
        View spacer = new View(this);
        TextView resize = btn("\u2198", 30);
        TextView move = btn("\u2630", 30);
        TextView close = btn("\u2715", 30);
        bar.addView(minus);
        bar.addView(zoomLabel, new LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.WRAP_CONTENT));
        bar.addView(plus);
        bar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        bar.addView(resize);
        bar.addView(move);
        bar.addView(close);
        viewer.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38), Gravity.BOTTOM));

        vlp = new WindowManager.LayoutParams(vw, vh, overlayType(), flags(), PixelFormat.TRANSLUCENT);
        vlp.gravity = Gravity.TOP | Gravity.START;
        vlp.x = sp.getInt("vx", (sw - vw) / 2);
        vlp.y = sp.getInt("vy", dp(60));
        clampViewer();

        lcx = sp.getInt("lcx", sw / 2);
        lcy = sp.getInt("lcy", (int) (sh * 0.62f));

        lensFrame = new View(this);
        GradientDrawable lg = new GradientDrawable();
        lg.setColor(0x00000000);
        lg.setCornerRadius(dp(6));
        lg.setStroke(dp(2), Ui.A1);
        lensFrame.setBackground(lg);
        flp = new WindowManager.LayoutParams(dp(60), dp(60), overlayType(),
                flags() | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
        flp.gravity = Gravity.TOP | Gravity.START;

        lensHandle = Ui.text(this, "\u25C9", 15, Ui.DARK, true);
        lensHandle.setGravity(Gravity.CENTER);
        lensHandle.setBackground(Ui.oval(this, 0, 0, true));
        hlp = new WindowManager.LayoutParams(dp(34), dp(34), overlayType(), flags(), PixelFormat.TRANSLUCENT);
        hlp.gravity = Gravity.TOP | Gravity.START;

        attachDrag(move, (dx, dy) -> {
            vlp.x += (int) dx;
            vlp.y += (int) dy;
            clampViewer();
            wm.updateViewLayout(viewer, vlp);
        }, () -> sp.edit().putInt("vx", vlp.x).putInt("vy", vlp.y).apply());
        attachDrag(resize, (dx, dy) -> {
            vlp.width = Math.max(dp(140), Math.min(sw, vlp.width + (int) dx));
            vlp.height = Math.max(dp(120), Math.min(sh, vlp.height + (int) dy));
            clampViewer();
            wm.updateViewLayout(viewer, vlp);
            updateLens();
        }, () -> sp.edit().putInt("vw", vlp.width).putInt("vh", vlp.height).apply());
        attachDrag(lensHandle, (dx, dy) -> {
            lcx += (int) dx;
            lcy += (int) dy;
            updateLens();
        }, () -> sp.edit().putInt("lcx", lcx).putInt("lcy", lcy).apply());
        minus.setOnClickListener(v -> setZoom(zoom - 0.5f));
        plus.setOnClickListener(v -> setZoom(zoom + 0.5f));
        close.setOnClickListener(v -> stopSelf());

        wm.addView(viewer, vlp);
        wm.addView(lensFrame, flp);
        wm.addView(lensHandle, hlp);
        updateLens();
    }

    private void clampViewer() {
        vlp.x = Math.max(0, Math.min(sw - vlp.width, vlp.x));
        vlp.y = Math.max(0, Math.min(sh - vlp.height, vlp.y));
    }

    public void setZoom(float z) {
        zoom = Math.max(1f, Math.min(8f, z));
        sp.edit().putLong("zoom10", Math.round(zoom * 10)).apply();
        updateLens();
    }

    public void setViewerSize(int w, int hh) {
        vlp.width = Math.max(dp(140), Math.min(sw, w));
        vlp.height = Math.max(dp(120), Math.min(sh, hh));
        clampViewer();
        wm.updateViewLayout(viewer, vlp);
        sp.edit().putInt("vw", vlp.width).putInt("vh", vlp.height).apply();
        updateLens();
    }

    private void updateLens() {
        if (viewer == null) {
            return;
        }
        zoomLabel.setText(String.format(Locale.US, "%.1fx", zoom));
        float tw = vlp.width - dp(8);
        float th = vlp.height - dp(8);
        float lw = Math.max(dp(16), tw / zoom);
        float lh = Math.max(dp(16), th / zoom);
        lcx = (int) Math.max(lw / 2, Math.min(sw - lw / 2, lcx));
        lcy = (int) Math.max(lh / 2, Math.min(sh - lh / 2, lcy));
        flp.width = (int) lw;
        flp.height = (int) lh;
        flp.x = (int) (lcx - lw / 2);
        flp.y = (int) (lcy - lh / 2);
        hlp.x = (int) (lcx + lw / 2);
        hlp.y = (int) (lcy + lh / 2);
        try {
            wm.updateViewLayout(lensFrame, flp);
            wm.updateViewLayout(lensHandle, hlp);
        } catch (Exception ignored) {
        }
        tv.post(this::applyTransform);
    }

    private void applyTransform() {
        if (tv == null) {
            return;
        }
        float tw = tv.getWidth();
        float th = tv.getHeight();
        if (tw <= 0 || th <= 0) {
            return;
        }
        float lw = Math.max(dp(16), tw / zoom);
        float lh = Math.max(dp(16), th / zoom);
        float lx = lcx - lw / 2f;
        float ly = lcy - lh / 2f;
        Matrix m = new Matrix();
        m.setScale(sw / lw, sh / lh);
        m.postTranslate(-lx * (tw / lw), -ly * (th / lh));
        tv.setTransform(m);
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int hh) {
        st = s;
        s.setDefaultBufferSize(sw, sh);
        surface = new Surface(s);
        vd = mp.createVirtualDisplay("zoomwin", sw, sh, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, surface, null, null);
        applyTransform();
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int hh) {
        s.setDefaultBufferSize(sw, sh);
        applyTransform();
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture s) {
        if (vd != null) {
            vd.release();
            vd = null;
        }
        if (surface != null) {
            surface.release();
            surface = null;
        }
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture s) {
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (wm == null || viewer == null) {
            return;
        }
        readScreen();
        if (vd != null) {
            vd.resize(sw, sh, dpi);
        }
        if (st != null) {
            st.setDefaultBufferSize(sw, sh);
        }
        vlp.width = Math.min(vlp.width, sw);
        vlp.height = Math.min(vlp.height, sh);
        clampViewer();
        try {
            wm.updateViewLayout(viewer, vlp);
        } catch (Exception ignored) {
        }
        updateLens();
    }

    @Override
    public void onDestroy() {
        running = false;
        instance = null;
        if (wm != null) {
            try {
                if (viewer != null) {
                    wm.removeView(viewer);
                }
            } catch (Exception ignored) {
            }
            try {
                if (lensFrame != null) {
                    wm.removeView(lensFrame);
                }
            } catch (Exception ignored) {
            }
            try {
                if (lensHandle != null) {
                    wm.removeView(lensHandle);
                }
            } catch (Exception ignored) {
            }
        }
        viewer = null;
        if (vd != null) {
            vd.release();
            vd = null;
        }
        if (mp != null) {
            try {
                mp.stop();
            } catch (Exception ignored) {
            }
            mp = null;
        }
        super.onDestroy();
    }
                                                       }
