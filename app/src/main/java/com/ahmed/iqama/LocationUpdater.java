package com.ahmed.iqama;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.Locale;

/** Gets one position fix, saves it, and reschedules the alarm. */
final class LocationUpdater implements LocationListener {
    private final Context c;
    private final LocationManager lm;
    private final Runnable done;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean finished;

    private LocationUpdater(Context c, Runnable done) {
        this.c = c.getApplicationContext();
        this.lm = c.getSystemService(LocationManager.class);
        this.done = done;
    }

    static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    /** Must be called on the main thread. {@code done} always runs, also on the main thread. */
    static void update(Context c, Runnable done) {
        new LocationUpdater(c, done).start();
    }

    private void start() {
        boolean any = false;
        if (allowed(c)) {
            for (String provider : lm.getProviders(true)) {
                if (provider.equals(LocationManager.PASSIVE_PROVIDER)) continue;
                try {
                    lm.requestLocationUpdates(provider, 0L, 0f, this, Looper.getMainLooper());
                    any = true;
                } catch (SecurityException | IllegalArgumentException ignored) {
                    // This provider needs precise location; another one may do.
                }
            }
        }
        handler.postDelayed(() -> finish(lastKnown()), any ? 40000 : 0);
    }

    private Location lastKnown() {
        Location best = null;
        if (!allowed(c)) return null;
        for (String provider : lm.getProviders(true)) {
            try {
                Location l = lm.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            } catch (SecurityException ignored) {
                // Skip.
            }
        }
        return best != null && best.getTime() > new Store(c).locationTime() ? best : null;
    }

    private void finish(Location l) {
        if (finished) return;
        finished = true;
        handler.removeCallbacksAndMessages(null);
        lm.removeUpdates(this);
        if (l == null) {
            Scheduler.schedule(c);
            done.run();
            return;
        }
        new Thread(() -> {
            save(l);
            Scheduler.schedule(c);
            handler.post(done);
        }).start();
    }

    private void save(Location l) {
        Store s = new Store(c);
        String place = "", cc = "";
        try {
            List<Address> a = new Geocoder(c, new Locale("ar")).getFromLocation(l.getLatitude(), l.getLongitude(), 1);
            if (a != null && !a.isEmpty()) {
                Address x = a.get(0);
                cc = x.getCountryCode() == null ? "" : x.getCountryCode();
                String area = x.getSubLocality() != null ? x.getSubLocality() : "";
                String city = x.getLocality() != null ? x.getLocality()
                        : x.getAdminArea() != null ? x.getAdminArea() : "";
                place = area.isEmpty() ? city : city.isEmpty() ? area : area + "، " + city;
            }
        } catch (Exception ignored) {
            // No internet: handled below.
        }
        if (cc.isEmpty() && s.hasLocation()) {
            float[] d = new float[1];
            Location.distanceBetween(s.lat(), s.lng(), l.getLatitude(), l.getLongitude(), d);
            if (d[0] < 30000) {
                cc = s.country();
                if (d[0] < 3000) place = s.place();
            }
        }
        s.saveLocation(l.getLatitude(), l.getLongitude(), place, cc, l.getTime());
    }

    @Override
    public void onLocationChanged(Location l) {
        if (!l.hasAccuracy() || l.getAccuracy() < 5000) finish(l);
    }

    // Needed on older Android versions, where these have no default body.
    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
    @Override public void onProviderEnabled(String provider) {}
    @Override public void onProviderDisabled(String provider) {}
}
