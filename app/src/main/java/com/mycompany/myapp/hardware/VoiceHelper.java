package com.mycompany.myapp.hardware;

import android.content.Context;
import android.speech.tts.TextToSpeech;

import java.util.Locale;

/**
 * Optional friendly voice helper powered by Android's built-in offline Text-to-Speech.
 */
public class VoiceHelper implements TextToSpeech.OnInitListener {

    private TextToSpeech tts;
    private volatile boolean ready = false;
    private volatile boolean enabled = true;
    private volatile boolean muted = false;

    public VoiceHelper(Context context) {
        try {
            tts = new TextToSpeech(context.getApplicationContext(), this);
        } catch (Throwable ignored) {
            tts = null;
        }
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && tts != null) {
            try {
                int res = tts.setLanguage(Locale.US);
                if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts.setPitch(1.22f);
                    tts.setSpeechRate(1.02f);
                    ready = true;
                }
            } catch (Throwable ignored) {
                ready = false;
            }
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            stopSpeaking();
        }
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
        if (muted) {
            stopSpeaking();
        }
    }

    public void speak(String phrase) {
        if (!ready || !enabled || muted || tts == null || phrase == null || phrase.isEmpty()) {
            return;
        }
        try {
            tts.speak(phrase, TextToSpeech.QUEUE_FLUSH, null, "desk_buddy_tts");
        } catch (Throwable ignored) {
        }
    }

    public void stopSpeaking() {
        if (tts != null) {
            try {
                tts.stop();
            } catch (Throwable ignored) {
            }
        }
    }

    public void release() {
        ready = false;
        if (tts != null) {
            try {
                tts.stop();
                tts.shutdown();
            } catch (Throwable ignored) {
            }
            tts = null;
        }
    }
}
