package com.goldmanyo.sibo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 지속 시간 1~300초 범위 검증과 표기를 확인한다.
 */
public class AlarmDurationTest {

    @Test
    public void rangeBoundaries() {
        assertTrue(AlarmDuration.isValid(1));
        assertTrue(AlarmDuration.isValid(300));
        assertTrue(AlarmDuration.isValid(10));
        assertFalse(AlarmDuration.isValid(0));
        assertFalse(AlarmDuration.isValid(-5));
        assertFalse(AlarmDuration.isValid(301));
    }

    @Test
    public void clampKeepsInsideRange() {
        assertEquals(1, AlarmDuration.clamp(0));
        assertEquals(1, AlarmDuration.clamp(-100));
        assertEquals(300, AlarmDuration.clamp(301));
        assertEquals(300, AlarmDuration.clamp(9999));
        assertEquals(45, AlarmDuration.clamp(45));
    }

    @Test
    public void textFormats() {
        assertEquals("1초", AlarmDuration.text(1));
        assertEquals("45초", AlarmDuration.text(45));
        assertEquals("1분", AlarmDuration.text(60));
        assertEquals("2분", AlarmDuration.text(120));
        assertEquals("2분 30초", AlarmDuration.text(150));
        assertEquals("5분", AlarmDuration.text(300));
    }

    @Test
    public void alarmSummary() {
        AlarmItem item = new AlarmItem();
        item.hour = 7;
        item.minute = 5;
        item.repeatType = AlarmTimeCalc.R_WEEKDAYS;
        item.durationSec = 30;
        item.mode = AlarmItem.SOUND_TONE;
        assertEquals("평일(월~금) · 30초 · 비프음만", item.summary());
        assertEquals("오전 7시 5분", item.timeText());
        assertEquals("설정하신 오전 7시 5분 알람입니다.", item.announceText());
    }
}
