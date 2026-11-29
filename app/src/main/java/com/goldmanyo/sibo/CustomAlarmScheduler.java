package com.goldmanyo.sibo;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.util.List;
import java.util.TimeZone;

/**
 * 지정 알람 예약을 맡는다.
 * 라디오 시보(requestCode 1001/1002)와 겹치지 않도록 알람 id 기반의
 * 높은 번호대(10000/20000/30000+)를 쓴다.
 */
public final class CustomAlarmScheduler {

    public static final String ACTION_FIRE = "com.goldmanyo.sibo.action.CUSTOM_ALARM_FIRE";
    public static final String ACTION_STOP = "com.goldmanyo.sibo.action.CUSTOM_ALARM_STOP";
    public static final String EXTRA_ID = "alarm_id";

    private static final int REQ_FIRE_BASE = 10000;
    private static final int REQ_SHOW_BASE = 20000;
    private static final int REQ_STOP_BASE = 30000;

    private CustomAlarmScheduler() {
    }

    private static PendingIntent fireIntent(Context context, int id, boolean create) {
        Intent intent = new Intent(context, CustomAlarmReceiver.class);
        intent.setAction(ACTION_FIRE);
        intent.putExtra(EXTRA_ID, id);
        int flags = PendingIntent.FLAG_IMMUTABLE;
        flags |= create ? PendingIntent.FLAG_UPDATE_CURRENT : PendingIntent.FLAG_NO_CREATE;
        return PendingIntent.getBroadcast(context, REQ_FIRE_BASE + id, intent, flags);
    }

    /** 알람이 울릴 때 잠금화면에 보이는 알람 표시. 누르면 앱이 열린다. */
    private static PendingIntent showIntent(Context context, int id) {
        Intent open = new Intent(context, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open.putExtra(EXTRA_ID, id);
        return PendingIntent.getActivity(
                context,
                REQ_SHOW_BASE + id,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** 알림의 "끄기" 버튼이 보내는 신호. */
    public static PendingIntent stopIntent(Context context, int id) {
        Intent stop = new Intent(context, CustomAlarmReceiver.class);
        stop.setAction(ACTION_STOP);
        stop.putExtra(EXTRA_ID, id);
        return PendingIntent.getBroadcast(
                context,
                REQ_STOP_BASE + id,
                stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /**
     * 알람 하나를 다음 시각으로 예약하고 그 시각을 돌려준다.
     * 꺼져 있거나 울릴 요일이 없으면 예약을 지우고 -1.
     */
    public static long schedule(Context context, AlarmItem item) {
        if (item == null) {
            return -1L;
        }
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return -1L;
        }
        PendingIntent pi = fireIntent(context, item.id, true);
        if (!item.enabled) {
            am.cancel(pi);
            return -1L;
        }
        long next = AlarmTimeCalc.nextTrigger(
                System.currentTimeMillis(),
                item.hour,
                item.minute,
                item.repeatType,
                item.daysMask,
                TimeZone.getDefault());
        if (next <= 0L) {
            am.cancel(pi);
            return -1L;
        }
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(next, showIntent(context, item.id)), pi);
        } catch (SecurityException e) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi);
            } catch (Throwable ignored) {
                return -1L;
            }
        } catch (Throwable t) {
            return -1L;
        }
        return next;
    }

    public static void cancel(Context context, int id) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return;
        }
        PendingIntent pi = fireIntent(context, id, false);
        if (pi != null) {
            am.cancel(pi);
            pi.cancel();
        }
    }

    /** 켜 둔 알람을 전부 다시 예약하고, 꺼진 알람의 예약은 지운다. */
    public static void rescheduleAll(Context context) {
        List<AlarmItem> items = AlarmStore.all(context);
        for (AlarmItem item : items) {
            if (item.enabled) {
                schedule(context, item);
            } else {
                cancel(context, item.id);
            }
        }
    }
}
