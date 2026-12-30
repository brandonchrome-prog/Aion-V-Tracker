package com.aionv.planner;

import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

// Main-thread only. Keep just this session's last results for review while parked.
final class Probe {
    static final String[] LABEL = {"Battery", "Remaining range", "Odometer", "Speed", "Charge port"};
    static final String[] rows = new String[LABEL.length];
    static boolean active;
    static long started;
    static int generation;
    static final String PREFIX = "com.google.android.gms.permission.CAR_";
    static final String[] ACCESS = {PREFIX+"FUEL", PREFIX+"MILEAGE", PREFIX+"SPEED"};
    static final int[] GROUP = {0,0,1,2,0};

    static int begin() {
        started = System.currentTimeMillis();
        active = true;
        Arrays.fill(rows, "Waiting for car");
        return ++generation;
    }

    static String clock(long time) {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm:ss", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("America/Jamaica"));
        return f.format(new Date(time));
    }

    // AndroidX CarValue status codes. Never interpret a missing datum as a zero.
    static String format(int field, int status, Object value, long received) {
        if (status == 2) return "Unsupported";
        if (status == 3) return "Unavailable";
        if (status != 1) return "Unknown";
        if (value == null) return "Missing";
        String result;
        if (field == 4) {
            if (!(value instanceof Boolean)) return "Invalid";
            result = (Boolean)value ? "Plugged in" : "Unplugged";
        } else {
            if (!(value instanceof Number)) return "Invalid";
            double n = ((Number)value).doubleValue();
            if (!Double.isFinite(n) || n < 0 || (field == 0 && n > 100)) return "Invalid";
            if (field == 1) n /= 1000;
            if (field == 3) n *= 3.6;
            String unit = field == 0 ? "%" : field == 3 ? " km/h" : " km";
            result = String.format(Locale.US,"%.1f",n) + unit;
        }
        return result + (field == 0 ? " · confirmed " : " · received ") + clock(received);
    }
}
