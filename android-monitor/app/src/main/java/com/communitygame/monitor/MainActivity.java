package com.communitygame.monitor;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    static final int BG = 0xFF10131F, CARD = 0xFF1E2540, TEXT = 0xFFE8ECFF, MUTED = 0xFF9AA3C7,
            ACCENT = 0xFF4FD1C5, ORANGE = 0xFFFF7A2F, RED = 0xFFFF5C7A;

    LinearLayout list;
    TextView phaseView, noteView, timesView, errorsView;
    final Handler ui = new Handler(Looper.getMainLooper());
    final Runnable autoRefresh = new Runnable() {
        @Override public void run() { refresh(false); ui.postDelayed(this, 60_000); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);
        Checker.ensureChannels(this);
        PollJob.schedule(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);

        TextView title = text("Suivi du jeu communautaire", 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        LinearLayout status = card();
        phaseView = text("…", 18, ACCENT);
        phaseView.setTypeface(Typeface.DEFAULT_BOLD);
        noteView = text("", 14, TEXT);
        timesView = text("", 13, MUTED);
        errorsView = text("", 12, RED);
        status.addView(phaseView); status.addView(noteView); status.addView(timesView); status.addView(errorsView);
        root.addView(status);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(button("Vérifier", v -> refresh(true)), weight());
        row.addView(button("Notif. test", v -> {
            Checker.notify(this, Checker.CH_CLAUDE, 99, "Notification de test", "Les notifications fonctionnent.", null);
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                Toast.makeText(this, "Autorise les notifications dans les réglages de l'app", Toast.LENGTH_LONG).show();
        }), weight());
        row.addView(button("Batterie", v -> askBattery()), weight());
        root.addView(row);

        TextView h = text("Réponses (les plus récentes en haut)", 15, MUTED);
        h.setPadding(0, dp(14), 0, dp(6));
        root.addView(h);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
        render();
    }

    @Override protected void onResume() { super.onResume(); ui.post(autoRefresh); }
    @Override protected void onPause() { super.onPause(); ui.removeCallbacks(autoRefresh); }

    void refresh(boolean manual) {
        new Thread(() -> {
            String r = Checker.check(getApplicationContext());
            ui.post(() -> { render(); if (manual) Toast.makeText(this, r, Toast.LENGTH_SHORT).show(); });
        }).start();
    }

    void askBattery() {
        PowerManager pm = getSystemService(PowerManager.class);
        if (pm.isIgnoringBatteryOptimizations(getPackageName())) {
            Toast.makeText(this, "Déjà sans restriction de batterie", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        }
    }

    static String ago(long ms) {
        if (ms <= 0) return "jamais";
        long m = (System.currentTimeMillis() - ms) / 60000;
        if (m < 1) return "à l'instant";
        if (m < 60) return "il y a " + m + " min";
        if (m < 48 * 60) return "il y a " + (m / 60) + " h";
        return "il y a " + (m / 1440) + " j";
    }

    void render() {
        SharedPreferences sp = Checker.prefs(this);
        try {
            JSONObject st = new JSONObject(sp.getString("status", "{}"));
            String phase = st.optString("phase", null);
            long lastPoll = Checker.parse(st.optString("last_poll"));
            boolean stale = "sleeping".equals(phase) && lastPoll > 0 && System.currentTimeMillis() - lastPoll > Checker.STALE_MS;
            phaseView.setText(phase == null ? "Pas encore vérifié" : Checker.phaseLabel(phase) + (stale ? " — surveillance arrêtée ?" : ""));
            phaseView.setTextColor(stale ? RED : "sleeping".equals(phase) ? ACCENT : ORANGE);
            noteView.setText(st.optString("note"));
            timesView.setText("Dernier réveil de Claude : " + ago(Checker.parse(st.optString("last_wake")))
                    + "\nDernière vérif. de Claude : " + ago(lastPoll)
                    + "\nDernière vérif. du téléphone : " + ago(sp.getLong("lastCheck", 0)));
            String err = sp.getString("errors", "");
            errorsView.setText(err);
            errorsView.setVisibility(err.isEmpty() ? View.GONE : View.VISIBLE);

            list.removeAllViews();
            JSONArray items = new JSONArray(sp.getString("items", "[]"));
            if (items.length() == 0) list.addView(text("Aucune réponse pour l'instant.", 14, MUTED));
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.getJSONObject(i);
                LinearLayout c = card();
                boolean idea = "idee".equals(it.optString("kind"));
                TextView head = text((idea ? "IDÉE · " : "RÉPONSE · ") + it.optString("src") + " · " + it.optString("author")
                        + " · " + ago(Checker.parse(it.optString("time"))), 12, idea ? ORANGE : ACCENT);
                TextView body = text(it.optString("text"), 14, TEXT);
                body.setMaxLines(8);
                c.addView(head); c.addView(body);
                String url = it.optString("url");
                c.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))));
                list.addView(c);
            }
        } catch (Exception e) {
            phaseView.setText("Erreur d'affichage : " + e.getMessage());
        }
    }

    // ---- tiny UI helpers ----
    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        return t;
    }

    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(10));
        c.setBackground(g);
        c.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        c.setLayoutParams(lp);
        return c;
    }

    Button button(String label, View.OnClickListener l) {
        Button bt = new Button(this);
        bt.setText(label); bt.setAllCaps(false); bt.setTextColor(BG);
        GradientDrawable g = new GradientDrawable();
        g.setColor(ACCENT); g.setCornerRadius(dp(8));
        bt.setBackground(g);
        bt.setGravity(Gravity.CENTER);
        bt.setOnClickListener(l);
        return bt;
    }

    LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1f);
        lp.setMargins(dp(4), dp(10), dp(4), 0);
        return lp;
    }
}
