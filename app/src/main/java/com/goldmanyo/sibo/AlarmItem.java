package com.goldmanyo.sibo;

/**
 * 사용자가 추가한 지정 알람 한 건. 안드로이드에 기대지 않는 값 객체다.
 * 소리 방식 값은 Prefs.MODE_VOICE / MODE_BOTH / MODE_TONE 과 같은 숫자를 쓴다.
 */
public final class AlarmItem {

    public static final int SOUND_BOTH = 0;
    public static final int SOUND_VOICE = 1;
    public static final int SOUND_TONE = 2;
    /** 소리·음성 없이 진동만 */
    public static final int SOUND_VIBRATE = 3;

    public int id;
    public int hour;
    public int minute;
    public int repeatType = AlarmTimeCalc.R_ONCE;
    /** repeatType 이 R_CUSTOM 일 때 고른 요일 마스크. */
    public int daysMask = AlarmTimeCalc.MASK_NONE;
    public int durationSec = AlarmDuration.DEFAULT_SECONDS;
    /** 사용자가 입력한 TTS 멘트. 비어 있으면 기본 멘트를 쓴다. */
    public String text = "";
    public int mode = SOUND_BOTH;
    public boolean enabled = true;

    public AlarmItem() {
    }

    /** 실제 계산에 쓰는 요일 마스크. */
    public int mask() {
        return AlarmTimeCalc.maskOf(repeatType, daysMask);
    }

    /** "오후 3시 30분" */
    public String timeText() {
        return AlarmTimeCalc.timeText(hour, minute);
    }

    /** "매일 · 30초 · 비프음+음성" */
    public String summary() {
        return AlarmTimeCalc.repeatText(repeatType, daysMask)
                + " · " + AlarmDuration.text(durationSec)
                + " · " + soundText(mode);
    }

    /** 고른 방식이 소리 없이 진동만 내는지. 목록에서 눈에 띄게 보여 줄 때 쓴다. */
    public boolean isVibrateOnly() {
        return mode == SOUND_VIBRATE;
    }

    /** 목록에 보여 줄 알람 문구. 비어 있으면 기본 멘트. */
    public String announceText() {
        if (text == null || text.trim().isEmpty()) {
            return AlarmTimeCalc.defaultAnnounce(hour, minute);
        }
        return text.trim();
    }

    public static String soundText(int mode) {
        switch (mode) {
            case SOUND_VOICE:
                return "음성만";
            case SOUND_TONE:
                return "비프음만";
            case SOUND_VIBRATE:
                return "진동만";
            case SOUND_BOTH:
            default:
                return "비프음+음성";
        }
    }

    public AlarmItem copy() {
        AlarmItem out = new AlarmItem();
        out.id = id;
        out.hour = hour;
        out.minute = minute;
        out.repeatType = repeatType;
        out.daysMask = daysMask;
        out.durationSec = durationSec;
        out.text = text;
        out.mode = mode;
        out.enabled = enabled;
        return out;
    }
}
