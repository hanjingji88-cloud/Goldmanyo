package com.goldmanyo.sibo;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;

/**
 * 라디오 시보풍의 맑은 삐- 소리를 직접 만들어 재생한다.
 * 알람 음량(STREAM_ALARM)으로 나가므로 무음·진동 모드에서도 알람 벨소리 설정을 따른다.
 */
public final class ChimePlayer {

    public interface Callback {
        void onDone();
    }

    private static final int SAMPLE_RATE = 44100;

    private AudioTrack track;
    private Handler handler;
    private Callback callback;
    private boolean finished;

    /** 880Hz 세 번 + 660Hz 한 번 (약 0.9초) */
    public void play(Callback cb) {
        this.callback = cb;
        this.finished = false;
        this.handler = new Handler(Looper.getMainLooper());

        final short[] pcm = buildSequence();
        try {
            int bytes = pcm.length * 2;
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(bytes)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();

            if (track.getState() != AudioTrack.STATE_INITIALIZED) {
                complete();
                return;
            }
            track.write(pcm, 0, pcm.length);
            track.setNotificationMarkerPosition(pcm.length);
            track.setPlaybackPositionUpdateListener(
                    new AudioTrack.OnPlaybackPositionUpdateListener() {
                        @Override
                        public void onMarkerReached(AudioTrack audioTrack) {
                            complete();
                        }

                        @Override
                        public void onPeriodicNotification(AudioTrack audioTrack) {
                        }
                    },
                    handler);
            track.play();

            long durationMs = (long) pcm.length * 1000L / SAMPLE_RATE;
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    complete();
                }
            }, durationMs + 350L);
        } catch (Throwable t) {
            complete();
        }
    }

    private void complete() {
        if (finished) {
            return;
        }
        finished = true;
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
            handler = null;
        }
        releaseTrack();
        Callback cb = callback;
        callback = null;
        if (cb != null) {
            cb.onDone();
        }
    }

    public void release() {
        finished = true;
        if (handler != null) {
            handler.removeCallbacksAndMessages(null);
            handler = null;
        }
        callback = null;
        releaseTrack();
    }

    private void releaseTrack() {
        if (track != null) {
            try {
                if (track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop();
                }
            } catch (Throwable ignored) {
            }
            try {
                track.release();
            } catch (Throwable ignored) {
            }
            track = null;
        }
    }

    // ---- 소리 만들기 ----

    private static short[] buildSequence() {
        short[] a = tone(880, 130);
        short[] gap = tone(0, 70);
        short[] b = tone(660, 320);
        return concat(a, gap, a, gap, a, gap, b);
    }

    private static short[] tone(int freq, int ms) {
        int n = SAMPLE_RATE * ms / 1000;
        short[] out = new short[n];
        if (freq <= 0) {
            return out;
        }
        double amp = 0.38 * Short.MAX_VALUE;
        int fade = Math.min(n / 4, SAMPLE_RATE / 200); // 약 5ms
        for (int i = 0; i < n; i++) {
            double env = 1.0;
            if (fade > 0) {
                if (i < fade) {
                    env = (double) i / (double) fade;
                } else if (i > n - fade) {
                    env = (double) (n - i) / (double) fade;
                }
            }
            out[i] = (short) (amp * env * Math.sin(2.0 * Math.PI * freq * i / SAMPLE_RATE));
        }
        return out;
    }

    private static short[] concat(short[]... parts) {
        int total = 0;
        for (short[] p : parts) {
            total += p.length;
        }
        short[] out = new short[total];
        int pos = 0;
        for (short[] p : parts) {
            System.arraycopy(p, 0, out, pos, p.length);
            pos += p.length;
        }
        return out;
    }
}
