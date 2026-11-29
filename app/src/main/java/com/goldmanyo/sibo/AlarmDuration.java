package com.goldmanyo.sibo;

/**
 * 지정 알람이 울리는 시간(초)의 범위와 표기를 담당한다. 1초 ~ 300초.
 */
public final class AlarmDuration {

    public static final int MIN_SECONDS = 1;
    public static final int MAX_SECONDS = 300;
    public static final int DEFAULT_SECONDS = 10;

    private AlarmDuration() {
    }

    public static boolean isValid(int seconds) {
        return seconds >= MIN_SECONDS && seconds <= MAX_SECONDS;
    }

    /** 범위를 벗어난 값을 1~300 안으로 당긴다. */
    public static int clamp(int seconds) {
        if (seconds < MIN_SECONDS) {
            return MIN_SECONDS;
        }
        if (seconds > MAX_SECONDS) {
            return MAX_SECONDS;
        }
        return seconds;
    }

    /** "45초" / "2분" / "2분 30초" */
    public static String text(int seconds) {
        int s = clamp(seconds);
        if (s < 60) {
            return s + "초";
        }
        int m = s / 60;
        int rest = s % 60;
        if (rest == 0) {
            return m + "분";
        }
        return m + "분 " + rest + "초";
    }
}
