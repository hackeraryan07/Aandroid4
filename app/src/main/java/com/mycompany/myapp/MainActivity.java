package com.mycompany.myapp;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;

import com.mycompany.myapp.buddy.BuddyAccessory;
import com.mycompany.myapp.buddy.BuddyTheme;
import com.mycompany.myapp.buddy.FacePack;
import com.mycompany.myapp.hardware.AmbientSoundPlayer;
import com.mycompany.myapp.hardware.SoundEffects;
import com.mycompany.myapp.hardware.VoiceHelper;
import com.mycompany.myapp.hardware.WeatherHelper;
import com.mycompany.myapp.ota.OtaUpdateManager;
import com.mycompany.myapp.ui.BuddyFaceView;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Fullscreen landscape host activity for Desk Buddy.
 * Persists user customization, manages immersive mode, audio engines,
 * battery monitoring, and in-app GitHub OTA updates.
 */
public class MainActivity extends Activity implements BuddyFaceView.HostCallbacks {

    private static final String PREFS_NAME = "desk_buddy_prefs";
    private static final String KEY_MUTED = "muted";
    private static final String KEY_KEEP_AWAKE = "keep_awake";
    private static final String KEY_THEME = "theme";
    private static final String KEY_FACE_PACK = "face_pack";
    private static final String KEY_ACCESSORY = "accessory";
    private static final String KEY_AMBIENT = "ambient";
    private static final String KEY_VOICE = "voice";
    private static final String KEY_NIGHT_DIM = "night_dim";
    private static final String KEY_WATER = "water_reminder";
    private static final String KEY_AUTO_SHOW = "auto_show";
    private static final String KEY_XP = "xp";
    private static final String KEY_FOCUS_DATE = "focus_date";
    private static final String KEY_FOCUS_MINS = "focus_mins";
    private static final String KEY_FOCUS_SESSIONS = "focus_sessions";

    private SharedPreferences prefs;
    private SoundEffects soundEffects;
    private AmbientSoundPlayer ambientPlayer;
    private VoiceHelper voiceHelper;
    private WeatherHelper weatherHelper;
    private OtaUpdateManager otaManager;
    private BuddyFaceView buddyFaceView;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private boolean lastKnownCharging = false;
    private boolean hasBatteryReading = false;
    private boolean batteryReceiverRegistered = false;
    private File pendingApkFile = null;
    private boolean awaitingInstallPermission = false;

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
        boolean autoShowOn = prefs.getBoolean(KEY_AUTO_SHOW, true);
        int xp = prefs.getInt(KEY_XP, 0);

        String todayKey = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        int todayFocusMins = 0;
        int todayFocusSessions = 0;
        if (todayKey.equals(prefs.getString(KEY_FOCUS_DATE, ""))) {
            todayFocusMins = prefs.getInt(KEY_FOCUS_MINS, 0);
            todayFocusSessions = prefs.getInt(KEY_FOCUS_SESSIONS, 0);
        } else {
            prefs.edit()
                    .putString(KEY_FOCUS_DATE, todayKey)
                    .putInt(KEY_FOCUS_MINS, 0)
                    .putInt(KEY_FOCUS_SESSIONS, 0)
                    .apply();
        }

        FacePack savedFacePack = readEnum(FacePack.class, prefs.getString(KEY_FACE_PACK, null), FacePack.KAWAII_EMOJI);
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

        otaManager = new OtaUpdateManager(this);
        otaManager.cleanupOldApks();

        weatherHelper = new WeatherHelper(this);

        buddyFaceView = new BuddyFaceView(this, soundEffects, ambientPlayer, voiceHelper, this);
        buddyFaceView.applySavedState(savedFacePack, savedTheme, savedAccessory, muted, keepAwake, nightDim, waterOn,
                autoShowOn, xp, todayFocusMins, todayFocusSessions, otaManager.getCurrentVersionName());

        setContentView(buddyFaceView);
        applyKeepAwakeFlag(keepAwake);
        enterImmersiveMode();

        // Silent background OTA & live weather checks shortly after launch
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                checkForOtaUpdate(false);
                refreshWeatherLoop();
            }
        }, 2200L);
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
        if (awaitingInstallPermission && pendingApkFile != null
                && pendingApkFile.exists() && otaManager.canInstallPackages()) {
            awaitingInstallPermission = false;
            launchApkInstaller();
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
        mainHandler.removeCallbacksAndMessages(null);
        if (otaManager != null) {
            otaManager.release();
        }
        if (weatherHelper != null) {
            weatherHelper.release();
        }
        if (ambientPlayer != null) {
            ambientPlayer.stop();
        }
        if (voiceHelper != null) {
            voiceHelper.release();
        }
        if (soundEffects != null) {
            soundEffects.release();
        }
        if (buddyFaceView != null) {
            buddyFaceView.release();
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
    public void onFacePackChanged(FacePack facePack) {
        prefs.edit().putString(KEY_FACE_PACK, facePack.name()).apply();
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
    public void onAutoShowToggled(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_SHOW, enabled).apply();
    }

    @Override
    public void onFocusSessionCompleted(int minutes) {
        String todayKey = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        int prevMins = todayKey.equals(prefs.getString(KEY_FOCUS_DATE, "")) ? prefs.getInt(KEY_FOCUS_MINS, 0) : 0;
        int prevSess = todayKey.equals(prefs.getString(KEY_FOCUS_DATE, "")) ? prefs.getInt(KEY_FOCUS_SESSIONS, 0) : 0;
        prefs.edit()
                .putString(KEY_FOCUS_DATE, todayKey)
                .putInt(KEY_FOCUS_MINS, prevMins + minutes)
                .putInt(KEY_FOCUS_SESSIONS, prevSess + 1)
                .apply();
    }

    private void refreshWeatherLoop() {
        if (weatherHelper == null) {
            return;
        }
        weatherHelper.fetchWeather(new WeatherHelper.Callback() {
            @Override
            public void onWeatherUpdated(String summaryText, boolean isRainy, boolean isCold) {
                if (buddyFaceView != null) {
                    buddyFaceView.setWeatherInfo(summaryText, isRainy, isCold);
                }
            }
        });
        mainHandler.postDelayed(new Runnable() {
            @Override
            public void run() {
                refreshWeatherLoop();
            }
        }, 30 * 60_000L);
    }

    @Override
    public void onXpChanged(int xp) {
        prefs.edit().putInt(KEY_XP, xp).apply();
    }

    @Override
    public void onCheckOtaRequested() {
        checkForOtaUpdate(true);
    }

    @Override
    public void onStartOtaDownloadRequested(OtaUpdateManager.ReleaseInfo release) {
        if (otaManager == null || buddyFaceView == null || release == null) {
            return;
        }
        buddyFaceView.setOtaProgress(0, 0L, release.sizeBytes);
        otaManager.downloadUpdate(release, new OtaUpdateManager.DownloadCallback() {
            @Override
            public void onProgress(int percent, long downloadedBytes, long totalBytes) {
                if (buddyFaceView != null) {
                    buddyFaceView.setOtaProgress(percent, downloadedBytes, totalBytes);
                }
            }

            @Override
            public void onReadyToInstall(File apkFile) {
                pendingApkFile = apkFile;
                onInstallDownloadedApkRequested();
            }

            @Override
            public void onError(String message) {
                if (buddyFaceView != null) {
                    buddyFaceView.setOtaError(message);
                }
            }
        });
    }

    @Override
    public void onCancelOtaDownloadRequested() {
        if (otaManager != null) {
            otaManager.cancelDownload();
        }
    }

    @Override
    public void onInstallDownloadedApkRequested() {
        if (pendingApkFile == null || !pendingApkFile.exists() || otaManager == null) {
            return;
        }
        if (!otaManager.canInstallPackages()) {
            awaitingInstallPermission = true;
            if (buddyFaceView != null) {
                buddyFaceView.setOtaReadyToInstall(pendingApkFile, true);
            }
            try {
                startActivity(otaManager.buildUnknownSourcesPermissionIntent());
            } catch (Throwable ignored) {
            }
            return;
        }
        if (buddyFaceView != null) {
            buddyFaceView.setOtaReadyToInstall(pendingApkFile, false);
        }
        launchApkInstaller();
    }

    private void launchApkInstaller() {
        if (pendingApkFile == null || !pendingApkFile.exists()) {
            return;
        }
        try {
            startActivity(otaManager.buildInstallApkIntent(pendingApkFile));
        } catch (Throwable t) {
            if (buddyFaceView != null) {
                buddyFaceView.setOtaError("Could not launch installer on this device.");
            }
        }
    }

    private void checkForOtaUpdate(final boolean userInitiated) {
        if (otaManager == null || buddyFaceView == null) {
            return;
        }
        if (userInitiated) {
            buddyFaceView.setOtaChecking(otaManager.getCurrentVersionName());
        }
        otaManager.checkForUpdate(new OtaUpdateManager.CheckCallback() {
            @Override
            public void onUpdateAvailable(OtaUpdateManager.ReleaseInfo release,
                                          String currentVersionName,
                                          int currentVersionCode) {
                if (buddyFaceView != null) {
                    buddyFaceView.setOtaAvailable(release, currentVersionName, true);
                }
            }

            @Override
            public void onUpToDate(String currentVersionName, int currentVersionCode) {
                if (buddyFaceView != null) {
                    buddyFaceView.setOtaUpToDate(currentVersionName, userInitiated);
                }
            }

            @Override
            public void onError(String message) {
                if (userInitiated && buddyFaceView != null) {
                    buddyFaceView.setOtaError(message);
                }
            }
        });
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
