package com.ahmed.iqama;

import android.content.Context;
import android.content.SharedPreferences;

/** All saved settings, kept on the phone only. */
final class Store {
    static final String[] NAMES = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};
    private static final int[] DEFAULT_IQAMA = {25, 20, 20, 5, 20};
    final SharedPreferences p;

    Store(Context c) { p = c.getSharedPreferences("iqama", Context.MODE_PRIVATE); }

    boolean hasLocation() { return p.contains("lat"); }
    double lat() { return Double.longBitsToDouble(p.getLong("lat", 0)); }
    double lng() { return Double.longBitsToDouble(p.getLong("lng", 0)); }
    String place() { return p.getString("place", ""); }
    long locationTime() { return p.getLong("locTime", 0); }

    String country() {
        String cc = p.getString("cc", "");
        return cc.isEmpty() ? PrayerTimes.guessCountry(lat(), lng()) : cc;
    }

    void saveLocation(double lat, double lng, String place, String cc, long time) {
        p.edit().putLong("lat", Double.doubleToRawLongBits(lat)).putLong("lng", Double.doubleToRawLongBits(lng))
                .putString("place", place).putString("cc", cc).putLong("locTime", time).apply();
    }

    int lead() { return p.getInt("lead", 8); }
    int iqama(int i) { return p.getInt("iqama" + i, DEFAULT_IQAMA[i]); }
    int adjust(int i) { return p.getInt("adj" + i, 0); }
    boolean enabled(int i) { return p.getBoolean("on" + i, true); }
    /** Friday sermon time in the UAE, in minutes after midnight. */
    int jumuah() { return p.getInt("jumuah", 12 * 60 + 45); }
    void set(String key, int value) { p.edit().putInt(key, value).apply(); }
    void setEnabled(int i, boolean on) { p.edit().putBoolean("on" + i, on).apply(); }

    String fired(int i) { return p.getString("fired" + i, ""); }
    void setFired(int i, String day) { p.edit().putString("fired" + i, day).commit(); }
}
