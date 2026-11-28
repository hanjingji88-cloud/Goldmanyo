package com.goldmanyo.sibo;

import android.content.Context;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.Log;

import java.util.Locale;

/**
 * 시보음과 한국어 음성을 차례로 내고, 끝나면 알린다.
 * 서비스에서도 쓰고, 서비스 시작이 막힌 경우 리시버에서도 같은 방식으로 쓴다.
 */
public final class Announcer {

    public interface Listener {
        void onFinished();
    }

    private static final String TAG = "SiboAnnouncer";
    private static final long HARD_STOP_MS = 15000L;

    private final Context app;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TextToSpeech tts;
    private ChimePlayer chime;
    private Listener listener;
    private String text;
    private int mode;
    private boolean ttsReady;
    private boolean finished;

    public Announcer(Context context) {
        this.app = context.getApplicationContext();
    }

    public void announce(int mode, String text, Listener listener) {
        this.mode = mode;
        this.text = text;
        this.listener = listener;

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                Log.w(TAG, "hard stop after timeout");
                finish();
            }
        }, HARD_STOP_MS);

        if (mode == Prefs.MODE_VOICE) {
            startSpeech();
            return;
        }
        chime = new ChimePlayer();
        chime.play(new ChimePlayer.Callback() {
            @Override
            public void onDone() {
                if (Announcer.this.mode == Prefs.MODE_BOTH) {
                    startSpeech();
                } else {
                    finish();
                }
            }
        });
    }

    private void startSpeech() {
        if (finished) {
            return;
        }
        try {
            tts = new TextToSpeech(app, new TextToSpeech.OnInitListener() {
                @Override
                public void onInit(int status) {
                    if (finished) {
                        return;
                    }
                    if (status != TextToSpeech.SUCCESS || tts == null) {
                        Log.w(TAG, "TTS init failed: " + status);
                        finish();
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
                                finish();
                            }

                            @Override
                            public void onError(String utteranceId) {
                                Log.w(TAG, "TTS error: " + utteranceId);
                                finish();
                            }

                            @Override
                            public void onError(String utteranceId, int errorCode) {
                                Log.w(TAG, "TTS error: " + utteranceId + " / " + errorCode);
                                finish();
                            }
                        });
                        ttsReady = true;
                        speakNow();
                    } catch (Throwable t) {
                        Log.w(TAG, "TTS setup failed", t);
                        finish();
                    }
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, "TTS create failed", t);
            finish();
        }
    }

    private void speakNow() {
        if (!ttsReady || tts == null || text == null || finished) {
            return;
        }
        try {
            Bundle params = new Bundle();
            params.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_ALARM);
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f);
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "sibo-" + System.currentTimeMillis());
        } catch (Throwable t) {
            Log.w(TAG, "speak failed", t);
            finish();
        }
    }

    public void finish() {
        if (finished) {
            return;
        }
        finished = true;
        handler.removeCallbacksAndMessages(null);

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
