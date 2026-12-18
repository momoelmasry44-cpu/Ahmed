package com.ahmed.iqama;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** Vibrates until the user dismisses it. */
public class AlarmService extends Service {
    static final String STOP = "com.ahmed.iqama.STOP";
    private static final String CHANNEL = "iqama_alarm";
    static volatile boolean ringing;
    static volatile String title = "";
    static volatile long iqama;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock wake;

    // Re-sent every few seconds because some phones cancel a vibration when the screen goes off.
    private final Runnable pulse = new Runnable() {
        @Override
        public void run() {
            Vibrator v = getSystemService(Vibrator.class);
            AudioAttributes alarm = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
            v.vibrate(VibrationEffect.createWaveform(new long[]{0, 900, 350, 900, 350}, -1), alarm);
            handler.postDelayed(this, 2600);
        }
    };

    static void stop(Context c) { c.stopService(new Intent(c, AlarmService.class)); }

    @Override
    public int onStartCommand(Intent in, int flags, int startId) {
        if (in != null && STOP.equals(in.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (in != null && in.hasExtra("title")) {
            title = in.getStringExtra("title");
            iqama = in.getLongExtra("iqama", 0);
        }
        Notification n = notification();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, n);
        }
        ringing = true;
        if (wake == null) {
            wake = getSystemService(PowerManager.class)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "iqama:alarm");
            wake.acquire();
        }
        handler.removeCallbacks(pulse);
        handler.post(pulse);
        return START_REDELIVER_INTENT;
    }

    private Notification notification() {
        NotificationChannel ch = new NotificationChannel(CHANNEL, "تنبيه الإقامة",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(null, null);
        ch.enableVibration(false);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);

        int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent open = PendingIntent.getActivity(this, 10, new Intent(this, AlarmActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), f);
        PendingIntent stop = PendingIntent.getService(this, 11,
                new Intent(this, AlarmService.class).setAction(STOP), f);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title.equals("تجربة") ? title : "صلاة " + title)
                .setContentText("الموعد " + Scheduler.clock(iqama))
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setContentIntent(open)
                .setDeleteIntent(stop)
                .setFullScreenIntent(open, true)
                .addAction(new Notification.Action.Builder(null, "وقّف الاهتزاز", stop).build())
                .build();
    }

    @Override
    public void onDestroy() {
        ringing = false;
        handler.removeCallbacks(pulse);
        getSystemService(Vibrator.class).cancel();
        if (wake != null && wake.isHeld()) wake.release();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
