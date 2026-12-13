package com.mycompany.myapp;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

import com.mycompany.myapp.buddy.BuddyAccessory;
import com.mycompany.myapp.buddy.BuddyTheme;
import com.mycompany.myapp.hardware.AmbientSoundPlayer;
import com.mycompany.myapp.hardware.SoundEffects;
import com.mycompany.myapp.hardware.VoiceHelper;
import com.mycompany.myapp.ui.BuddyFaceView;

/**
 * Fullscreen landscape host activity for Desk Buddy.
 * Persists user customization, manages immersive mode, audio engines, and battery monitoring.
 */
public class MainActivity extends Activity implements BuddyFaceView.HostCallbacks {

    private static final String PREFS_NAME = "desk_buddy_prefs";
    private static final String KEY_MUTED = "muted";
    private static final String KEY_KEEP_AWAKE = "keep_awake";
    private static final String KEY_THEME = "theme";
    private static final String KEY_ACCESSORY = "accessory";
    private static final String KEY_AMBIENT = "ambient";
    private static final String KEY_VOICE = "voice";
    private static final String KEY_NIGHT_DIM = "night_dim";
    private static final String KEY_WATER = "water_reminder";
    private static final String KEY_XP = "xp";

    private SharedPreferences prefs;
    private SoundEffects soundEffects;
    private AmbientSoundPlayer ambientPlayer;
    private VoiceHelper voiceHelper;
    private BuddyFaceView buddyFaceView;

    private boolean lastKnownCharging = false;
    private boolean hasBatteryReading = false;
    private boolean batteryReceiverRegistered = false;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) {
                return;
            }
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int percent = (level >= 0 && scale > 0) ? Math.round((level * 100f) / scale) : 100;

            int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                    || status == BatteryManager.BATTERY_STATUS_FULL;

            boolean justPluggedIn = hasBatteryReading && !lastKnownCharging && charging;
            lastKnownCharging = charging;
            hasBatteryReading = true;

            if (buddyFaceView != null) {
                buddyFaceView.setBatteryState(percent, charging, justPluggedIn);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean muted = prefs.getBoolean(KEY_MUTED, false);
        boolean keepAwake = prefs.getBoolean(KEY_KEEP_AWAKE, true);
        boolean voiceEnabled = prefs.getBoolean(KEY_VOICE, true);
        boolean nightDim = prefs.getBoolean(KEY_NIGHT_DIM, false);
        boolean waterOn = prefs.getBoolean(KEY_WATER, true);
        int xp = prefs.getInt(KEY_XP, 0);

        BuddyTheme savedTheme = readEnum(BuddyTheme.class, prefs.getString(KEY_THEME, null), BuddyTheme.SKY_CYAN);
        BuddyAccessory savedAccessory = readEnum(BuddyAccessory.class, prefs.getString(KEY_ACCESSORY, null), BuddyAccessory.CAT_EARS);
        AmbientSoundPlayer.AmbientMode savedAmbient = readEnum(
                AmbientSoundPlayer.AmbientMode.class,
                prefs.getString(KEY_AMBIENT, null),
                AmbientSoundPlayer.AmbientMode.OFF
        );

        soundEffects = new SoundEffects();
        soundEffects.setMuted(muted);

        ambientPlayer = new AmbientSoundPlayer();
        ambientPlayer.setMuted(muted);
        ambientPlayer.setMode(savedAmbient);

        voiceHelper = new VoiceHelper(this);
        voiceHelper.setEnabled(voiceEnabled);
        voiceHelper.setMuted(muted);

        buddyFaceView = new BuddyFaceView(this, soundEffects, ambientPlayer, voiceHelper, this);
        buddyFaceView.applySavedState(savedTheme, savedAccessory, muted, keepAwake, nightDim, waterOn, xp);

        setContentView(buddyFaceView);
        applyKeepAwakeFlag(keepAwake);
        enterImmersiveMode();
    }

    @Override
    protected void onResume() {
        super.onResume();
        enterImmersiveMode();
        if (buddyFaceView != null) {
            buddyFaceView.startAnimation();
        }
        if (ambientPlayer != null) {
            ambientPlayer.resumeIfActive();
        }
        if (!batteryReceiverRegistered) {
            registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            batteryReceiverRegistered = true;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (buddyFaceView != null) {
            buddyFaceView.stopAnimation();
        }
        if (ambientPlayer != null) {
            ambientPlayer.stop();
        }
        if (voiceHelper != null) {
            voiceHelper.stopSpeaking();
        }
        if (batteryReceiverRegistered) {
            unregisterReceiver(batteryReceiver);
            batteryReceiverRegistered = false;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (ambientPlayer != null) {
            ambientPlayer.stop();
        }
        if (voiceHelper != null) {
            voiceHelper.release();
        }
        if (soundEffects != null) {
            soundEffects.release();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            enterImmersiveMode();
        }
    }

    @Override
    public void onToggleSound() {
        boolean nextMuted = !soundEffects.isMuted();
        soundEffects.setMuted(nextMuted);
        ambientPlayer.setMuted(nextMuted);
        voiceHelper.setMuted(nextMuted);
        prefs.edit().putBoolean(KEY_MUTED, nextMuted).apply();
        if (buddyFaceView != null) {
            buddyFaceView.setMuted(nextMuted);
        }
        if (!nextMuted) {
            soundEffects.playHappyChirp();
        }
    }

    @Override
    public void onToggleKeepAwake() {
        boolean nextAwake = !prefs.getBoolean(KEY_KEEP_AWAKE, true);
        prefs.edit().putBoolean(KEY_KEEP_AWAKE, nextAwake).apply();
        applyKeepAwakeFlag(nextAwake);
        if (buddyFaceView != null) {
            buddyFaceView.setKeepAwake(nextAwake);
        }
    }

    @Override
    public void onThemeChanged(BuddyTheme theme) {
        prefs.edit().putString(KEY_THEME, theme.name()).apply();
    }

    @Override
    public void onAccessoryChanged(BuddyAccessory accessory) {
        prefs.edit().putString(KEY_ACCESSORY, accessory.name()).apply();
    }

    @Override
    public void onAmbientModeChanged(AmbientSoundPlayer.AmbientMode mode) {
        prefs.edit().putString(KEY_AMBIENT, mode.name()).apply();
    }

    @Override
    public void onVoiceToggled(boolean enabled) {
        prefs.edit().putBoolean(KEY_VOICE, enabled).apply();
    }

    @Override
    public void onNightDimToggled(boolean enabled) {
        prefs.edit().putBoolean(KEY_NIGHT_DIM, enabled).apply();
    }

    @Override
    public void onWaterReminderToggled(boolean enabled) {
        prefs.edit().putBoolean(KEY_WATER, enabled).apply();
    }

    @Override
    public void onXpChanged(int xp) {
        prefs.edit().putInt(KEY_XP, xp).apply();
    }

    private void applyKeepAwakeFlag(boolean keepAwake) {
        if (keepAwake) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void enterImmersiveMode() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
        );
    }

    private static <T extends Enum<T>> T readEnum(Class<T> type, String value, T fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }
}
