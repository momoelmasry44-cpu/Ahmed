package com.ahmed.iqama;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;

/** Offline astronomical prayer-time calculation. No Android classes, so it can be tested on its own. */
final class PrayerTimes {
    static final int FAJR = 0, DHUHR = 1, ASR = 2, MAGHRIB = 3, ISHA = 4;

    private PrayerTimes() {}

    /** Adhan times in epoch millis, rounded to the minute, indexed by the constants above. */
    static long[] compute(LocalDate date, double lat, double lng, String cc) {
        lat = Math.max(-60, Math.min(60, lat));
        double fajrAngle = 18, ishaAngle = 17;   // Muslim World League, the default
        int ishaMinutes = 0;                     // if > 0, Isha is fixed after Maghrib
        int[] adj = {0, 0, 0, 0, 0};
        switch (cc) {
            case "AE": fajrAngle = 18.2; ishaAngle = 18.2; adj = new int[]{0, 3, 0, 3, 0}; break;
            case "EG": fajrAngle = 19.5; ishaAngle = 17.5; break;
            case "SA": case "BH":
                fajrAngle = 18.5; ishaMinutes = isRamadan(date) ? 120 : 90; break;
            case "QA": ishaMinutes = 90; break;
            case "KW": ishaAngle = 17.5; break;
            case "OM": ishaAngle = 18; break;
            default: break;
        }

        double jd = date.toEpochDay() + 2440587.5 - lng / 360.0;
        double noon = noon(jd, 12, lng);
        double sunrise = angleTime(jd, 0.833, 6, lat, lng, true);
        double sunset = angleTime(jd, 0.833, 18, lat, lng, false);
        double night = 24 - (sunset - sunrise);

        double fajr = angleTime(jd, fajrAngle, 5, lat, lng, true);
        double fajrLimit = sunrise - night * fajrAngle / 60;
        if (Double.isNaN(fajr) || (Math.abs(lat) > 48 && fajr < fajrLimit)) fajr = fajrLimit;

        double isha;
        if (ishaMinutes > 0) {
            isha = sunset + ishaMinutes / 60.0;
        } else {
            isha = angleTime(jd, ishaAngle, 18, lat, lng, false);
            double ishaLimit = sunset + night * ishaAngle / 60;
            if (Double.isNaN(isha) || (Math.abs(lat) > 48 && isha > ishaLimit)) isha = ishaLimit;
        }

        double[] h = {fajr, noon, asr(jd, lat, lng), sunset, isha};
        long midnight = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        long[] out = new long[5];
        for (int i = 0; i < 5; i++) {
            out[i] = midnight + (Math.round(h[i] * 60) + adj[i]) * 60000L;
        }
        return out;
    }

    /** Rough country guess, used only when the phone cannot look the place up (no internet). */
    static String guessCountry(double lat, double lng) {
        if (lat > 22.6 && lat < 26.1 && lng > 51.5 && lng < 56.4) return "AE";
        if (lat > 22 && lat < 31.7 && lng > 24.7 && lng < 34.3) return "EG";
        return "";
    }

    private static boolean isRamadan(LocalDate d) {
        try {
            return HijrahDate.from(d).get(ChronoField.MONTH_OF_YEAR) == 9;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Returns {declination in degrees, equation of time in hours}. */
    private static double[] sun(double jd) {
        double d = jd - 2451545.0;
        double g = Math.toRadians(357.529 + 0.98560028 * d);
        double q = 280.459 + 0.98564736 * d;
        double l = Math.toRadians(q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g));
        double e = Math.toRadians(23.439 - 0.00000036 * d);
        double ra = Math.toDegrees(Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l))) / 15;
        double eqt = q / 15 - ra;
        eqt -= 24 * Math.round(eqt / 24);
        return new double[]{Math.toDegrees(Math.asin(Math.sin(e) * Math.sin(l))), eqt};
    }

    private static double noon(double jd, double guess, double lng) {
        return 12 - sun(jd + guess / 24)[1] - lng / 15;
    }

    /** Hour (UTC, may be negative) at which the sun is {@code angle} degrees below the horizon. */
    private static double angleTime(double jd, double angle, double guess, double lat, double lng, boolean before) {
        double t = guess;
        for (int i = 0; i < 3; i++) {
            double dec = Math.toRadians(sun(jd + t / 24)[0]);
            double phi = Math.toRadians(lat);
            double c = (-Math.sin(Math.toRadians(angle)) - Math.sin(dec) * Math.sin(phi))
                    / (Math.cos(dec) * Math.cos(phi));
            double ha = Math.toDegrees(Math.acos(c)) / 15;
            if (Double.isNaN(ha)) return Double.NaN;
            double n = noon(jd, t, lng);
            double r = before ? n - ha : n + ha;
            t = r + lng / 15;
            if (i == 2) return r;
        }
        return Double.NaN;
    }

    private static double asr(double jd, double lat, double lng) {
        double t = 15;
        double r = 0;
        for (int i = 0; i < 3; i++) {
            double dec = sun(jd + t / 24)[0];
            double alt = Math.toDegrees(Math.atan(1 / (1 + Math.tan(Math.toRadians(Math.abs(lat - dec))))));
            double d = Math.toRadians(dec), phi = Math.toRadians(lat);
            double c = (Math.sin(Math.toRadians(alt)) - Math.sin(d) * Math.sin(phi)) / (Math.cos(d) * Math.cos(phi));
            r = noon(jd, t, lng) + Math.toDegrees(Math.acos(c)) / 15;
            t = r + lng / 15;
        }
        return r;
    }
}
