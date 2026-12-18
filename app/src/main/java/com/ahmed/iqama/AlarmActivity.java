package com.ahmed.iqama;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Full-screen page shown over the lock screen while the phone vibrates. */
public class AlarmActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView name, left;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!AlarmService.ringing) {
                finishAndRemoveTask();
                return;
            }
            name.setText(AlarmService.title);
            long min = Math.round((AlarmService.iqama - System.currentTimeMillis()) / 60000.0);
            left.setText("الموعد " + Scheduler.clock(AlarmService.iqama)
                    + (min > 0 ? "\nباقي " + Scheduler.minutes(min) : "\nالموعد دخل"));
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        int pad = Ui.dp(this, 24);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(pad, pad, pad, pad);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        name = Ui.text(this, "", 56, Ui.ACCENT, true);
        name.setGravity(Gravity.CENTER);
        left = Ui.text(this, "", 24, Ui.TEXT, false);
        left.setGravity(Gravity.CENTER);
        Button stop = Ui.button(this, "وقّف الاهتزاز", true);
        stop.setTextSize(26);
        stop.setOnClickListener(v -> {
            AlarmService.stop(this);
            finishAndRemoveTask();
        });
        root.addView(name, new LinearLayout.LayoutParams(-1, -2));
        root.addView(left, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Ui.dp(this, 140));
        lp.topMargin = Ui.dp(this, 56);
        root.addView(stop, lp);
        setContentView(root);
    }

    @Override
    protected void onStart() {
        super.onStart();
        handler.post(tick);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(tick);
        super.onStop();
    }
}
