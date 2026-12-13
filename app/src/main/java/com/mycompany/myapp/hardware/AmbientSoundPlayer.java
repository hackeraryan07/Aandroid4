package com.mycompany.myapp.hardware;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.Random;

/**
 * Generates soothing offline background soundscapes (Rain, Brown Noise, Space Pad)
 * in real time with zero external audio files.
 */
public class AmbientSoundPlayer {

    public enum AmbientMode {
        OFF("Amb: Off"),
        RAIN("Rain"),
        BROWN_NOISE("Cozy Hum"),
        SPACE_PAD("Space Pad");

        public final String label;

        AmbientMode(String label) {
            this.label = label;
        }

        public AmbientMode next() {
            AmbientMode[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    private static final int SAMPLE_RATE = 16000;
    private static final int CHUNK_SAMPLES = 2048;

    private volatile AmbientMode currentMode = AmbientMode.OFF;
    private volatile boolean muted = false;
    private volatile boolean running = false;
    private Thread workerThread;

    public AmbientMode getMode() {
        return currentMode;
    }

    public synchronized void setMode(AmbientMode mode) {
        if (mode == currentMode) {
            return;
        }
        currentMode = mode;
        restartIfNeeded();
    }

    public synchronized void setMuted(boolean muted) {
        this.muted = muted;
        restartIfNeeded();
    }

    public synchronized void stop() {
        running = false;
        if (workerThread != null) {
            workerThread.interrupt();
            workerThread = null;
        }
    }

    public synchronized void resumeIfActive() {
        restartIfNeeded();
    }

    private void restartIfNeeded() {
        if (muted || currentMode == AmbientMode.OFF) {
            stop();
            return;
        }
        if (running && workerThread != null && workerThread.isAlive()) {
            return;
        }
        running = true;
        workerThread = new Thread(new Runnable() {
            @Override
            public void run() {
                streamLoop();
            }
        }, "DeskBuddyAmbientAudio");
        workerThread.start();
    }

    private void streamLoop() {
        int minBufBytes = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );
        int bufferBytes = Math.max(minBufBytes, CHUNK_SAMPLES * 4);
        AudioTrack track = null;

        try {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build();
            AudioFormat format = new AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build();

            track = new AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(bufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();

            if (track.getState() != AudioTrack.STATE_INITIALIZED) {
                return;
            }
            track.play();

            Random rand = new Random();
            short[] buffer = new short[CHUNK_SAMPLES];
            double brownState = 0.0;
            double lpState = 0.0;
            double dropEnv = 0.0;
            double dropPhase = 0.0;
            double dropFreq = 900.0;
            double padPhase1 = 0.0;
            double padPhase2 = 0.0;
            double padPhase3 = 0.0;
            double lfoPhase = 0.0;
            double fadeIn = 0.0;

            while (running && !muted && currentMode != AmbientMode.OFF) {
                AmbientMode mode = currentMode;
                for (int i = 0; i < CHUNK_SAMPLES; i++) {
                    fadeIn = Math.min(1.0, fadeIn + 0.00025);
                    double sample = 0.0;

                    if (mode == AmbientMode.BROWN_NOISE) {
                        double white = rand.nextDouble() * 2.0 - 1.0;
                        brownState = (brownState + 0.025 * white) / 1.025;
                        sample = brownState * 0.85;
                    } else if (mode == AmbientMode.RAIN) {
                        double white = rand.nextDouble() * 2.0 - 1.0;
                        brownState = (brownState + 0.04 * white) / 1.04;
                        lpState = lpState * 0.72 + white * 0.28;
                        // Occasional soft water droplet plink
                        if (dropEnv < 0.001 && rand.nextInt(3800) == 0) {
                            dropEnv = 0.16;
                            dropFreq = 750.0 + rand.nextDouble() * 650.0;
                            dropPhase = 0.0;
                        }
                        double drop = 0.0;
                        if (dropEnv > 0.001) {
                            dropPhase += (2.0 * Math.PI * dropFreq) / SAMPLE_RATE;
                            drop = Math.sin(dropPhase) * dropEnv;
                            dropEnv *= 0.992;
                        }
                        sample = (brownState * 0.55 + lpState * 0.18 + drop) * 0.75;
                    } else if (mode == AmbientMode.SPACE_PAD) {
                        lfoPhase += (2.0 * Math.PI * 0.12) / SAMPLE_RATE;
                        double lfo = 0.65 + 0.35 * Math.sin(lfoPhase);
                        padPhase1 += (2.0 * Math.PI * 130.81) / SAMPLE_RATE; // C3
                        padPhase2 += (2.0 * Math.PI * 196.00) / SAMPLE_RATE; // G3
                        padPhase3 += (2.0 * Math.PI * 246.94) / SAMPLE_RATE; // B3
                        if (padPhase1 > 2 * Math.PI) padPhase1 -= 2 * Math.PI;
                        if (padPhase2 > 2 * Math.PI) padPhase2 -= 2 * Math.PI;
                        if (padPhase3 > 2 * Math.PI) padPhase3 -= 2 * Math.PI;
                        sample = (Math.sin(padPhase1) * 0.45
                                + Math.sin(padPhase2) * 0.32
                                + Math.sin(padPhase3) * 0.23) * 0.16 * lfo;
                    }

                    double clamped = Math.max(-0.95, Math.min(0.95, sample * fadeIn));
                    buffer[i] = (short) (clamped * Short.MAX_VALUE);
                }

                if (!running) {
                    break;
                }
                track.write(buffer, 0, CHUNK_SAMPLES);
            }
        } catch (Throwable ignored) {
            // Safely stop if audio hardware becomes unavailable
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
}
