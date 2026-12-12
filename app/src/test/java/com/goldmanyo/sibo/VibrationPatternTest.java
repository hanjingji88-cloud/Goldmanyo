package com.goldmanyo.sibo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 진동만 모드의 파형·시간 범위·표기를 확인한다.
 */
public class VibrationPatternTest {

    private static long sum(long[] values) {
        long total = 0L;
        for (long v : values) {
            total += v;
        }
        return total;
    }

    @Test
    public void waveformLastsExactlyTheGivenSeconds() {
        assertEquals(1000L, sum(VibrationPattern.waveform(1)));
        assertEquals(3000L, sum(VibrationPattern.waveform(3)));
        assertEquals(60000L, sum(VibrationPattern.waveform(60)));
        assertEquals(300000L, sum(VibrationPattern.waveform(300)));
    }

    @Test
    public void waveformStructure() {
        long[] w = VibrationPattern.waveform(3);
        // 첫 값(기다림 0) + 펄스마다 울림/쉼 한 쌍
        assertEquals(1 + 3 * 2, w.length);
        assertEquals(0L, w[0]);
        assertEquals(VibrationPattern.PULSE_ON_MS, w[1]);
        assertEquals(VibrationPattern.PULSE_OFF_MS, w[2]);
        assertEquals(3, VibrationPattern.pulseCount(3));
        assertEquals(0, VibrationPattern.pulseCount(0));
        assertEquals(0, VibrationPattern.pulseCount(-4));
    }

    @Test
    public void emptyForNoSeconds() {
        long[] w = VibrationPattern.waveform(0);
        assertEquals(1, w.length);
        assertEquals(0L, w[0]);
        assertEquals(0L, VibrationPattern.durationMs(0));
        assertEquals(5000L, VibrationPattern.durationMs(5));
    }

    @Test
    public void secondsText() {
        assertEquals("0초", VibrationPattern.text(0));
        assertEquals("3초", VibrationPattern.text(3));
        assertEquals("59초", VibrationPattern.text(59));
        assertEquals("1분", VibrationPattern.text(60));
        assertEquals("1분 30초", VibrationPattern.text(90));
        assertEquals("5분", VibrationPattern.text(300));
    }

    @Test
    public void siboVibrateRange() {
        assertEquals(3, SiboVibrate.DEFAULT_SECONDS);
        assertTrue(SiboVibrate.isValid(1));
        assertTrue(SiboVibrate.isValid(60));
        assertFalse(SiboVibrate.isValid(0));
        assertFalse(SiboVibrate.isValid(61));
        assertFalse(SiboVibrate.isValid(-1));
        assertEquals(1, SiboVibrate.clamp(0));
        assertEquals(1, SiboVibrate.clamp(-30));
        assertEquals(60, SiboVibrate.clamp(61));
        assertEquals(60, SiboVibrate.clamp(999));
        assertEquals(7, SiboVibrate.clamp(7));
    }

    @Test
    public void siboVibrateText() {
        assertEquals("1초", SiboVibrate.text(1));
        assertEquals("3초", SiboVibrate.text(3));
        assertEquals("1분", SiboVibrate.text(60));
        // 범위를 벗어난 값도 1~60 안으로 당겨 표기한다.
        assertEquals("1분", SiboVibrate.text(120));
    }
}
