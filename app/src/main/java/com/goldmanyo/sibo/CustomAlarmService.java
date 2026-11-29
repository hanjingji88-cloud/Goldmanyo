package com.goldmanyo.sibo;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

/**
 * 지정 알람을 실제로 울리는 포그라운드 서비스.
 * 지속 시간이 끝나거나 사용자가 "끄기"를 누르면 스스로 멈춘다.
 */
public class CustomAlarmService extends Service {

    public static final String ACTION_START = "com.goldmanyo.sibo.action.START_CUSTOM_ALARM";
    public static final String ACTION_STOP = "com.goldmanyo.sibo.action.STOP_CUSTOM_ALARM";

    public static final String EXTRA_ID = "alarm_id";
    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_TEXT = "text";
    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_DURATION_MS = "duration_ms";
    public static final String EXTRA_TEST = "test";

    private static final String TAG = "CustomAlarmService";

    /** 앱 화면에서 "지금 울리는 중" 배너를 띄우기 위한 표시. */
    public static volatile boolean ringing;
    public static volatile int ringingId;
    public static volatile String ringingText = "";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private AlarmAnnouncer announcer;
    private PowerManager.WakeLock wakeLock;
    private boolean started;
    private boolean destroyed;

    private final Runnable hardStop = new Runnable() {
        @Override
        public void run() {
            stopSoon();
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            // startForegroundService 로 들어온 경우에도 5초 규칙을 지키도록 알림을 먼저 올린다.
            startForeground(
                    CustomAlarmNotification.NOTIFICATION_ID,
                    CustomAlarmNotification.build(this, 0, "지정 알람", "알람을 끕니다."));
            stopSoon();
            return START_NOT_STICKY;
        }

        int id = intent == null ? 0 : intent.getIntExtra(EXTRA_ID, 0);
        String title = intent == null ? null : intent.getStringExtra(EXTRA_TITLE);
        String text = intent == null ? null : intent.getStringExtra(EXTRA_TEXT);
        int mode = intent == null ? AlarmItem.SOUND_BOTH : intent.getIntExtra(EXTRA_MODE, AlarmItem.SOUND_BOTH);
        long durationMs = intent == null ? AlarmDuration.DEFAULT_SECONDS * 1000L
                : intent.getLongExtra(EXTRA_DURATION_MS, AlarmDuration.DEFAULT_SECONDS * 1000L);
        boolean test = intent != null && intent.getBooleanExtra(EXTRA_TEST, false);

        if (title == null || title.isEmpty()) {
            title = test ? "지정 알람 테스트" : "지정 알람";
        }
        if (text == null || text.isEmpty()) {
            text = "알람이 울리고 있습니다.";
        }

        // 5초 안에 startForeground 를 호출해야 한다.
        startForeground(
                CustomAlarmNotification.NOTIFICATION_ID,
                CustomAlarmNotification.build(this, id, title, text + " (" + AlarmDuration.text((int) (durationMs / 1000L)) + ")"));
        CustomAlarmNotification.ensureChannel(this);

        if (started) {
            return START_NOT_STICKY;
        }
        started = true;
        ringing = true;
        ringingId = id;
        ringingText = text;

        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "goldmanyo:alarm");
            wakeLock.setReferenceCounted(false);
            try {
                wakeLock.acquire(durationMs + 30000L);
            } catch (Throwable t) {
                Log.w(TAG, "wakelock failed", t);
            }
        }

        announcer = new AlarmAnnouncer(this);
        announcer.start(mode, text, durationMs, new AlarmAnnouncer.Listener() {
            @Override
            public void onFinished() {
                stopSoon();
            }
        });
        handler.postDelayed(hardStop, durationMs + 1000L);
        return START_NOT_STICKY;
    }

    private void stopSoon() {
        if (destroyed) {
            return;
        }
        ringing = false;
        handler.removeCallbacksAndMessages(null);
        if (announcer != null) {
            announcer.finish();
            announcer = null;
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
        ringing = false;
        handler.removeCallbacksAndMessages(null);
        if (announcer != null) {
            announcer.finish();
            announcer = null;
        }
        releaseWakeLock();
        super.onDestroy();
    }
}
