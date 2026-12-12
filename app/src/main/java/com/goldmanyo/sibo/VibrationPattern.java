package com.goldmanyo.sibo;

/**
 * 진동만 모드에서 쓰는 진동 파형을 만든다. 안드로이드에 기대지 않는 순수 계산이다.
 *
 * 짧게 울리고 잠시 쉬는 펄스를 1초에 한 번씩 내서, 정한 초 동안만 진동하게 한다.
 * 파형의 합이 정확히 seconds*1000ms 가 되므로 진동이 스스로 끝나고,
 * 기기가 파형을 끝까지 재생하지 못하는 경우를 대비해 호출하는 쪽에서 한 번 더 끈다.
 */
public final class VibrationPattern {

    /** 한 번 울리는 길이 */
    public static final long PULSE_ON_MS = 400L;
    /** 펄스 사이에 쉬는 길이 */
    public static final long PULSE_OFF_MS = 600L;
    /** 1초에 한 번 (울림 + 쉼) */
    public static final long CYCLE_MS = PULSE_ON_MS + PULSE_OFF_MS;

    private VibrationPattern() {
    }

    /** 그 초 동안 울릴 펄스 수. 1초에 한 번. */
    public static int pulseCount(int seconds) {
        return seconds <= 0 ? 0 : seconds;
    }

    /** 그 초가 밀리초로 얼마인지. */
    public static long durationMs(int seconds) {
        return seconds <= 0 ? 0L : seconds * 1000L;
    }

    /**
     * VibrationEffect.createWaveform 에 그대로 넣는 배열.
     * 첫 값은 기다리는 시간(0), 그 뒤로 울림/쉼을 번갈아 넣는다.
     * 합은 정확히 durationMs(seconds) 가 된다.
     */
    public static long[] waveform(int seconds) {
        int pulses = pulseCount(seconds);
        long[] out = new long[pulses * 2 + 1];
        out[0] = 0L;
        for (int i = 0; i < pulses; i++) {
            out[1 + i * 2] = PULSE_ON_MS;
            out[2 + i * 2] = PULSE_OFF_MS;
        }
        return out;
    }

    /** "3초" / "1분" / "1분 30초" */
    public static String text(int seconds) {
        int s = Math.max(0, seconds);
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
