package com.mycompany.myapp.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import com.mycompany.myapp.buddy.BuddyAccessory;
import com.mycompany.myapp.buddy.BuddyMood;
import com.mycompany.myapp.buddy.BuddyTheme;
import com.mycompany.myapp.buddy.FacePack;
import com.mycompany.myapp.buddy.QuoteRepository;
import com.mycompany.myapp.hardware.AmbientSoundPlayer;
import com.mycompany.myapp.hardware.SoundEffects;
import com.mycompany.myapp.hardware.VoiceHelper;
import com.mycompany.myapp.ota.OtaUpdateManager;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * Custom 60 FPS Canvas view rendering Desk Buddy's ultra-cute aesthetic face,
 * clean single-button Menu drawer, and all 5 desk modes.
 */
public class BuddyFaceView extends View {

    public interface HostCallbacks {
        void onToggleSound();
        void onToggleKeepAwake();
        void onThemeChanged(BuddyTheme theme);
        void onFacePackChanged(FacePack facePack);
        void onAccessoryChanged(BuddyAccessory accessory);
        void onAmbientModeChanged(AmbientSoundPlayer.AmbientMode mode);
        void onVoiceToggled(boolean enabled);
        void onNightDimToggled(boolean enabled);
        void onWaterReminderToggled(boolean enabled);
        void onAutoShowToggled(boolean enabled);
        void onFocusSessionCompleted(int minutes);
        void onXpChanged(int xp);
        void onCheckOtaRequested();
        void onStartOtaDownloadRequested(OtaUpdateManager.ReleaseInfo release);
        void onCancelOtaDownloadRequested();
        void onInstallDownloadedApkRequested();
    }

    private static final int COOL_RIM = Color.parseColor("#22D3EE");
    private static final int COOL_LENS = Color.parseColor("#0F172A");
    private static final int MINT_CHARGE = Color.parseColor("#34D399");
    private static final int GOLD_CROWN = Color.parseColor("#FBBF24");
    private static final int TEXT_PRIMARY = Color.parseColor("#F1F5F9");
    private static final int TEXT_MUTED = Color.parseColor("#94A3B8");

    private static final long NIGHT_IDLE_SLEEP_MS = 300_000L;
    private static final long MOOD_RECOVER_MS = 3_600L;
    private static final long WATER_INTERVAL_MS = 30 * 60_000L;
    private static final long AUTO_TICKER_INTERVAL_MS = 18_000L;
    private static final long AUTO_SHOW_BUDDY_MS = 38_000L;
    private static final long AUTO_SHOW_CLOCK_MS = 12_000L;
    private static final int PARTICLE_COUNT = 22;
    private static final int CONFETTI_COUNT = 32;

    private static final int[] LAMP_COLORS = {
            Color.parseColor("#FFB36B"),
            Color.parseColor("#FF7A59"),
            Color.parseColor("#FFF4E6"),
            Color.parseColor("#FDA4AF"),
            Color.parseColor("#5EEAD4")
    };
    private static final String[] LAMP_NAMES = {"Candle", "Sunset", "Warm", "Sakura", "Aurora"};
    private static final String[] RPS_CHOICES = {"Rock", "Paper", "Scissors"};

    private final Random random = new Random();
    private final SoundEffects soundEffects;
    private final AmbientSoundPlayer ambientPlayer;
    private final VoiceHelper voiceHelper;
    private final WebFaceRenderer webFaceRenderer;
    private final CuteBuddyRenderer cuteBuddyRenderer = new CuteBuddyRenderer();
    private final StarSpiritRenderer starSpiritRenderer = new StarSpiritRenderer();
    private final FluffyPuppyRenderer fluffyPuppyRenderer = new FluffyPuppyRenderer();
    private final HostCallbacks hostCallbacks;
    private final GestureDetector gestureDetector;
    private final float touchSlop;

    // Pre-allocated drawing tools (zero allocations in onDraw)
    private final Paint bgGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyeGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mouthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blushPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint particlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint menuLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint clockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bigClockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint coolLensPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint coolRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sleepZPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringFgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dimOverlayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint menuBackdropPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF tempRect = new RectF();
    private final RectF tempRect2 = new RectF();
    private final Path tempPath = new Path();

    // Minimal always-visible HUD (Battery + Single Menu Button)
    private final RectF batteryPillRect = new RectF();
    private final RectF menuBtnRect = new RectF();

    // Single Menu popup card & its buttons
    private boolean menuOpen = false;
    private final RectF menuCardRect = new RectF();
    private final RectF menuCloseRect = new RectF();
    private final RectF menuOtaRect = new RectF();
    private final RectF[] modeBtnRects = new RectF[DeskMode.values().length];
    private final RectF facePackBtnRect = new RectF();
    private final RectF themeBtnRect = new RectF();
    private final RectF hatBtnRect = new RectF();
    private final RectF sleepBtnRect = new RectF();
    private final RectF quoteBtnRect = new RectF();
    private final RectF soundBtnRect = new RectF();
    private final RectF voiceBtnRect = new RectF();
    private final RectF ambientBtnRect = new RectF();
    private final RectF waterBtnRect = new RectF();
    private final RectF autoShowBtnRect = new RectF();
    private final RectF dimBtnRect = new RectF();
    private final RectF awakeBtnRect = new RectF();

    // In-app OTA Update modal card & state
    public enum OtaUiState {
        IDLE,
        CHECKING,
        UP_TO_DATE,
        AVAILABLE,
        DOWNLOADING,
        READY_TO_INSTALL,
        NEEDS_PERMISSION,
        ERROR
    }

    private boolean otaCardOpen = false;
    private OtaUiState otaUiState = OtaUiState.IDLE;
    private OtaUpdateManager.ReleaseInfo otaRelease = null;
    private String otaCurrentVersion = "";
    private String otaDetailText = "Tap Check Now to look for updates on GitHub.";
    private int otaProgressPercent = 0;
    private File otaDownloadedApk = null;
    private final RectF otaCardRect = new RectF();
    private final RectF otaPrimaryBtnRect = new RectF();
    private final RectF otaCloseBtnRect = new RectF();
    private final RectF otaProgressTrackRect = new RectF();

    // Section label Y positions inside menu
    private float menuHeaderY;
    private float menuModeLabelY;
    private float menuStyleLabelY;
    private float menuAudioLabelY;

    // Mode-specific interactive controls (only shown when that mode is active & menu closed)
    private final RectF focus15Rect = new RectF();
    private final RectF focus25Rect = new RectF();
    private final RectF focus50Rect = new RectF();
    private final RectF focusStartRect = new RectF();
    private final RectF focusResetRect = new RectF();

    private final RectF[] lampPresetRects = new RectF[LAMP_COLORS.length];
    private final RectF lampDimmerRect = new RectF();
    private final RectF lampBrighterRect = new RectF();

    private final RectF rpsRockRect = new RectF();
    private final RectF rpsPaperRect = new RectF();
    private final RectF rpsScissorsRect = new RectF();
    private final RectF coinFlipRect = new RectF();
    private final RectF diceRollRect = new RectF();

    // Ambient particles & celebration confetti
    private final float[] particleX = new float[PARTICLE_COUNT];
    private final float[] particleY = new float[PARTICLE_COUNT];
    private final float[] particleRadius = new float[PARTICLE_COUNT];
    private final float[] particleSpeed = new float[PARTICLE_COUNT];
    private final int[] particleAlpha = new int[PARTICLE_COUNT];
    private final boolean[] particleIsStar = new boolean[PARTICLE_COUNT];

    private final float[] confettiX = new float[CONFETTI_COUNT];
    private final float[] confettiY = new float[CONFETTI_COUNT];
    private final float[] confettiVy = new float[CONFETTI_COUNT];
    private final float[] confettiVx = new float[CONFETTI_COUNT];
    private final int[] confettiColor = new int[CONFETTI_COUNT];
    private long confettiUntilMs = 0L;

    private final float[] heartX = new float[6];
    private final float[] heartPhase = new float[6];

    // Clock formatting
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("h:mm a", Locale.getDefault());
    private final SimpleDateFormat bigHourMinFormat = new SimpleDateFormat("h:mm", Locale.getDefault());
    private final SimpleDateFormat secFormat = new SimpleDateFormat("ss", Locale.US);
    private final SimpleDateFormat amPmFormat = new SimpleDateFormat("a", Locale.US);
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("EEE, MMM d", Locale.getDefault());
    private final Date reusableDate = new Date();
    private String cachedTimeStr = "";
    private String cachedBigHourMin = "";
    private String cachedSecStr = "";
    private String cachedAmPmStr = "";
    private String cachedDateStr = "";
    private long lastClockUpdateMs = 0L;

    // Core state
    private boolean animating = false;
    private long lastFrameMs = 0L;
    private float elapsedSec = 0f;
    private float lastDt = 0.016f;

    private DeskMode deskMode = DeskMode.BUDDY;
    private FacePack facePack = FacePack.STAR_SPIRIT;
    private BuddyTheme theme = BuddyTheme.SKY_CYAN;
    private BuddyAccessory accessory = BuddyAccessory.CAT_EARS;
    private BuddyMood currentMood = BuddyMood.NEUTRAL;
    private long moodStartedMs = SystemClock.uptimeMillis();
    private long moodExpiresAtMs = 0L;
    private long lastInteractionMs = SystemClock.uptimeMillis();
    private long lastPetSoundMs = 0L;

    private float lookX = 0f;
    private float lookY = 0f;
    private float targetLookX = 0f;
    private float targetLookY = 0f;
    private long nextLookSwitchMs = 0L;
    private long nextAutoLifeMs = 0L;
    private int tapCycleIndex = 0;

    // RoboEyes-inspired smooth morphing interpolation states
    private float curEyeScaleLX = 1f;
    private float curEyeScaleLY = 1f;
    private float curEyeScaleRX = 1f;
    private float curEyeScaleRY = 1f;
    private float curHappyBottom = 0f;
    private float curTiredTop = 0f;
    private float curAngryTilt = 0f;
    private float curSadTilt = 0f;
    private float curHeadTiltDeg = 0f;
    private float curLeftOpen = 1f;
    private float curRightOpen = 1f;

    private float blinkProgress = 0f;
    private boolean blinking = false;
    private boolean doubleBlinkPending = false;
    private long nextBlinkMs = 0L;

    private boolean fingerActive = false;
    private boolean draggedDuringTouch = false;
    private float downX = 0f;
    private float downY = 0f;

    private String statusText = "";
    private long statusExpiresAtMs = 0L;
    private String lastQuote = "";

    // Settings & stats
    private int batteryPercent = 100;
    private boolean isCharging = false;
    private boolean muted = false;
    private boolean keepAwake = true;
    private boolean nightDim = false;
    private boolean waterReminderOn = true;
    private boolean autoShowOn = true;
    private boolean autoClockPreviewActive = false;
    private float clockTransition = 0f;
    private long nextAutoShowToggleMs = SystemClock.uptimeMillis() + AUTO_SHOW_BUDDY_MS;
    private long nextTickerMs = SystemClock.uptimeMillis() + 6_000L;
    private int tickerIndex = 0;
    private long nextWaterReminderMs = SystemClock.uptimeMillis() + WATER_INTERVAL_MS;
    private int xp = 0;
    private int todayFocusMinutes = 0;
    private int todayFocusSessions = 0;
    private String weatherSummary = "";
    private boolean weatherRainy = false;
    private boolean weatherCold = false;
    private final Calendar calendar = Calendar.getInstance();

    // Pomodoro Focus state
    private int focusMinutes = 25;
    private long focusRemainingMs = 25 * 60_000L;
    private boolean focusRunning = false;
    private long lastFocusTickMs = 0L;

    // Lamp state
    private int lampPresetIndex = 0;
    private float lampBrightness = 0.85f;

    // Mini-game state
    private String rpsHeadline = "Pick Rock, Paper, or Scissors!";
    private String rpsDetail = "Win to earn +10 XP";
    private String luckResult = "Tap Coin or Dice for a quick roll!";

    private final Runnable frameRunnable = new Runnable() {
        @Override
        public void run() {
            if (!animating) {
                return;
            }
            stepAnimation();
            invalidate();
            postOnAnimation(this);
        }
    };

    public BuddyFaceView(Context context,
                         SoundEffects soundEffects,
                         AmbientSoundPlayer ambientPlayer,
                         VoiceHelper voiceHelper,
                         HostCallbacks hostCallbacks) {
        super(context);
        this.soundEffects = soundEffects;
        this.ambientPlayer = ambientPlayer;
        this.voiceHelper = voiceHelper;
        this.webFaceRenderer = new WebFaceRenderer(context);
        this.hostCallbacks = hostCallbacks;
        this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        for (int i = 0; i < modeBtnRects.length; i++) {
            modeBtnRects[i] = new RectF();
        }
        for (int i = 0; i < lampPresetRects.length; i++) {
            lampPresetRects[i] = new RectF();
        }

        initPaints();
        initParticles();
        initHearts();
        scheduleNextBlink(SystemClock.uptimeMillis());
        scheduleNextLook(SystemClock.uptimeMillis());
        scheduleNextAutoLife(SystemClock.uptimeMillis());

        this.gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (!menuOpen && !otaCardOpen && deskMode == DeskMode.BUDDY && !isOnTopButton(e.getX(), e.getY())) {
                    toggleCoolMode();
                    return true;
                }
                return false;
            }
        });

        showStatus("Pet my head or tap Menu for modes & themes!", 3600L);
    }

    private void initPaints() {
        eyePaint.setStyle(Paint.Style.FILL);
        eyeGlowPaint.setStyle(Paint.Style.FILL);
        highlightPaint.setStyle(Paint.Style.FILL);
        highlightPaint.setColor(Color.WHITE);

        mouthPaint.setStyle(Paint.Style.STROKE);
        mouthPaint.setStrokeCap(Paint.Cap.ROUND);
        mouthPaint.setStrokeJoin(Paint.Join.ROUND);

        blushPaint.setStyle(Paint.Style.FILL);
        particlePaint.setStyle(Paint.Style.FILL);
        hudBgPaint.setStyle(Paint.Style.FILL);
        hudBorderPaint.setStyle(Paint.Style.STROKE);
        framePaint.setStyle(Paint.Style.STROKE);

        hudTextPaint.setColor(TEXT_PRIMARY);
        hudTextPaint.setTextAlign(Paint.Align.CENTER);
        hudTextPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        menuLabelPaint.setColor(TEXT_MUTED);
        menuLabelPaint.setTextAlign(Paint.Align.LEFT);
        menuLabelPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        clockPaint.setColor(TEXT_PRIMARY);
        clockPaint.setTextAlign(Paint.Align.LEFT);
        clockPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        datePaint.setColor(TEXT_MUTED);
        datePaint.setTextAlign(Paint.Align.LEFT);

        bigClockPaint.setColor(TEXT_PRIMARY);
        bigClockPaint.setTextAlign(Paint.Align.LEFT);
        bigClockPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        coolLensPaint.setStyle(Paint.Style.FILL);
        coolLensPaint.setColor(COOL_LENS);

        coolRimPaint.setStyle(Paint.Style.STROKE);
        coolRimPaint.setStrokeJoin(Paint.Join.ROUND);
        coolRimPaint.setColor(COOL_RIM);

        sleepZPaint.setTextAlign(Paint.Align.CENTER);
        sleepZPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        ringBgPaint.setStyle(Paint.Style.STROKE);
        ringBgPaint.setStrokeCap(Paint.Cap.ROUND);

        ringFgPaint.setStyle(Paint.Style.STROKE);
        ringFgPaint.setStrokeCap(Paint.Cap.ROUND);

        dimOverlayPaint.setStyle(Paint.Style.FILL);
        dimOverlayPaint.setColor(Color.argb(145, 0, 0, 0));

        menuBackdropPaint.setStyle(Paint.Style.FILL);
        menuBackdropPaint.setColor(Color.argb(175, 2, 4, 10));
    }

    private void initParticles() {
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            particleX[i] = random.nextFloat();
            particleY[i] = random.nextFloat();
            particleRadius[i] = 1.5f + random.nextFloat() * 3.4f;
            particleSpeed[i] = 0.012f + random.nextFloat() * 0.028f;
            particleAlpha[i] = 24 + random.nextInt(65);
            particleIsStar[i] = (i % 4 == 0);
        }
    }

    private void initHearts() {
        for (int i = 0; i < heartX.length; i++) {
            heartX[i] = (i - 2.5f) * 0.16f;
            heartPhase[i] = i / (float) heartX.length;
        }
    }

    private void triggerConfetti() {
        int[] palette = {
                theme.primaryColor, theme.brightColor, theme.blushColor,
                GOLD_CROWN, MINT_CHARGE
        };
        for (int i = 0; i < CONFETTI_COUNT; i++) {
            confettiX[i] = 0.15f + random.nextFloat() * 0.70f;
            confettiY[i] = -0.05f - random.nextFloat() * 0.25f;
            confettiVx[i] = (random.nextFloat() - 0.5f) * 0.18f;
            confettiVy[i] = 0.28f + random.nextFloat() * 0.35f;
            confettiColor[i] = palette[i % palette.length];
        }
        confettiUntilMs = SystemClock.uptimeMillis() + 3600L;
    }

    public void applySavedState(FacePack facePack, BuddyTheme theme, BuddyAccessory accessory, boolean muted,
                                boolean keepAwake, boolean nightDim, boolean waterOn,
                                boolean autoShowOn, int xp, int todayFocusMinutes,
                                int todayFocusSessions, String appVersionName) {
        this.facePack = facePack;
        this.theme = theme;
        this.accessory = accessory;
        this.muted = muted;
        this.keepAwake = keepAwake;
        this.nightDim = nightDim;
        this.waterReminderOn = waterOn;
        this.autoShowOn = autoShowOn;
        this.xp = xp;
        this.todayFocusMinutes = todayFocusMinutes;
        this.todayFocusSessions = todayFocusSessions;
        if (appVersionName != null) {
            this.otaCurrentVersion = appVersionName;
        }
        rebuildBgGlow(getWidth(), getHeight());
        invalidate();
    }

    public void setWeatherInfo(String summary, boolean rainy, boolean cold) {
        this.weatherSummary = summary != null ? summary : "";
        this.weatherRainy = rainy;
        this.weatherCold = cold;
        if (!this.weatherSummary.isEmpty() && deskMode == DeskMode.BUDDY && !menuOpen) {
            if (rainy) {
                showStatus("Rainy outside (" + this.weatherSummary + ") — cozy desk time!", 4200L);
            } else if (cold) {
                showStatus("Chilly outside (" + this.weatherSummary + ") — stay warm!", 4200L);
            } else {
                showStatus("Outside right now: " + this.weatherSummary, 3800L);
            }
        }
        invalidate();
    }

    public void startAnimation() {
        if (!animating) {
            animating = true;
            lastFrameMs = SystemClock.uptimeMillis();
            lastFocusTickMs = lastFrameMs;
            postOnAnimation(frameRunnable);
        }
    }

    public void stopAnimation() {
        animating = false;
        removeCallbacks(frameRunnable);
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
        invalidate();
    }

    public void setKeepAwake(boolean keepAwake) {
        this.keepAwake = keepAwake;
        invalidate();
    }

    public void setBatteryState(int percent, boolean charging, boolean justPluggedIn) {
        this.batteryPercent = percent;
        this.isCharging = charging;
        if (justPluggedIn) {
            lastInteractionMs = SystemClock.uptimeMillis();
            setMoodTemporary(BuddyMood.CHARGING, 3800L);
            showStatus("Powering up! (" + percent + "%)", 3000L);
            soundEffects.playChargingPowerUp();
            voiceHelper.speak("Powering up!");
        } else if (!charging && percent <= 20 && currentMood == BuddyMood.NEUTRAL) {
            showStatus("Battery low (" + percent + "%) — getting sleepy!", 2800L);
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        rebuildBgGlow(w, h);
        layoutAllControls(w, h);
    }

    private void rebuildBgGlow(int w, int h) {
        if (w <= 0 || h <= 0) {
            return;
        }
        int glowCenter = Color.argb(46, Color.red(theme.primaryColor),
                Color.green(theme.primaryColor), Color.blue(theme.primaryColor));
        bgGlowPaint.setShader(new RadialGradient(
                w * 0.5f, h * 0.48f, Math.max(w, h) * 0.55f,
                glowCenter, theme.bgColor, Shader.TileMode.CLAMP
        ));
    }

    private void layoutAllControls(int w, int h) {
        float dp = getResources().getDisplayMetrics().density;
        float topScale = Math.min(1f, w / (540f * dp));
        float pad = 14f * dp;
        float topBtnH = 32f * dp * Math.max(0.85f, topScale);
        float gap = 8f * dp;

        // Top-right minimal HUD: single Menu button + small battery badge
        float menuW = 86f * dp;
        menuBtnRect.set(w - pad - menuW, pad, w - pad, pad + topBtnH);

        float batW = 64f * dp;
        batteryPillRect.set(menuBtnRect.left - gap - batW, pad, menuBtnRect.left - gap, pad + topBtnH);

        // Single centered Menu overlay card
        float menuScale = Math.min(1f, Math.min(w / (560f * dp), h / (325f * dp)));
        float cardW = Math.min(w - 28f * dp, 520f * dp);
        float mPad = 14f * dp * menuScale;
        float mGap = 7f * dp * menuScale;
        float rowH = 31f * dp * menuScale;
        float labelH = 14f * dp * menuScale;
        float headerH = 26f * dp * menuScale;

        float cardH = mPad + headerH + mGap * 1.2f
                + labelH + rowH + mGap * 1.2f
                + labelH + rowH + mGap * 1.2f
                + labelH + rowH + mGap + rowH + mPad;

        float cardLeft = (w - cardW) * 0.5f;
        float cardTop = (h - cardH) * 0.5f;
        menuCardRect.set(cardLeft, cardTop, cardLeft + cardW, cardTop + cardH);

        float innerLeft = cardLeft + mPad;
        float innerW = cardW - mPad * 2f;
        float y = cardTop + mPad;

        // Header + OTA button + Close X
        menuHeaderY = y + headerH * 0.72f;
        float closeSize = 28f * dp * menuScale;
        menuCloseRect.set(cardLeft + cardW - mPad - closeSize, y, cardLeft + cardW - mPad, y + closeSize);
        float otaBtnW = 92f * dp * menuScale;
        menuOtaRect.set(menuCloseRect.left - mGap - otaBtnW, y, menuCloseRect.left - mGap, y + closeSize);
        y += headerH + mGap * 1.2f;

        // Section 1: Modes (5 buttons)
        menuModeLabelY = y + labelH * 0.75f;
        y += labelH;
        int modeCount = DeskMode.values().length;
        float modeBtnW = (innerW - mGap * (modeCount - 1)) / modeCount;
        for (int i = 0; i < modeCount; i++) {
            float bx = innerLeft + i * (modeBtnW + mGap);
            modeBtnRects[i].set(bx, y, bx + modeBtnW, y + rowH);
        }
        y += rowH + mGap * 1.2f;

        // Section 2: Style & Fun (5 buttons)
        menuStyleLabelY = y + labelH * 0.75f;
        y += labelH;
        float styleW = (innerW - mGap * 4f) / 5f;
        facePackBtnRect.set(innerLeft, y, innerLeft + styleW, y + rowH);
        themeBtnRect.set(facePackBtnRect.right + mGap, y, facePackBtnRect.right + mGap + styleW, y + rowH);
        hatBtnRect.set(themeBtnRect.right + mGap, y, themeBtnRect.right + mGap + styleW, y + rowH);
        sleepBtnRect.set(hatBtnRect.right + mGap, y, hatBtnRect.right + mGap + styleW, y + rowH);
        quoteBtnRect.set(sleepBtnRect.right + mGap, y, sleepBtnRect.right + mGap + styleW, y + rowH);
        y += rowH + mGap * 1.2f;

        // Section 3: Audio & Desk (Row 3A: 4 buttons, Row 3B: 3 buttons)
        menuAudioLabelY = y + labelH * 0.75f;
        y += labelH;
        float audio4W = (innerW - mGap * 3f) / 4f;
        soundBtnRect.set(innerLeft, y, innerLeft + audio4W, y + rowH);
        voiceBtnRect.set(soundBtnRect.right + mGap, y, soundBtnRect.right + mGap + audio4W, y + rowH);
        ambientBtnRect.set(voiceBtnRect.right + mGap, y, voiceBtnRect.right + mGap + audio4W, y + rowH);
        waterBtnRect.set(ambientBtnRect.right + mGap, y, ambientBtnRect.right + mGap + audio4W, y + rowH);
        y += rowH + mGap;
        float audio3W = (innerW - mGap * 2f) / 3f;
        autoShowBtnRect.set(innerLeft, y, innerLeft + audio3W, y + rowH);
        dimBtnRect.set(autoShowBtnRect.right + mGap, y, autoShowBtnRect.right + mGap + audio3W, y + rowH);
        awakeBtnRect.set(dimBtnRect.right + mGap, y, dimBtnRect.right + mGap + audio3W, y + rowH);

        // OTA Update card layout
        float otaW = Math.min(w - 40f * dp, 420f * dp);
        float otaH = Math.min(h - 36f * dp, 210f * dp * menuScale);
        float otaLeft = (w - otaW) * 0.5f;
        float otaTop = (h - otaH) * 0.5f;
        otaCardRect.set(otaLeft, otaTop, otaLeft + otaW, otaTop + otaH);
        float otaPad = 18f * dp * menuScale;
        float otaBarY = otaTop + otaH * 0.56f;
        otaProgressTrackRect.set(otaLeft + otaPad, otaBarY, otaLeft + otaW - otaPad, otaBarY + 12f * dp * menuScale);
        float otaBtnY = otaTop + otaH - otaPad - 34f * dp * menuScale;
        float otaBtnH = 34f * dp * menuScale;
        float otaCloseW = 96f * dp * menuScale;
        otaCloseBtnRect.set(otaLeft + otaW - otaPad - otaCloseW, otaBtnY, otaLeft + otaW - otaPad, otaBtnY + otaBtnH);
        otaPrimaryBtnRect.set(otaLeft + otaPad, otaBtnY, otaCloseBtnRect.left - 10f * dp, otaBtnY + otaBtnH);

        // Mode-specific controls (Focus, Lamp, Games)
        float modeBtnH = 34f * dp * Math.max(0.85f, topScale);
        float focusPanelX = w * 0.56f;
        float focusPanelW = w * 0.36f;
        float fBtnW = (focusPanelW - 2 * gap) / 3f;
        float fRow1Y = h * 0.58f;
        focus15Rect.set(focusPanelX, fRow1Y, focusPanelX + fBtnW, fRow1Y + modeBtnH);
        focus25Rect.set(focus15Rect.right + gap, fRow1Y, focus15Rect.right + gap + fBtnW, fRow1Y + modeBtnH);
        focus50Rect.set(focus25Rect.right + gap, fRow1Y, focus25Rect.right + gap + fBtnW, fRow1Y + modeBtnH);

        float fRow2Y = fRow1Y + modeBtnH + gap * 1.3f;
        float halfW = (focusPanelW - gap) * 0.5f;
        focusStartRect.set(focusPanelX, fRow2Y, focusPanelX + halfW, fRow2Y + modeBtnH * 1.15f);
        focusResetRect.set(focusStartRect.right + gap, fRow2Y, focusStartRect.right + gap + halfW, fRow2Y + modeBtnH * 1.15f);

        float lampChipW = 72f * dp * Math.max(0.85f, topScale);
        float totalLampW = LAMP_COLORS.length * lampChipW + (LAMP_COLORS.length - 1) * gap;
        float lx = (w - totalLampW) * 0.5f;
        float ly = h * 0.56f;
        for (int i = 0; i < LAMP_COLORS.length; i++) {
            lampPresetRects[i].set(lx + i * (lampChipW + gap), ly, lx + i * (lampChipW + gap) + lampChipW, ly + modeBtnH);
        }
        float bW = 98f * dp * Math.max(0.85f, topScale);
        float by = ly + modeBtnH + gap * 1.5f;
        lampDimmerRect.set(w * 0.5f - bW - gap * 0.5f, by, w * 0.5f - gap * 0.5f, by + modeBtnH);
        lampBrighterRect.set(w * 0.5f + gap * 0.5f, by, w * 0.5f + gap * 0.5f + bW, by + modeBtnH);

        float gTop = h * 0.58f;
        float rpsW = 74f * dp * Math.max(0.82f, topScale);
        float rpsTotal = rpsW * 3 + gap * 2;
        float rpsStart = w * 0.28f - rpsTotal * 0.5f;
        rpsRockRect.set(rpsStart, gTop, rpsStart + rpsW, gTop + modeBtnH * 1.15f);
        rpsPaperRect.set(rpsRockRect.right + gap, gTop, rpsRockRect.right + gap + rpsW, gTop + modeBtnH * 1.15f);
        rpsScissorsRect.set(rpsPaperRect.right + gap, gTop, rpsPaperRect.right + gap + rpsW, gTop + modeBtnH * 1.15f);

        float luckW = 98f * dp * Math.max(0.82f, topScale);
        float luckStart = w * 0.74f - (luckW * 2 + gap) * 0.5f;
        coinFlipRect.set(luckStart, gTop, luckStart + luckW, gTop + modeBtnH * 1.15f);
        diceRollRect.set(coinFlipRect.right + gap, gTop, coinFlipRect.right + gap + luckW, gTop + modeBtnH * 1.15f);
    }

    private void stepAnimation() {
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;
        lastDt = dt;
        elapsedSec += dt;
        cuteBuddyRenderer.stepSpring(dt);
        boolean freeRoamAllowed = (deskMode == DeskMode.BUDDY && clockTransition < 0.08f
                && !menuOpen && currentMood != BuddyMood.SLEEPY);
        starSpiritRenderer.stepSpring(dt, freeRoamAllowed);
        fluffyPuppyRenderer.stepSpring(dt);

        float targetClockT = (deskMode == DeskMode.CLOCK
                || (deskMode == DeskMode.BUDDY && autoClockPreviewActive)) ? 1f : 0f;
        float maxStep = dt * 1.45f;
        if (clockTransition < targetClockT) {
            clockTransition = Math.min(targetClockT, clockTransition + maxStep);
        } else if (clockTransition > targetClockT) {
            clockTransition = Math.max(targetClockT, clockTransition - maxStep);
        }

        if (moodExpiresAtMs > 0L && now >= moodExpiresAtMs) {
            moodExpiresAtMs = 0L;
            if (currentMood != BuddyMood.COOL && currentMood != BuddyMood.SLEEPY && currentMood != BuddyMood.FOCUSED) {
                currentMood = focusRunning ? BuddyMood.FOCUSED : BuddyMood.NEUTRAL;
            }
        }

        // Only auto-sleep late at night (11:30 PM - 6:00 AM) after 5 mins untouched; stay active all day!
        if (deskMode == DeskMode.BUDDY && !menuOpen && !isCharging && currentMood == BuddyMood.NEUTRAL
                && isLateNight() && (now - lastInteractionMs) > NIGHT_IDLE_SLEEP_MS) {
            currentMood = BuddyMood.SLEEPY;
            autoClockPreviewActive = false;
            soundEffects.playSleepyYawn();
        }

        // AutoShow smart desk cycle: Buddy smoothly summons & presents the minimal Clock view
        if (autoShowOn && deskMode == DeskMode.BUDDY && !menuOpen && !otaCardOpen
                && currentMood != BuddyMood.SLEEPY && now >= nextAutoShowToggleMs) {
            autoClockPreviewActive = !autoClockPreviewActive;
            nextAutoShowToggleMs = now + (autoClockPreviewActive ? AUTO_SHOW_CLOCK_MS : AUTO_SHOW_BUDDY_MS);
            if (autoClockPreviewActive) {
                setMoodTemporary(BuddyMood.STARRY, 2000L);
            } else {
                setMoodTemporary(BuddyMood.WINK, 1400L);
            }
        } else if (!autoShowOn || deskMode != DeskMode.BUDDY || currentMood == BuddyMood.SLEEPY) {
            autoClockPreviewActive = false;
        }

        // Auto-rotating useful desk ticker (coaching, focus stats, posture, weather, quotes)
        if (deskMode == DeskMode.BUDDY && !menuOpen && !otaCardOpen
                && currentMood != BuddyMood.SLEEPY && now >= nextTickerMs) {
            nextTickerMs = now + AUTO_TICKER_INTERVAL_MS;
            if (now >= statusExpiresAtMs) {
                showStatus(buildNextUsefulTicker(), 9_500L);
            }
        }

        if (waterReminderOn && now >= nextWaterReminderMs) {
            nextWaterReminderMs = now + WATER_INTERVAL_MS;
            showStatus("Hydration check! Sip some water 💧", 4500L);
            soundEffects.playWaterDrop();
            voiceHelper.speak("Time for a sip of water!");
        }

        if (focusRunning) {
            long elapsedFocus = now - lastFocusTickMs;
            lastFocusTickMs = now;
            focusRemainingMs -= elapsedFocus;
            if (focusRemainingMs <= 0L) {
                focusRemainingMs = 0L;
                focusRunning = false;
                todayFocusMinutes += focusMinutes;
                todayFocusSessions += 1;
                if (hostCallbacks != null) {
                    hostCallbacks.onFocusSessionCompleted(focusMinutes);
                }
                addXp(50);
                setMoodTemporary(BuddyMood.CELEBRATE, 4500L);
                triggerConfetti();
                showStatus("Focus complete! +50 XP! Today: " + todayFocusMinutes + "m", 5500L);
                soundEffects.playPomodoroComplete();
                voiceHelper.speak("Focus session complete! Great job!");
            }
        } else {
            lastFocusTickMs = now;
        }

        // Autonomous lifelike idle skits & expressions so Buddy feels active on your desk
        if (deskMode == DeskMode.BUDDY && !menuOpen && !otaCardOpen && !fingerActive
                && currentMood == BuddyMood.NEUTRAL && now >= nextAutoLifeMs) {
            scheduleNextAutoLife(now);
            int roll = random.nextInt(6);
            if (roll == 0) {
                setMoodTemporary(BuddyMood.WINK, 1900L);
            } else if (roll == 1) {
                // Check the corner clock!
                setMoodTemporary(BuddyMood.CURIOUS, 2400L);
                targetLookX = -0.78f;
                targetLookY = -0.68f;
            } else if (roll == 2) {
                setMoodTemporary(BuddyMood.SILLY, 2100L);
            } else if (roll == 3) {
                // Mini study/reading skit
                setMoodTemporary(BuddyMood.FOCUSED, 3200L);
                targetLookX = -0.45f;
                targetLookY = 0.25f;
            } else if (roll == 4) {
                setMoodTemporary(BuddyMood.HAPPY, 2500L);
            } else {
                // Curious peek right
                setMoodTemporary(BuddyMood.CURIOUS, 2300L);
                targetLookX = 0.80f;
                targetLookY = -0.10f;
            }
        }

        // RoboEyes-style smooth morphing & 3D perspective gaze interpolation
        float targetScaleLX = 1f;
        float targetScaleLY = 1f;
        float targetScaleRX = 1f;
        float targetScaleRY = 1f;
        float targetHappyBottom = 0f;
        float targetTiredTop = 0f;
        float targetAngryTilt = 0f;
        float targetSadTilt = 0f;
        float targetHeadTilt = 0f;
        float targetLeftOpen = 1f;
        float targetRightOpen = 1f;

        // 3D perspective head-turn illusion when looking left or right
        if (lookX < -0.25f) {
            float p = Math.min(1f, (-lookX - 0.25f) / 0.75f);
            targetScaleLX += 0.14f * p;
            targetScaleLY += 0.14f * p;
            targetScaleRX -= 0.08f * p;
            targetScaleRY -= 0.08f * p;
            targetHeadTilt = -3.2f * p;
        } else if (lookX > 0.25f) {
            float p = Math.min(1f, (lookX - 0.25f) / 0.75f);
            targetScaleRX += 0.14f * p;
            targetScaleRY += 0.14f * p;
            targetScaleLX -= 0.08f * p;
            targetScaleLY -= 0.08f * p;
            targetHeadTilt = 3.2f * p;
        }

        switch (currentMood) {
            case HAPPY:
            case EXCITED:
                targetHappyBottom = 0.52f;
                break;
            case SHY:
            case COZY:
                targetHappyBottom = 0.62f;
                targetHeadTilt = (currentMood == BuddyMood.SHY ? -4.5f : 2.5f);
                break;
            case POUTY:
                targetAngryTilt = 0.65f;
                targetScaleLY *= 0.80f;
                targetScaleRY *= 0.80f;
                targetHeadTilt = -3.0f;
                break;
            case DIZZY:
                targetScaleLX *= 1.10f;
                targetScaleRY *= 0.85f;
                targetHeadTilt = (float) Math.sin(elapsedSec * 7.5f) * 8.0f;
                break;
            case STARRY:
                targetScaleLX = 1.20f;
                targetScaleLY = 1.22f;
                targetScaleRX = 1.20f;
                targetScaleRY = 1.22f;
                break;
            case CURIOUS:
                targetScaleLX *= 1.12f;
                targetScaleLY *= 1.14f;
                targetScaleRX *= 0.92f;
                targetScaleRY *= 0.92f;
                targetHeadTilt = (lookX >= 0f ? 5.5f : -5.5f);
                break;
            case CONFUSED:
                targetScaleLX *= 1.16f;
                targetScaleLY *= 1.16f;
                targetScaleRX *= 0.78f;
                targetScaleRY *= 0.78f;
                targetHeadTilt = (float) Math.sin(elapsedSec * 3.5f) * 5.0f;
                break;
            case SURPRISED:
                targetScaleLX = 1.24f;
                targetScaleLY = 1.26f;
                targetScaleRX = 1.24f;
                targetScaleRY = 1.26f;
                break;
            case ANNOYED:
                targetAngryTilt = 1.0f;
                targetScaleLY *= 0.72f;
                targetScaleRY *= 0.72f;
                break;
            case SAD:
                targetSadTilt = 1.0f;
                targetTiredTop = 0.35f;
                targetHeadTilt = -3.5f;
                break;
            case SLEEPY:
                targetTiredTop = 0.72f;
                targetLeftOpen = 0.22f;
                targetRightOpen = 0.22f;
                targetHeadTilt = (float) Math.sin(elapsedSec * 1.1f) * 3.0f;
                break;
            case WINK:
                targetLeftOpen = 0.14f;
                targetHappyBottom = 0.28f;
                targetHeadTilt = -4.0f;
                break;
            case SILLY:
                targetHappyBottom = 0.45f;
                targetHeadTilt = (float) Math.sin(elapsedSec * 6f) * 4.0f;
                break;
            case FOCUSED:
                targetScaleLY *= 0.82f;
                targetScaleRY *= 0.82f;
                break;
            default:
                break;
        }

        float morphRate = Math.min(1f, dt * 10.5f);
        curEyeScaleLX += (targetScaleLX - curEyeScaleLX) * morphRate;
        curEyeScaleLY += (targetScaleLY - curEyeScaleLY) * morphRate;
        curEyeScaleRX += (targetScaleRX - curEyeScaleRX) * morphRate;
        curEyeScaleRY += (targetScaleRY - curEyeScaleRY) * morphRate;
        curHappyBottom += (targetHappyBottom - curHappyBottom) * morphRate;
        curTiredTop += (targetTiredTop - curTiredTop) * morphRate;
        curAngryTilt += (targetAngryTilt - curAngryTilt) * morphRate;
        curSadTilt += (targetSadTilt - curSadTilt) * morphRate;
        curHeadTiltDeg += (targetHeadTilt - curHeadTiltDeg) * morphRate;
        curLeftOpen += (targetLeftOpen - curLeftOpen) * morphRate;
        curRightOpen += (targetRightOpen - curRightOpen) * morphRate;

        float lerpRate = Math.min(1f, dt * 8.5f);
        lookX += (targetLookX - lookX) * lerpRate;
        lookY += (targetLookY - lookY) * lerpRate;

        if (!fingerActive && clockTransition > 0.25f) {
            targetLookX = -0.82f;
            targetLookY = -0.05f;
        } else if (!fingerActive && now >= nextLookSwitchMs) {
            if (currentMood == BuddyMood.SLEEPY || currentMood == BuddyMood.COOL) {
                targetLookX = 0f;
                targetLookY = 0f;
            } else if (random.nextFloat() < 0.28f) {
                targetLookX = 0f;
                targetLookY = 0f;
            } else {
                targetLookX = (random.nextFloat() * 2f - 1f) * 0.85f;
                targetLookY = (random.nextFloat() * 2f - 1f) * 0.50f;
            }
            scheduleNextLook(now);
        }

        if (!blinking && now >= nextBlinkMs && currentMood != BuddyMood.SLEEPY) {
            blinking = true;
            blinkProgress = 0f;
        }
        if (blinking) {
            blinkProgress += dt * 7.8f;
            if (blinkProgress >= 2f) {
                blinking = false;
                blinkProgress = 0f;
                if (doubleBlinkPending) {
                    doubleBlinkPending = false;
                    blinking = true;
                } else {
                    scheduleNextBlink(now);
                }
            }
        }

        for (int i = 0; i < PARTICLE_COUNT; i++) {
            particleY[i] -= particleSpeed[i] * dt;
            if (particleY[i] < -0.06f) {
                particleY[i] = 1.06f;
                particleX[i] = random.nextFloat();
            }
        }

        if (now < confettiUntilMs) {
            for (int i = 0; i < CONFETTI_COUNT; i++) {
                confettiX[i] += confettiVx[i] * dt;
                confettiY[i] += confettiVy[i] * dt;
            }
        }

        if (now - lastClockUpdateMs >= 500L || cachedTimeStr.isEmpty()) {
            lastClockUpdateMs = now;
            reusableDate.setTime(System.currentTimeMillis());
            cachedTimeStr = timeFormat.format(reusableDate);
            cachedBigHourMin = bigHourMinFormat.format(reusableDate);
            cachedSecStr = secFormat.format(reusableDate);
            cachedAmPmStr = amPmFormat.format(reusableDate).toUpperCase(Locale.US);
            cachedDateStr = dateFormat.format(reusableDate).toUpperCase(Locale.US);
        }
    }

    private void scheduleNextBlink(long now) {
        nextBlinkMs = now + 2300L + random.nextInt(3200);
        doubleBlinkPending = random.nextFloat() < 0.24f;
    }

    private void scheduleNextLook(long now) {
        nextLookSwitchMs = now + 1700L + random.nextInt(2400);
    }

    private void scheduleNextAutoLife(long now) {
        nextAutoLifeMs = now + 7500L + random.nextInt(6500);
    }

    private boolean isLateNight() {
        calendar.setTimeInMillis(System.currentTimeMillis());
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        return hour >= 23 || hour < 6;
    }

    private String buildNextUsefulTicker() {
        calendar.setTimeInMillis(System.currentTimeMillis());
        int hour = calendar.get(Calendar.HOUR_OF_DAY);
        int minute = calendar.get(Calendar.MINUTE);
        int slot = tickerIndex % 5;
        tickerIndex++;

        if (slot == 0) {
            if (!weatherSummary.isEmpty()) {
                return "Weather outside: " + weatherSummary;
            }
            return "Time check: " + (60 - minute) + "m left in this hour";
        } else if (slot == 1) {
            if (todayFocusMinutes > 0) {
                return "Today's Focus: " + todayFocusMinutes + "m (" + todayFocusSessions + " sessions) • Keep going!";
            }
            return "Ready for a 25m study sprint? Open Menu -> Focus";
        } else if (slot == 2) {
            if (waterReminderOn) {
                long minsLeft = Math.max(1L, (nextWaterReminderMs - SystemClock.uptimeMillis()) / 60_000L);
                return "Next water break in " + minsLeft + "m • Stay hydrated 💧";
            }
            return "20-20-20 Eye Rule: Look 20 ft away for 20s!";
        } else if (slot == 3) {
            if (hour >= 6 && hour < 12) {
                return "Good morning! Prioritize your #1 goal today.";
            } else if (hour >= 12 && hour < 17) {
                return "Afternoon check-in: Stretch your back & relax shoulders!";
            } else if (hour >= 17 && hour < 22) {
                return "Evening focus! Put on Rain or Cozy Hum in Menu.";
            } else {
                return "Late night mode — take care of your eyes & rest soon!";
            }
        } else {
            lastQuote = QuoteRepository.nextRandom(lastQuote);
            return lastQuote;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        float dp = getResources().getDisplayMetrics().density;

        if (deskMode == DeskMode.LAMP) {
            drawLampMode(canvas, w, h, dp);
            drawMinimalTopHud(canvas, w, h, dp);
            if (menuOpen) {
                drawMenuOverlay(canvas, w, h, dp);
            } else if (otaCardOpen) {
                drawOtaOverlay(canvas, w, h, dp);
            }
            if (nightDim) {
                canvas.drawRect(0, 0, w, h, dimOverlayPaint);
            }
            return;
        }

        boolean puppySkyActive = (facePack == FacePack.FLUFFY_PUPPY && deskMode == DeskMode.BUDDY);
        if (puppySkyActive) {
            fluffyPuppyRenderer.drawSkyBackdrop(canvas, w, h, elapsedSec, dp);
        } else if (facePack == FacePack.STAR_SPIRIT) {
            starSpiritRenderer.drawNightBackdrop(canvas, w, h, elapsedSec, dp);
            drawParticles(canvas, w, h, dp);
        } else {
            canvas.drawColor(theme.bgColor);
            canvas.drawRect(0, 0, w, h, bgGlowPaint);
            drawVisorFrame(canvas, w, h, dp);
            drawParticles(canvas, w, h, dp);
        }

        // Burn-in safe pixel shift
        float driftX = (float) Math.sin(elapsedSec * 0.08f) * 2.5f * dp;
        float driftY = (float) Math.cos(elapsedSec * 0.06f) * 2.0f * dp;

        canvas.save();
        canvas.translate(driftX, driftY);
        switch (deskMode) {
            case FOCUS:
                drawFocusMode(canvas, w, h, dp);
                break;
            case GAMES:
                drawGamesMode(canvas, w, h, dp);
                break;
            case CLOCK:
            case BUDDY:
            default:
                drawBuddyAndAnimatedClock(canvas, w, h, dp);
                break;
        }
        canvas.restore();

        if (SystemClock.uptimeMillis() < confettiUntilMs) {
            drawConfetti(canvas, w, h, dp);
        }

        drawMinimalTopHud(canvas, w, h, dp);
        drawStatusToast(canvas, w, h, dp);

        if (menuOpen) {
            drawMenuOverlay(canvas, w, h, dp);
        } else if (otaCardOpen) {
            drawOtaOverlay(canvas, w, h, dp);
        }

        if (nightDim) {
            canvas.drawRect(0, 0, w, h, dimOverlayPaint);
        }
    }

    private void drawVisorFrame(Canvas canvas, int w, int h, float dp) {
        if (facePack == FacePack.NEKO_BOT) {
            cuteBuddyRenderer.drawCatVisorFrame(canvas, w, h, theme, currentMood, elapsedSec, dp);
            return;
        }
        framePaint.setColor(theme.primaryColor);
        framePaint.setAlpha(36);
        framePaint.setStrokeWidth(1.5f * dp);
        float inset = 6f * dp;
        tempRect.set(inset, inset, w - inset, h - inset);
        canvas.drawRoundRect(tempRect, 26f * dp, 26f * dp, framePaint);
    }

    private void drawParticles(Canvas canvas, int w, int h, float dp) {
        int baseColor = getMoodAccentColor();
        particlePaint.setColor(baseColor);
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            int alpha = currentMood == BuddyMood.SLEEPY ? particleAlpha[i] / 2 : particleAlpha[i];
            particlePaint.setAlpha(alpha);
            float px = particleX[i] * w;
            float py = particleY[i] * h;
            float r = particleRadius[i] * dp;
            if (particleIsStar[i]) {
                canvas.drawLine(px - r * 1.4f, py, px + r * 1.4f, py, particlePaint);
                canvas.drawLine(px, py - r * 1.4f, px, py + r * 1.4f, particlePaint);
                canvas.drawCircle(px, py, r * 0.55f, particlePaint);
            } else {
                canvas.drawCircle(px, py, r, particlePaint);
            }
        }
    }

    private void drawConfetti(Canvas canvas, int w, int h, float dp) {
        for (int i = 0; i < CONFETTI_COUNT; i++) {
            particlePaint.setColor(confettiColor[i]);
            particlePaint.setAlpha(235);
            float cx = confettiX[i] * w;
            float cy = confettiY[i] * h;
            tempRect.set(cx - 4f * dp, cy - 2.5f * dp, cx + 4f * dp, cy + 2.5f * dp);
            canvas.drawRoundRect(tempRect, 1.5f * dp, 1.5f * dp, particlePaint);
        }
    }

    private void drawFace(Canvas canvas, float centerX, float eyeCenterY, float base, float dp, boolean fullAccessories) {
        float eyeSpacing = base * 0.37f;
        float eyeW = base * 0.27f;
        float eyeH = base * 0.34f;

        float breathY = (float) Math.sin(elapsedSec * 2.2f) * 3f * dp;
        if (currentMood == BuddyMood.GIGGLE || currentMood == BuddyMood.CELEBRATE) {
            breathY += (float) Math.abs(Math.sin(elapsedSec * 13f)) * -8f * dp;
        } else if (currentMood == BuddyMood.HAPPY || currentMood == BuddyMood.LOVE) {
            breathY += (float) Math.sin(elapsedSec * 5.5f) * 4f * dp;
        }

        float gazeShiftX = lookX * (eyeW * 0.22f);
        float gazeShiftY = lookY * (eyeH * 0.16f);

        float leftEyeX = centerX - eyeSpacing + gazeShiftX;
        float rightEyeX = centerX + eyeSpacing + gazeShiftX;
        float eyesY = eyeCenterY + breathY + gazeShiftY;

        canvas.save();
        canvas.rotate(curHeadTiltDeg, centerX, eyeCenterY);

        if (facePack == FacePack.FLUFFY_PUPPY) {
            canvas.restore();
            boolean musicPlaying = ambientPlayer.getMode() != AmbientSoundPlayer.AmbientMode.OFF;
            fluffyPuppyRenderer.draw(
                    canvas, currentMood, theme,
                    centerX, eyeCenterY, base,
                    lookX, lookY, blinking, blinkProgress,
                    elapsedSec, musicPlaying, dp
            );
            if ((currentMood == BuddyMood.LOVE || currentMood == BuddyMood.COZY) && fullAccessories) {
                drawFloatingHearts(canvas, centerX, eyeCenterY - base * 0.22f, base, dp);
            }
            if (currentMood == BuddyMood.SLEEPY) {
                drawFloatingZzz(canvas, centerX + base * 0.30f, eyeCenterY - base * 0.16f, base, dp);
            }
            return;
        }

        if (facePack == FacePack.STAR_SPIRIT) {
            canvas.restore();
            boolean musicPlaying = ambientPlayer.getMode() != AmbientSoundPlayer.AmbientMode.OFF;
            boolean freeRoamAllowed = (deskMode == DeskMode.BUDDY && clockTransition < 0.08f
                    && !menuOpen && currentMood != BuddyMood.SLEEPY);
            starSpiritRenderer.draw(
                    canvas, currentMood, theme,
                    centerX, eyeCenterY, base,
                    lookX, lookY, blinking, blinkProgress,
                    elapsedSec, musicPlaying, dp,
                    freeRoamAllowed, clockTransition
            );
            if ((currentMood == BuddyMood.LOVE || currentMood == BuddyMood.COZY) && fullAccessories) {
                drawFloatingHearts(canvas, centerX, eyeCenterY - base * 0.22f, base, dp);
            }
            if (currentMood == BuddyMood.SLEEPY) {
                drawFloatingZzz(canvas, centerX + base * 0.30f, eyeCenterY - base * 0.16f, base, dp);
            }
            return;
        }

        if (facePack == FacePack.NEKO_BOT) {
            canvas.restore();
            boolean musicPlaying = ambientPlayer.getMode() != AmbientSoundPlayer.AmbientMode.OFF;
            cuteBuddyRenderer.draw(
                    canvas, currentMood, theme,
                    centerX, eyeCenterY, base,
                    lookX, lookY, blinking, blinkProgress,
                    elapsedSec, musicPlaying, dp
            );
            if ((currentMood == BuddyMood.LOVE || currentMood == BuddyMood.COZY) && fullAccessories) {
                drawFloatingHearts(canvas, centerX, eyeCenterY - base * 0.22f, base, dp);
            }
            if (currentMood == BuddyMood.SLEEPY) {
                drawFloatingZzz(canvas, centerX + base * 0.34f, eyeCenterY - base * 0.16f, base, dp);
            }
            return;
        }

        if (facePack != FacePack.VECTOR_BOT) {
            long animTimeMs = Math.max(0L, SystemClock.uptimeMillis() - moodStartedMs);
            if (facePack == FacePack.BLOUB) {
                canvas.restore();
                webFaceRenderer.drawFacePack(
                        canvas, facePack, currentMood, theme,
                        centerX, eyeCenterY, base * 0.96f,
                        lookX, lookY, blinking, blinkProgress,
                        elapsedSec, lastDt, animTimeMs
                );
                if (currentMood == BuddyMood.LOVE && fullAccessories) {
                    drawFloatingHearts(canvas, centerX, eyeCenterY - base * 0.16f, base, dp);
                }
                return;
            }
            float webSize = base * 0.90f;
            boolean drewWebFace = webFaceRenderer.drawFacePack(
                    canvas,
                    facePack,
                    currentMood,
                    theme,
                    centerX + gazeShiftX * 0.25f,
                    eyeCenterY + breathY + gazeShiftY * 0.20f,
                    webSize,
                    lookX, lookY, blinking, blinkProgress,
                    elapsedSec, lastDt, animTimeMs
            );
            if (drewWebFace) {
                if (currentMood == BuddyMood.LOVE && fullAccessories) {
                    drawFloatingHearts(canvas, centerX, eyesY - eyeH * 0.45f, base, dp);
                }
                canvas.restore();
                return;
            }
        }

        if (fullAccessories) {
            drawAccessory(canvas, centerX + gazeShiftX * 0.25f, eyesY, eyeSpacing, eyeW, eyeH, base, dp);
        }

        if (currentMood == BuddyMood.LOVE || currentMood == BuddyMood.HAPPY
                || currentMood == BuddyMood.GIGGLE || currentMood == BuddyMood.CELEBRATE
                || currentMood == BuddyMood.WINK || currentMood == BuddyMood.SILLY
                || currentMood == BuddyMood.SHY || currentMood == BuddyMood.EXCITED
                || currentMood == BuddyMood.COZY || currentMood == BuddyMood.STARRY) {
            float blushY = eyesY + eyeH * 0.56f;
            float blushOffset = eyeSpacing + eyeW * 0.35f;
            blushPaint.setColor(theme.blushColor);
            blushPaint.setAlpha(currentMood == BuddyMood.LOVE ? 140 : 90);
            drawBlushOval(canvas, centerX - blushOffset, blushY, eyeW * 0.30f, eyeH * 0.12f, dp);
            drawBlushOval(canvas, centerX + blushOffset, blushY, eyeW * 0.30f, eyeH * 0.12f, dp);
        }

        if (currentMood == BuddyMood.LOVE && fullAccessories) {
            drawFloatingHearts(canvas, centerX, eyesY - eyeH * 0.4f, base, dp);
        }

        if (currentMood != BuddyMood.COOL && currentMood != BuddyMood.ANNOYED) {
            drawEyebrows(canvas, leftEyeX, rightEyeX, eyesY - eyeH * 0.68f, eyeW, dp);
        }

        int accent = getMoodAccentColor();
        switch (currentMood) {
            case LOVE:
                float heartScale = 1.0f + 0.09f * (float) Math.sin(elapsedSec * 8f);
                drawHeartEye(canvas, leftEyeX, eyesY, eyeW * 0.56f * heartScale, dp);
                drawHeartEye(canvas, rightEyeX, eyesY, eyeW * 0.56f * heartScale, dp);
                break;

            case GIGGLE:
            case CELEBRATE:
            case COZY:
                drawHappyArchEye(canvas, leftEyeX, eyesY, eyeW, eyeH, accent, dp);
                drawHappyArchEye(canvas, rightEyeX, eyesY, eyeW, eyeH, accent, dp);
                break;

            case DIZZY:
                drawRoboEye(canvas, leftEyeX, eyesY, eyeW * curEyeScaleLX, eyeH * curEyeScaleLY, theme.primaryColor, curLeftOpen, false, dp);
                drawRoboEye(canvas, rightEyeX, eyesY, eyeW * curEyeScaleRX, eyeH * curEyeScaleRY, theme.primaryColor, curRightOpen, false, dp);
                break;

            case STARRY:
            case EXCITED:
                drawRoboEye(canvas, leftEyeX, eyesY, eyeW * curEyeScaleLX, eyeH * curEyeScaleLY, theme.brightColor, 1f, true, dp);
                drawRoboEye(canvas, rightEyeX, eyesY, eyeW * curEyeScaleRX, eyeH * curEyeScaleRY, theme.brightColor, 1f, true, dp);
                break;

            case SHY:
            case POUTY:
                drawRoboEye(canvas, leftEyeX, eyesY, eyeW * curEyeScaleLX, eyeH * curEyeScaleLY,
                        theme.primaryColor, curLeftOpen, false, dp);
                drawRoboEye(canvas, rightEyeX, eyesY, eyeW * curEyeScaleRX, eyeH * curEyeScaleRY,
                        theme.primaryColor, curRightOpen, false, dp);
                drawEyelidMasks(canvas, leftEyeX, eyesY, eyeW * curEyeScaleLX, eyeH * curEyeScaleLY, true, dp);
                drawEyelidMasks(canvas, rightEyeX, eyesY, eyeW * curEyeScaleRX, eyeH * curEyeScaleRY, false, dp);
                break;

            case WINK:
                drawHappyArchEye(canvas, leftEyeX, eyesY, eyeW, eyeH, accent, dp);
                drawRoboEye(canvas, rightEyeX, eyesY, eyeW * curEyeScaleRX, eyeH * curEyeScaleRY,
                        theme.primaryColor, 1f, false, dp);
                break;

            case SLEEPY:
                drawSleepyEye(canvas, leftEyeX, eyesY, eyeW, eyeH, dp);
                drawSleepyEye(canvas, rightEyeX, eyesY, eyeW, eyeH, dp);
                drawFloatingZzz(canvas, rightEyeX + eyeW * 0.65f, eyesY - eyeH * 0.38f, base, dp);
                break;

            case COOL:
                drawCoolSunglasses(canvas, centerX + gazeShiftX * 0.4f, eyesY, eyeSpacing, eyeW, eyeH, dp);
                break;

            case FOCUSED:
                drawFocusedEyes(canvas, leftEyeX, rightEyeX, eyesY, eyeW, eyeH, dp);
                drawSweatDrop(canvas, rightEyeX + eyeW * 0.68f, eyesY - eyeH * 0.35f, base * 0.07f, dp);
                break;

            case CHARGING:
                drawRoboEye(canvas, leftEyeX, eyesY, eyeW * curEyeScaleLX, eyeH * curEyeScaleLY, MINT_CHARGE, 1f, false, dp);
                drawRoboEye(canvas, rightEyeX, eyesY, eyeW * curEyeScaleRX, eyeH * curEyeScaleRY, MINT_CHARGE, 1f, false, dp);
                drawLightningBadge(canvas, centerX, eyesY - eyeH * 0.78f, base * 0.08f);
                break;

            case SAD:
                drawRoboEye(canvas, leftEyeX, eyesY, eyeW * curEyeScaleLX, eyeH * curEyeScaleLY, theme.primaryColor, curLeftOpen, false, dp);
                drawRoboEye(canvas, rightEyeX, eyesY, eyeW * curEyeScaleRX, eyeH * curEyeScaleRY, theme.primaryColor, curRightOpen, false, dp);
                drawTearDrop(canvas, leftEyeX - eyeW * 0.32f, eyesY + eyeH * 0.42f, base * 0.065f, dp);
                break;

            case CONFUSED:
                drawRoboEye(canvas, leftEyeX, eyesY, eyeW * curEyeScaleLX, eyeH * curEyeScaleLY, theme.primaryColor, curLeftOpen, false, dp);
                drawRoboEye(canvas, rightEyeX, eyesY, eyeW * curEyeScaleRX, eyeH * curEyeScaleRY, theme.primaryColor, curRightOpen, false, dp);
                sleepZPaint.setColor(theme.brightColor);
                sleepZPaint.setAlpha(210);
                sleepZPaint.setTextSize(22f * dp);
                canvas.drawText("?", rightEyeX + eyeW * 0.62f, eyesY - eyeH * 0.48f + (float) Math.sin(elapsedSec * 5f) * 4f * dp, sleepZPaint);
                break;

            case SURPRISED:
                drawRoboEye(canvas, leftEyeX, eyesY, eyeW * curEyeScaleLX, eyeH * curEyeScaleLY, theme.primaryColor, 1f, true, dp);
                drawRoboEye(canvas, rightEyeX, eyesY, eyeW * curEyeScaleRX, eyeH * curEyeScaleRY, theme.primaryColor, 1f, true, dp);
                break;

            case ANNOYED:
            case HAPPY:
            case SILLY:
            case CURIOUS:
            case NEUTRAL:
            default:
                drawRoboEye(canvas, leftEyeX, eyesY, eyeW * curEyeScaleLX, eyeH * curEyeScaleLY,
                        theme.primaryColor, curLeftOpen, false, dp);
                drawRoboEye(canvas, rightEyeX, eyesY, eyeW * curEyeScaleRX, eyeH * curEyeScaleRY,
                        theme.primaryColor, curRightOpen, false, dp);
                drawEyelidMasks(canvas, leftEyeX, eyesY, eyeW * curEyeScaleLX, eyeH * curEyeScaleLY, true, dp);
                drawEyelidMasks(canvas, rightEyeX, eyesY, eyeW * curEyeScaleRX, eyeH * curEyeScaleRY, false, dp);
                break;
        }

        drawMouth(canvas, centerX + gazeShiftX * 0.35f, eyeCenterY + eyeH * 0.78f + breathY, base, dp);
        canvas.restore();
    }

    private void drawAccessory(Canvas canvas, float cx, float eyesY, float eyeSpacing,
                               float eyeW, float eyeH, float base, float dp) {
        switch (accessory) {
            case CAT_EARS:
                float earX = eyeSpacing * 0.95f;
                float earBaseY = eyesY - eyeH * 0.72f;
                float earH = base * 0.20f;
                float earW = base * 0.17f;
                drawCatEar(canvas, cx - earX, earBaseY, earW, earH, -0.18f, dp);
                drawCatEar(canvas, cx + earX, earBaseY, earW, earH, 0.18f, dp);
                mouthPaint.setColor(theme.primaryColor);
                mouthPaint.setAlpha(110);
                mouthPaint.setStrokeWidth(2.5f * dp);
                float wx = eyeSpacing + eyeW * 0.72f;
                float wy = eyesY + eyeH * 0.38f;
                canvas.drawLine(cx - wx, wy - 6f * dp, cx - wx - 18f * dp, wy - 10f * dp, mouthPaint);
                canvas.drawLine(cx - wx, wy + 4f * dp, cx - wx - 18f * dp, wy + 6f * dp, mouthPaint);
                canvas.drawLine(cx + wx, wy - 6f * dp, cx + wx + 18f * dp, wy - 10f * dp, mouthPaint);
                canvas.drawLine(cx + wx, wy + 4f * dp, cx + wx + 18f * dp, wy + 6f * dp, mouthPaint);
                mouthPaint.setAlpha(255);
                break;

            case HEADPHONES:
                float arcR = eyeSpacing + eyeW * 0.76f;
                float arcCy = eyesY + eyeH * 0.08f;
                mouthPaint.setColor(theme.brightColor);
                mouthPaint.setStrokeWidth(7f * dp);
                tempRect.set(cx - arcR, arcCy - arcR * 0.92f, cx + arcR, arcCy + arcR * 0.7f);
                canvas.drawArc(tempRect, 195f, 150f, false, mouthPaint);
                eyePaint.setColor(theme.primaryColor);
                eyePaint.setAlpha(230);
                float cupW = base * 0.085f;
                float cupH = base * 0.24f;
                tempRect.set(cx - arcR - cupW * 0.4f, arcCy - cupH * 0.5f, cx - arcR + cupW * 0.6f, arcCy + cupH * 0.5f);
                canvas.drawRoundRect(tempRect, cupW * 0.4f, cupW * 0.4f, eyePaint);
                tempRect.set(cx + arcR - cupW * 0.6f, arcCy - cupH * 0.5f, cx + arcR + cupW * 0.4f, arcCy + cupH * 0.5f);
                canvas.drawRoundRect(tempRect, cupW * 0.4f, cupW * 0.4f, eyePaint);
                break;

            case HALO:
                float bob = (float) Math.sin(elapsedSec * 3.0f) * 4f * dp;
                float haloY = eyesY - eyeH * 1.02f + bob;
                eyeGlowPaint.setColor(GOLD_CROWN);
                eyeGlowPaint.setAlpha(55);
                tempRect.set(cx - base * 0.22f, haloY - base * 0.055f, cx + base * 0.22f, haloY + base * 0.055f);
                canvas.drawOval(tempRect, eyeGlowPaint);
                mouthPaint.setColor(GOLD_CROWN);
                mouthPaint.setStrokeWidth(4.5f * dp);
                tempRect.set(cx - base * 0.19f, haloY - base * 0.038f, cx + base * 0.19f, haloY + base * 0.038f);
                canvas.drawOval(tempRect, mouthPaint);
                break;

            case CROWN:
                float crownY = eyesY - eyeH * 0.88f;
                float cw = base * 0.22f;
                float ch = base * 0.13f;
                eyePaint.setColor(GOLD_CROWN);
                eyePaint.setAlpha(245);
                tempPath.reset();
                tempPath.moveTo(cx - cw * 0.5f, crownY);
                tempPath.lineTo(cx - cw * 0.56f, crownY - ch * 0.85f);
                tempPath.lineTo(cx - cw * 0.22f, crownY - ch * 0.42f);
                tempPath.lineTo(cx, crownY - ch);
                tempPath.lineTo(cx + cw * 0.22f, crownY - ch * 0.42f);
                tempPath.lineTo(cx + cw * 0.56f, crownY - ch * 0.85f);
                tempPath.lineTo(cx + cw * 0.5f, crownY);
                tempPath.close();
                canvas.drawPath(tempPath, eyePaint);
                highlightPaint.setAlpha(210);
                canvas.drawCircle(cx, crownY - ch * 0.35f, 3f * dp, highlightPaint);
                break;

            case NONE:
            default:
                break;
        }
    }

    private void drawCatEar(Canvas canvas, float cx, float baseY, float w, float h, float tilt, float dp) {
        canvas.save();
        canvas.rotate((float) Math.toDegrees(tilt), cx, baseY);
        mouthPaint.setColor(theme.primaryColor);
        mouthPaint.setStrokeWidth(5.5f * dp);
        tempPath.reset();
        tempPath.moveTo(cx - w * 0.5f, baseY);
        tempPath.quadTo(cx, baseY - h * 1.1f, cx + w * 0.5f, baseY);
        canvas.drawPath(tempPath, mouthPaint);

        blushPaint.setColor(theme.blushColor);
        blushPaint.setAlpha(155);
        tempPath.reset();
        tempPath.moveTo(cx - w * 0.26f, baseY - 2f * dp);
        tempPath.quadTo(cx, baseY - h * 0.72f, cx + w * 0.26f, baseY - 2f * dp);
        tempPath.close();
        canvas.drawPath(tempPath, blushPaint);
        canvas.restore();
    }

    private void drawEyebrows(Canvas canvas, float lx, float rx, float y, float eyeW, float dp) {
        float lift = 0f;
        float tilt = 0f;
        if (currentMood == BuddyMood.CURIOUS || currentMood == BuddyMood.HAPPY) {
            lift = -6f * dp;
            tilt = 8f;
        } else if (currentMood == BuddyMood.SLEEPY) {
            lift = 6f * dp;
            tilt = -6f;
        }
        mouthPaint.setColor(theme.brightColor);
        mouthPaint.setAlpha(185);
        mouthPaint.setStrokeWidth(4.5f * dp);
        float half = eyeW * 0.28f;
        canvas.save();
        canvas.rotate(-tilt, lx, y + lift);
        canvas.drawLine(lx - half, y + lift, lx + half, y + lift, mouthPaint);
        canvas.restore();

        canvas.save();
        canvas.rotate(tilt, rx, y + lift);
        canvas.drawLine(rx - half, y + lift, rx + half, y + lift, mouthPaint);
        canvas.restore();
        mouthPaint.setAlpha(255);
    }

    private void drawBlushOval(Canvas canvas, float cx, float cy, float rx, float ry, float dp) {
        tempRect.set(cx - rx, cy - ry, cx + rx, cy + ry);
        canvas.drawOval(tempRect, blushPaint);
        mouthPaint.setColor(theme.blushColor);
        mouthPaint.setAlpha(175);
        mouthPaint.setStrokeWidth(2.2f * dp);
        for (int i = -1; i <= 1; i++) {
            float ox = cx + i * rx * 0.42f;
            canvas.drawLine(ox - 3f * dp, cy + 4f * dp, ox + 3f * dp, cy - 4f * dp, mouthPaint);
        }
        mouthPaint.setAlpha(255);
    }

    private void drawFloatingHearts(Canvas canvas, float centerX, float startY, float base, float dp) {
        blushPaint.setColor(theme.blushColor);
        for (int i = 0; i < heartX.length; i++) {
            float cycle = (elapsedSec * 0.55f + heartPhase[i]) % 1.0f;
            float hx = centerX + heartX[i] * base * 1.6f + (float) Math.sin(cycle * 6f) * 8f * dp;
            float hy = startY - cycle * base * 0.38f;
            int alpha = (int) (Math.sin(cycle * Math.PI) * 210);
            blushPaint.setAlpha(Math.max(0, alpha));
            float r = (5f + (i % 3) * 2.5f) * dp;
            tempPath.reset();
            tempPath.moveTo(hx, hy + r * 0.75f);
            tempPath.cubicTo(hx - r * 1.2f, hy - r * 0.1f, hx - r * 0.6f, hy - r, hx, hy - r * 0.3f);
            tempPath.cubicTo(hx + r * 0.6f, hy - r, hx + r * 1.2f, hy - r * 0.1f, hx, hy + r * 0.75f);
            tempPath.close();
            canvas.drawPath(tempPath, blushPaint);
        }
    }

    private void drawRoboEye(Canvas canvas, float cx, float cy, float eyeW, float eyeH,
                             int color, float scaleOpen, boolean surprisedTinyPupil, float dp) {
        float openFactor = scaleOpen;
        if (blinking) {
            openFactor *= Math.max(0.06f, Math.abs(1f - blinkProgress));
        }
        float curH = eyeH * openFactor;
        float corner = Math.min(eyeW, curH) * 0.42f;

        eyeGlowPaint.setColor(color);
        eyeGlowPaint.setAlpha(48);
        float glowPad = 10f * dp;
        tempRect.set(cx - eyeW * 0.5f - glowPad, cy - curH * 0.5f - glowPad,
                cx + eyeW * 0.5f + glowPad, cy + curH * 0.5f + glowPad);
        canvas.drawRoundRect(tempRect, corner + glowPad, corner + glowPad, eyeGlowPaint);

        eyePaint.setColor(color);
        eyePaint.setAlpha(255);
        tempRect.set(cx - eyeW * 0.5f, cy - curH * 0.5f, cx + eyeW * 0.5f, cy + curH * 0.5f);
        canvas.drawRoundRect(tempRect, corner, corner, eyePaint);

        eyeGlowPaint.setColor(theme.brightColor);
        eyeGlowPaint.setAlpha(65);
        tempRect.set(cx - eyeW * 0.34f, cy - curH * 0.34f, cx + eyeW * 0.34f, cy + curH * 0.34f);
        canvas.drawRoundRect(tempRect, corner * 0.7f, corner * 0.7f, eyeGlowPaint);

        if (openFactor > 0.45f) {
            highlightPaint.setAlpha(225);
            float dotR = surprisedTinyPupil ? eyeW * 0.085f : eyeW * 0.135f;
            canvas.drawCircle(cx - eyeW * 0.18f + lookX * 4f * dp,
                    cy - curH * 0.21f + lookY * 3f * dp, dotR, highlightPaint);
            highlightPaint.setAlpha(165);
            canvas.drawCircle(cx + eyeW * 0.17f + lookX * 3f * dp,
                    cy + curH * 0.18f + lookY * 2f * dp, dotR * 0.46f, highlightPaint);
        }
    }

    /**
     * RoboEyes-style smooth negative-space eyelid overlays that morph glowing eyes
     * seamlessly into happy crescents, angry squints, or tired/sad droops.
     */
    private void drawEyelidMasks(Canvas canvas, float cx, float cy, float eyeW, float eyeH,
                                 boolean isLeft, float dp) {
        if (curHappyBottom > 0.03f) {
            eyePaint.setColor(theme.bgColor);
            eyePaint.setAlpha(255);
            float lift = eyeH * (1f - curHappyBottom * 0.78f);
            tempRect.set(cx - eyeW * 0.62f, cy + lift - eyeH * 0.42f,
                    cx + eyeW * 0.62f, cy + lift + eyeH * 0.65f);
            canvas.drawRoundRect(tempRect, eyeW * 0.46f, eyeH * 0.46f, eyePaint);
        }

        if (curAngryTilt > 0.03f) {
            eyePaint.setColor(theme.bgColor);
            eyePaint.setAlpha(255);
            float drop = eyeH * 0.44f * curAngryTilt;
            tempPath.reset();
            if (isLeft) {
                tempPath.moveTo(cx - eyeW * 0.58f, cy - eyeH * 0.56f);
                tempPath.lineTo(cx + eyeW * 0.58f, cy - eyeH * 0.56f);
                tempPath.lineTo(cx + eyeW * 0.58f, cy - eyeH * 0.50f + drop);
                tempPath.lineTo(cx - eyeW * 0.58f, cy - eyeH * 0.52f + drop * 0.15f);
            } else {
                tempPath.moveTo(cx - eyeW * 0.58f, cy - eyeH * 0.56f);
                tempPath.lineTo(cx + eyeW * 0.58f, cy - eyeH * 0.56f);
                tempPath.lineTo(cx + eyeW * 0.58f, cy - eyeH * 0.52f + drop * 0.15f);
                tempPath.lineTo(cx - eyeW * 0.58f, cy - eyeH * 0.50f + drop);
            }
            tempPath.close();
            canvas.drawPath(tempPath, eyePaint);
        }

        if (curSadTilt > 0.03f || curTiredTop > 0.03f) {
            eyePaint.setColor(theme.bgColor);
            eyePaint.setAlpha(255);
            float topDrop = eyeH * 0.48f * Math.max(curTiredTop, curSadTilt * 0.75f);
            tempPath.reset();
            tempPath.moveTo(cx - eyeW * 0.58f, cy - eyeH * 0.58f);
            tempPath.lineTo(cx + eyeW * 0.58f, cy - eyeH * 0.58f);
            if (curSadTilt > 0.03f) {
                if (isLeft) {
                    tempPath.lineTo(cx + eyeW * 0.58f, cy - eyeH * 0.52f + topDrop * 0.2f);
                    tempPath.lineTo(cx - eyeW * 0.58f, cy - eyeH * 0.48f + topDrop);
                } else {
                    tempPath.lineTo(cx + eyeW * 0.58f, cy - eyeH * 0.48f + topDrop);
                    tempPath.lineTo(cx - eyeW * 0.58f, cy - eyeH * 0.52f + topDrop * 0.2f);
                }
            } else {
                tempPath.lineTo(cx + eyeW * 0.58f, cy - eyeH * 0.50f + topDrop);
                tempPath.lineTo(cx - eyeW * 0.58f, cy - eyeH * 0.50f + topDrop);
            }
            tempPath.close();
            canvas.drawPath(tempPath, eyePaint);
        }
    }

    private void drawSweatDrop(Canvas canvas, float x, float y, float size, float dp) {
        float slide = (elapsedSec * 0.9f) % 1.0f;
        float dy = y + slide * 18f * dp;
        int alpha = (int) (Math.sin(slide * Math.PI) * 215);
        eyePaint.setColor(theme.brightColor);
        eyePaint.setAlpha(Math.max(0, alpha));
        tempPath.reset();
        tempPath.moveTo(x, dy - size);
        tempPath.quadTo(x + size * 0.8f, dy + size * 0.35f, x, dy + size * 0.85f);
        tempPath.quadTo(x - size * 0.8f, dy + size * 0.35f, x, dy - size);
        tempPath.close();
        canvas.drawPath(tempPath, eyePaint);
    }

    private void drawTearDrop(Canvas canvas, float x, float y, float size, float dp) {
        float fall = (elapsedSec * 0.75f) % 1.0f;
        float dy = y + fall * 24f * dp;
        int alpha = (int) (Math.sin(fall * Math.PI) * 225);
        eyePaint.setColor(theme.brightColor);
        eyePaint.setAlpha(Math.max(0, alpha));
        tempPath.reset();
        tempPath.moveTo(x, dy - size);
        tempPath.quadTo(x + size * 0.75f, dy + size * 0.3f, x, dy + size * 0.8f);
        tempPath.quadTo(x - size * 0.75f, dy + size * 0.3f, x, dy - size);
        tempPath.close();
        canvas.drawPath(tempPath, eyePaint);
    }

    private void drawFocusedEyes(Canvas canvas, float lx, float rx, float eyesY,
                                 float eyeW, float eyeH, float dp) {
        drawRoboEye(canvas, lx, eyesY, eyeW * 0.92f, eyeH * 0.78f, theme.primaryColor, 1f, false, dp);
        drawRoboEye(canvas, rx, eyesY, eyeW * 0.92f, eyeH * 0.78f, theme.primaryColor, 1f, false, dp);

        coolRimPaint.setColor(GOLD_CROWN);
        coolRimPaint.setStrokeWidth(4f * dp);
        float r = Math.max(eyeW, eyeH) * 0.68f;
        canvas.drawCircle(lx, eyesY, r, coolRimPaint);
        canvas.drawCircle(rx, eyesY, r, coolRimPaint);
        canvas.drawLine(lx + r, eyesY - 2f * dp, rx - r, eyesY - 2f * dp, coolRimPaint);
        coolRimPaint.setColor(COOL_RIM);
    }

    private void drawHappyArchEye(Canvas canvas, float cx, float cy, float eyeW, float eyeH, int color, float dp) {
        eyeGlowPaint.setColor(color);
        eyeGlowPaint.setAlpha(38);
        canvas.drawCircle(cx, cy, eyeW * 0.52f, eyeGlowPaint);

        mouthPaint.setColor(theme.brightColor);
        mouthPaint.setStrokeWidth(Math.max(8f * dp, eyeW * 0.15f));
        tempRect.set(cx - eyeW * 0.46f, cy - eyeH * 0.24f, cx + eyeW * 0.46f, cy + eyeH * 0.44f);
        canvas.drawArc(tempRect, 195f, 150f, false, mouthPaint);
    }

    private void drawHeartEye(Canvas canvas, float cx, float cy, float r, float dp) {
        eyeGlowPaint.setColor(theme.blushColor);
        eyeGlowPaint.setAlpha(65);
        canvas.drawCircle(cx, cy, r * 1.18f, eyeGlowPaint);

        eyePaint.setColor(theme.blushColor);
        eyePaint.setAlpha(255);
        tempPath.reset();
        tempPath.moveTo(cx, cy + r * 0.84f);
        tempPath.cubicTo(cx - r * 1.38f, cy - r * 0.05f, cx - r * 0.74f, cy - r * 1.06f, cx, cy - r * 0.35f);
        tempPath.cubicTo(cx + r * 0.74f, cy - r * 1.06f, cx + r * 1.38f, cy - r * 0.05f, cx, cy + r * 0.84f);
        tempPath.close();
        canvas.drawPath(tempPath, eyePaint);

        highlightPaint.setAlpha(185);
        canvas.drawCircle(cx - r * 0.38f, cy - r * 0.35f, r * 0.16f, highlightPaint);
    }

    private void drawAnnoyedEye(Canvas canvas, float cx, float cy, float eyeW, float eyeH, boolean isLeft, float dp) {
        float halfH = eyeH * 0.26f;
        eyePaint.setColor(theme.primaryColor);
        eyePaint.setAlpha(245);
        tempRect.set(cx - eyeW * 0.5f, cy - halfH * 0.35f, cx + eyeW * 0.5f, cy + halfH);
        canvas.drawRoundRect(tempRect, halfH * 0.45f, halfH * 0.45f, eyePaint);

        mouthPaint.setColor(theme.bgColor);
        mouthPaint.setStrokeWidth(10f * dp);
        if (isLeft) {
            canvas.drawLine(cx - eyeW * 0.55f, cy - halfH * 0.8f, cx + eyeW * 0.55f, cy + halfH * 0.05f, mouthPaint);
            mouthPaint.setColor(theme.brightColor);
            mouthPaint.setStrokeWidth(4.5f * dp);
            canvas.drawLine(cx - eyeW * 0.48f, cy - halfH * 0.75f, cx + eyeW * 0.48f, cy, mouthPaint);
        } else {
            canvas.drawLine(cx - eyeW * 0.55f, cy + halfH * 0.05f, cx + eyeW * 0.55f, cy - halfH * 0.8f, mouthPaint);
            mouthPaint.setColor(theme.brightColor);
            mouthPaint.setStrokeWidth(4.5f * dp);
            canvas.drawLine(cx - eyeW * 0.48f, cy, cx + eyeW * 0.48f, cy - halfH * 0.75f, mouthPaint);
        }
    }

    private void drawSleepyEye(Canvas canvas, float cx, float cy, float eyeW, float eyeH, float dp) {
        mouthPaint.setColor(theme.primaryColor);
        mouthPaint.setAlpha(200);
        mouthPaint.setStrokeWidth(Math.max(5.5f * dp, eyeW * 0.10f));
        tempRect.set(cx - eyeW * 0.44f, cy - eyeH * 0.14f, cx + eyeW * 0.44f, cy + eyeH * 0.26f);
        canvas.drawArc(tempRect, 15f, 150f, false, mouthPaint);
        mouthPaint.setAlpha(255);
    }

    private void drawFloatingZzz(Canvas canvas, float startX, float startY, float base, float dp) {
        sleepZPaint.setColor(facePack == FacePack.FLUFFY_PUPPY ? Color.rgb(92, 68, 120) : theme.brightColor);
        for (int i = 0; i < 3; i++) {
            float cycle = (elapsedSec * 0.45f + i * 0.33f) % 1.0f;
            float zx = startX + cycle * 24f * dp + (float) Math.sin(cycle * 6f) * 5f * dp;
            float zy = startY - cycle * base * 0.22f;
            int alpha = (int) (Math.sin(cycle * Math.PI) * 210);
            sleepZPaint.setAlpha(Math.max(0, alpha));
            sleepZPaint.setTextSize((15f + i * 4.5f) * dp);
            canvas.drawText(i == 0 ? "z" : "Z", zx, zy, sleepZPaint);
        }
    }

    private void drawCoolSunglasses(Canvas canvas, float cx, float cy, float eyeSpacing, float eyeW, float eyeH, float dp) {
        float lensW = eyeW * 1.18f;
        float lensH = eyeH * 0.82f;
        float corner = lensH * 0.30f;

        tempRect.set(cx - eyeSpacing - lensW * 0.5f, cy - lensH * 0.5f,
                cx - eyeSpacing + lensW * 0.5f, cy + lensH * 0.5f);
        tempRect2.set(cx + eyeSpacing - lensW * 0.5f, cy - lensH * 0.5f,
                cx + eyeSpacing + lensW * 0.5f, cy + lensH * 0.5f);

        coolRimPaint.setColor(COOL_RIM);
        coolRimPaint.setStrokeWidth(5.5f * dp);
        canvas.drawLine(tempRect.right - 2f * dp, cy - lensH * 0.14f,
                tempRect2.left + 2f * dp, cy - lensH * 0.14f, coolRimPaint);

        canvas.drawRoundRect(tempRect, corner, corner, coolLensPaint);
        canvas.drawRoundRect(tempRect2, corner, corner, coolLensPaint);
        canvas.drawRoundRect(tempRect, corner, corner, coolRimPaint);
        canvas.drawRoundRect(tempRect2, corner, corner, coolRimPaint);

        float shinePos = ((elapsedSec * 0.7f) % 1.8f) - 0.4f;
        if (shinePos >= 0f && shinePos <= 1f) {
            highlightPaint.setAlpha(105);
            float sx1 = tempRect.left + lensW * shinePos;
            float sx2 = tempRect2.left + lensW * shinePos;
            canvas.drawLine(sx1 - 11f * dp, tempRect.bottom - 7f * dp, sx1 + 11f * dp, tempRect.top + 7f * dp, highlightPaint);
            canvas.drawLine(sx2 - 11f * dp, tempRect2.bottom - 7f * dp, sx2 + 11f * dp, tempRect2.top + 7f * dp, highlightPaint);
        }
    }

    private void drawLightningBadge(Canvas canvas, float cx, float cy, float size) {
        eyePaint.setColor(MINT_CHARGE);
        eyePaint.setAlpha(240);
        tempPath.reset();
        tempPath.moveTo(cx + size * 0.15f, cy - size);
        tempPath.lineTo(cx - size * 0.45f, cy + size * 0.08f);
        tempPath.lineTo(cx + size * 0.05f, cy + size * 0.08f);
        tempPath.lineTo(cx - size * 0.15f, cy + size);
        tempPath.lineTo(cx + size * 0.45f, cy - size * 0.08f);
        tempPath.lineTo(cx - size * 0.05f, cy - size * 0.08f);
        tempPath.close();
        canvas.drawPath(tempPath, eyePaint);
    }

    private void drawMouth(Canvas canvas, float cx, float cy, float base, float dp) {
        float mouthW = base * 0.17f;
        float mouthH = base * 0.08f;
        mouthPaint.setColor(getMoodAccentColor());
        mouthPaint.setStrokeWidth(Math.max(4f * dp, base * 0.015f));

        switch (currentMood) {
            case GIGGLE:
            case CELEBRATE:
            case EXCITED:
                eyePaint.setColor(theme.blushColor);
                eyePaint.setAlpha(225);
                tempRect.set(cx - mouthW * 0.56f, cy - mouthH * 0.3f, cx + mouthW * 0.56f, cy + mouthH * 1.1f);
                canvas.drawArc(tempRect, 0f, 180f, true, eyePaint);
                canvas.drawArc(tempRect, 0f, 180f, false, mouthPaint);
                break;

            case LOVE:
            case HAPPY:
            case WINK:
            case COZY:
            case SHY:
                tempRect.set(cx - mouthW * 0.50f, cy - mouthH * 0.32f, cx, cy + mouthH * 0.46f);
                canvas.drawArc(tempRect, 15f, 155f, false, mouthPaint);
                tempRect.set(cx, cy - mouthH * 0.32f, cx + mouthW * 0.50f, cy + mouthH * 0.46f);
                canvas.drawArc(tempRect, 10f, 155f, false, mouthPaint);
                break;

            case SILLY:
                tempRect.set(cx - mouthW * 0.50f, cy - mouthH * 0.32f, cx, cy + mouthH * 0.46f);
                canvas.drawArc(tempRect, 15f, 155f, false, mouthPaint);
                tempRect.set(cx, cy - mouthH * 0.32f, cx + mouthW * 0.50f, cy + mouthH * 0.46f);
                canvas.drawArc(tempRect, 10f, 155f, false, mouthPaint);
                float wag = (float) Math.sin(elapsedSec * 12f) * 3f * dp;
                eyePaint.setColor(theme.blushColor);
                eyePaint.setAlpha(235);
                tempRect.set(cx - mouthW * 0.16f + wag, cy + mouthH * 0.25f,
                        cx + mouthW * 0.16f + wag, cy + mouthH * 1.15f);
                canvas.drawRoundRect(tempRect, mouthW * 0.16f, mouthW * 0.16f, eyePaint);
                break;

            case ANNOYED:
                canvas.drawLine(cx - mouthW * 0.42f, cy + mouthH * 0.25f,
                        cx + mouthW * 0.42f, cy + mouthH * 0.08f, mouthPaint);
                break;

            case SAD:
            case POUTY:
                tempRect.set(cx - mouthW * 0.42f, cy + mouthH * 0.15f, cx + mouthW * 0.42f, cy + mouthH * 0.78f);
                canvas.drawArc(tempRect, 200f, 140f, false, mouthPaint);
                break;

            case CONFUSED:
            case DIZZY:
                tempPath.reset();
                tempPath.moveTo(cx - mouthW * 0.38f, cy + mouthH * 0.22f);
                tempPath.quadTo(cx - mouthW * 0.15f, cy, cx, cy + mouthH * 0.22f);
                tempPath.quadTo(cx + mouthW * 0.15f, cy + mouthH * 0.44f, cx + mouthW * 0.38f, cy + mouthH * 0.22f);
                canvas.drawPath(tempPath, mouthPaint);
                break;

            case CURIOUS:
            case SURPRISED:
            case STARRY:
                float pop = (currentMood == BuddyMood.SURPRISED || currentMood == BuddyMood.STARRY) ? 0.24f : 0.16f;
                canvas.drawCircle(cx, cy + mouthH * 0.25f, mouthW * pop, mouthPaint);
                break;

            case SLEEPY:
                float yawnR = mouthW * (0.16f + 0.05f * (float) Math.sin(elapsedSec * 2.2f));
                canvas.drawCircle(cx, cy + mouthH * 0.25f, yawnR, mouthPaint);
                break;

            case FOCUSED:
                canvas.drawLine(cx - mouthW * 0.25f, cy + mouthH * 0.18f,
                        cx + mouthW * 0.25f, cy + mouthH * 0.18f, mouthPaint);
                break;

            case COOL:
                tempRect.set(cx - mouthW * 0.44f, cy - mouthH * 0.2f, cx + mouthW * 0.54f, cy + mouthH * 0.55f);
                canvas.drawArc(tempRect, 20f, 120f, false, mouthPaint);
                break;

            case CHARGING:
                tempRect.set(cx - mouthW * 0.62f, cy - mouthH * 0.5f, cx + mouthW * 0.62f, cy + mouthH * 0.85f);
                canvas.drawArc(tempRect, 15f, 150f, false, mouthPaint);
                break;

            case NEUTRAL:
            default:
                tempRect.set(cx - mouthW * 0.44f, cy - mouthH * 0.24f, cx + mouthW * 0.44f, cy + mouthH * 0.46f);
                canvas.drawArc(tempRect, 25f, 130f, false, mouthPaint);
                break;
        }
    }

    private void drawBuddyAndAnimatedClock(Canvas canvas, int w, int h, float dp) {
        float t = clockTransition;
        float ease = t * t * (3f - 2f * t);
        float minDim = Math.min(w, h);

        // Gentle twilight dimming when Fluffy Pup's bright sky transitions to Clock view
        if (facePack == FacePack.FLUFFY_PUPPY && deskMode == DeskMode.BUDDY && ease > 0.01f) {
            hudBgPaint.setColor(Color.argb(Math.round(145f * ease), 12, 18, 34));
            canvas.drawRect(-12f * dp, -12f * dp, w + 12f * dp, h + 12f * dp, hudBgPaint);
        }

        if (ease > 0.01f) {
            drawAnimatedClockPanel(canvas, w, h, dp, ease);
        }

        // Buddy smoothly glides from center stage over to the right stage while looking at the Clock
        float buddyCx = w * (0.50f + 0.27f * ease);
        float buddyCy = h * (0.50f + 0.02f * ease);
        float buddyScale = minDim * (0.96f - 0.46f * ease);
        drawFace(canvas, buddyCx, buddyCy, buddyScale, dp, true);
    }

    private void drawAnimatedClockPanel(Canvas canvas, int w, int h, float dp, float ease) {
        int alpha = Math.max(0, Math.min(255, Math.round(255f * ease)));
        float slideX = -(1f - ease) * w * 0.14f;

        float leftX = w * 0.08f;
        float maxW = w * 0.47f;

        canvas.save();
        canvas.translate(slideX, 0f);

        // 1. Auto-fit hero digits + side AM/PM & seconds stack so nothing ever clips or overflows
        float heroSize = Math.min(h * 0.33f, w * 0.155f);
        bigClockPaint.setTextSize(heroSize);
        float heroW = bigClockPaint.measureText(cachedBigHourMin);
        float sideStackW = 46f * dp;
        if (heroW + sideStackW > maxW && heroW > 1f) {
            heroSize *= Math.max(0.45f, (maxW - sideStackW) / heroW);
            bigClockPaint.setTextSize(heroSize);
            heroW = bigClockPaint.measureText(cachedBigHourMin);
        }

        Paint.FontMetrics heroFm = bigClockPaint.getFontMetrics();
        float capH = -heroFm.ascent * 0.72f;
        float baseY = h * 0.53f + capH * 0.36f;

        // 2. Clean spaced uppercase date + weather right above the hero digits
        StringBuilder topMeta = new StringBuilder(cachedDateStr);
        if (!weatherSummary.isEmpty()) {
            topMeta.append("   •   ").append(weatherSummary.toUpperCase(Locale.US));
        }
        String topMetaStr = topMeta.toString();
        float metaSize = 12.5f * dp;
        datePaint.setTextSize(metaSize);
        float metaW = datePaint.measureText(topMetaStr);
        if (metaW > maxW && metaW > 1f) {
            datePaint.setTextSize(metaSize * Math.max(0.70f, maxW / metaW));
        }
        datePaint.setColor(TEXT_MUTED);
        datePaint.setAlpha(Math.round(215f * ease));
        float dateY = baseY - capH - 18f * dp;
        canvas.drawText(topMetaStr, leftX, dateY, datePaint);

        // 3. Minimalist hero HH:MM
        bigClockPaint.setColor(TEXT_PRIMARY);
        bigClockPaint.setAlpha(alpha);
        canvas.drawText(cachedBigHourMin, leftX, baseY, bigClockPaint);
        bigClockPaint.setAlpha(255);

        // 4. Stacked AM/PM (top) + ticking seconds (bottom) beside the digits
        float sideX = leftX + heroW + 10f * dp;
        menuLabelPaint.setColor(theme.primaryColor);
        menuLabelPaint.setAlpha(Math.round(230f * ease));
        menuLabelPaint.setTextSize(Math.max(10f * dp, heroSize * 0.145f));
        canvas.drawText(cachedAmPmStr, sideX, baseY - capH + Math.max(12f * dp, heroSize * 0.16f), menuLabelPaint);
        menuLabelPaint.setAlpha(255);

        datePaint.setColor(TEXT_MUTED);
        datePaint.setAlpha(Math.round(220f * ease));
        datePaint.setTextSize(Math.max(14f * dp, heroSize * 0.21f));
        canvas.drawText(cachedSecStr, sideX, baseY - 2f * dp, datePaint);

        // 5. Sleek 2.5dp minute progress bar underneath
        float secFraction = (System.currentTimeMillis() % 60_000L) / 60_000f;
        float barW = Math.min(maxW * 0.90f, heroW + 38f * dp);
        float barH = 2.6f * dp;
        float barTop = baseY + 18f * dp;

        hudBgPaint.setColor(TEXT_MUTED);
        hudBgPaint.setAlpha(Math.round(52f * ease));
        tempRect.set(leftX, barTop, leftX + barW, barTop + barH);
        canvas.drawRoundRect(tempRect, barH * 0.5f, barH * 0.5f, hudBgPaint);

        hudBgPaint.setColor(theme.primaryColor);
        hudBgPaint.setAlpha(Math.round(225f * ease));
        tempRect.set(leftX, barTop, leftX + Math.max(barH * 2f, barW * secFraction), barTop + barH);
        canvas.drawRoundRect(tempRect, barH * 0.5f, barH * 0.5f, hudBgPaint);

        // 6. Quiet focus status line below the progress bar (only when active/logged)
        if (focusRunning || todayFocusMinutes > 0) {
            String focusMeta = focusRunning
                    ? "FOCUSING NOW"
                    : ("FOCUS  " + todayFocusMinutes + "M TODAY");
            datePaint.setColor(theme.primaryColor);
            datePaint.setAlpha(Math.round(190f * ease));
            datePaint.setTextSize(11.5f * dp);
            canvas.drawText(focusMeta, leftX, barTop + 21f * dp, datePaint);
        }

        datePaint.setAlpha(255);
        canvas.restore();
    }

    private void drawFocusMode(Canvas canvas, int w, int h, float dp) {
        float ringCx = w * 0.28f;
        float ringCy = h * 0.52f;
        float ringR = Math.min(w, h) * 0.28f;

        ringBgPaint.setColor(theme.hudBorder);
        ringBgPaint.setStrokeWidth(11f * dp);
        canvas.drawCircle(ringCx, ringCy, ringR, ringBgPaint);

        float totalMs = focusMinutes * 60_000f;
        float progress = totalMs > 0f ? Math.max(0f, Math.min(1f, focusRemainingMs / totalMs)) : 0f;
        ringFgPaint.setColor(focusRunning ? theme.primaryColor : theme.brightColor);
        ringFgPaint.setStrokeWidth(11f * dp);
        tempRect.set(ringCx - ringR, ringCy - ringR, ringCx + ringR, ringCy + ringR);
        canvas.drawArc(tempRect, -90f, 360f * progress, false, ringFgPaint);

        long totalSec = (focusRemainingMs + 999L) / 1000L;
        long mins = totalSec / 60L;
        long secs = totalSec % 60L;
        String timerStr = String.format(Locale.US, "%02d:%02d", mins, secs);

        hudTextPaint.setColor(TEXT_PRIMARY);
        hudTextPaint.setTextSize(34f * dp);
        Paint.FontMetrics fm = hudTextPaint.getFontMetrics();
        canvas.drawText(timerStr, ringCx, ringCy - (fm.ascent + fm.descent) * 0.5f - 6f * dp, hudTextPaint);

        hudTextPaint.setColor(TEXT_MUTED);
        hudTextPaint.setTextSize(12f * dp);
        canvas.drawText(focusRunning ? "FOCUSING" : "READY", ringCx, ringCy + 24f * dp, hudTextPaint);

        BuddyMood savedMood = currentMood;
        if (focusRunning && currentMood == BuddyMood.NEUTRAL) {
            currentMood = BuddyMood.FOCUSED;
        }
        drawFace(canvas, w * 0.74f, h * 0.35f, Math.min(w, h) * 0.36f, dp, false);
        currentMood = savedMood;

        hudTextPaint.setTextSize(12f * dp);
        drawPill(canvas, focus15Rect, "15m", focusMinutes == 15);
        drawPill(canvas, focus25Rect, "25m", focusMinutes == 25);
        drawPill(canvas, focus50Rect, "50m", focusMinutes == 50);
        drawPill(canvas, focusStartRect, focusRunning ? "Pause" : "Start", focusRunning);
        drawPill(canvas, focusResetRect, "Reset", false);
    }

    private void drawLampMode(Canvas canvas, int w, int h, float dp) {
        int baseColor = LAMP_COLORS[lampPresetIndex];
        int r = Math.round(Color.red(baseColor) * lampBrightness);
        int g = Math.round(Color.green(baseColor) * lampBrightness);
        int b = Math.round(Color.blue(baseColor) * lampBrightness);
        canvas.drawColor(Color.rgb(r, g, b));

        hudTextPaint.setColor(Color.rgb(22, 22, 26));
        hudTextPaint.setTextSize(20f * dp);
        canvas.drawText("Cozy Desk Lamp • " + Math.round(lampBrightness * 100) + "%", w * 0.5f, h * 0.42f, hudTextPaint);

        hudTextPaint.setTextSize(12f * dp);
        for (int i = 0; i < LAMP_COLORS.length; i++) {
            drawPill(canvas, lampPresetRects[i], LAMP_NAMES[i], i == lampPresetIndex);
        }
        drawPill(canvas, lampDimmerRect, "Dimmer -", false);
        drawPill(canvas, lampBrighterRect, "Brighter +", false);
    }

    private void drawGamesMode(Canvas canvas, int w, int h, float dp) {
        drawFace(canvas, w * 0.5f, h * 0.27f, Math.min(w, h) * 0.30f, dp, false);

        hudTextPaint.setColor(theme.brightColor);
        hudTextPaint.setTextSize(15f * dp);
        canvas.drawText(rpsHeadline, w * 0.28f, h * 0.47f, hudTextPaint);
        hudTextPaint.setColor(TEXT_MUTED);
        hudTextPaint.setTextSize(12f * dp);
        canvas.drawText(rpsDetail, w * 0.28f, h * 0.52f, hudTextPaint);

        drawPill(canvas, rpsRockRect, "Rock", false);
        drawPill(canvas, rpsPaperRect, "Paper", false);
        drawPill(canvas, rpsScissorsRect, "Scissors", false);

        hudTextPaint.setColor(theme.brightColor);
        hudTextPaint.setTextSize(15f * dp);
        canvas.drawText("Quick Luck", w * 0.74f, h * 0.47f, hudTextPaint);
        hudTextPaint.setColor(TEXT_MUTED);
        hudTextPaint.setTextSize(12f * dp);
        canvas.drawText(luckResult, w * 0.74f, h * 0.52f, hudTextPaint);

        drawPill(canvas, coinFlipRect, "Flip Coin", false);
        drawPill(canvas, diceRollRect, "Roll Dice", false);
    }

    private void drawMinimalTopHud(Canvas canvas, int w, int h, float dp) {
        float pad = 14f * dp;

        // Top-left minimal clock, date & weather (smoothly cross-fades out when Big Clock slides in)
        float clockFadeOut = (deskMode == DeskMode.CLOCK) ? 0f : Math.max(0f, 1f - clockTransition * 1.4f);
        if (clockFadeOut > 0.02f) {
            boolean lightBackdrop = (deskMode == DeskMode.LAMP)
                    || (deskMode == DeskMode.BUDDY && facePack == FacePack.FLUFFY_PUPPY);
            clockPaint.setColor(lightBackdrop ? Color.rgb(42, 30, 26) : TEXT_PRIMARY);
            datePaint.setColor(lightBackdrop ? Color.rgb(86, 66, 58) : TEXT_MUTED);
            int hudClockAlpha = Math.round(255f * clockFadeOut);
            clockPaint.setAlpha(hudClockAlpha);
            datePaint.setAlpha(hudClockAlpha);
            clockPaint.setTextSize(20f * dp);
            datePaint.setTextSize(11.5f * dp);
            canvas.drawText(cachedTimeStr, pad, pad + 19f * dp, clockPaint);
            String subLine = weatherSummary.isEmpty() ? cachedDateStr : (cachedDateStr + "  •  " + weatherSummary);
            canvas.drawText(subLine, pad, pad + 35f * dp, datePaint);
            clockPaint.setAlpha(255);
            datePaint.setAlpha(255);
        }

        // Top-right: Battery badge + SINGLE Menu button
        hudTextPaint.setTextSize(12f * dp);
        hudBorderPaint.setStrokeWidth(1.1f * dp);

        String batLabel = isCharging ? (batteryPercent + "% ⚡") : (batteryPercent + "%");
        drawPill(canvas, batteryPillRect, batLabel, isCharging);
        boolean updateReadyDot = (otaUiState == OtaUiState.AVAILABLE || otaUiState == OtaUiState.READY_TO_INSTALL);
        String menuLabel = menuOpen ? "✕ Close" : (updateReadyDot ? "☰ Menu •" : "☰ Menu");
        drawPill(canvas, menuBtnRect, menuLabel, menuOpen || updateReadyDot);
    }

    private void drawMenuOverlay(Canvas canvas, int w, int h, float dp) {
        canvas.drawRect(0, 0, w, h, menuBackdropPaint);

        // Card background + border
        float radius = 20f * dp;
        hudBgPaint.setColor(theme.bgColor);
        hudBgPaint.setAlpha(246);
        canvas.drawRoundRect(menuCardRect, radius, radius, hudBgPaint);

        hudBorderPaint.setColor(theme.primaryColor);
        hudBorderPaint.setAlpha(155);
        hudBorderPaint.setStrokeWidth(1.5f * dp);
        canvas.drawRoundRect(menuCardRect, radius, radius, hudBorderPaint);

        float menuScale = Math.min(1f, Math.min(w / (560f * dp), h / (325f * dp)));
        float mPad = 14f * dp * menuScale;
        float textLeft = menuCardRect.left + mPad;

        // Menu Header + Version + Level/XP
        int level = (xp / 100) + 1;
        String verTag = otaCurrentVersion.isEmpty() ? "" : ("v" + otaCurrentVersion + "  •  ");
        menuLabelPaint.setColor(TEXT_PRIMARY);
        menuLabelPaint.setTextSize(13.5f * dp * menuScale);
        canvas.drawText("Menu  •  " + verTag + "Lv." + level + " (" + xp + " XP)", textLeft, menuHeaderY, menuLabelPaint);

        hudTextPaint.setTextSize(12f * dp * menuScale);
        boolean otaHighlight = (otaUiState == OtaUiState.AVAILABLE || otaUiState == OtaUiState.READY_TO_INSTALL);
        drawPill(canvas, menuOtaRect, otaHighlight ? "OTA Update •" : "OTA Update", otaHighlight);
        drawPill(canvas, menuCloseRect, "✕", false);

        // Section labels
        menuLabelPaint.setColor(TEXT_MUTED);
        menuLabelPaint.setTextSize(10.5f * dp * menuScale);
        canvas.drawText("MODE", textLeft, menuModeLabelY, menuLabelPaint);
        canvas.drawText("STYLE & FUN", textLeft, menuStyleLabelY, menuLabelPaint);
        canvas.drawText("AUDIO & DESK", textLeft, menuAudioLabelY, menuLabelPaint);

        hudTextPaint.setTextSize(11.5f * dp * menuScale);
        hudBorderPaint.setStrokeWidth(1.1f * dp);

        // Modes row
        DeskMode[] modes = DeskMode.values();
        for (int i = 0; i < modes.length; i++) {
            drawPill(canvas, modeBtnRects[i], modes[i].label, deskMode == modes[i]);
        }

        // Style & Fun row (5 pills)
        drawPill(canvas, facePackBtnRect, facePack.label, true);
        drawPill(canvas, themeBtnRect, theme.label, false);
        drawPill(canvas, hatBtnRect, accessory.label, accessory != BuddyAccessory.NONE);
        drawPill(canvas, sleepBtnRect, "Sleep", currentMood == BuddyMood.SLEEPY);
        drawPill(canvas, quoteBtnRect, "Quote ✨", false);

        // Audio & Desk rows (4 + 3 pills)
        drawPill(canvas, soundBtnRect, muted ? "Sound: Off" : "Sound: On", !muted);
        drawPill(canvas, voiceBtnRect, voiceHelper.isEnabled() ? "Voice: On" : "Voice: Off", voiceHelper.isEnabled());
        drawPill(canvas, ambientBtnRect, ambientPlayer.getMode().label,
                ambientPlayer.getMode() != AmbientSoundPlayer.AmbientMode.OFF);
        drawPill(canvas, waterBtnRect, waterReminderOn ? "Water: On" : "Water: Off", waterReminderOn);

        drawPill(canvas, autoShowBtnRect, autoShowOn ? "AutoShow: On" : "AutoShow: Off", autoShowOn);
        drawPill(canvas, dimBtnRect, nightDim ? "Dim: On" : "Dim: Off", nightDim);
        drawPill(canvas, awakeBtnRect, keepAwake ? "Awake: On" : "Awake: Off", keepAwake);
    }

    private void drawOtaOverlay(Canvas canvas, int w, int h, float dp) {
        canvas.drawRect(0, 0, w, h, menuBackdropPaint);

        float radius = 20f * dp;
        hudBgPaint.setColor(theme.bgColor);
        hudBgPaint.setAlpha(248);
        canvas.drawRoundRect(otaCardRect, radius, radius, hudBgPaint);

        hudBorderPaint.setColor(theme.primaryColor);
        hudBorderPaint.setAlpha(175);
        hudBorderPaint.setStrokeWidth(1.5f * dp);
        canvas.drawRoundRect(otaCardRect, radius, radius, hudBorderPaint);

        float menuScale = Math.min(1f, Math.min(w / (560f * dp), h / (325f * dp)));
        float pad = 18f * dp * menuScale;
        float textX = otaCardRect.left + pad;

        menuLabelPaint.setColor(TEXT_PRIMARY);
        menuLabelPaint.setTextSize(16f * dp * menuScale);
        canvas.drawText("Desk Buddy OTA Update", textX, otaCardRect.top + pad + 14f * dp * menuScale, menuLabelPaint);

        String verLine = "Installed: v" + (otaCurrentVersion.isEmpty() ? "?" : otaCurrentVersion);
        if (otaRelease != null) {
            float mb = otaRelease.sizeBytes / (1024f * 1024f);
            String sizeStr = otaRelease.sizeBytes > 0 ? String.format(Locale.US, " (%.1f MB)", mb) : "";
            verLine += "   •   Latest: v" + otaRelease.versionName + sizeStr;
        }
        menuLabelPaint.setColor(theme.brightColor);
        menuLabelPaint.setTextSize(12f * dp * menuScale);
        canvas.drawText(verLine, textX, otaCardRect.top + pad + 38f * dp * menuScale, menuLabelPaint);

        menuLabelPaint.setColor(TEXT_MUTED);
        menuLabelPaint.setTextSize(12.5f * dp * menuScale);
        canvas.drawText(otaDetailText, textX, otaCardRect.top + pad + 64f * dp * menuScale, menuLabelPaint);

        // Progress bar during download or ready state
        if (otaUiState == OtaUiState.DOWNLOADING || otaUiState == OtaUiState.READY_TO_INSTALL) {
            float r = otaProgressTrackRect.height() * 0.5f;
            hudBgPaint.setColor(theme.hudBg);
            hudBgPaint.setAlpha(235);
            canvas.drawRoundRect(otaProgressTrackRect, r, r, hudBgPaint);

            float fillW = otaProgressTrackRect.width() * (Math.max(2, otaProgressPercent) / 100f);
            tempRect.set(otaProgressTrackRect.left, otaProgressTrackRect.top,
                    otaProgressTrackRect.left + fillW, otaProgressTrackRect.bottom);
            eyePaint.setColor(otaUiState == OtaUiState.READY_TO_INSTALL ? MINT_CHARGE : theme.primaryColor);
            eyePaint.setAlpha(255);
            canvas.drawRoundRect(tempRect, r, r, eyePaint);
        }

        String primaryLabel;
        boolean primaryActive = true;
        switch (otaUiState) {
            case CHECKING:
                primaryLabel = "Checking...";
                primaryActive = false;
                break;
            case AVAILABLE:
                primaryLabel = "Download & Install";
                break;
            case DOWNLOADING:
                primaryLabel = "Cancel (" + otaProgressPercent + "%)";
                primaryActive = false;
                break;
            case READY_TO_INSTALL:
            case NEEDS_PERMISSION:
                primaryLabel = "Install Now";
                break;
            case UP_TO_DATE:
            case ERROR:
            case IDLE:
            default:
                primaryLabel = "Check GitHub Now";
                break;
        }

        hudTextPaint.setTextSize(12.5f * dp * menuScale);
        drawPill(canvas, otaPrimaryBtnRect, primaryLabel, primaryActive);
        drawPill(canvas, otaCloseBtnRect, "Close", false);
    }

    private void drawPill(Canvas canvas, RectF rect, String label, boolean active) {
        float radius = rect.height() * 0.5f;
        hudBgPaint.setColor(active ? theme.hudActiveBg : theme.hudBg);
        hudBgPaint.setAlpha(active ? 235 : 210);
        canvas.drawRoundRect(rect, radius, radius, hudBgPaint);

        hudBorderPaint.setColor(active ? theme.primaryColor : theme.hudBorder);
        hudBorderPaint.setAlpha(active ? 215 : 220);
        canvas.drawRoundRect(rect, radius, radius, hudBorderPaint);

        hudTextPaint.setColor(active ? theme.brightColor : TEXT_PRIMARY);
        Paint.FontMetrics fm = hudTextPaint.getFontMetrics();
        float textY = rect.centerY() - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(label, rect.centerX(), textY, hudTextPaint);
    }

    private void drawStatusToast(Canvas canvas, int w, int h, float dp) {
        long now = SystemClock.uptimeMillis();
        if (menuOpen || now >= statusExpiresAtMs || statusText.isEmpty()) {
            return;
        }
        hudTextPaint.setTextSize(12.5f * dp);
        hudTextPaint.setColor(TEXT_PRIMARY);
        float textW = hudTextPaint.measureText(statusText);
        float pillW = Math.min(w - 32f * dp, textW + 28f * dp);
        float pillH = 28f * dp;
        float cx = w * 0.5f;
        float bottom = h - 14f * dp;

        tempRect.set(cx - pillW * 0.5f, bottom - pillH, cx + pillW * 0.5f, bottom);
        hudBgPaint.setColor(theme.hudBg);
        hudBgPaint.setAlpha(230);
        canvas.drawRoundRect(tempRect, pillH * 0.5f, pillH * 0.5f, hudBgPaint);

        hudBorderPaint.setColor(theme.primaryColor);
        hudBorderPaint.setAlpha(150);
        canvas.drawRoundRect(tempRect, pillH * 0.5f, pillH * 0.5f, hudBorderPaint);

        Paint.FontMetrics fm = hudTextPaint.getFontMetrics();
        float textY = tempRect.centerY() - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(statusText, cx, textY, hudTextPaint);
    }

    private int getMoodAccentColor() {
        switch (currentMood) {
            case LOVE:
                return theme.blushColor;
            case CHARGING:
                return MINT_CHARGE;
            case COOL:
                return COOL_RIM;
            default:
                return theme.primaryColor;
        }
    }

    public void setOtaChecking(String currentVersion) {
        this.otaCurrentVersion = currentVersion;
        this.otaUiState = OtaUiState.CHECKING;
        this.otaDetailText = "Checking GitHub for the latest Desk Buddy release...";
        invalidate();
    }

    public void setOtaUpToDate(String currentVersion, boolean showPopupToast) {
        this.otaCurrentVersion = currentVersion;
        this.otaUiState = OtaUiState.UP_TO_DATE;
        this.otaRelease = null;
        this.otaDetailText = "You are already running the latest version!";
        if (showPopupToast && !otaCardOpen) {
            showStatus("Desk Buddy is up to date (v" + currentVersion + ")", 2600L);
        }
        invalidate();
    }

    public void setOtaAvailable(OtaUpdateManager.ReleaseInfo release, String currentVersion, boolean autoAnnounce) {
        this.otaCurrentVersion = currentVersion;
        this.otaRelease = release;
        this.otaUiState = OtaUiState.AVAILABLE;
        this.otaDetailText = "New update v" + release.versionName + " ready to download inside the app.";
        if (autoAnnounce) {
            setMoodTemporary(BuddyMood.HAPPY, 3600L);
            showStatus("OTA Update v" + release.versionName + " available! Open Menu -> OTA Update", 5000L);
            soundEffects.playHappyChirp();
            voiceHelper.speak("New update available!");
        }
        invalidate();
    }

    public void setOtaProgress(int percent, long downloadedBytes, long totalBytes) {
        this.otaUiState = OtaUiState.DOWNLOADING;
        this.otaProgressPercent = percent;
        float dlMb = downloadedBytes / (1024f * 1024f);
        float totMb = totalBytes / (1024f * 1024f);
        if (totalBytes > 0) {
            this.otaDetailText = String.format(Locale.US, "Downloading update... %.1f / %.1f MB (%d%%)", dlMb, totMb, percent);
        } else {
            this.otaDetailText = String.format(Locale.US, "Downloading update... %.1f MB", dlMb);
        }
        invalidate();
    }

    public void setOtaReadyToInstall(File apkFile, boolean needsPermission) {
        this.otaDownloadedApk = apkFile;
        this.otaProgressPercent = 100;
        this.otaUiState = needsPermission ? OtaUiState.NEEDS_PERMISSION : OtaUiState.READY_TO_INSTALL;
        this.otaDetailText = needsPermission
                ? "Tap Install Now and allow 'Install unknown apps' for Desk Buddy."
                : "Download complete! Tap Install Now if installer did not open.";
        invalidate();
    }

    public void setOtaError(String message) {
        this.otaUiState = OtaUiState.ERROR;
        this.otaDetailText = message != null ? message : "Update check failed.";
        invalidate();
    }

    private boolean isOnTopButton(float x, float y) {
        return menuBtnRect.contains(x, y) || batteryPillRect.contains(x, y);
    }

    private boolean isOnModeControl(float x, float y) {
        if (deskMode == DeskMode.FOCUS) {
            return focus15Rect.contains(x, y) || focus25Rect.contains(x, y) || focus50Rect.contains(x, y)
                    || focusStartRect.contains(x, y) || focusResetRect.contains(x, y);
        } else if (deskMode == DeskMode.LAMP) {
            for (RectF r : lampPresetRects) {
                if (r.contains(x, y)) return true;
            }
            return lampDimmerRect.contains(x, y) || lampBrighterRect.contains(x, y);
        } else if (deskMode == DeskMode.GAMES) {
            return rpsRockRect.contains(x, y) || rpsPaperRect.contains(x, y) || rpsScissorsRect.contains(x, y)
                    || coinFlipRect.contains(x, y) || diceRollRect.contains(x, y);
        }
        return false;
    }

    private boolean handleMenuTap(float x, float y) {
        if (menuOtaRect.contains(x, y)) {
            menuOpen = false;
            otaCardOpen = true;
            soundEffects.playTapClick();
            if (otaUiState == OtaUiState.IDLE || otaUiState == OtaUiState.ERROR) {
                if (hostCallbacks != null) hostCallbacks.onCheckOtaRequested();
            }
            invalidate();
            return true;
        }
        if (menuCloseRect.contains(x, y) || menuBtnRect.contains(x, y) || !menuCardRect.contains(x, y)) {
            menuOpen = false;
            soundEffects.playTapClick();
            invalidate();
            return true;
        }

        // Modes (auto-close menu after switching mode)
        DeskMode[] modes = DeskMode.values();
        for (int i = 0; i < modes.length; i++) {
            if (modeBtnRects[i].contains(x, y)) {
                deskMode = modes[i];
                menuOpen = false;
                soundEffects.playTapClick();
                if (deskMode == DeskMode.FOCUS && focusRunning) {
                    currentMood = BuddyMood.FOCUSED;
                } else if (deskMode != DeskMode.FOCUS && currentMood == BuddyMood.FOCUSED) {
                    currentMood = BuddyMood.NEUTRAL;
                }
                invalidate();
                return true;
            }
        }

        // Style & Fun
        if (facePackBtnRect.contains(x, y)) {
            facePack = facePack.next();
            if (hostCallbacks != null) hostCallbacks.onFacePackChanged(facePack);
            soundEffects.playThemeSwitch();
            int idx = facePack.ordinal() + 1;
            int total = FacePack.values().length;
            showStatus(facePack.label + " (" + idx + "/" + total + ")", 2200L);
            invalidate();
            return true;
        }
        if (themeBtnRect.contains(x, y)) {
            theme = theme.next();
            rebuildBgGlow(getWidth(), getHeight());
            if (hostCallbacks != null) hostCallbacks.onThemeChanged(theme);
            soundEffects.playThemeSwitch();
            showStatus("Theme: " + theme.label, 2000L);
            invalidate();
            return true;
        }
        if (hatBtnRect.contains(x, y)) {
            accessory = accessory.next();
            if (hostCallbacks != null) hostCallbacks.onAccessoryChanged(accessory);
            soundEffects.playCuriousBoop();
            showStatus("Hat (Vector): " + accessory.label, 2000L);
            invalidate();
            return true;
        }
        if (sleepBtnRect.contains(x, y)) {
            toggleSleepMode();
            menuOpen = false;
            invalidate();
            return true;
        }
        if (quoteBtnRect.contains(x, y)) {
            lastQuote = QuoteRepository.nextRandom(lastQuote);
            menuOpen = false;
            setMoodTemporary(BuddyMood.HAPPY, 3600L);
            soundEffects.playHappyChirp();
            showStatus(lastQuote, 5200L);
            voiceHelper.speak(lastQuote);
            return true;
        }

        // Audio & Desk
        if (soundBtnRect.contains(x, y)) {
            if (hostCallbacks != null) hostCallbacks.onToggleSound();
            return true;
        }
        if (voiceBtnRect.contains(x, y)) {
            boolean next = !voiceHelper.isEnabled();
            voiceHelper.setEnabled(next);
            if (hostCallbacks != null) hostCallbacks.onVoiceToggled(next);
            soundEffects.playTapClick();
            if (next) voiceHelper.speak("Voice on!");
            invalidate();
            return true;
        }
        if (ambientBtnRect.contains(x, y)) {
            AmbientSoundPlayer.AmbientMode nextAmb = ambientPlayer.getMode().next();
            ambientPlayer.setMode(nextAmb);
            if (hostCallbacks != null) hostCallbacks.onAmbientModeChanged(nextAmb);
            soundEffects.playTapClick();
            invalidate();
            return true;
        }
        if (waterBtnRect.contains(x, y)) {
            waterReminderOn = !waterReminderOn;
            if (waterReminderOn) {
                nextWaterReminderMs = SystemClock.uptimeMillis() + WATER_INTERVAL_MS;
                soundEffects.playWaterDrop();
            } else {
                soundEffects.playTapClick();
            }
            if (hostCallbacks != null) hostCallbacks.onWaterReminderToggled(waterReminderOn);
            invalidate();
            return true;
        }
        if (autoShowBtnRect.contains(x, y)) {
            autoShowOn = !autoShowOn;
            autoClockPreviewActive = false;
            nextAutoShowToggleMs = SystemClock.uptimeMillis() + AUTO_SHOW_BUDDY_MS;
            if (hostCallbacks != null) hostCallbacks.onAutoShowToggled(autoShowOn);
            soundEffects.playTapClick();
            showStatus(autoShowOn ? "AutoShow ON: cycles Buddy & Big Clock!" : "AutoShow OFF", 2400L);
            invalidate();
            return true;
        }
        if (dimBtnRect.contains(x, y)) {
            nightDim = !nightDim;
            if (hostCallbacks != null) hostCallbacks.onNightDimToggled(nightDim);
            soundEffects.playTapClick();
            invalidate();
            return true;
        }
        if (awakeBtnRect.contains(x, y)) {
            if (hostCallbacks != null) hostCallbacks.onToggleKeepAwake();
            soundEffects.playTapClick();
            return true;
        }
        return true;
    }

    private boolean handleOtaCardTap(float x, float y) {
        if (otaCloseBtnRect.contains(x, y) || !otaCardRect.contains(x, y)) {
            if (otaUiState != OtaUiState.DOWNLOADING) {
                otaCardOpen = false;
                soundEffects.playTapClick();
                invalidate();
            }
            return true;
        }
        if (otaPrimaryBtnRect.contains(x, y)) {
            soundEffects.playTapClick();
            switch (otaUiState) {
                case CHECKING:
                    return true;
                case AVAILABLE:
                    if (otaRelease != null && hostCallbacks != null) {
                        hostCallbacks.onStartOtaDownloadRequested(otaRelease);
                    }
                    return true;
                case DOWNLOADING:
                    if (hostCallbacks != null) {
                        hostCallbacks.onCancelOtaDownloadRequested();
                    }
                    otaUiState = (otaRelease != null) ? OtaUiState.AVAILABLE : OtaUiState.IDLE;
                    otaDetailText = "Download cancelled.";
                    invalidate();
                    return true;
                case READY_TO_INSTALL:
                case NEEDS_PERMISSION:
                    if (otaDownloadedApk != null && hostCallbacks != null) {
                        hostCallbacks.onInstallDownloadedApkRequested();
                    }
                    return true;
                case UP_TO_DATE:
                case ERROR:
                case IDLE:
                default:
                    if (hostCallbacks != null) {
                        hostCallbacks.onCheckOtaRequested();
                    }
                    return true;
            }
        }
        return true;
    }

    private boolean handleModeControlTap(float x, float y) {
        if (deskMode == DeskMode.FOCUS) {
            if (focus15Rect.contains(x, y)) { setFocusPreset(15); return true; }
            if (focus25Rect.contains(x, y)) { setFocusPreset(25); return true; }
            if (focus50Rect.contains(x, y)) { setFocusPreset(50); return true; }
            if (focusStartRect.contains(x, y)) {
                if (focusRemainingMs <= 0L) focusRemainingMs = focusMinutes * 60_000L;
                focusRunning = !focusRunning;
                lastFocusTickMs = SystemClock.uptimeMillis();
                if (focusRunning) {
                    currentMood = BuddyMood.FOCUSED;
                    soundEffects.playFocusStart();
                    voiceHelper.speak("Focus started!");
                } else {
                    currentMood = BuddyMood.NEUTRAL;
                    soundEffects.playTapClick();
                }
                invalidate();
                return true;
            }
            if (focusResetRect.contains(x, y)) {
                focusRunning = false;
                focusRemainingMs = focusMinutes * 60_000L;
                currentMood = BuddyMood.NEUTRAL;
                soundEffects.playTapClick();
                invalidate();
                return true;
            }
        } else if (deskMode == DeskMode.LAMP) {
            for (int i = 0; i < LAMP_COLORS.length; i++) {
                if (lampPresetRects[i].contains(x, y)) {
                    lampPresetIndex = i;
                    soundEffects.playTapClick();
                    invalidate();
                    return true;
                }
            }
            if (lampDimmerRect.contains(x, y)) {
                lampBrightness = Math.max(0.20f, lampBrightness - 0.15f);
                soundEffects.playTapClick();
                invalidate();
                return true;
            }
            if (lampBrighterRect.contains(x, y)) {
                lampBrightness = Math.min(1.0f, lampBrightness + 0.15f);
                soundEffects.playTapClick();
                invalidate();
                return true;
            }
        } else if (deskMode == DeskMode.GAMES) {
            if (rpsRockRect.contains(x, y)) { playRps(0); return true; }
            if (rpsPaperRect.contains(x, y)) { playRps(1); return true; }
            if (rpsScissorsRect.contains(x, y)) { playRps(2); return true; }
            if (coinFlipRect.contains(x, y)) {
                boolean heads = random.nextBoolean();
                luckResult = "Coin landed on: " + (heads ? "HEADS!" : "TAILS!");
                setMoodTemporary(BuddyMood.HAPPY, 2200L);
                soundEffects.playCuriousBoop();
                invalidate();
                return true;
            }
            if (diceRollRect.contains(x, y)) {
                int roll = 1 + random.nextInt(6);
                luckResult = "Lucky Dice rolled: [ " + roll + " ]";
                setMoodTemporary(BuddyMood.GIGGLE, 2200L);
                soundEffects.playHappyChirp();
                invalidate();
                return true;
            }
        }
        return false;
    }

    private void setFocusPreset(int minutes) {
        focusRunning = false;
        focusMinutes = minutes;
        focusRemainingMs = minutes * 60_000L;
        currentMood = BuddyMood.NEUTRAL;
        soundEffects.playTapClick();
        invalidate();
    }

    private void playRps(int userChoice) {
        int buddyChoice = random.nextInt(3);
        String userStr = RPS_CHOICES[userChoice];
        String buddyStr = RPS_CHOICES[buddyChoice];
        if (userChoice == buddyChoice) {
            rpsHeadline = "Draw! Both picked " + buddyStr;
            rpsDetail = "Try again!";
            setMoodTemporary(BuddyMood.CURIOUS, 2400L);
            soundEffects.playCuriousBoop();
        } else if ((userChoice == 0 && buddyChoice == 2)
                || (userChoice == 1 && buddyChoice == 0)
                || (userChoice == 2 && buddyChoice == 1)) {
            addXp(10);
            rpsHeadline = "You Win! " + userStr + " beats " + buddyStr;
            rpsDetail = "+10 XP earned!";
            setMoodTemporary(BuddyMood.ANNOYED, 2400L);
            soundEffects.playGameWin();
        } else {
            rpsHeadline = "Buddy Wins! " + buddyStr + " beats " + userStr;
            rpsDetail = "Hehe, better luck next round!";
            setMoodTemporary(BuddyMood.GIGGLE, 2400L);
            soundEffects.playGameLose();
        }
        invalidate();
    }

    private void addXp(int delta) {
        xp += delta;
        if (hostCallbacks != null) {
            hostCallbacks.onXpChanged(xp);
        }
    }

    private void toggleSleepMode() {
        lastInteractionMs = SystemClock.uptimeMillis();
        if (currentMood == BuddyMood.SLEEPY) {
            setMoodTemporary(BuddyMood.HAPPY, 2600L);
            showStatus("I'm awake!", 2200L);
            soundEffects.playHappyChirp();
        } else {
            currentMood = BuddyMood.SLEEPY;
            moodExpiresAtMs = 0L;
            autoClockPreviewActive = false;
            showStatus("Taking a nap... Zzz", 2200L);
            soundEffects.playSleepyYawn();
        }
        invalidate();
    }

    private void toggleCoolMode() {
        lastInteractionMs = SystemClock.uptimeMillis();
        if (currentMood == BuddyMood.COOL) {
            currentMood = BuddyMood.NEUTRAL;
            moodExpiresAtMs = 0L;
            showStatus("Shades off!", 1800L);
            soundEffects.playTapClick();
        } else {
            currentMood = BuddyMood.COOL;
            moodExpiresAtMs = 0L;
            showStatus("Cool mode 😎", 2200L);
            soundEffects.playCoolChime();
        }
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        gestureDetector.onTouchEvent(event);

        float x = event.getX();
        float y = event.getY();
        long now = SystemClock.uptimeMillis();
        lastInteractionMs = now;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = y;
                draggedDuringTouch = false;
                if (menuOpen || otaCardOpen || isOnTopButton(x, y) || isOnModeControl(x, y)) {
                    return true;
                }
                if (deskMode == DeskMode.BUDDY) {
                    fingerActive = true;
                    updateLookTowardFinger(x, y);
                }
                return true;

            case MotionEvent.ACTION_MOVE:
                if (!menuOpen && !otaCardOpen && deskMode == DeskMode.BUDDY && fingerActive) {
                    updateLookTowardFinger(x, y);
                    if (Math.hypot(x - downX, y - downY) > touchSlop) {
                        draggedDuringTouch = true;
                        handleDragReaction(x, y, now);
                    }
                }
                return true;

            case MotionEvent.ACTION_UP:
                fingerActive = false;
                if (menuOpen) {
                    handleMenuTap(x, y);
                    return true;
                }
                if (otaCardOpen) {
                    handleOtaCardTap(x, y);
                    return true;
                }
                if (!draggedDuringTouch) {
                    if (menuBtnRect.contains(x, y)) {
                        menuOpen = true;
                        soundEffects.playTapClick();
                        invalidate();
                        return true;
                    }
                    if (batteryPillRect.contains(x, y)) {
                        soundEffects.playTapClick();
                        showStatus(isCharging ? "Charging at " + batteryPercent + "% ⚡" : "Battery at " + batteryPercent + "%", 2200L);
                        return true;
                    }
                    if (handleModeControlTap(x, y)) {
                        return true;
                    }
                    if (deskMode == DeskMode.BUDDY) {
                        if (autoClockPreviewActive) {
                            autoClockPreviewActive = false;
                            nextAutoShowToggleMs = now + AUTO_SHOW_BUDDY_MS;
                        }
                        handleBuddyTapReaction(x, y);
                    } else if (deskMode == DeskMode.CLOCK && x > getWidth() * 0.55f) {
                        setMoodTemporary(BuddyMood.LOVE, 2600L);
                        soundEffects.playLovePurr();
                    }
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                fingerActive = false;
                return true;
        }
        return super.onTouchEvent(event);
    }

    private void updateLookTowardFinger(float x, float y) {
        int w = getWidth();
        int h = getHeight();
        if (w > 0 && h > 0) {
            targetLookX = clamp((x - w * 0.5f) / (w * 0.35f), -1f, 1f);
            targetLookY = clamp((y - h * 0.50f) / (h * 0.35f), -1f, 1f);
        }
    }

    private void handleDragReaction(float x, float y, long now) {
        if (currentMood == BuddyMood.COOL || now - lastPetSoundMs < 950L) {
            return;
        }
        lastPetSoundMs = now;
        if (facePack == FacePack.FLUFFY_PUPPY) {
            handlePuppyZoneReaction(fluffyPuppyRenderer.hitTest(x, y), true);
            return;
        }
        if (facePack == FacePack.STAR_SPIRIT) {
            handleSpiritZoneReaction(starSpiritRenderer.hitTest(x, y), true);
            return;
        }
        int h = getHeight();
        if (y < h * 0.34f) {
            addXp(2);
            setMoodTemporary(BuddyMood.LOVE, MOOD_RECOVER_MS);
            showStatus("Purr... forehead pets feel cozy!", 2300L);
            soundEffects.playLovePurr();
        } else if (y > h * 0.68f) {
            addXp(2);
            setMoodTemporary(BuddyMood.GIGGLE, MOOD_RECOVER_MS);
            showStatus("Hehe, that tickles!", 2300L);
            soundEffects.playGiggle();
        } else {
            setMoodTemporary(BuddyMood.HAPPY, MOOD_RECOVER_MS);
            showStatus("Happy Buddy!", 2000L);
            soundEffects.playHappyChirp();
        }
    }

    private void handleBuddyTapReaction(float x, float y) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        if (currentMood == BuddyMood.SLEEPY) {
            setMoodTemporary(BuddyMood.HAPPY, 2600L);
            showStatus("Good to see you!", 2200L);
            soundEffects.playHappyChirp();
            voiceHelper.speak("Good to see you!");
            return;
        }

        if (currentMood == BuddyMood.COOL) {
            showStatus("Double-tap to take shades off!", 2000L);
            soundEffects.playTapClick();
            return;
        }

        if (facePack == FacePack.FLUFFY_PUPPY) {
            handlePuppyZoneReaction(fluffyPuppyRenderer.hitTest(x, y), false);
            return;
        }
        if (facePack == FacePack.STAR_SPIRIT) {
            handleSpiritZoneReaction(starSpiritRenderer.hitTest(x, y), false);
            return;
        }

        float base = Math.min(w, h) * 0.96f;
        float centerX = w * 0.5f;
        float eyeCenterY = h * 0.50f;
        float eyeSpacing = base * 0.37f;
        float eyeW = base * 0.27f;
        float eyeH = base * 0.34f;

        boolean hitLeftEye = Math.abs(x - (centerX - eyeSpacing)) < eyeW * 0.65f
                && Math.abs(y - eyeCenterY) < eyeH * 0.62f;
        boolean hitRightEye = Math.abs(x - (centerX + eyeSpacing)) < eyeW * 0.65f
                && Math.abs(y - eyeCenterY) < eyeH * 0.62f;

        if (hitLeftEye || hitRightEye) {
            setMoodTemporary(BuddyMood.ANNOYED, 2300L);
            showStatus("Hey! Careful with my eyes!", 2200L);
            soundEffects.playAnnoyedBuzz();
        } else if (y < eyeCenterY - eyeH * 0.45f) {
            addXp(2);
            setMoodTemporary(BuddyMood.LOVE, MOOD_RECOVER_MS);
            showStatus("Aww, thank you for the head pat!", 2300L);
            soundEffects.playLovePurr();
        } else if (y > eyeCenterY + eyeH * 0.58f) {
            addXp(2);
            setMoodTemporary(BuddyMood.GIGGLE, MOOD_RECOVER_MS);
            showStatus("Hehe! Chin tickles!", 2300L);
            soundEffects.playGiggle();
        } else {
            int step = tapCycleIndex % 5;
            tapCycleIndex++;
            if (step == 0) {
                setMoodTemporary(BuddyMood.WINK, 2100L);
                showStatus("Wink! 😉", 1800L);
                soundEffects.playWinkChime();
            } else if (step == 1) {
                setMoodTemporary(BuddyMood.SILLY, 2200L);
                showStatus("Blep! :P", 1800L);
                soundEffects.playSillyBlep();
            } else if (step == 2) {
                setMoodTemporary(BuddyMood.SURPRISED, 2000L);
                showStatus("Whoa! Surprised me!", 1800L);
                soundEffects.playSurprisedGasps();
            } else if (step == 3) {
                setMoodTemporary(BuddyMood.CONFUSED, 2300L);
                showStatus("Hmm? Curious...", 1900L);
                soundEffects.playCuriousBoop();
            } else {
                setMoodTemporary(BuddyMood.HAPPY, 2300L);
                showStatus("Happy Buddy!", 1900L);
                soundEffects.playHappyChirp();
            }
        }
    }

    private void handlePuppyZoneReaction(FluffyPuppyRenderer.TouchZone zone, boolean isRub) {
        fluffyPuppyRenderer.triggerZoneReaction(zone);
        int step = tapCycleIndex++;
        switch (zone) {
            case LEFT_EAR:
                addXp(1);
                if (step % 3 == 0) {
                    setMoodTemporary(BuddyMood.CURIOUS, 2400L);
                    showStatus("Left ear wiggle! *flop flop*", 2000L);
                    soundEffects.playCuriousBoop();
                } else if (step % 3 == 1) {
                    setMoodTemporary(BuddyMood.COZY, 2500L);
                    showStatus("Soft left ear scratches~", 2000L);
                    soundEffects.playShyChime();
                } else {
                    setMoodTemporary(BuddyMood.SHY, 2400L);
                    showStatus("Hehe, my left ear is ticklish!", 2000L);
                    soundEffects.playGiggle();
                }
                break;

            case RIGHT_EAR:
                addXp(1);
                if (step % 3 == 0) {
                    setMoodTemporary(BuddyMood.WINK, 2300L);
                    showStatus("Right ear perk! *wink*", 2000L);
                    soundEffects.playWinkChime();
                } else if (step % 3 == 1) {
                    setMoodTemporary(BuddyMood.COZY, 2500L);
                    showStatus("Right ear rubs feel cozy~", 2000L);
                    soundEffects.playShyChime();
                } else {
                    setMoodTemporary(BuddyMood.EXCITED, 2400L);
                    showStatus("Ear flip! Ready to play!", 2000L);
                    soundEffects.playHappyBark();
                }
                break;

            case HEAD_TOP:
                addXp(2);
                if (step % 3 == 0) {
                    setMoodTemporary(BuddyMood.COZY, 2800L);
                    showStatus("Head pats feel so cozy! *wag*", 2200L);
                    soundEffects.playLovePurr();
                } else if (step % 3 == 1) {
                    setMoodTemporary(BuddyMood.LOVE, 2800L);
                    showStatus("Aww, more head pats please! ♡", 2200L);
                    soundEffects.playLovePurr();
                } else {
                    setMoodTemporary(BuddyMood.HAPPY, 2600L);
                    showStatus("Good puppy! *happy tail wag*", 2200L);
                    soundEffects.playHappyBark();
                }
                break;

            case NOSE:
                if (step % 3 == 0) {
                    setMoodTemporary(BuddyMood.SURPRISED, 2100L);
                    showStatus("Boop! *sniff sniff*", 1900L);
                    soundEffects.playCuriousBoop();
                } else if (step % 3 == 1) {
                    setMoodTemporary(BuddyMood.SILLY, 2200L);
                    showStatus("Boop! *blep* :P", 1900L);
                    soundEffects.playSillyBlep();
                } else {
                    setMoodTemporary(BuddyMood.SHY, 2200L);
                    showStatus("Eep! You booped my pink nose!", 1900L);
                    soundEffects.playShyChime();
                }
                break;

            case EYES:
                if (step % 3 == 0) {
                    setMoodTemporary(BuddyMood.POUTY, 2300L);
                    showStatus("Hmph! Careful with my eyes!", 2000L);
                    soundEffects.playAnnoyedBuzz();
                } else if (step % 3 == 1) {
                    setMoodTemporary(BuddyMood.DIZZY, 2300L);
                    showStatus("Whoa, spinning stars! @ @", 2000L);
                    soundEffects.playDizzyWobble();
                } else {
                    setMoodTemporary(BuddyMood.ANNOYED, 2200L);
                    showStatus("Hey! Don't poke my eyes!", 2000L);
                    soundEffects.playAnnoyedBuzz();
                }
                break;

            case LEFT_CHEEK:
            case RIGHT_CHEEK:
                addXp(1);
                if (step % 2 == 0) {
                    setMoodTemporary(BuddyMood.SHY, 2500L);
                    showStatus(isRub ? "Squishy cheek rubs~ ♡" : "Hehe, blushing! ♡", 2100L);
                    soundEffects.playShyChime();
                } else {
                    setMoodTemporary(BuddyMood.LOVE, 2500L);
                    showStatus("Soft fluffy cheeks!", 2100L);
                    soundEffects.playLovePurr();
                }
                break;

            case LEFT_PAW:
            case RIGHT_PAW:
                addXp(2);
                if (step % 2 == 0) {
                    setMoodTemporary(BuddyMood.EXCITED, 2400L);
                    showStatus("High five! Look at my pink toe beans!", 2100L);
                    soundEffects.playHappyBark();
                } else {
                    setMoodTemporary(BuddyMood.CELEBRATE, 2400L);
                    showStatus("Paw shake! *arf arf*", 2100L);
                    soundEffects.playWinkChime();
                }
                break;

            case BELLY:
                addXp(2);
                if (step % 2 == 0) {
                    setMoodTemporary(BuddyMood.GIGGLE, 2600L);
                    showStatus(isRub ? "Belly rubs!! *fast tail wag*" : "Hehe, tummy tickles!", 2200L);
                    soundEffects.playGiggle();
                } else {
                    setMoodTemporary(BuddyMood.EXCITED, 2500L);
                    showStatus("So happy!! *arf arf*", 2100L);
                    soundEffects.playHappyBark();
                }
                break;

            case TAIL:
                addXp(1);
                if (step % 2 == 0) {
                    setMoodTemporary(BuddyMood.SURPRISED, 2200L);
                    showStatus("Whoa! Caught my fluffy tail!", 2000L);
                    soundEffects.playSurprisedGasps();
                } else {
                    setMoodTemporary(BuddyMood.EXCITED, 2400L);
                    showStatus("Turbo tail wag! *whoosh*", 2000L);
                    soundEffects.playHappyBark();
                }
                break;

            case LEFT_STAR:
            case RIGHT_STAR:
                addXp(2);
                setMoodTemporary(BuddyMood.STARRY, 2500L);
                showStatus("Ooh, shiny wish star! ★", 2100L);
                soundEffects.playStarSparkle();
                break;

            case NONE:
            default:
                int skyStep = step % 6;
                if (skyStep == 0) {
                    setMoodTemporary(BuddyMood.EXCITED, 2300L);
                    showStatus("Woof! Ready to hang out!", 1900L);
                    soundEffects.playHappyBark();
                } else if (skyStep == 1) {
                    setMoodTemporary(BuddyMood.SHY, 2300L);
                    showStatus("Feeling shy today~", 1900L);
                    soundEffects.playShyChime();
                } else if (skyStep == 2) {
                    setMoodTemporary(BuddyMood.COZY, 2300L);
                    showStatus("Comfy clouds & chill vibes!", 1900L);
                    soundEffects.playLovePurr();
                } else if (skyStep == 3) {
                    setMoodTemporary(BuddyMood.POUTY, 2200L);
                    showStatus("Hmph! Pet my head or paws!", 1900L);
                    soundEffects.playCuriousBoop();
                } else if (skyStep == 4) {
                    setMoodTemporary(BuddyMood.STARRY, 2300L);
                    showStatus("Starry eyes! ★", 1900L);
                    soundEffects.playStarSparkle();
                } else {
                    setMoodTemporary(BuddyMood.DIZZY, 2200L);
                    showStatus("Spinny dizzy pup! @ @", 1900L);
                    soundEffects.playDizzyWobble();
                }
                break;
        }
    }

    private void handleSpiritZoneReaction(StarSpiritRenderer.TouchZone zone, boolean isRub) {
        starSpiritRenderer.triggerBounce(2.4f);
        int step = tapCycleIndex++;
        switch (zone) {
            case MOON:
                addXp(2);
                starSpiritRenderer.triggerMoonPulse();
                setMoodTemporary(BuddyMood.STARRY, 2600L);
                showStatus("Wish upon the crescent moon! 🌙✨", 2200L);
                soundEffects.playStarSparkle();
                break;

            case HEAD:
                addXp(2);
                if (step % 2 == 0) {
                    setMoodTemporary(BuddyMood.COZY, 2600L);
                    showStatus(isRub ? "Cozy ghost head rubs~ ♡" : "Squishy head pat!", 2100L);
                    soundEffects.playLovePurr();
                } else {
                    setMoodTemporary(BuddyMood.LOVE, 2600L);
                    showStatus("Mochi Boo loves head pats! ♡", 2100L);
                    soundEffects.playShyChime();
                }
                break;

            case EYES:
                if (step % 3 == 0) {
                    setMoodTemporary(BuddyMood.DIZZY, 2300L);
                    showStatus("Whoa, starry spin! @ @", 2000L);
                    soundEffects.playDizzyWobble();
                } else if (step % 3 == 1) {
                    setMoodTemporary(BuddyMood.POUTY, 2200L);
                    showStatus("Hmph! Don't poke my eyes!", 2000L);
                    soundEffects.playAnnoyedBuzz();
                } else {
                    setMoodTemporary(BuddyMood.STARRY, 2300L);
                    showStatus("Twinkle twinkle! ★", 2000L);
                    soundEffects.playStarSparkle();
                }
                break;

            case ARMS:
                addXp(1);
                setMoodTemporary(BuddyMood.EXCITED, 2400L);
                showStatus("Waving my ghostly arms! ~", 2000L);
                soundEffects.playHappyChirp();
                break;

            case SKIRT:
                addXp(2);
                starSpiritRenderer.triggerPeekABoo();
                setMoodTemporary(BuddyMood.SHY, 2400L);
                showStatus("Peek-a-boo!! ✨", 2000L);
                soundEffects.playGiggle();
                break;

            case NONE:
            default:
                if (step % 3 == 0) {
                    starSpiritRenderer.triggerPeekABoo();
                    setMoodTemporary(BuddyMood.SURPRISED, 2200L);
                    showStatus("Boo! Flying around the sky!", 2000L);
                    soundEffects.playCuriousBoop();
                } else if (step % 3 == 1) {
                    setMoodTemporary(BuddyMood.COZY, 2400L);
                    showStatus("Floating on stardust~", 2000L);
                    soundEffects.playShyChime();
                } else {
                    setMoodTemporary(BuddyMood.STARRY, 2400L);
                    showStatus("Catching shooting stars! ★", 2000L);
                    soundEffects.playStarSparkle();
                }
                break;
        }
    }

    private void setMoodTemporary(BuddyMood mood, long durationMs) {
        if (this.currentMood != mood) {
            this.moodStartedMs = SystemClock.uptimeMillis();
            cuteBuddyRenderer.triggerBounce(2.2f);
            starSpiritRenderer.triggerBounce(2.4f);
            fluffyPuppyRenderer.triggerBounce(2.3f);
        }
        this.currentMood = mood;
        this.moodExpiresAtMs = SystemClock.uptimeMillis() + durationMs;
        invalidate();
    }

    public void release() {
        stopAnimation();
        webFaceRenderer.release();
    }

    private void showStatus(String text, long durationMs) {
        this.statusText = text;
        this.statusExpiresAtMs = SystemClock.uptimeMillis() + durationMs;
        invalidate();
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
