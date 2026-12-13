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

import com.mycompany.myapp.hardware.SoundEffects;
import com.mycompany.myapp.ui.BuddyFaceView;

/**
 * Fullscreen landscape host activity for Desk Buddy.
 * Manages immersive mode, keep-screen-on preference, audio, and battery/charging events.
 */
public class MainActivity extends Activity implements BuddyFaceView.HostCallbacks {

    private static final String PREFS_NAME = "desk_buddy_prefs";
    private static final String KEY_MUTED = "muted";
    private static final String KEY_KEEP_AWAKE = "keep_awake";

    private SharedPreferences prefs;
    private SoundEffects soundEffects;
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

        soundEffects = new SoundEffects();
        soundEffects.setMuted(muted);

        buddyFaceView = new BuddyFaceView(this, soundEffects, this);
        buddyFaceView.setMuted(muted);
        buddyFaceView.setKeepAwake(keepAwake);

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
        if (batteryReceiverRegistered) {
            unregisterReceiver(batteryReceiver);
            batteryReceiverRegistered = false;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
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
}
