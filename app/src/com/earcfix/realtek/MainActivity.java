package com.earcfix.realtek;

import android.app.Activity;
import android.content.Context;
import android.os.*;
import android.view.Gravity;
import android.widget.*;

/** D-pad friendly settings/status screen. */
public class MainActivity extends Activity {
    TextView tv, hint;
    Button enable, port, mat, lpcm;
    final Handler h = new Handler(Looper.getMainLooper());
    final Runnable tick = new Runnable() { public void run() { refresh(); h.postDelayed(this, 1000); } };

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(Config.localized(base)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FixService.start(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(80, 60, 80, 60);
        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextSize(30);
        tv = new TextView(this); tv.setTextSize(22);
        port = new Button(this);
        port.setOnClickListener(v -> { Config.setPort(this, Config.port(this) % 4 + 1); FixService.applyNow(this); refresh(); });
        enable = new Button(this);
        enable.setOnClickListener(v -> { Config.setEnabled(this, !Config.enabled(this)); FixService.applyNow(this); refresh(); });
        mat = new Button(this);
        mat.setOnClickListener(v -> { Config.setMat(this, !Config.mat(this)); FixService.applyNow(this); refresh(); });
        lpcm = new Button(this);
        lpcm.setOnClickListener(v -> { Config.setLpcmMulti(this, !Config.lpcmMulti(this)); FixService.applyNow(this); refresh(); });
        Button apply = new Button(this);
        apply.setText(R.string.apply);
        apply.setOnClickListener(v -> FixService.applyNow(this));
        Button lang = new Button(this);
        lang.setText(R.string.lang);
        lang.setOnClickListener(v -> { Config.toggleLang(this); recreate(); });
        hint = new TextView(this); hint.setTextSize(16);
        l.addView(title); l.addView(tv); l.addView(enable); l.addView(port); l.addView(mat); l.addView(lpcm); l.addView(apply); l.addView(lang); l.addView(hint);
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(l);
        setContentView(sv);
        apply.requestFocus();
    }

    void refresh() {
        tv.setText(getString(R.string.status, FixService.status));
        port.setText(getString(R.string.port, Config.port(this)));
        enable.setText(Config.enabled(this) ? R.string.enabled_on : R.string.enabled_off);
        mat.setText(Config.mat(this) ? R.string.mat_on : R.string.mat_off);
        lpcm.setText(Config.lpcmMulti(this) ? R.string.lpcm_on : R.string.lpcm_off);
        hint.setText(getString(R.string.hint, "[" + Config.sadList(this) + "]"));
    }

    @Override protected void onResume() { super.onResume(); h.post(tick); }
    @Override protected void onPause() { h.removeCallbacks(tick); super.onPause(); }
}
