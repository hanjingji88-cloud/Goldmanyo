package com.goldmanyo.sibo;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * AlarmManager 로 다음 시보 시각을 등록한다.
 * setAlarmClock 은 도즈(Doze) 상태에서도 정확히 울리고 잠금화면에 알람 표시가 남는다.
 */
public final class AlarmScheduler {

    public static final String ACTION_SIBO = "com.goldmanyo.sibo.action.SIBO_FIRE";

    private static final int REQUEST_CODE = 1001;

    private AlarmScheduler() {
    }

    /** 알람 아이콘을 눌렀을 때 앱 화면이 열리도록 하는 인텐트. */
    private static PendingIntent showIntent(Context context) {
        Intent open = new Intent(context, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(
                context,
                1002,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static PendingIntent pendingIntent(Context context) {
        Intent intent = new Intent(context, SiboReceiver.class);
        intent.setAction(ACTION_SIBO);
        return PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static boolean canScheduleExact(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            return am != null && am.canScheduleExactAlarms();
        }
        return true;
    }

    /**
     * 다음 시보를 등록하고 그 시각(밀리초)을 돌려준다. 등록할 시보가 없으면 -1.
     */
    public static long schedule(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) {
            return -1L;
        }
        PendingIntent pi = pendingIntent(context);
        long next = SiboTime.nextTrigger(context);
        if (next <= 0L) {
            am.cancel(pi);
            return -1L;
        }

        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(next, showIntent(context)), pi);
        } catch (SecurityException e) {
            // 정확한 알람 권한이 없으면 최대한 가까운 시각으로라도 등록한다.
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

    public static void cancel(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            am.cancel(pendingIntent(context));
        }
    }
}
