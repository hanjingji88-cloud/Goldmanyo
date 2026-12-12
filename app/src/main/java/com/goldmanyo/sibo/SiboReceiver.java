package com.goldmanyo.sibo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
import android.util.Log;

/**
 * 알람 시각이 되면 서비스를 깨워 시보를 울리고, 다음 시보를 다시 예약한다.
 * 재부팅·시간 변경 시에도 예약을 다시 잡는다.
 */
public class SiboReceiver extends BroadcastReceiver {

    private static final String TAG = "SiboReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();

        if (AlarmScheduler.ACTION_SIBO.equals(action)) {
            // 지금 울리는 것과 별개로 다음 시보를 먼저 예약해 둔다.
            AlarmScheduler.schedule(context);

            long now = System.currentTimeMillis();
            long lastSlot = Prefs.lastSlot(context);
            if (lastSlot > 0L && Math.abs(now - lastSlot) < 60000L) {
                Log.i(TAG, "duplicate sibo ignored");
                return;
            }
            Prefs.setLastSlot(context, now);
            announce(context, now);
            return;
        }

        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            AlarmScheduler.schedule(context);
            CustomAlarmScheduler.rescheduleAll(context);
        }
    }

    private void announce(Context context, long at) {
        Intent service = new Intent(context, SiboService.class);
        service.setAction(SiboService.ACTION_ANNOUNCE);
        service.putExtra(SiboService.EXTRA_AT, at);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(service);
            } else {
                context.startService(service);
            }
        } catch (Throwable t) {
            // 안드로이드 12+ 백그라운드 서비스 시작 제한에 걸린 경우:
            // 리시버 안에서 직접 재생한다.
            Log.w(TAG, "foreground service start blocked; playing inline", t);
            announceInline(context, at);
        }
    }

    private void announceInline(final Context context, long at) {
        final PendingResult pending = goAsync();
        final PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        final PowerManager.WakeLock lock;
        if (pm != null) {
            lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "goldmanyo:sibo-inline");
            lock.setReferenceCounted(false);
            try {
                long holdMs = Math.max(20000L,
                        VibrationPattern.durationMs(Prefs.vibrateSeconds(context)) + 15000L);
                lock.acquire(holdMs);
            } catch (Throwable ignored) {
            }
        } else {
            lock = null;
        }

        final Announcer announcer = new Announcer(context);
        // 방송 리시버에서 직접 울리는 대체 경로는 10초 안에 끝내야 ANR 이 나지 않는다.
        int inlineVibrateSec = Math.min(Prefs.vibrateSeconds(context), 10);
        announcer.announce(Prefs.mode(context), SiboTime.speakText(at),
                inlineVibrateSec, new Announcer.Listener() {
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
