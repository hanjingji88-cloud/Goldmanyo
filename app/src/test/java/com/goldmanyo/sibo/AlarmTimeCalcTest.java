package com.goldmanyo.sibo;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 지정 알람의 다음 울림 시각 계산과 반복 요일 마스크를 검증한다.
 */
public class AlarmTimeCalcTest {

    private static final TimeZone SEOUL = TimeZone.getTimeZone("Asia/Seoul");

    private static long at(int year, int month1to12, int day, int hour, int minute) {
        Calendar c = Calendar.getInstance(SEOUL);
        c.clear();
        c.set(year, month1to12 - 1, day, hour, minute, 0);
        return c.getTimeInMillis();
    }

    private static Calendar cal(long millis) {
        Calendar c = Calendar.getInstance(SEOUL);
        c.setTimeInMillis(millis);
        return c;
    }

    @Test
    public void dailyLaterToday() {
        long now = at(2026, 11, 29, 6, 0);   // 일요일
        long next = AlarmTimeCalc.nextTrigger(now, 7, 30, AlarmTimeCalc.R_DAILY, 0, SEOUL);
        Calendar c = cal(next);
        assertEquals(29, c.get(Calendar.DAY_OF_MONTH));
        assertEquals(7, c.get(Calendar.HOUR_OF_DAY));
        assertEquals(30, c.get(Calendar.MINUTE));
        assertEquals(0, c.get(Calendar.SECOND));
        assertTrue(next > now);
    }

    @Test
    public void dailyAlreadyPassedRollsToTomorrow() {
        long now = at(2026, 11, 29, 9, 0);
        long next = AlarmTimeCalc.nextTrigger(now, 8, 0, AlarmTimeCalc.R_DAILY, 0, SEOUL);
        Calendar c = cal(next);
        assertEquals(30, c.get(Calendar.DAY_OF_MONTH));
        assertEquals(8, c.get(Calendar.HOUR_OF_DAY));
    }

    @Test
    public void exactSameMinuteMovesToNextDay() {
        long now = at(2026, 11, 29, 8, 0);
        long next = AlarmTimeCalc.nextTrigger(now, 8, 0, AlarmTimeCalc.R_DAILY, 0, SEOUL);
        assertEquals(30, cal(next).get(Calendar.DAY_OF_MONTH));
        assertTrue(next > now);
    }

    @Test
    public void oneTimeUsesNextOccurrence() {
        long now = at(2026, 11, 29, 6, 0);
        long next = AlarmTimeCalc.nextTrigger(now, 7, 0, AlarmTimeCalc.R_ONCE, 0, SEOUL);
        assertEquals(29, cal(next).get(Calendar.DAY_OF_MONTH));
    }

    @Test
    public void weekdaysSkipWeekend() {
        // 2026-11-28 은 토요일. 평일 알람은 월요일(11-30)로 넘어간다.
        long now = at(2026, 11, 28, 10, 0);
        long next = AlarmTimeCalc.nextTrigger(now, 9, 0, AlarmTimeCalc.R_WEEKDAYS, 0, SEOUL);
        Calendar c = cal(next);
        assertEquals(Calendar.MONDAY, c.get(Calendar.DAY_OF_WEEK));
        assertEquals(30, c.get(Calendar.DAY_OF_MONTH));
    }

    @Test
    public void weekendFromFriday() {
        // 2026-11-27 은 금요일 13시. 주말 알람은 토요일 8시.
        long now = at(2026, 11, 27, 13, 0);
        long next = AlarmTimeCalc.nextTrigger(now, 8, 0, AlarmTimeCalc.R_WEEKEND, 0, SEOUL);
        Calendar c = cal(next);
        assertEquals(Calendar.SATURDAY, c.get(Calendar.DAY_OF_WEEK));
        assertEquals(28, c.get(Calendar.DAY_OF_MONTH));
    }

    @Test
    public void customDays() {
        int mask = AlarmTimeCalc.MASK_WEEKDAYS;
        assertTrue(AlarmTimeCalc.occursOn(Calendar.MONDAY, mask));
        assertTrue(AlarmTimeCalc.occursOn(Calendar.FRIDAY, mask));
        assertFalse(AlarmTimeCalc.occursOn(Calendar.SATURDAY, mask));
        assertFalse(AlarmTimeCalc.occursOn(Calendar.SUNDAY, mask));
    }

    @Test
    public void customMaskOnlySelectedDays() {
        // 월·수·금 08:00, 2026-11-29 09:00(일) 기준 -> 월요일 11-30.
        int mask = AlarmTimeCalc.dayBit(Calendar.MONDAY)
                | AlarmTimeCalc.dayBit(Calendar.WEDNESDAY)
                | AlarmTimeCalc.dayBit(Calendar.FRIDAY);
        long now = at(2026, 11, 29, 9, 0);
        long next = AlarmTimeCalc.nextTrigger(now, 8, 0, AlarmTimeCalc.R_CUSTOM, mask, SEOUL);
        Calendar c = cal(next);
        assertEquals(Calendar.MONDAY, c.get(Calendar.DAY_OF_WEEK));
        assertEquals(30, c.get(Calendar.DAY_OF_MONTH));

        // 화요일 07:00 기준이면 수요일로.
        long next2 = AlarmTimeCalc.nextTrigger(at(2026, 12, 1, 7, 0), 8, 0,
                AlarmTimeCalc.R_CUSTOM, mask, SEOUL);
        Calendar c2 = cal(next2);
        assertEquals(Calendar.WEDNESDAY, c2.get(Calendar.DAY_OF_WEEK));
        assertEquals(2, c2.get(Calendar.DAY_OF_MONTH));
    }

    @Test
    public void emptyMaskReturnsMinusOne() {
        long next = AlarmTimeCalc.nextTriggerForMask(at(2026, 11, 29, 9, 0), 7, 0,
                AlarmTimeCalc.MASK_NONE, SEOUL);
        assertEquals(-1L, next);
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidHourRejected() {
        AlarmTimeCalc.nextTrigger(at(2026, 11, 29, 9, 0), 24, 0, AlarmTimeCalc.R_DAILY, 0, SEOUL);
    }

    @Test(expected = IllegalArgumentException.class)
    public void invalidMinuteRejected() {
        AlarmTimeCalc.nextTrigger(at(2026, 11, 29, 9, 0), 7, 60, AlarmTimeCalc.R_DAILY, 0, SEOUL);
    }

    @Test
    public void repeatTexts() {
        assertEquals("한 번만", AlarmTimeCalc.repeatText(AlarmTimeCalc.R_ONCE, 0));
        assertEquals("매일", AlarmTimeCalc.repeatText(AlarmTimeCalc.R_DAILY, 0));
        assertEquals("평일(월~금)", AlarmTimeCalc.repeatText(AlarmTimeCalc.R_WEEKDAYS, 0));
        assertEquals("주말(토·일)", AlarmTimeCalc.repeatText(AlarmTimeCalc.R_WEEKEND, 0));
        assertEquals("월·수·금", AlarmTimeCalc.repeatText(AlarmTimeCalc.R_CUSTOM,
                AlarmTimeCalc.dayBit(Calendar.MONDAY)
                        | AlarmTimeCalc.dayBit(Calendar.WEDNESDAY)
                        | AlarmTimeCalc.dayBit(Calendar.FRIDAY)));
    }

    @Test
    public void koreanTimeText() {
        assertEquals("오전 12시 정각", AlarmTimeCalc.timeText(0, 0));
        assertEquals("오후 3시 30분", AlarmTimeCalc.timeText(15, 30));
        assertEquals("오후 12시 5분", AlarmTimeCalc.timeText(12, 5));
        assertEquals("오전 7시 정각", AlarmTimeCalc.timeText(7, 0));
        assertEquals("설정하신 오후 3시 30분 알람입니다.", AlarmTimeCalc.defaultAnnounce(15, 30));
    }
}
