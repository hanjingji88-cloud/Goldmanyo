package com.goldmanyo.sibo;

import android.content.Context;

import java.util.Calendar;

/**
 * 다음 시보 시각 계산과 한국어 시각 문구를 담당한다.
 */
public final class SiboTime {

    private SiboTime() {
    }

    /** 해당 시각이 야간 무음 구간에 들어가는지. start == end 이면 무음 없음. */
    public static boolean isQuiet(long timeMillis, boolean nightEnabled, int startMin, int endMin) {
        if (!nightEnabled) {
            return false;
        }
        if (startMin == endMin) {
            return false;
        }
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(timeMillis);
        int minutes = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        if (startMin < endMin) {
            return minutes >= startMin && minutes < endMin;
        }
        // 자정을 넘어가는 구간 (예: 23:00 ~ 07:00)
        return minutes >= startMin || minutes < endMin;
    }

    /**
     * 지금부터 가장 가까운 시보 시각(밀리초). 켜져 있지 않거나 울릴 시각이 없으면 -1.
     */
    public static long nextTrigger(Context context) {
        if (!Prefs.enabled(context)) {
            return -1L;
        }
        boolean onHour = Prefs.onHour(context);
        boolean onHalf = Prefs.onHalf(context);
        if (!onHour && !onHalf) {
            return -1L;
        }
        boolean night = Prefs.nightEnabled(context);
        int start = Prefs.nightStart(context);
        int end = Prefs.nightEnd(context);

        long now = System.currentTimeMillis();
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        int minute = c.get(Calendar.MINUTE);
        if (minute < 30) {
            c.set(Calendar.MINUTE, 30);
        } else {
            c.set(Calendar.MINUTE, 0);
            c.add(Calendar.HOUR_OF_DAY, 1);
        }

        for (int i = 0; i < 96; i++) {
            long candidate = c.getTimeInMillis();
            int m = c.get(Calendar.MINUTE);
            boolean wanted = (m == 0 && onHour) || (m == 30 && onHalf);
            if (wanted && candidate > now + 400L && !isQuiet(candidate, night, start, end)) {
                return candidate;
            }
            c.add(Calendar.MINUTE, 30);
        }
        return -1L;
    }

    /** "오후 3시 정각" / "오후 3시 30분" */
    public static String clockText(long timeMillis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(timeMillis);
        int hour = c.get(Calendar.HOUR_OF_DAY);
        int minute = c.get(Calendar.MINUTE);
        String ampm = hour < 12 ? "오전" : "오후";
        int hour12 = hour % 12;
        if (hour12 == 0) {
            hour12 = 12;
        }
        if (minute == 0) {
            return ampm + " " + hour12 + "시 정각";
        }
        return ampm + " " + hour12 + "시 " + minute + "분";
    }

    /** 음성으로 읽을 문장 */
    public static String speakText(long timeMillis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(timeMillis);
        int hour = c.get(Calendar.HOUR_OF_DAY);
        int minute = c.get(Calendar.MINUTE);
        String ampm = hour < 12 ? "오전" : "오후";
        int hour12 = hour % 12;
        if (hour12 == 0) {
            hour12 = 12;
        }
        if (minute == 0) {
            return "지금은 " + ampm + " " + hour12 + "시 정각입니다.";
        }
        return "지금은 " + ampm + " " + hour12 + "시 " + minute + "분입니다.";
    }

    /** "18분 후" / "1시간 5분 후" */
    public static String remainingText(long timeMillis) {
        long diff = timeMillis - System.currentTimeMillis();
        if (diff < 0) {
            diff = 0;
        }
        long minutes = (diff + 59999L) / 60000L;
        if (minutes < 1) {
            return "곧";
        }
        long h = minutes / 60;
        long m = minutes % 60;
        if (h > 0 && m > 0) {
            return h + "시간 " + m + "분 후";
        }
        if (h > 0) {
            return h + "시간 후";
        }
        return m + "분 후";
    }

    /** "23:00" 형식 */
    public static String hhmm(int minuteOfDay) {
        int h = (minuteOfDay / 60) % 24;
        int m = minuteOfDay % 60;
        return String.format(java.util.Locale.KOREA, "%02d:%02d", h, m);
    }
}
