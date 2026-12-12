package com.goldmanyo.sibo;

import android.content.Context;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import java.util.Locale;

/**
 * 지정 알람용 반복 안내. 정해진 시간(1~300초) 동안
 * 비프음과 TTS 멘트를 번갈아 내고, 시간이 다 되면 스스로 멈춘다.
 */
public final class AlarmAnnouncer {

    public interface Listener {
        void onFinished();
    }

    private static final String TAG = "AlarmAnnouncer";
    private static final long CYCLE_GAP_MS = 1200L;
    private static final int TTS_WAIT_RETRIES = 12;

    private final Context app;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextToSpeech tts;
    private ChimePlayer chime;
    private VibratorPlayer vibrator;
    private Listener listener;
    private String text;
    private int mode;
    private long durationMs;
    private long startAt;
    private int utteranceSeq;
    private int ttsWait;
    private boolean ttsReady;
    private boolean ttsFailed;
    private boolean speaking;
    private boolean finished;

    private final Runnable cycle = new Runnable() {
        @Override
        public void run() {
            playCycle();
        }
    };

    public AlarmAnnouncer(Context context) {
        this.app = context.getApplicationContext();
    }

    public void start(int mode, String text, long durationMs, Listener listener) {
        this.mode = mode;
        this.text = text;
        this.durationMs = Math.max(500L, durationMs);
        this.listener = listener;
        this.startAt = SystemClock.elapsedRealtime();
        this.finished = false;

        if (mode == AlarmItem.SOUND_VIBRATE) {
            // 소리·음성 없이 정한 울림 시간만큼만 진동하고 멈춘다.
            startVibrate();
            return;
        }
        if (mode != AlarmItem.SOUND_TONE) {
            initTts();
        }
        handler.post(cycle);
    }

    /** 지정 알람을 진동만으로 울린다. 시간이 다 되면 스스로 finish 된다. */
    private void startVibrate() {
        if (vibrator != null) {
            return;
        }
        int seconds = Math.max(1, (int) Math.round(durationMs / 1000.0));
        vibrator = new VibratorPlayer();
        vibrator.start(app, seconds, new Runnable() {
            @Override
            public void run() {
                finish();
            }
        });
    }

    public boolean isFinished() {
        return finished;
    }

    private void playCycle() {
        if (finished) {
            return;
        }
        if (elapsed() >= durationMs) {
            finish();
            return;
        }
        if (mode == AlarmItem.SOUND_TONE || mode == AlarmItem.SOUND_BOTH) {
            if (chime == null) {
                chime = new ChimePlayer();
            }
            chime.play(new ChimePlayer.Callback() {
                @Override
                public void onDone() {
                    if (finished) {
                        return;
                    }
                    if (mode == AlarmItem.SOUND_BOTH) {
                        speak();
                    } else {
                        scheduleNext();
                    }
                }
            });
            return;
        }
        speak();
    }

    private void speak() {
        if (finished) {
            return;
        }
        if (elapsed() >= durationMs) {
            finish();
            return;
        }
        if (ttsReady) {
            doSpeak();
            return;
        }
        if (ttsFailed) {
            // 음성을 못 쓰면 비프음으로라도 울리게 한다. (알람이 조용히 지나가지 않도록)
            if (mode == AlarmItem.SOUND_VOICE) {
                mode = AlarmItem.SOUND_BOTH;
            }
            scheduleNext();
            return;
        }
        if (ttsWait++ < TTS_WAIT_RETRIES) {
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    speak();
                }
            }, 250L);
        } else {
            Log.w(TAG, "TTS not ready; falling back to chime");
            if (mode == AlarmItem.SOUND_VOICE) {
                mode = AlarmItem.SOUND_BOTH;
            }
            scheduleNext();
        }
    }

    private void doSpeak() {
        if (tts == null || finished || speaking) {
            if (speaking) {
                scheduleNext();
            }
            return;
        }
        ttsWait = 0;
        speaking = true;
        try {
            Bundle params = new Bundle();
            params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM);
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
            int result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, params,
                    "alarm-" + (++utteranceSeq));
            if (result == TextToSpeech.ERROR) {
                speaking = false;
                scheduleNext();
            }
        } catch (Throwable t) {
            Log.w(TAG, "speak failed", t);
            speaking = false;
            scheduleNext();
        }
    }

    private void scheduleNext() {
        if (finished) {
            return;
        }
        long remaining = durationMs - elapsed();
        if (remaining <= 0L) {
            finish();
            return;
        }
        handler.postDelayed(cycle, Math.min(CYCLE_GAP_MS, remaining));
    }

    private long elapsed() {
        return SystemClock.elapsedRealtime() - startAt;
    }

    private void initTts() {
        try {
            tts = new TextToSpeech(app, new TextToSpeech.OnInitListener() {
                @Override
                public void onInit(int status) {
                    if (finished) {
                        return;
                    }
                    if (status != TextToSpeech.SUCCESS || tts == null) {
                        Log.w(TAG, "TTS init failed: " + status);
                        ttsFailed = true;
                        return;
                    }
                    try {
                        int result = tts.setLanguage(Locale.KOREAN);
                        if (result == TextToSpeech.LANG_MISSING_DATA
                                || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                            Log.w(TAG, "Korean TTS not available; speaking anyway");
                        }
                        tts.setSpeechRate(0.95f);
                        tts.setPitch(1.0f);
                        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                            @Override
                            public void onStart(String utteranceId) {
                            }

                            @Override
                            public void onDone(String utteranceId) {
                                speaking = false;
                                scheduleNext();
                            }

                            @Override
                            public void onError(String utteranceId) {
                                Log.w(TAG, "TTS error: " + utteranceId);
                                speaking = false;
                                scheduleNext();
                            }

                            @Override
                            public void onError(String utteranceId, int errorCode) {
                                Log.w(TAG, "TTS error: " + utteranceId + " / " + errorCode);
                                speaking = false;
                                scheduleNext();
                            }
                        });
                        ttsReady = true;
                    } catch (Throwable t) {
                        Log.w(TAG, "TTS setup failed", t);
                        ttsFailed = true;
                    }
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, "TTS create failed", t);
            ttsFailed = true;
        }
    }

    /** 즉시 멈춘다. 서비스에서 알람을 끌 때도 부른다. */
    public void finish() {
        if (finished) {
            return;
        }
        finished = true;
        handler.removeCallbacksAndMessages(null);
        if (vibrator != null) {
            vibrator.stop();
            vibrator = null;
        }
        if (tts != null) {
            try {
                tts.stop();
            } catch (Throwable ignored) {
            }
            try {
                tts.shutdown();
            } catch (Throwable ignored) {
            }
            tts = null;
        }
        if (chime != null) {
            chime.release();
            chime = null;
        }
        Listener l = listener;
        listener = null;
        if (l != null) {
            l.onFinished();
        }
    }
}
