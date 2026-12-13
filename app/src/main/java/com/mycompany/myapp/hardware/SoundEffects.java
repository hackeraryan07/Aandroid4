package com.mycompany.myapp.hardware;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Generates expressive, musical robot chimes, chirps, and UI sounds procedurally.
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
                new ToneSegment(620f, 940f, 70, 0.22f),
                new ToneSegment(0f, 0f, 22, 0f),
                new ToneSegment(920f, 1260f, 95, 0.24f)
        });
    }

    public void playLovePurr() {
        playSequence(new ToneSegment[]{
                new ToneSegment(523f, 659f, 85, 0.20f),
                new ToneSegment(659f, 784f, 85, 0.22f),
                new ToneSegment(784f, 1046f, 110, 0.23f),
                new ToneSegment(1046f, 1318f, 130, 0.21f)
        });
    }

    public void playAnnoyedBuzz() {
        playSequence(new ToneSegment[]{
                new ToneSegment(330f, 220f, 100, 0.22f),
                new ToneSegment(0f, 0f, 25, 0f),
                new ToneSegment(240f, 165f, 125, 0.20f)
        });
    }

    public void playGiggle() {
        playSequence(new ToneSegment[]{
                new ToneSegment(740f, 1020f, 50, 0.20f),
                new ToneSegment(0f, 0f, 20, 0f),
                new ToneSegment(860f, 1160f, 50, 0.21f),
                new ToneSegment(0f, 0f, 20, 0f),
                new ToneSegment(980f, 1340f, 60, 0.22f),
                new ToneSegment(0f, 0f, 20, 0f),
                new ToneSegment(1120f, 1480f, 75, 0.20f)
        });
    }

    public void playCuriousBoop() {
        playSequence(new ToneSegment[]{
                new ToneSegment(480f, 860f, 115, 0.21f)
        });
    }

    public void playWinkChime() {
        playSequence(new ToneSegment[]{
                new ToneSegment(784f, 1046f, 65, 0.19f),
                new ToneSegment(1046f, 1318f, 85, 0.21f)
        });
    }

    public void playSurprisedGasps() {
        playSequence(new ToneSegment[]{
                new ToneSegment(420f, 1280f, 120, 0.22f)
        });
    }

    public void playSillyBlep() {
        playSequence(new ToneSegment[]{
                new ToneSegment(640f, 520f, 60, 0.19f),
                new ToneSegment(520f, 920f, 95, 0.21f)
        });
    }

    public void playChargingPowerUp() {
        playSequence(new ToneSegment[]{
                new ToneSegment(440f, 440f, 65, 0.20f),
                new ToneSegment(554f, 554f, 65, 0.21f),
                new ToneSegment(659f, 659f, 65, 0.22f),
                new ToneSegment(880f, 1046f, 160, 0.24f)
        });
    }

    public void playCoolChime() {
        playSequence(new ToneSegment[]{
                new ToneSegment(587f, 587f, 65, 0.18f),
                new ToneSegment(0f, 0f, 18, 0f),
                new ToneSegment(880f, 880f, 120, 0.22f)
        });
    }

    public void playSleepyYawn() {
        playSequence(new ToneSegment[]{
                new ToneSegment(540f, 250f, 260, 0.14f)
        });
    }

    public void playFocusStart() {
        playSequence(new ToneSegment[]{
                new ToneSegment(523f, 523f, 80, 0.18f),
                new ToneSegment(784f, 784f, 140, 0.22f)
        });
    }

    public void playPomodoroComplete() {
        playSequence(new ToneSegment[]{
                new ToneSegment(523f, 523f, 80, 0.22f),
                new ToneSegment(659f, 659f, 80, 0.22f),
                new ToneSegment(784f, 784f, 80, 0.23f),
                new ToneSegment(1046f, 1046f, 140, 0.25f),
                new ToneSegment(0f, 0f, 30, 0f),
                new ToneSegment(1046f, 1318f, 210, 0.25f)
        });
    }

    public void playWaterDrop() {
        playSequence(new ToneSegment[]{
                new ToneSegment(600f, 1320f, 70, 0.20f),
                new ToneSegment(0f, 0f, 45, 0f),
                new ToneSegment(720f, 1520f, 85, 0.22f)
        });
    }

    public void playGameWin() {
        playSequence(new ToneSegment[]{
                new ToneSegment(659f, 659f, 70, 0.21f),
                new ToneSegment(880f, 1174f, 130, 0.23f)
        });
    }

    public void playGameLose() {
        playSequence(new ToneSegment[]{
                new ToneSegment(440f, 349f, 90, 0.19f),
                new ToneSegment(330f, 247f, 130, 0.18f)
        });
    }

    public void playThemeSwitch() {
        playSequence(new ToneSegment[]{
                new ToneSegment(740f, 988f, 65, 0.16f)
        });
    }

    public void playHappyBark() {
        playSequence(new ToneSegment[]{
                new ToneSegment(440f, 760f, 55, 0.21f),
                new ToneSegment(0f, 0f, 38, 0f),
                new ToneSegment(490f, 860f, 65, 0.22f)
        });
    }

    public void playShyChime() {
        playSequence(new ToneSegment[]{
                new ToneSegment(784f, 698f, 75, 0.17f),
                new ToneSegment(698f, 880f, 95, 0.18f)
        });
    }

    public void playDizzyWobble() {
        playSequence(new ToneSegment[]{
                new ToneSegment(680f, 520f, 65, 0.19f),
                new ToneSegment(520f, 740f, 65, 0.19f),
                new ToneSegment(740f, 460f, 80, 0.18f)
        });
    }

    public void playStarSparkle() {
        playSequence(new ToneSegment[]{
                new ToneSegment(880f, 1174f, 55, 0.19f),
                new ToneSegment(1174f, 1568f, 85, 0.20f)
        });
    }

    public void playTapClick() {
        playSequence(new ToneSegment[]{
                new ToneSegment(760f, 580f, 32, 0.13f)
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
                    double sample = Math.sin(phase) * 0.78
                            + Math.sin(phase * 2.0) * 0.16
                            + Math.sin(phase * 3.0) * 0.06;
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
