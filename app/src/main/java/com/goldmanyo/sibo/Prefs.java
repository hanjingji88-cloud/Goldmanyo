package com.goldmanyo.sibo;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 앱 설정값을 한곳에서 읽고 쓴다.
 */
public final class Prefs {

    private static final String FILE = "goldmanyo_sibo";

    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_ON_HOUR = "on_hour";
    public static final String KEY_ON_HALF = "on_half";
    public static final String KEY_MODE = "mode";
    public static final String KEY_NIGHT = "night_enabled";
    public static final String KEY_NIGHT_START = "night_start";
    public static final String KEY_NIGHT_END = "night_end";
    public static final String KEY_LAST_SLOT = "last_slot";
    public static final String KEY_VIBRATE_SEC = "vibrate_sec";

    /** 시보음 + 음성 안내 */
    public static final int MODE_BOTH = 0;
    /** 음성 안내만 */
    public static final int MODE_VOICE = 1;
    /** 시보음만 */
    public static final int MODE_TONE = 2;
    /** 진동만 (소리·음성 없이 진동만) */
    public static final int MODE_VIBRATE = 3;

    public static final int DEFAULT_NIGHT_START = 23 * 60;
    public static final int DEFAULT_NIGHT_END = 7 * 60;

    private Prefs() {
    }

    public static SharedPreferences get(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public static boolean enabled(Context context) {
        return get(context).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean value) {
        get(context).edit().putBoolean(KEY_ENABLED, value).apply();
    }

    public static boolean onHour(Context context) {
        return get(context).getBoolean(KEY_ON_HOUR, true);
    }

    public static void setOnHour(Context context, boolean value) {
        get(context).edit().putBoolean(KEY_ON_HOUR, value).apply();
    }

    public static boolean onHalf(Context context) {
        return get(context).getBoolean(KEY_ON_HALF, true);
    }

    public static void setOnHalf(Context context, boolean value) {
        get(context).edit().putBoolean(KEY_ON_HALF, value).apply();
    }

    public static int mode(Context context) {
        return get(context).getInt(KEY_MODE, MODE_BOTH);
    }

    public static void setMode(Context context, int value) {
        get(context).edit().putInt(KEY_MODE, value).apply();
    }

    /** 진동만 모드에서 울리는 시간(초). 1~60초, 기본 3초. */
    public static int vibrateSeconds(Context context) {
        return SiboVibrate.clamp(get(context).getInt(KEY_VIBRATE_SEC, SiboVibrate.DEFAULT_SECONDS));
    }

    public static void setVibrateSeconds(Context context, int seconds) {
        get(context).edit().putInt(KEY_VIBRATE_SEC, SiboVibrate.clamp(seconds)).apply();
    }

    public static boolean nightEnabled(Context context) {
        return get(context).getBoolean(KEY_NIGHT, false);
    }

    public static void setNightEnabled(Context context, boolean value) {
        get(context).edit().putBoolean(KEY_NIGHT, value).apply();
    }

    public static int nightStart(Context context) {
        return get(context).getInt(KEY_NIGHT_START, DEFAULT_NIGHT_START);
    }

    public static void setNightStart(Context context, int minuteOfDay) {
        get(context).edit().putInt(KEY_NIGHT_START, minuteOfDay).apply();
    }

    public static int nightEnd(Context context) {
        return get(context).getInt(KEY_NIGHT_END, DEFAULT_NIGHT_END);
    }

    public static void setNightEnd(Context context, int minuteOfDay) {
        get(context).edit().putInt(KEY_NIGHT_END, minuteOfDay).apply();
    }

    public static long lastSlot(Context context) {
        return get(context).getLong(KEY_LAST_SLOT, 0L);
    }

    public static void setLastSlot(Context context, long slotMillis) {
        get(context).edit().putLong(KEY_LAST_SLOT, slotMillis).apply();
    }
}
