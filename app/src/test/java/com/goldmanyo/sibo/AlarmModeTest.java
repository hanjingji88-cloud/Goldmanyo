package com.goldmanyo.sibo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 지정 알람의 소리 방식에 '진동만'이 더해지면서
 * 기존 방식(비프음+음성·음성만·비프음만)이 그대로 남는지 확인한다.
 */
public class AlarmModeTest {

    @Test
    public void modeValuesStayCompatible() {
        // 저장된 알람의 mode 숫자가 바뀌면 예전 알람이 다른 방식으로 울린다.
        assertEquals(0, AlarmItem.SOUND_BOTH);
        assertEquals(1, AlarmItem.SOUND_VOICE);
        assertEquals(2, AlarmItem.SOUND_TONE);
        assertEquals(3, AlarmItem.SOUND_VIBRATE);
    }

    @Test
    public void soundNames() {
        assertEquals("비프음+음성", AlarmItem.soundText(AlarmItem.SOUND_BOTH));
        assertEquals("음성만", AlarmItem.soundText(AlarmItem.SOUND_VOICE));
        assertEquals("비프음만", AlarmItem.soundText(AlarmItem.SOUND_TONE));
        assertEquals("진동만", AlarmItem.soundText(AlarmItem.SOUND_VIBRATE));
        // 모르는 값은 예전처럼 기본 방식으로 본다.
        assertEquals("비프음+음성", AlarmItem.soundText(99));
    }

    @Test
    public void vibrateOnlySummaryAndFlag() {
        AlarmItem item = new AlarmItem();
        item.hour = 6;
        item.minute = 30;
        item.repeatType = AlarmTimeCalc.R_DAILY;
        item.durationSec = 15;
        item.mode = AlarmItem.SOUND_VIBRATE;

        assertEquals("매일 · 15초 · 진동만", item.summary());
        assertTrue(item.isVibrateOnly());
        assertTrue(item.copy().isVibrateOnly());

        item.mode = AlarmItem.SOUND_TONE;
        assertFalse(item.isVibrateOnly());
        assertEquals("매일 · 15초 · 비프음만", item.summary());
    }

    @Test
    public void vibrateOnlyUsesFullAlarmDuration() {
        // 지정 알람은 울리는 시간(1~300초)을 그대로 진동 시간으로 쓴다.
        AlarmItem item = new AlarmItem();
        item.durationSec = 300;
        item.mode = AlarmItem.SOUND_VIBRATE;
        assertEquals(300000L, VibrationPattern.durationMs(item.durationSec));
        assertEquals(300, VibrationPattern.pulseCount(item.durationSec));
    }
}
