package com.mycompany.myapp.hardware;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Generates cute, retro robot bleeps and chirps procedurally in real time.
 * Runs 100% offline with zero audio asset files required.
 */
public class SoundEffects {

    private static final int SAMPLE_RATE = 22050;
    private final ExecutorService audioExecutor = Executors.newSingleThreadExecutor();
    private volatile boolean muted = false;
    private volatile boolean released = false;

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    public void playHappyChirp() {
        playSequence(new ToneSegment[]{
                new ToneSegment(580f, 880f, 75, 0.22f),
                new ToneSegment(0f, 0f, 25, 0f),
                new ToneSegment(880f, 1180f, 95, 0.24f)
        });
    }

    public void playLovePurr() {
        playSequence(new ToneSegment[]{
                new ToneSegment(523f, 659f, 90, 0.20f),
                new ToneSegment(659f, 784f, 90, 0.22f),
                new ToneSegment(784f, 1046f, 140, 0.24f)
        });
    }

    public void playAnnoyedBuzz() {
        playSequence(new ToneSegment[]{
                new ToneSegment(320f, 210f, 110, 0.22f),
                new ToneSegment(0f, 0f, 30, 0f),
                new ToneSegment(240f, 170f, 130, 0.20f)
        });
    }

    public void playGiggle() {
        playSequence(new ToneSegment[]{
                new ToneSegment(700f, 960f, 55, 0.20f),
                new ToneSegment(0f, 0f, 25, 0f),
                new ToneSegment(820f, 1120f, 55, 0.22f),
                new ToneSegment(0f, 0f, 25, 0f),
                new ToneSegment(920f, 1280f, 75, 0.22f)
        });
    }

    public void playChargingPowerUp() {
        playSequence(new ToneSegment[]{
                new ToneSegment(440f, 440f, 70, 0.20f),
                new ToneSegment(554f, 554f, 70, 0.22f),
                new ToneSegment(659f, 659f, 70, 0.22f),
                new ToneSegment(880f, 988f, 160, 0.25f)
        });
    }

    public void playCoolChime() {
        playSequence(new ToneSegment[]{
                new ToneSegment(660f, 660f, 70, 0.18f),
                new ToneSegment(0f, 0f, 20, 0f),
                new ToneSegment(990f, 990f, 120, 0.22f)
        });
    }

    public void playSleepyYawn() {
        playSequence(new ToneSegment[]{
                new ToneSegment(520f, 260f, 240, 0.14f)
        });
    }

    public void playTapClick() {
        playSequence(new ToneSegment[]{
                new ToneSegment(720f, 560f, 35, 0.14f)
        });
    }

    private void playSequence(final ToneSegment[] segments) {
        if (muted || released) {
            return;
        }
        audioExecutor.execute(new Runnable() {
            @Override
            public void run() {
                if (muted || released) {
                    return;
                }
                playPcmBlocking(segments);
            }
        });
    }

    private void playPcmBlocking(ToneSegment[] segments) {
        int totalSamples = 0;
        for (ToneSegment seg : segments) {
            totalSamples += Math.max(1, (SAMPLE_RATE * seg.durationMs) / 1000);
        }
        if (totalSamples <= 0) {
            return;
        }

        short[] pcm = new short[totalSamples];
        int cursor = 0;
        double phase = 0.0;

        for (ToneSegment seg : segments) {
            int segSamples = Math.max(1, (SAMPLE_RATE * seg.durationMs) / 1000);
            for (int i = 0; i < segSamples && cursor < totalSamples; i++) {
                float progress = (float) i / segSamples;
                float freq = seg.startFreq + (seg.endFreq - seg.startFreq) * progress;

                // Smooth attack and decay envelope to prevent speaker clicks
                float env = 1.0f;
                int fadeSamples = Math.min(segSamples / 5, 160);
                if (i < fadeSamples) {
                    env = (float) i / fadeSamples;
                } else if (i > segSamples - fadeSamples) {
                    env = (float) (segSamples - i) / fadeSamples;
                }

                if (freq <= 0f || seg.volume <= 0f) {
                    pcm[cursor++] = 0;
                    phase = 0.0;
                } else {
                    phase += (2.0 * Math.PI * freq) / SAMPLE_RATE;
                    if (phase > 2.0 * Math.PI) {
                        phase -= 2.0 * Math.PI;
                    }
                    double sample = Math.sin(phase) * 0.82 + Math.sin(phase * 2.0) * 0.18;
                    pcm[cursor++] = (short) (sample * env * seg.volume * Short.MAX_VALUE);
                }
            }
        }

        int byteCount = pcm.length * 2;
        AudioTrack track = null;
        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            AudioFormat format = new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();

            track = new AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();

            if (track.getState() == AudioTrack.STATE_INITIALIZED) {
                track.write(pcm, 0, pcm.length);
                track.play();
                long waitMs = (totalSamples * 1000L) / SAMPLE_RATE + 30L;
                Thread.sleep(waitMs);
            }
        } catch (Throwable ignored) {
            // Safely ignore audio interruptions on older or busy devices
        } finally {
            if (track != null) {
                try {
                    if (track.getPlayState() == AudioTrack.PLAYSTATE_PLAYING) {
                        track.stop();
                    }
                    track.release();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    public void release() {
        released = true;
        audioExecutor.shutdownNow();
    }

    private static final class ToneSegment {
        final float startFreq;
        final float endFreq;
        final int durationMs;
        final float volume;

        ToneSegment(float startFreq, float endFreq, int durationMs, float volume) {
            this.startFreq = startFreq;
            this.endFreq = endFreq;
            this.durationMs = durationMs;
            this.volume = volume;
        }
    }
}
