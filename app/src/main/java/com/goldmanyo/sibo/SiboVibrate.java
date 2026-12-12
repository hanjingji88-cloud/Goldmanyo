package com.goldmanyo.sibo;

/**
 * 시보를 진동으로만 알릴 때의 진동 울림 시간(초) 범위와 표기. 1초 ~ 60초, 기본 3초.
 * 안드로이드에 기대지 않는 순수 계산만 담아 단위 테스트로 검증한다.
 */
public final class SiboVibrate {

    public static final int MIN_SECONDS = 1;
    public static final int MAX_SECONDS = 60;
    public static final int DEFAULT_SECONDS = 3;

    private SiboVibrate() {
    }

    public static boolean isValid(int seconds) {
        return seconds >= MIN_SECONDS && seconds <= MAX_SECONDS;
    }

    /** 범위를 벗어난 값을 1~60 안으로 당긴다. */
    public static int clamp(int seconds) {
        if (seconds < MIN_SECONDS) {
            return MIN_SECONDS;
        }
        if (seconds > MAX_SECONDS) {
            return MAX_SECONDS;
        }
        return seconds;
    }

    /** "3초" / "1분" / "1분 30초" */
    public static String text(int seconds) {
        return VibrationPattern.text(clamp(seconds));
    }
}
