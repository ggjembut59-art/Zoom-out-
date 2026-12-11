package com.demo.zoomwin;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    static final int REQ = 7;
    static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private SharedPreferences sp;
    private LinearLayout root;
    private TextView startBtn;
    private TextView statusText;
    private View statusDot;
    private final TextView[] zoomChips = new TextView[5];
    private final TextView[] sizeChips = new TextView[3];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final long[] zooms = {15, 20, 30, 40, 60};
    private final String[] zoomNames = {"1.5x", "2x", "3x", "4x", "6x"};
    private final String[] sizeNames = {"Kecil", "Sedang", "Besar"};

    static class LogoView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        LogoView(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth();
            float h = getHeight();
            float s = w / 108f;
            float rad = w * 0.23f;
            p.setStyle(Paint.Style.FILL);
            p.setShader(new LinearGradient(0, 0, 0, h, 0xFF1F2536, 0xFF090B10, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(0, 0, w, h), rad, rad, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setColor(0x26FFFFFF);
            p.setStrokeWidth(2f);
            c.drawRoundRect(new RectF(1, 1, w - 1, h - 1), rad, rad, p);
            p.setShader(new LinearGradient(0, 0, w, h, Ui.A1, Ui.A2, Shader.TileMode.CLAMP));
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(5f * s);
            c.drawCircle(50f * s, 50f * s, 17f * s, p);
            c.drawLine(62f * s, 62f * s, 75f * s, 75f * s, p);
            p.setStrokeWidth(3f * s);
            c.drawLine(44f * s, 50f * s, 56f * s, 50f * s, p);
            c.drawLine(50f * s, 44f * s, 50f * s, 56f * s, p);
            p.setShader(null);
        }
    }

    private int dp(int v) {
        return Ui.dp(this, v);
    }

    private LinearLayout.LayoutParams lay(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(MATCH, WRAP);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private LinearLayout hrow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.box(this, Ui.CARD, 18, Ui.LINE));
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        TextView t = Ui.text(this, title, 11, Ui.MU, true);
        t.setLetterSpacing(0.12f);
        c.addView(t, lay(0, 0, 0, 8));
        root.addView(c, lay(0, 0, 0, 12));
        return c;
    }

    private TextView chip(String s) {
        TextView t = Ui.text(this, s, 13, Ui.TX, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(4), dp(11), dp(4), dp(11));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP, 1f);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        t.setLayoutParams(p);
        return t;
    }

    @Override
    protected void onCreate(Bundle state) {
        setTheme(android.R.style.Theme_DeviceDefault_NoActionBar);
        super.onCreate(state);
        sp = getSharedPreferences("zw", MODE_PRIVATE);
        getWindow().setBackgroundDrawable(new ColorDrawable(Ui.BG));
        getWindow().setStatusBarColor(Ui.BG);
        getWindow().setNavigationBarColor(Ui.BG);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Ui.BG);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setPadding(dp(18), dp(20), dp(18), dp(28));
        sv.addView(root, new ViewGroup.LayoutParams(MATCH, WRAP));

        LinearLayout head = hrow();
        head.addView(new LogoView(this), new LinearLayout.LayoutParams(dp(56), dp(56)));
        LinearLayout tt = new LinearLayout(this);
        tt.setOrientation(LinearLayout.VERTICAL);
        tt.setPadding(dp(14), 0, 0, 0);
        tt.addView(Ui.text(this, "Zoom Window", 22, Ui.TX, true));
        tt.addView(Ui.text(this, "Jendela pembesar melayang", 13, Ui.MU, false));
        head.addView(tt);
        root.addView(head, lay(0, 0, 0, 16));

        LinearLayout c0 = card("STATUS");
        LinearLayout sr = hrow();
        statusDot = new View(this);
        sr.addView(statusDot, new LinearLayout.LayoutParams(dp(10), dp(10)));
        statusText = Ui.text(this, "", 15, Ui.TX, true);
        statusText.setPadding(dp(10), 0, 0, 0);
        sr.addView(statusText);
        c0.addView(sr, lay(0, 0, 0, 10));
        startBtn = Ui.text(this, "", 15, Ui.DARK, true);
        startBtn.setGravity(Gravity.CENTER);
        startBtn.setPadding(dp(8), dp(15), dp(8), dp(15));
        startBtn.setOnClickListener(v -> toggle());
        c0.addView(startBtn, lay(0, 0, 0, 0));
        c0.addView(Ui.text(this, "Saat memulai, Android meminta izin merekam layar. Izin itu dipakai hanya "
                + "untuk menampilkan area yang dibesarkan, dan tidak ada yang disimpan atau dikirim.",
                11, Ui.MU, false), lay(0, 10, 0, 0));

        LinearLayout c1 = card("TINGKAT ZOOM AWAL");
        LinearLayout zr = hrow();
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            TextView t = chip(zoomNames[i]);
            t.setOnClickListener(v -> {
                sp.edit().putLong("zoom10", zooms[idx]).apply();
                if (ZoomService.instance != null) {
                    ZoomService.instance.setZoom(zooms[idx] / 10f);
                }
                refresh();
            });
            zoomChips[i] = t;
            zr.addView(t);
        }
        c1.addView(zr);

        LinearLayout c2 = card("UKURAN JENDELA");
        LinearLayout ur = hrow();
        final int[][] sizes = {{220, 160}, {300, 220}, {360, 300}};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = chip(sizeNames[i]);
            t.setOnClickListener(v -> {
                int w = dp(sizes[idx][0]);
                int hh = dp(sizes[idx][1]);
                sp.edit().putInt("vw", w).putInt("vh", hh).apply();
                if (ZoomService.instance != null) {
                    ZoomService.instance.setViewerSize(w, hh);
                }
                refresh();
            });
            sizeChips[i] = t;
            ur.addView(t);
        }
        c2.addView(ur);

        LinearLayout c3 = card("CARA PAKAI");
        c3.addView(Ui.text(this, "Ada dua bagian di layar. Bingkai kecil (lensa) menandai area yang dibesarkan, "
                + "dan jendela besar menampilkan hasilnya.\n\n"
                + "Geser lensa dengan lingkaran di sudut kanan bawahnya. Geser jendela dengan tombol garis tiga, "
                + "ubah ukurannya dengan tombol panah, dan ubah zoom dengan tombol plus dan minus.\n\n"
                + "Jangan taruh jendela di atas area lensa, karena hasilnya akan memantul ke dirinya sendiri.",
                12, Ui.MU, false));

        setContentView(sv);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        boolean on = ZoomService.running;
        statusDot.setBackground(Ui.oval(this, on ? Ui.OK : Ui.BAD, 0, false));
        statusText.setText(on ? "Jendela pembesar aktif" : "Belum aktif");
        startBtn.setText(on ? "Berhenti" : "Mulai pembesar");
        startBtn.setTextColor(on ? Ui.TX : Ui.DARK);
        startBtn.setBackground(on ? Ui.box(this, 0x1AFFFFFF, 14, Ui.LINE) : Ui.grad(this, 14));
        long z = sp.getLong("zoom10", 20);
        for (int i = 0; i < 5; i++) {
            boolean sel = zooms[i] == z;
            zoomChips[i].setBackground(Ui.box(this, sel ? 0x22FFB020 : 0x0DFFFFFF, 12, sel ? Ui.A1 : Ui.LINE));
            zoomChips[i].setTextColor(sel ? Ui.A1 : Ui.TX);
        }
        int vw = sp.getInt("vw", dp(300));
        int[] ws = {dp(220), dp(300), dp(360)};
        for (int i = 0; i < 3; i++) {
            boolean sel = ws[i] == vw;
            sizeChips[i].setBackground(Ui.box(this, sel ? 0x22FFB020 : 0x0DFFFFFF, 12, sel ? Ui.A1 : Ui.LINE));
            sizeChips[i].setTextColor(sel ? Ui.A1 : Ui.TX);
        }
    }

    private void toggle() {
        if (ZoomService.running) {
            stopService(new Intent(this, ZoomService.class));
            handler.postDelayed(this::refresh, 350);
            return;
        }
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Izinkan 'Tampil di atas aplikasi lain', lalu kembali ke sini",
                    Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
            return;
        }
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        startActivityForResult(m.createScreenCaptureIntent(), REQ);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ || res != RESULT_OK || data == null) {
            return;
        }
        Intent i = new Intent(this, ZoomService.class);
        i.putExtra("code", res);
        i.putExtra("data", data);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(i);
        } else {
            startService(i);
        }
        handler.postDelayed(this::refresh, 500);
        moveTaskToBack(true);
    }
}
