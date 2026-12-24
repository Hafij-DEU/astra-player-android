package com.hafij.astraplayer;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Counts this device once a day, so the developer knows how many devices use the app. It sends the app's
 * name, its version, the system and a code. The code is a hash of the app, the month and the device's own
 * number: the same all month, also after a reinstall, and another one next month. The number itself never
 * leaves the device. No name, file or account is sent. The "Count this device" setting turns it off.
 */
public final class DeviceCount {
    public static final String SETTING = "Count this device";
    public static final String SETTING_HINT = "Once a day, tells the developer that one more device uses this app. It sends the version, "
            + "the system and a code that changes every month, no name and no files.";
    private static final String SERVER = "https://app-counter.hafijbd.workers.dev";
    private static final String APP = "reefora-player";
    /** A new device waits, so that it can be turned off before anything is sent. */
    private static final long FIRST_WAIT = 24 * 3600_000L;
    private static boolean running;

    private DeviceCount() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("device_count", Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context c) {
        return !prefs(c).getBoolean("off", false);
    }

    public static void setEnabled(Context c, boolean on) {
        prefs(c).edit().putBoolean("off", !on).apply();
    }

    /** Called when the app opens: counts in the background when this device was not counted today. */
    public static synchronized void start(Context context) {
        if (running) return;
        running = true;
        Context c = context.getApplicationContext();
        Thread t = new Thread(() -> {
            try {
                count(c);
            } catch (Exception e) {
                // offline: the next start tries again
            } finally {
                synchronized (DeviceCount.class) {
                    running = false;
                }
            }
        }, "device-count");
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    @SuppressLint("HardwareIds")
    private static void count(Context c) throws Exception {
        SharedPreferences p = prefs(c);
        if (p.getBoolean("off", false)) return;
        long now = System.currentTimeMillis();
        long since = p.getLong("since", 0);
        if (since == 0) {
            p.edit().putLong("since", now).apply();
            return;
        }
        if (now >= since && now - since < FIRST_WAIT) return;
        String day = day(now);
        if (day.equals(p.getString("day", ""))) return;
        String device = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ANDROID_ID);
        if (device == null || device.isEmpty()) return;
        String version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        send(SERVER, version, code(day, device));
        p.edit().putString("day", day).apply();
    }

    static String day(long time) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(time));
    }

    static String code(String day, String device) throws Exception {
        byte[] hash = MessageDigest.getInstance("SHA-256").digest((APP + "|" + day.substring(0, 7) + "|" + device).getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : hash) hex.append(String.format(Locale.ROOT, "%02x", b));
        return hex.toString();
    }

    static void send(String server, String version, String code) throws IOException {
        String body = "{\"app\":\"" + APP + "\",\"version\":\"" + version + "\",\"os\":\"android\",\"code\":\"" + code + "\"}";
        HttpURLConnection h = (HttpURLConnection) new URL(server + "/v1/count").openConnection();
        try {
            h.setRequestMethod("POST");
            h.setConnectTimeout(20_000);
            h.setReadTimeout(20_000);
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/json");
            try (OutputStream out = h.getOutputStream()) {
                out.write(body.getBytes(StandardCharsets.UTF_8));
            }
            if (h.getResponseCode() != 204) throw new IOException("the counter answered " + h.getResponseCode());
        } finally {
            h.disconnect();
        }
    }
}
