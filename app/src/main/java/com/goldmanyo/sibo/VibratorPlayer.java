package com.goldmanyo.sibo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

/**
 * 정한 초 동안만 진동을 울리고 스스로 멈춘다.
 * 펄스 파형이 끝나면 기기 스스로 멈추고, 혹시 남아 있으면 한 번 더 끈다.
 * 소리는 전혀 내지 않는다.
 */
public final class VibratorPlayer {

    private static final String TAG = "SiboVibrator";
    /** 파형이 끝난 뒤 한 번 더 끄기까지의 여유. */
    private static final long SAFETY_MS = 250L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private Vibrator vibrator;
    private Runnable onDone;
    private int generation;

    /**
     * seconds 초 동안 진동한다. 다 울리면 메인 스레드에서 onDone 을 한 번 부른다.
     * onDone 은 null 이어도 된다.
     */
    public void start(Context context, int seconds, final Runnable onDone) {
        stop();
        final int s = Math.max(1, seconds);
        this.onDone = onDone;
        final int myGeneration = ++generation;

        try {
            vibrator = (Vibrator) context.getApplicationContext()
                    .getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                vibrator.vibrate(VibrationEffect.createWaveform(VibrationPattern.waveform(s), -1));
            } else {
                Log.w(TAG, "no vibrator on this device");
            }
        } catch (Throwable t) {
            Log.w(TAG, "vibrate failed", t);
            vibrator = null;
        }

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (myGeneration == generation) {
                    complete();
                }
            }
        }, VibrationPattern.durationMs(s) + SAFETY_MS);
    }

    /** 지금 울리는 진동을 바로 끈다. 끝났다는 알림은 보내지 않는다. */
    public void stop() {
        generation++;
        handler.removeCallbacksAndMessages(null);
        onDone = null;
        cancelVibrator();
    }

    private void complete() {
        handler.removeCallbacksAndMessages(null);
        cancelVibrator();
        Runnable cb = onDone;
        onDone = null;
        if (cb != null) {
            cb.run();
        }
    }

    private void cancelVibrator() {
        if (vibrator != null) {
            try {
                vibrator.cancel();
            } catch (Throwable ignored) {
            }
            vibrator = null;
        }
    }
}
