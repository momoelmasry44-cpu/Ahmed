package com.ahmed.iqama;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

/** Works out the next alarm and hands it to the system alarm clock. */
final class Scheduler {
    static final class Slot {
        int prayer;
        String day;
        long adhan, iqama, alarm;
        boolean jumuah;
    }

    private Scheduler() {}

    static Slot[] day(Store s, LocalDate date) {
        String cc = s.country();
        long[] adhan = PrayerTimes.compute(date, s.lat(), s.lng(), cc);
        Slot[] out = new Slot[5];
        for (int i = 0; i < 5; i++) {
            Slot x = new Slot();
            x.prayer = i;
            x.day = date.toString();
            x.adhan = adhan[i] + s.adjust(i) * 60000L;
            x.iqama = x.adhan + s.iqama(i) * 60000L;
            if (i == PrayerTimes.DHUHR && date.getDayOfWeek() == DayOfWeek.FRIDAY && cc.equals("AE")) {
                x.jumuah = true;
                x.iqama = date.atStartOfDay(ZoneId.systemDefault()).plusMinutes(s.jumuah())
                        .toInstant().toEpochMilli();
            }
            x.alarm = x.iqama - s.lead() * 60000L;
            out[i] = x;
        }
        return out;
    }

    static Slot next(Store s) {
        if (!s.hasLocation()) return null;
        long now = System.currentTimeMillis();
        LocalDate today = LocalDate.now();
        Slot best = null;
        for (int d = -1; d <= 2; d++) {
            for (Slot x : day(s, today.plusDays(d))) {
                if (!s.enabled(x.prayer) || x.day.equals(s.fired(x.prayer)) || x.iqama <= now) continue;
                // Missed (phone was off, or the times just shifted) but the iqama is still ahead: ring now.
                if (x.alarm <= now) x.alarm = now + 3000;
                if (best == null || x.alarm < best.alarm) best = x;
            }
        }
        return best;
    }

    static void schedule(Context c) {
        Slot n = next(new Store(c));
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (n == null) {
            am.cancel(pending(c, 1, new Intent(c, AlarmReceiver.class)));
            return;
        }
        Intent i = new Intent(c, AlarmReceiver.class)
                .putExtra("prayer", n.prayer).putExtra("day", n.day)
                .putExtra("iqama", n.iqama).putExtra("title", title(n));
        set(c, am, n.alarm, pending(c, 1, i));
    }

    static void scheduleTest(Context c) {
        long now = System.currentTimeMillis();
        Intent i = new Intent(c, AlarmReceiver.class)
                .putExtra("prayer", -1).putExtra("iqama", now + 8 * 60000L).putExtra("title", "تجربة");
        set(c, c.getSystemService(AlarmManager.class), now + 10000, pending(c, 2, i));
    }

    private static void set(Context c, AlarmManager am, long at, PendingIntent pi) {
        PendingIntent show = PendingIntent.getActivity(c, 3, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), pi);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    private static PendingIntent pending(Context c, int code, Intent i) {
        return PendingIntent.getBroadcast(c, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static String title(Slot x) { return x.jumuah ? "الجمعة" : Store.NAMES[x.prayer]; }

    static String minutes(long n) {
        if (n == 1) return "دقيقة واحدة";
        if (n == 2) return "دقيقتين";
        return n + (n >= 3 && n <= 10 ? " دقايق" : " دقيقة");
    }

    static String clock(long ms) {
        java.time.LocalTime t = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalTime();
        int h = t.getHour() % 12 == 0 ? 12 : t.getHour() % 12;
        return String.format(Locale.US, "%d:%02d %s", h, t.getMinute(), t.getHour() < 12 ? "ص" : "م");
    }
}
