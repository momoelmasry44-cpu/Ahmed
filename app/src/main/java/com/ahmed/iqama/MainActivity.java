package com.ahmed.iqama;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.LocationManager;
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
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.util.Locale;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Store store;
    private LinearLayout list;
    private TextView countdown;
    private Scheduler.Slot next;
    private boolean locating;
    private boolean wasRinging;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            boolean nextPassed = next != null && next.alarm < System.currentTimeMillis() - 1500;
            if (wasRinging != AlarmService.ringing || nextPassed) render();
            updateCountdown();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 16);
        list.setPadding(p, p, p, p * 2);
        scroll.addView(list);
        setContentView(scroll);
        LocationJob.ensure(this);
        if (b == null) askFirst();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Scheduler.schedule(this);
        render();
        if (LocationUpdater.allowed(this)) locate();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    private void askFirst() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (!LocationUpdater.allowed(this) || !granted(Manifest.permission.POST_NOTIFICATIONS)) {
                requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.POST_NOTIFICATIONS}, 1);
            }
        } else if (!LocationUpdater.allowed(this)) {
            askLocation();
        }
    }

    private void askLocation() {
        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
    }

    private boolean granted(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void locate() {
        if (locating) return;
        locating = true;
        render();
        LocationUpdater.update(this, () -> {
            locating = false;
            if (!isDestroyed()) render();
        });
    }

    private void changed() {
        Scheduler.schedule(this);
        render();
    }

    // ---- Screen ----

    private void render() {
        wasRinging = AlarmService.ringing;
        next = Scheduler.next(store);
        countdown = null;
        list.removeAllViews();

        if (wasRinging) {
            Button stop = Ui.button(this, "وقّف الاهتزاز", true);
            stop.setTextSize(22);
            stop.setOnClickListener(v -> AlarmService.stop(this));
            add(stop, 96);
        }

        header();
        if (store.hasLocation()) {
            hero();
            for (Scheduler.Slot s : Scheduler.day(store, LocalDate.now())) row(s);
        } else {
            LinearLayout c = card();
            c.addView(Ui.text(this, locating ? "بحدد مكانك…" : "محتاج أعرف مكانك عشان أحسب المواقيت", 18, Ui.TEXT, true));
        }
        fixes();
        settings();
    }

    private void header() {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        String place = store.place().isEmpty()
                ? (store.hasLocation() ? "موقعك الحالي" : "منبه الإقامة") : store.place();
        t.addView(Ui.text(this, place, 22, Ui.TEXT, true));
        if (store.hasLocation()) {
            t.addView(Ui.text(this, locating ? "بحدّث المكان…"
                    : "المكان اتحدّث " + ago(store.locationTime()), 14, Ui.MUTED, false));
        }
        h.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Button r = Ui.button(this, "حدّث", false);
        r.setOnClickListener(v -> {
            if (LocationUpdater.allowed(this)) locate(); else askLocation();
        });
        h.addView(r, new LinearLayout.LayoutParams(-2, Ui.dp(this, 48)));
        add(h, -2);
    }

    private void hero() {
        LinearLayout c = card();
        if (next == null) {
            c.addView(Ui.text(this, "كل التنبيهات مقفولة", 20, Ui.TEXT, true));
            return;
        }
        c.addView(Ui.text(this, "الاهتزاز الجاي: " + Scheduler.title(next) + " "
                + Scheduler.clock(next.alarm), 18, Ui.TEXT, true));
        countdown = Ui.text(this, "", 40, Ui.ACCENT, true);
        c.addView(countdown);
        updateCountdown();
    }

    private void updateCountdown() {
        if (countdown == null || next == null) return;
        long s = Math.max(0, (next.alarm - System.currentTimeMillis()) / 1000);
        countdown.setText(String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60));
    }

    private void row(Scheduler.Slot s) {
        LinearLayout c = card();
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        boolean on = store.enabled(s.prayer);
        t.addView(Ui.text(this, Scheduler.title(s) + "  " + Scheduler.clock(s.adhan), 20, on ? Ui.TEXT : Ui.MUTED, true));
        t.addView(Ui.text(this, (s.jumuah ? "الخطبة " : "الإقامة ") + Scheduler.clock(s.iqama)
                + (on ? "  ·  اهتزاز " + Scheduler.clock(s.alarm) : "  ·  مقفول"), 15, Ui.MUTED, false));
        c.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Switch sw = new Switch(this);
        sw.setChecked(on);
        sw.setContentDescription("تنبيه " + Scheduler.title(s));
        sw.setOnCheckedChangeListener((v, checked) -> {
            store.setEnabled(s.prayer, checked);
            handler.post(this::changed);
        });
        c.addView(sw);
        c.setOnClickListener(v -> edit(s.prayer));
    }

    private void edit(int i) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, p, p, 0);
        stepper(box, "الإقامة بعد الأذان (دقيقة)", "iqama" + i, store.iqama(i), 0, 90);
        stepper(box, "تصحيح وقت الأذان (دقيقة)", "adj" + i, store.adjust(i), -30, 30);
        new AlertDialog.Builder(this).setTitle(Store.NAMES[i]).setView(box)
                .setPositiveButton("تمام", null).setOnDismissListener(d -> changed()).show();
    }

    private void stepper(LinearLayout parent, String label, String key, int start, int min, int max) {
        parent.addView(Ui.text(this, label, 16, Ui.TEXT, false));
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER);
        int[] value = {start};
        TextView v = Ui.text(this, String.valueOf(start), 28, Ui.ACCENT, true);
        v.setGravity(Gravity.CENTER);
        v.setTextDirection(View.TEXT_DIRECTION_LTR);
        Button minus = Ui.button(this, "−", false), plus = Ui.button(this, "+", false);
        minus.setContentDescription("نقّص");
        plus.setContentDescription("زوّد");
        minus.setOnClickListener(x -> step(value, -1, min, max, key, v));
        plus.setOnClickListener(x -> step(value, 1, min, max, key, v));
        int d = Ui.dp(this, 56);
        r.addView(plus, new LinearLayout.LayoutParams(d, d));
        r.addView(v, new LinearLayout.LayoutParams(Ui.dp(this, 96), -2));
        r.addView(minus, new LinearLayout.LayoutParams(d, d));
        r.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 16));
        parent.addView(r);
    }

    private void step(int[] value, int by, int min, int max, String key, TextView v) {
        value[0] = Math.max(min, Math.min(max, value[0] + by));
        v.setText(String.valueOf(value[0]));
        store.set(key, value[0]);
    }

    private void settings() {
        LinearLayout c = card();
        Button lead = Ui.button(this, "الاهتزاز قبل الإقامة بـ " + Scheduler.minutes(store.lead()), false);
        lead.setOnClickListener(v -> {
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            int p = Ui.dp(this, 20);
            box.setPadding(p, p, p, 0);
            stepper(box, "قبل الإقامة (دقيقة)", "lead", store.lead(), 0, 60);
            new AlertDialog.Builder(this).setView(box).setPositiveButton("تمام", null)
                    .setOnDismissListener(d -> changed()).show();
        });
        int j = store.jumuah();
        Button jum = Ui.button(this, String.format(Locale.US, "خطبة الجمعة في الإمارات %02d:%02d", j / 60, j % 60), false);
        jum.setOnClickListener(v -> new TimePickerDialog(this, (tp, h, m) -> {
            store.set("jumuah", h * 60 + m);
            changed();
        }, j / 60, j % 60, true).show());
        Button test = Ui.button(this, "جرّب الاهتزاز بعد 10 ثواني", false);
        test.setOnClickListener(v -> {
            Scheduler.scheduleTest(this);
            Toast.makeText(this, "اقفل الشاشة واستنى 10 ثواني", Toast.LENGTH_LONG).show();
        });
        for (Button b : new Button[]{lead, jum, test}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 52));
            lp.bottomMargin = Ui.dp(this, 8);
            c.addView(b, lp);
        }
    }

    /** Shows a button for each phone setting that could stop the alarm from working. */
    private void fixes() {
        if (!LocationUpdater.allowed(this)) {
            fix("اسمح بالموقع عشان المواقيت تتحسب", v -> {
                askLocation();
                if (store.p.getBoolean("askedLoc", false)) openAppSettings();
                store.p.edit().putBoolean("askedLoc", true).apply();
            });
        } else {
            LocationManager lm = getSystemService(LocationManager.class);
            if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)
                    && !lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                fix("شغّل الـ GPS", v -> open(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
            }
            if (Build.VERSION.SDK_INT >= 29 && !granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
                fix("خلّي الموقع «السماح طوال الوقت» عشان يتحدّث لوحده",
                        v -> requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 2));
            }
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (!nm.areNotificationsEnabled()) {
            fix("اسمح بالإشعارات عشان يظهر زرار الإيقاف",
                    v -> open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())));
        }
        if (Build.VERSION.SDK_INT >= 34 && !nm.canUseFullScreenIntent()) {
            fix("اسمح بالظهور على الشاشة المقفولة",
                    v -> open(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri())));
        }
        if (!getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())) {
            fix("استثني التطبيق من توفير البطارية",
                    v -> open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri())));
        }
    }

    private void fix(String label, View.OnClickListener l) {
        Button b = Ui.button(this, label, true);
        b.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        b.setOnClickListener(l);
        add(b, 64);
    }

    private Uri packageUri() { return Uri.parse("package:" + getPackageName()); }

    private void openAppSettings() { open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri())); }

    private void open(Intent i) {
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.round(this, Ui.CARD, 18));
        int p = Ui.dp(this, 16);
        c.setPadding(p, p, p, p);
        add(c, -2);
        return c;
    }

    private void add(View v, int heightDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, heightDp < 0 ? -2 : Ui.dp(this, heightDp));
        lp.bottomMargin = Ui.dp(this, 10);
        list.addView(v, lp);
    }

    private static String ago(long time) {
        long m = Math.max(0, (System.currentTimeMillis() - time) / 60000);
        if (m < 2) return "دلوقتي";
        if (m < 60) return "من " + m + " دقيقة";
        if (m < 1440) return "من " + m / 60 + " ساعة";
        return "من " + m / 1440 + " يوم";
    }
}
