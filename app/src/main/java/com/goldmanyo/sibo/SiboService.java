package com.goldmanyo.sibo;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

/**
 * 시보음과 음성 안내를 실제로 내보내는 포그라운드 서비스.
 * 화면이 꺼져 있어도 재생이 끊기지 않도록 짧게 깨어 있는다.
 */
public class SiboService extends Service {

    public static final String ACTION_ANNOUNCE = "com.goldmanyo.sibo.action.ANNOUNCE";
    public static final String EXTRA_AT = "at";

    private static final String TAG = "SiboService";

    private Announcer announcer;
    private PowerManager.WakeLock wakeLock;
    private boolean started;
    private boolean destroyed;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        long at = System.currentTimeMillis();
        if (intent != null && intent.hasExtra(EXTRA_AT)) {
            at = intent.getLongExtra(EXTRA_AT, at);
        }
        String text = SiboTime.speakText(at);

        // 5초 안에 startForeground 를 호출해야 한다.
        startForeground(
                SiboNotification.NOTIFICATION_ID,
                SiboNotification.build(this, "골드만요 시보", text));

        if (started) {
            return START_NOT_STICKY;
        }
        started = true;

        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "goldmanyo:sibo");
            wakeLock.setReferenceCounted(false);
            try {
                // 진동만 모드는 정한 초(최대 60초) 동안 계속 깨어 있어야 한다.
                long holdMs = Math.max(30000L,
                        VibrationPattern.durationMs(Prefs.vibrateSeconds(this)) + 15000L);
                wakeLock.acquire(holdMs);
            } catch (Throwable t) {
                Log.w(TAG, "wakelock failed", t);
            }
        }

        announcer = new Announcer(this);
        announcer.announce(Prefs.mode(this), text, Prefs.vibrateSeconds(this), new Announcer.Listener() {
            @Override
            public void onFinished() {
                stopSoon();
            }
        });
        return START_NOT_STICKY;
    }

    private void stopSoon() {
        if (destroyed) {
            return;
        }
        releaseWakeLock();
        stopForeground(true);
        stopSelf();
    }

    private void releaseWakeLock() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        } catch (Throwable ignored) {
        }
        wakeLock = null;
    }

    @Override
    public void onDestroy() {
        destroyed = true;
        if (announcer != null) {
            announcer.finish();
            announcer = null;
        }
        releaseWakeLock();
        super.onDestroy();
    }
}
