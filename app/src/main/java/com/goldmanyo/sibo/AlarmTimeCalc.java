package com.goldmanyo.sibo;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * 지정 알람의 다음 울림 시각과 한국어 표기를 계산한다.
 * 안드로이드에 기대지 않는 순수 계산만 담아 단위 테스트로 검증한다.
 *
 * 요일 마스크는 Calendar.DAY_OF_WEEK 기준으로 1(일)~7(토)을
 * 0~6번 비트에 대응시킨다. (일=0x01, 월=0x02, ... 토=0x40)
 */
public final class AlarmTimeCalc {

    /** 한 번만 */
    public static final int R_ONCE = 0;
    /** 매일 */
    public static final int R_DAILY = 1;
    /** 평일(월~금) */
    public static final int R_WEEKDAYS = 2;
    /** 주말(토·일) */
    public static final int R_WEEKEND = 3;
    /** 요일 직접 선택 */
    public static final int R_CUSTOM = 4;

    public static final int MASK_NONE = 0;
    /** 일~토 모두 */
    public static final int MASK_DAILY = 0x7F;
    /** 월~금 */
    public static final int MASK_WEEKDAYS = 0x3E;
    /** 토·일 */
    public static final int MASK_WEEKEND = 0x41;

    private static final String[] DAY_LABELS = {"일", "월", "화", "수", "목", "금", "토"};
    private static final int MAX_LOOKAHEAD_DAYS = 8;

    private AlarmTimeCalc() {
    }

    /** Calendar.DAY_OF_WEEK(1~7)을 마스크 비트(0~6)로 바꾼다. */
    public static int dayBit(int dayOfWeek) {
        if (dayOfWeek < Calendar.SUNDAY || dayOfWeek > Calendar.SATURDAY) {
            throw new IllegalArgumentException("dayOfWeek out of range: " + dayOfWeek);
        }
        return 1 << (dayOfWeek - 1);
    }

    /** 반복 종류와 직접 고른 요일에서 실제 요일 마스크를 만든다. (한 번만은 매일 마스크로 계산) */
    public static int maskOf(int repeatType, int customMask) {
        switch (repeatType) {
            case R_DAILY:
                return MASK_DAILY;
            case R_WEEKDAYS:
                return MASK_WEEKDAYS;
            case R_WEEKEND:
                return MASK_WEEKEND;
            case R_CUSTOM:
                return customMask & MASK_DAILY;
            case R_ONCE:
            default:
                return MASK_DAILY;
        }
    }

    /** 그 요일에 울리는 알람인지. */
    public static boolean occursOn(int dayOfWeek, int daysMask) {
        if (daysMask == MASK_NONE) {
            return false;
        }
        return (daysMask & dayBit(dayOfWeek)) != 0;
    }

    /**
     * now 이후로 가장 가까운 울림 시각(밀리초). 울릴 요일이 없으면 -1.
     * 시각이 정확히 now 이면 다음 날로 넘긴다.
     */
    public static long nextTrigger(long now, int hour, int minute, int repeatType, int customMask,
                                   TimeZone timeZone) {
        return nextTriggerForMask(now, hour, minute, maskOf(repeatType, customMask), timeZone);
    }

    /** 요일 마스크를 직접 주는 계산. 테스트와 내부 계산에서 쓴다. */
    public static long nextTriggerForMask(long now, int hour, int minute, int daysMask,
                                          TimeZone timeZone) {
        if (hour < 0 || hour > 23) {
            throw new IllegalArgumentException("hour out of range: " + hour);
        }
        if (minute < 0 || minute > 59) {
            throw new IllegalArgumentException("minute out of range: " + minute);
        }
        if (daysMask == MASK_NONE) {
            return -1L;
        }
        TimeZone tz = timeZone == null ? TimeZone.getDefault() : timeZone;
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(now);

        for (int i = 0; i < MAX_LOOKAHEAD_DAYS; i++) {
            c.set(Calendar.HOUR_OF_DAY, hour);
            c.set(Calendar.MINUTE, minute);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            long candidate = c.getTimeInMillis();
            if (candidate > now && occursOn(c.get(Calendar.DAY_OF_WEEK), daysMask)) {
                return candidate;
            }
            // 날짜를 넘길 때 시·분이 흔들리지 않도록 다시 세팅한다.
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
        return -1L;
    }

    /** "오후 3시 30분" / "오전 12시 정각" */
    public static String timeText(int hour, int minute) {
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            throw new IllegalArgumentException("time out of range: " + hour + ":" + minute);
        }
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

    /** 알람마다 멘트를 비워 두었을 때 읽어 줄 기본 문구. */
    public static String defaultAnnounce(int hour, int minute) {
        return "설정하신 " + timeText(hour, minute) + " 알람입니다.";
    }

    /** "한 번만" / "매일" / "평일(월~금)" / "주말(토·일)" / "월·수·금" */
    public static String repeatText(int repeatType, int customMask) {
        switch (repeatType) {
            case R_ONCE:
                return "한 번만";
            case R_DAILY:
                return "매일";
            case R_WEEKDAYS:
                return "평일(월~금)";
            case R_WEEKEND:
                return "주말(토·일)";
            case R_CUSTOM:
            default:
                String names = weekDayNames(customMask);
                return names.isEmpty() ? "요일 없음" : names;
        }
    }

    /** "일·월·수" 처럼 고른 요일 이름을 잇는다. 없으면 빈 문자열. */
    public static String weekDayNames(int customMask) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((customMask & (1 << i)) != 0) {
                if (sb.length() > 0) {
                    sb.append("·");
                }
                sb.append(DAY_LABELS[i]);
            }
        }
        return sb.toString();
    }
}
