package com.goldmanyo.sibo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
import android.util.Log;

/**
 * 지정 알람 시각이 되면 서비스를 깨워 울리고, 다음 회차를 예약한다.
 * 알림의 "끄기" 버튼 신호도 여기서 받는다.
 */
public class CustomAlarmReceiver extends BroadcastReceiver {

    private static final String TAG = "CustomAlarmReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();

        if (CustomAlarmScheduler.ACTION_STOP.equals(action)
                || CustomAlarmService.ACTION_STOP.equals(action)) {
            stopRinging(context);
            return;
        }

        if (!CustomAlarmScheduler.ACTION_FIRE.equals(action)) {
            return;
        }

        int id = intent.getIntExtra(CustomAlarmScheduler.EXTRA_ID, -1);
        if (id <= 0) {
            return;
        }
        AlarmItem item = AlarmStore.find(context, id);
        if (item == null) {
            // 그 사이 지워진 알람.
            CustomAlarmScheduler.cancel(context, id);
            return;
        }
        if (!item.enabled) {
            CustomAlarmScheduler.cancel(context, id);
            return;
        }

        if (item.repeatType == AlarmTimeCalc.R_ONCE) {
            // 1회성 알람은 울린 뒤 자동으로 꺼진다.
            AlarmStore.setEnabled(context, id, false);
        } else {
            // 울리는 동안에도 다음 회차를 미리 잡아 둔다.
            CustomAlarmScheduler.schedule(context, item);
        }

        startAlarm(context, item);
    }

    private void stopRinging(Context context) {
        try {
            context.stopService(new Intent(context, CustomAlarmService.class));
        } catch (Throwable t) {
            Log.w(TAG, "stop failed", t);
        }
    }

    private void startAlarm(Context context, AlarmItem item) {
        Intent service = new Intent(context, CustomAlarmService.class);
        service.setAction(CustomAlarmService.ACTION_START);
        service.putExtra(CustomAlarmService.EXTRA_ID, item.id);
        service.putExtra(CustomAlarmService.EXTRA_TITLE, "지정 알람 · " + item.timeText());
        service.putExtra(CustomAlarmService.EXTRA_TEXT, item.announceText());
        service.putExtra(CustomAlarmService.EXTRA_MODE, item.mode);
        service.putExtra(CustomAlarmService.EXTRA_DURATION_MS, item.durationSec * 1000L);
        service.putExtra(CustomAlarmService.EXTRA_TEST, false);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(service);
            } else {
                context.startService(service);
            }
        } catch (Throwable t) {
            // 안드로이드 백그라운드 시작 제한에 걸린 경우: 한 번만이라도 직접 재생한다.
            Log.w(TAG, "foreground service start blocked; playing inline", t);
            playInline(context, item);
        }
    }

    private void playInline(final Context context, AlarmItem item) {
        final PendingResult pending = goAsync();
        final PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        final PowerManager.WakeLock lock;
        if (pm != null) {
            lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "goldmanyo:alarm-inline");
            lock.setReferenceCounted(false);
            try {
                lock.acquire((item.durationSec + 10L) * 1000L);
            } catch (Throwable ignored) {
            }
        } else {
            lock = null;
        }

        long ms = Math.min(item.durationSec * 1000L, 12000L);
        AlarmAnnouncer announcer = new AlarmAnnouncer(context);
        announcer.start(item.mode, item.announceText(), ms, new AlarmAnnouncer.Listener() {
            @Override
            public void onFinished() {
                try {
                    if (lock != null && lock.isHeld()) {
                        lock.release();
                    }
                } catch (Throwable ignored) {
                }
                pending.finish();
            }
        });
    }
}
