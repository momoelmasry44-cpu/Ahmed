package com.ahmed.iqama;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        int prayer = in.getIntExtra("prayer", -1);
        if (prayer >= 0) new Store(c).setFired(prayer, in.getStringExtra("day"));
        try {
            c.startForegroundService(new Intent(c, AlarmService.class)
                    .putExtra("title", in.getStringExtra("title"))
                    .putExtra("iqama", in.getLongExtra("iqama", 0)));
        } finally {
            if (prayer >= 0) Scheduler.schedule(c);
        }
    }
}
