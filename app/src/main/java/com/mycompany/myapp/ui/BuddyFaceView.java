package com.mycompany.myapp.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import com.mycompany.myapp.buddy.BuddyMood;
import com.mycompany.myapp.hardware.SoundEffects;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * Custom 60 FPS Canvas view rendering Desk Buddy's animated widescreen face,
 * touch reactions, ambient particles, and minimal landscape desk HUD.
 */
public class BuddyFaceView extends View {

    public interface HostCallbacks {
        void onToggleSound();
        void onToggleKeepAwake();
    }

    private static final int BG_COLOR = Color.parseColor("#05070B");
    private static final int CYAN_MAIN = Color.parseColor("#38BDF8");
    private static final int CYAN_BRIGHT = Color.parseColor("#7DD3FC");
    private static final int CYAN_GLOW = Color.parseColor("#0284C7");
    private static final int MINT_CHARGE = Color.parseColor("#34D399");
    private static final int PINK_LOVE = Color.parseColor("#FB7185");
    private static final int COOL_RIM = Color.parseColor("#22D3EE");
    private static final int COOL_LENS = Color.parseColor("#0F172A");
    private static final int HUD_BG = Color.parseColor("#111827");
    private static final int HUD_ACTIVE_BG = Color.parseColor("#164E63");
    private static final int HUD_BORDER = Color.parseColor("#1F2937");
    private static final int TEXT_PRIMARY = Color.parseColor("#E2E8F0");
    private static final int TEXT_MUTED = Color.parseColor("#94A3B8");

    private static final long IDLE_SLEEP_MS = 90_000L;
    private static final long MOOD_RECOVER_MS = 3_600L;
    private static final long STATUS_DURATION_MS = 2_800L;
    private static final int PARTICLE_COUNT = 18;

    private final Random random = new Random();
    private final SoundEffects soundEffects;
    private final HostCallbacks hostCallbacks;
    private final GestureDetector gestureDetector;
    private final float touchSlop;

    // Pre-allocated drawing tools (zero allocations during onDraw)
    private final Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyeGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mouthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blushPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint particlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint clockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint coolLensPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint coolRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sleepZPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF tempRect = new RectF();
    private final RectF tempRect2 = new RectF();
    private final Path tempPath = new Path();

    // HUD hit targets
    private final RectF soundBtnRect = new RectF();
    private final RectF awakeBtnRect = new RectF();
    private final RectF coolBtnRect = new RectF();
    private final RectF sleepBtnRect = new RectF();
    private final RectF helpBtnRect = new RectF();
    private final RectF batteryPillRect = new RectF();

    // Ambient particles
    private final float[] particleX = new float[PARTICLE_COUNT];
    private final float[] particleY = new float[PARTICLE_COUNT];
    private final float[] particleRadius = new float[PARTICLE_COUNT];
    private final float[] particleSpeed = new float[PARTICLE_COUNT];
    private final int[] particleAlpha = new int[PARTICLE_COUNT];

    // Clock formatting
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("h:mm a", Locale.getDefault());
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("EEE, MMM d", Locale.getDefault());
    private final Date reusableDate = new Date();
    private String cachedTimeStr = "";
    private String cachedDateStr = "";
    private long lastClockUpdateMs = 0L;

    // Animation & state
    private boolean animating = false;
    private long lastFrameMs = 0L;
    private float elapsedSec = 0f;

    private BuddyMood currentMood = BuddyMood.NEUTRAL;
    private long moodExpiresAtMs = 0L;
    private long lastInteractionMs = SystemClock.uptimeMillis();
    private long lastPetSoundMs = 0L;

    private float lookX = 0f;
    private float lookY = 0f;
    private float targetLookX = 0f;
    private float targetLookY = 0f;
    private long nextLookSwitchMs = 0L;

    private float blinkProgress = 0f;
    private boolean blinking = false;
    private boolean doubleBlinkPending = false;
    private long nextBlinkMs = 0L;

    private boolean fingerActive = false;
    private boolean touchStartedOnHud = false;
    private boolean draggedDuringTouch = false;
    private float downX = 0f;
    private float downY = 0f;

    private String statusText = "";
    private long statusExpiresAtMs = 0L;
    private boolean showHelpHint = false;

    // Device status
    private int batteryPercent = 100;
    private boolean isCharging = false;
    private boolean muted = false;
    private boolean keepAwake = true;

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

    public BuddyFaceView(Context context, SoundEffects soundEffects, HostCallbacks hostCallbacks) {
        super(context);
        this.soundEffects = soundEffects;
        this.hostCallbacks = hostCallbacks;
        this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();

        initPaints();
        initParticles();
        scheduleNextBlink(SystemClock.uptimeMillis());
        scheduleNextLook(SystemClock.uptimeMillis());

        this.gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (!isOnHudButton(e.getX(), e.getY())) {
                    toggleCoolMode();
                    return true;
                }
                return false;
            }
        });

        showStatus("Hello! Pet my head or tap around!", 3200L);
    }

    private void initPaints() {
        eyePaint.setStyle(Paint.Style.FILL);
        eyePaint.setColor(CYAN_MAIN);

        eyeGlowPaint.setStyle(Paint.Style.FILL);
        eyeGlowPaint.setColor(CYAN_GLOW);

        highlightPaint.setStyle(Paint.Style.FILL);
        highlightPaint.setColor(Color.WHITE);

        mouthPaint.setStyle(Paint.Style.STROKE);
        mouthPaint.setStrokeCap(Paint.Cap.ROUND);
        mouthPaint.setStrokeJoin(Paint.Join.ROUND);
        mouthPaint.setColor(CYAN_BRIGHT);

        blushPaint.setStyle(Paint.Style.FILL);
        blushPaint.setColor(PINK_LOVE);

        particlePaint.setStyle(Paint.Style.FILL);
        particlePaint.setColor(CYAN_MAIN);

        hudBgPaint.setStyle(Paint.Style.FILL);
        hudBorderPaint.setStyle(Paint.Style.STROKE);

        hudTextPaint.setColor(TEXT_PRIMARY);
        hudTextPaint.setTextAlign(Paint.Align.CENTER);
        hudTextPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        clockPaint.setColor(TEXT_PRIMARY);
        clockPaint.setTextAlign(Paint.Align.LEFT);
        clockPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        datePaint.setColor(TEXT_MUTED);
        datePaint.setTextAlign(Paint.Align.LEFT);

        coolLensPaint.setStyle(Paint.Style.FILL);
        coolLensPaint.setColor(COOL_LENS);

        coolRimPaint.setStyle(Paint.Style.STROKE);
        coolRimPaint.setStrokeJoin(Paint.Join.ROUND);
        coolRimPaint.setColor(COOL_RIM);

        sleepZPaint.setColor(CYAN_BRIGHT);
        sleepZPaint.setTextAlign(Paint.Align.CENTER);
        sleepZPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
    }

    private void initParticles() {
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            particleX[i] = random.nextFloat();
            particleY[i] = random.nextFloat();
            particleRadius[i] = 1.5f + random.nextFloat() * 3.0f;
            particleSpeed[i] = 0.015f + random.nextFloat() * 0.03f;
            particleAlpha[i] = 20 + random.nextInt(55);
        }
    }

    public void startAnimation() {
        if (!animating) {
            animating = true;
            lastFrameMs = SystemClock.uptimeMillis();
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
        } else if (!charging && percent <= 20 && currentMood == BuddyMood.NEUTRAL) {
            showStatus("Getting sleepy... battery at " + percent + "%", 2800L);
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        layoutHud(w, h);
    }

    private void layoutHud(int w, int h) {
        float dp = getResources().getDisplayMetrics().density;
        float pad = 16f * dp;
        float btnH = 34f * dp;
        float gap = 8f * dp;

        float right = w - pad;
        float top = pad;

        float helpW = 36f * dp;
        helpBtnRect.set(right - helpW, top, right, top + btnH);
        right = helpBtnRect.left - gap;

        float sleepW = 68f * dp;
        sleepBtnRect.set(right - sleepW, top, right, top + btnH);
        right = sleepBtnRect.left - gap;

        float coolW = 62f * dp;
        coolBtnRect.set(right - coolW, top, right, top + btnH);
        right = coolBtnRect.left - gap;

        float awakeW = 86f * dp;
        awakeBtnRect.set(right - awakeW, top, right, top + btnH);
        right = awakeBtnRect.left - gap;

        float soundW = 80f * dp;
        soundBtnRect.set(right - soundW, top, right, top + btnH);
        right = soundBtnRect.left - gap;

        float batW = 72f * dp;
        batteryPillRect.set(right - batW, top, right, top + btnH);
    }

    private void stepAnimation() {
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameMs) / 1000f));
        lastFrameMs = now;
        elapsedSec += dt;

        // Recover temporary reactions back to neutral
        if (moodExpiresAtMs > 0L && now >= moodExpiresAtMs) {
            moodExpiresAtMs = 0L;
            if (currentMood != BuddyMood.COOL && currentMood != BuddyMood.SLEEPY) {
                currentMood = BuddyMood.NEUTRAL;
            }
        }

        // Auto-sleep when idle on the desk (unless charging or in cool mode)
        if (!isCharging && currentMood == BuddyMood.NEUTRAL
                && (now - lastInteractionMs) > IDLE_SLEEP_MS) {
            currentMood = BuddyMood.SLEEPY;
            soundEffects.playSleepyYawn();
        }

        // Smooth eye look interpolation
        float lerpRate = Math.min(1f, dt * 8.5f);
        lookX += (targetLookX - lookX) * lerpRate;
        lookY += (targetLookY - lookY) * lerpRate;

        // Idle wandering gaze
        if (!fingerActive && now >= nextLookSwitchMs) {
            if (currentMood == BuddyMood.SLEEPY || currentMood == BuddyMood.COOL) {
                targetLookX = 0f;
                targetLookY = 0f;
            } else if (random.nextFloat() < 0.35f) {
                targetLookX = 0f;
                targetLookY = 0f;
            } else {
                targetLookX = (random.nextFloat() * 2f - 1f) * 0.65f;
                targetLookY = (random.nextFloat() * 2f - 1f) * 0.45f;
            }
            scheduleNextLook(now);
        }

        // Natural blinking
        if (!blinking && now >= nextBlinkMs && currentMood != BuddyMood.SLEEPY) {
            blinking = true;
            blinkProgress = 0f;
        }
        if (blinking) {
            blinkProgress += dt * 7.5f;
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

        // Drift ambient particles upward
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            particleY[i] -= particleSpeed[i] * dt;
            if (particleY[i] < -0.05f) {
                particleY[i] = 1.05f;
                particleX[i] = random.nextFloat();
            }
        }

        // Update clock string once per second
        if (now - lastClockUpdateMs >= 1000L || cachedTimeStr.isEmpty()) {
            lastClockUpdateMs = now;
            reusableDate.setTime(System.currentTimeMillis());
            cachedTimeStr = timeFormat.format(reusableDate);
            cachedDateStr = dateFormat.format(reusableDate);
        }
    }

    private void scheduleNextBlink(long now) {
        nextBlinkMs = now + 2400L + random.nextInt(3000);
        doubleBlinkPending = random.nextFloat() < 0.22f;
    }

    private void scheduleNextLook(long now) {
        nextLookSwitchMs = now + 1800L + random.nextInt(2600);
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
        canvas.drawColor(BG_COLOR);

        // Burn-in safe gentle pixel drift (max ~3dp)
        float driftX = (float) Math.sin(elapsedSec * 0.08f) * 3f * dp;
        float driftY = (float) Math.cos(elapsedSec * 0.06f) * 2.5f * dp;

        drawParticles(canvas, w, h, dp);

        canvas.save();
        canvas.translate(driftX, driftY);
        drawFace(canvas, w, h, dp);
        canvas.restore();

        drawHud(canvas, w, h, dp);
        drawBottomBanner(canvas, w, h, dp);
    }

    private void drawParticles(Canvas canvas, int w, int h, float dp) {
        int baseColor = getMoodAccentColor();
        particlePaint.setColor(baseColor);
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            int alpha = currentMood == BuddyMood.SLEEPY ? particleAlpha[i] / 2 : particleAlpha[i];
            particlePaint.setAlpha(alpha);
            float px = particleX[i] * w;
            float py = particleY[i] * h;
            canvas.drawCircle(px, py, particleRadius[i] * dp, particlePaint);
        }
    }

    private void drawFace(Canvas canvas, int w, int h, float dp) {
        float base = Math.min(w, h);
        float centerX = w * 0.5f;
        float eyeCenterY = h * 0.46f;
        float eyeSpacing = base * 0.36f;
        float eyeW = base * 0.27f;
        float eyeH = base * 0.33f;

        // Subtle breathing & mood bounce
        float breathY = (float) Math.sin(elapsedSec * 2.1f) * 3f * dp;
        if (currentMood == BuddyMood.GIGGLE) {
            breathY += (float) Math.abs(Math.sin(elapsedSec * 14f)) * -9f * dp;
        } else if (currentMood == BuddyMood.HAPPY || currentMood == BuddyMood.LOVE) {
            breathY += (float) Math.sin(elapsedSec * 6f) * 4f * dp;
        }

        float gazeShiftX = lookX * (eyeW * 0.22f);
        float gazeShiftY = lookY * (eyeH * 0.16f);

        float leftEyeX = centerX - eyeSpacing + gazeShiftX;
        float rightEyeX = centerX + eyeSpacing + gazeShiftX;
        float eyesY = eyeCenterY + breathY + gazeShiftY;

        // Draw blush when happy, loving, or giggling
        if (currentMood == BuddyMood.LOVE || currentMood == BuddyMood.HAPPY || currentMood == BuddyMood.GIGGLE) {
            float blushY = eyesY + eyeH * 0.56f;
            float blushOffset = eyeSpacing + eyeW * 0.34f;
            blushPaint.setAlpha(currentMood == BuddyMood.LOVE ? 125 : 80);
            tempRect.set(centerX - blushOffset - eyeW * 0.28f, blushY - eyeH * 0.11f,
                    centerX - blushOffset + eyeW * 0.28f, blushY + eyeH * 0.11f);
            canvas.drawOval(tempRect, blushPaint);
            tempRect.set(centerX + blushOffset - eyeW * 0.28f, blushY - eyeH * 0.11f,
                    centerX + blushOffset + eyeW * 0.28f, blushY + eyeH * 0.11f);
            canvas.drawOval(tempRect, blushPaint);
        }

        // Draw eyes according to mood
        switch (currentMood) {
            case LOVE:
                float heartScale = 1.0f + 0.08f * (float) Math.sin(elapsedSec * 8f);
                drawHeartEye(canvas, leftEyeX, eyesY, eyeW * 0.55f * heartScale, dp);
                drawHeartEye(canvas, rightEyeX, eyesY, eyeW * 0.55f * heartScale, dp);
                break;

            case HAPPY:
            case GIGGLE:
                drawHappyArchEye(canvas, leftEyeX, eyesY, eyeW, eyeH, dp);
                drawHappyArchEye(canvas, rightEyeX, eyesY, eyeW, eyeH, dp);
                break;

            case ANNOYED:
                drawAnnoyedEye(canvas, leftEyeX, eyesY, eyeW, eyeH, true, dp);
                drawAnnoyedEye(canvas, rightEyeX, eyesY, eyeW, eyeH, false, dp);
                break;

            case SLEEPY:
                drawSleepyEye(canvas, leftEyeX, eyesY, eyeW, eyeH, dp);
                drawSleepyEye(canvas, rightEyeX, eyesY, eyeW, eyeH, dp);
                drawFloatingZzz(canvas, rightEyeX + eyeW * 0.7f, eyesY - eyeH * 0.4f, base, dp);
                break;

            case COOL:
                drawCoolSunglasses(canvas, centerX + gazeShiftX * 0.5f, eyesY, eyeSpacing, eyeW, eyeH, dp);
                break;

            case CHARGING:
                drawGlowingRectEye(canvas, leftEyeX, eyesY, eyeW, eyeH, MINT_CHARGE, dp);
                drawGlowingRectEye(canvas, rightEyeX, eyesY, eyeW, eyeH, MINT_CHARGE, dp);
                drawLightningBadge(canvas, centerX, eyesY - eyeH * 0.75f, base * 0.08f, dp);
                break;

            case NEUTRAL:
            default:
                drawGlowingRectEye(canvas, leftEyeX, eyesY, eyeW, eyeH, CYAN_MAIN, dp);
                drawGlowingRectEye(canvas, rightEyeX, eyesY, eyeW, eyeH, CYAN_MAIN, dp);
                break;
        }

        // Draw expressive mouth
        drawMouth(canvas, centerX + gazeShiftX * 0.35f, eyeCenterY + eyeH * 0.78f + breathY, base, dp);
    }

    private void drawGlowingRectEye(Canvas canvas, float cx, float cy, float eyeW, float eyeH, int color, float dp) {
        float openFactor = 1f;
        if (blinking) {
            openFactor = Math.abs(1f - blinkProgress);
            openFactor = Math.max(0.06f, openFactor);
        }

        float curH = eyeH * openFactor;
        float corner = Math.min(eyeW, curH) * 0.36f;

        // Soft outer glow
        eyeGlowPaint.setColor(color);
        eyeGlowPaint.setAlpha(45);
        float glowPad = 8f * dp;
        tempRect.set(cx - eyeW * 0.5f - glowPad, cy - curH * 0.5f - glowPad,
                cx + eyeW * 0.5f + glowPad, cy + curH * 0.5f + glowPad);
        canvas.drawRoundRect(tempRect, corner + glowPad, corner + glowPad, eyeGlowPaint);

        // Main eye body
        eyePaint.setColor(color);
        eyePaint.setAlpha(255);
        tempRect.set(cx - eyeW * 0.5f, cy - curH * 0.5f, cx + eyeW * 0.5f, cy + curH * 0.5f);
        canvas.drawRoundRect(tempRect, corner, corner, eyePaint);

        // Specular sparkle when open
        if (openFactor > 0.45f) {
            highlightPaint.setAlpha(200);
            float dotR = eyeW * 0.11f;
            canvas.drawCircle(cx - eyeW * 0.18f + lookX * 4f * dp,
                    cy - curH * 0.22f + lookY * 3f * dp, dotR, highlightPaint);
            highlightPaint.setAlpha(120);
            canvas.drawCircle(cx + eyeW * 0.16f + lookX * 3f * dp,
                    cy + curH * 0.18f + lookY * 2f * dp, dotR * 0.5f, highlightPaint);
        }
    }

    private void drawHappyArchEye(Canvas canvas, float cx, float cy, float eyeW, float eyeH, float dp) {
        mouthPaint.setColor(CYAN_BRIGHT);
        mouthPaint.setStrokeWidth(Math.max(8f * dp, eyeW * 0.14f));
        tempRect.set(cx - eyeW * 0.46f, cy - eyeH * 0.25f, cx + eyeW * 0.46f, cy + eyeH * 0.45f);
        canvas.drawArc(tempRect, 195f, 150f, false, mouthPaint);
    }

    private void drawHeartEye(Canvas canvas, float cx, float cy, float r, float dp) {
        eyeGlowPaint.setColor(PINK_LOVE);
        eyeGlowPaint.setAlpha(55);
        canvas.drawCircle(cx, cy, r * 1.15f, eyeGlowPaint);

        eyePaint.setColor(PINK_LOVE);
        eyePaint.setAlpha(255);
        tempPath.reset();
        tempPath.moveTo(cx, cy + r * 0.82f);
        tempPath.cubicTo(cx - r * 1.35f, cy - r * 0.05f, cx - r * 0.72f, cy - r * 1.05f, cx, cy - r * 0.35f);
        tempPath.cubicTo(cx + r * 0.72f, cy - r * 1.05f, cx + r * 1.35f, cy - r * 0.05f, cx, cy + r * 0.82f);
        tempPath.close();
        canvas.drawPath(tempPath, eyePaint);
    }

    private void drawAnnoyedEye(Canvas canvas, float cx, float cy, float eyeW, float eyeH, boolean isLeft, float dp) {
        float halfH = eyeH * 0.26f;
        eyePaint.setColor(CYAN_MAIN);
        eyePaint.setAlpha(245);
        tempRect.set(cx - eyeW * 0.5f, cy - halfH * 0.4f, cx + eyeW * 0.5f, cy + halfH);
        canvas.drawRoundRect(tempRect, halfH * 0.4f, halfH * 0.4f, eyePaint);

        // Angled brow cut
        mouthPaint.setColor(BG_COLOR);
        mouthPaint.setStrokeWidth(10f * dp);
        float innerDrop = halfH * 0.65f;
        if (isLeft) {
            canvas.drawLine(cx - eyeW * 0.55f, cy - halfH * 0.8f, cx + eyeW * 0.55f, cy - halfH * 0.1f + innerDrop * 0.2f, mouthPaint);
            mouthPaint.setColor(CYAN_BRIGHT);
            mouthPaint.setStrokeWidth(5f * dp);
            canvas.drawLine(cx - eyeW * 0.48f, cy - halfH * 0.75f, cx + eyeW * 0.48f, cy - halfH * 0.05f, mouthPaint);
        } else {
            canvas.drawLine(cx - eyeW * 0.55f, cy - halfH * 0.1f + innerDrop * 0.2f, cx + eyeW * 0.55f, cy - halfH * 0.8f, mouthPaint);
            mouthPaint.setColor(CYAN_BRIGHT);
            mouthPaint.setStrokeWidth(5f * dp);
            canvas.drawLine(cx - eyeW * 0.48f, cy - halfH * 0.05f, cx + eyeW * 0.48f, cy - halfH * 0.75f, mouthPaint);
        }
    }

    private void drawSleepyEye(Canvas canvas, float cx, float cy, float eyeW, float eyeH, float dp) {
        mouthPaint.setColor(CYAN_MAIN);
        mouthPaint.setAlpha(180);
        mouthPaint.setStrokeWidth(Math.max(6f * dp, eyeW * 0.10f));
        tempRect.set(cx - eyeW * 0.45f, cy - eyeH * 0.15f, cx + eyeW * 0.45f, cy + eyeH * 0.25f);
        canvas.drawArc(tempRect, 15f, 150f, false, mouthPaint);
        mouthPaint.setAlpha(255);
    }

    private void drawFloatingZzz(Canvas canvas, float startX, float startY, float base, float dp) {
        for (int i = 0; i < 3; i++) {
            float cycle = (elapsedSec * 0.45f + i * 0.33f) % 1.0f;
            float zx = startX + cycle * 26f * dp + (float) Math.sin(cycle * 6f) * 6f * dp;
            float zy = startY - cycle * base * 0.22f;
            int alpha = (int) (Math.sin(cycle * Math.PI) * 210);
            sleepZPaint.setAlpha(Math.max(0, alpha));
            sleepZPaint.setTextSize((16f + i * 5f) * dp);
            canvas.drawText(i == 0 ? "z" : "Z", zx, zy, sleepZPaint);
        }
    }

    private void drawCoolSunglasses(Canvas canvas, float cx, float cy, float eyeSpacing, float eyeW, float eyeH, float dp) {
        float lensW = eyeW * 1.18f;
        float lensH = eyeH * 0.82f;
        float corner = lensH * 0.28f;

        tempRect.set(cx - eyeSpacing - lensW * 0.5f, cy - lensH * 0.5f,
                cx - eyeSpacing + lensW * 0.5f, cy + lensH * 0.5f);
        tempRect2.set(cx + eyeSpacing - lensW * 0.5f, cy - lensH * 0.5f,
                cx + eyeSpacing + lensW * 0.5f, cy + lensH * 0.5f);

        // Bridge
        coolRimPaint.setStrokeWidth(6f * dp);
        canvas.drawLine(tempRect.right - 2f * dp, cy - lensH * 0.15f,
                tempRect2.left + 2f * dp, cy - lensH * 0.15f, coolRimPaint);

        // Lenses + Neon Frame
        canvas.drawRoundRect(tempRect, corner, corner, coolLensPaint);
        canvas.drawRoundRect(tempRect2, corner, corner, coolLensPaint);
        canvas.drawRoundRect(tempRect, corner, corner, coolRimPaint);
        canvas.drawRoundRect(tempRect2, corner, corner, coolRimPaint);

        // Animated diagonal shine across shades
        float shinePos = ((elapsedSec * 0.7f) % 1.8f) - 0.4f;
        if (shinePos >= 0f && shinePos <= 1f) {
            highlightPaint.setAlpha(95);
            float sx1 = tempRect.left + lensW * shinePos;
            float sx2 = tempRect2.left + lensW * shinePos;
            canvas.drawLine(sx1 - 12f * dp, tempRect.bottom - 8f * dp, sx1 + 12f * dp, tempRect.top + 8f * dp, highlightPaint);
            canvas.drawLine(sx2 - 12f * dp, tempRect2.bottom - 8f * dp, sx2 + 12f * dp, tempRect2.top + 8f * dp, highlightPaint);
        }
    }

    private void drawLightningBadge(Canvas canvas, float cx, float cy, float size, float dp) {
        eyePaint.setColor(MINT_CHARGE);
        eyePaint.setAlpha(235);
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
        float mouthW = base * 0.18f;
        float mouthH = base * 0.08f;
        mouthPaint.setColor(getMoodAccentColor());
        mouthPaint.setStrokeWidth(Math.max(4.5f * dp, base * 0.015f));

        switch (currentMood) {
            case GIGGLE:
                eyePaint.setColor(PINK_LOVE);
                eyePaint.setAlpha(220);
                tempRect.set(cx - mouthW * 0.55f, cy - mouthH * 0.3f, cx + mouthW * 0.55f, cy + mouthH * 1.1f);
                canvas.drawArc(tempRect, 0f, 180f, true, eyePaint);
                canvas.drawArc(tempRect, 0f, 180f, false, mouthPaint);
                break;

            case LOVE:
                // Cute ':3' cat smile
                tempRect.set(cx - mouthW * 0.52f, cy - mouthH * 0.35f, cx, cy + mouthH * 0.45f);
                canvas.drawArc(tempRect, 15f, 155f, false, mouthPaint);
                tempRect.set(cx, cy - mouthH * 0.35f, cx + mouthW * 0.52f, cy + mouthH * 0.45f);
                canvas.drawArc(tempRect, 10f, 155f, false, mouthPaint);
                break;

            case ANNOYED:
                canvas.drawLine(cx - mouthW * 0.45f, cy + mouthH * 0.25f,
                        cx + mouthW * 0.45f, cy + mouthH * 0.08f, mouthPaint);
                break;

            case SLEEPY:
                float yawnR = mouthW * (0.18f + 0.05f * (float) Math.sin(elapsedSec * 2.2f));
                canvas.drawCircle(cx, cy + mouthH * 0.25f, yawnR, mouthPaint);
                break;

            case COOL:
                tempRect.set(cx - mouthW * 0.45f, cy - mouthH * 0.2f, cx + mouthW * 0.55f, cy + mouthH * 0.55f);
                canvas.drawArc(tempRect, 20f, 120f, false, mouthPaint);
                break;

            case HAPPY:
            case CHARGING:
                tempRect.set(cx - mouthW * 0.65f, cy - mouthH * 0.55f, cx + mouthW * 0.65f, cy + mouthH * 0.85f);
                canvas.drawArc(tempRect, 15f, 150f, false, mouthPaint);
                break;

            case NEUTRAL:
            default:
                tempRect.set(cx - mouthW * 0.45f, cy - mouthH * 0.25f, cx + mouthW * 0.45f, cy + mouthH * 0.45f);
                canvas.drawArc(tempRect, 25f, 130f, false, mouthPaint);
                break;
        }
    }

    private void drawHud(Canvas canvas, int w, int h, float dp) {
        float pad = 16f * dp;

        // Top-left clock & date
        clockPaint.setTextSize(26f * dp);
        datePaint.setTextSize(13f * dp);
        canvas.drawText(cachedTimeStr, pad, pad + 24f * dp, clockPaint);
        canvas.drawText(cachedDateStr, pad, pad + 42f * dp, datePaint);

        // Top-right pills
        hudTextPaint.setTextSize(12f * dp);
        hudBorderPaint.setStrokeWidth(1.2f * dp);

        String batLabel = isCharging ? (batteryPercent + "% ⚡") : (batteryPercent + "%");
        drawPill(canvas, batteryPillRect, batLabel, isCharging, dp);
        drawPill(canvas, soundBtnRect, muted ? "Muted" : "Sound", !muted, dp);
        drawPill(canvas, awakeBtnRect, keepAwake ? "Awake: On" : "Awake: Off", keepAwake, dp);
        drawPill(canvas, coolBtnRect, "Cool", currentMood == BuddyMood.COOL, dp);
        drawPill(canvas, sleepBtnRect, "Sleep", currentMood == BuddyMood.SLEEPY, dp);
        drawPill(canvas, helpBtnRect, "?", showHelpHint, dp);
    }

    private void drawPill(Canvas canvas, RectF rect, String label, boolean active, float dp) {
        float radius = rect.height() * 0.5f;
        hudBgPaint.setColor(active ? HUD_ACTIVE_BG : HUD_BG);
        hudBgPaint.setAlpha(active ? 225 : 190);
        canvas.drawRoundRect(rect, radius, radius, hudBgPaint);

        hudBorderPaint.setColor(active ? CYAN_MAIN : HUD_BORDER);
        hudBorderPaint.setAlpha(active ? 190 : 210);
        canvas.drawRoundRect(rect, radius, radius, hudBorderPaint);

        hudTextPaint.setColor(active ? CYAN_BRIGHT : TEXT_MUTED);
        Paint.FontMetrics fm = hudTextPaint.getFontMetrics();
        float textY = rect.centerY() - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(label, rect.centerX(), textY, hudTextPaint);
    }

    private void drawBottomBanner(Canvas canvas, int w, int h, float dp) {
        long now = SystemClock.uptimeMillis();
        String message = null;
        if (showHelpHint) {
            message = "Pet forehead • Stroke cheeks • Poke eyes • Tickle chin • Double-tap Cool";
        } else if (now < statusExpiresAtMs && !statusText.isEmpty()) {
            message = statusText;
        }
        if (message == null) {
            return;
        }

        hudTextPaint.setTextSize(13.5f * dp);
        hudTextPaint.setColor(TEXT_PRIMARY);
        float textW = hudTextPaint.measureText(message);
        float pillW = Math.min(w - 32f * dp, textW + 32f * dp);
        float pillH = 32f * dp;
        float cx = w * 0.5f;
        float bottom = h - 16f * dp;

        tempRect.set(cx - pillW * 0.5f, bottom - pillH, cx + pillW * 0.5f, bottom);
        hudBgPaint.setColor(HUD_BG);
        hudBgPaint.setAlpha(215);
        canvas.drawRoundRect(tempRect, pillH * 0.5f, pillH * 0.5f, hudBgPaint);

        hudBorderPaint.setColor(HUD_BORDER);
        hudBorderPaint.setAlpha(220);
        canvas.drawRoundRect(tempRect, pillH * 0.5f, pillH * 0.5f, hudBorderPaint);

        Paint.FontMetrics fm = hudTextPaint.getFontMetrics();
        float textY = tempRect.centerY() - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(message, cx, textY, hudTextPaint);
    }

    private int getMoodAccentColor() {
        switch (currentMood) {
            case LOVE:
                return PINK_LOVE;
            case CHARGING:
                return MINT_CHARGE;
            case COOL:
                return COOL_RIM;
            default:
                return CYAN_MAIN;
        }
    }

    private boolean isOnHudButton(float x, float y) {
        return soundBtnRect.contains(x, y)
                || awakeBtnRect.contains(x, y)
                || coolBtnRect.contains(x, y)
                || sleepBtnRect.contains(x, y)
                || helpBtnRect.contains(x, y)
                || batteryPillRect.contains(x, y);
    }

    private void handleHudTap(float x, float y) {
        soundEffects.playTapClick();
        if (soundBtnRect.contains(x, y)) {
            if (hostCallbacks != null) {
                hostCallbacks.onToggleSound();
            }
        } else if (awakeBtnRect.contains(x, y)) {
            if (hostCallbacks != null) {
                hostCallbacks.onToggleKeepAwake();
            }
        } else if (coolBtnRect.contains(x, y)) {
            toggleCoolMode();
        } else if (sleepBtnRect.contains(x, y)) {
            toggleSleepMode();
        } else if (helpBtnRect.contains(x, y)) {
            showHelpHint = !showHelpHint;
            invalidate();
        } else if (batteryPillRect.contains(x, y)) {
            String msg = isCharging
                    ? "Charging at " + batteryPercent + "% ⚡"
                    : "Battery at " + batteryPercent + "%";
            showStatus(msg, 2400L);
        }
    }

    private void toggleCoolMode() {
        lastInteractionMs = SystemClock.uptimeMillis();
        if (currentMood == BuddyMood.COOL) {
            currentMood = BuddyMood.NEUTRAL;
            moodExpiresAtMs = 0L;
            showStatus("Back to normal!", 2000L);
            soundEffects.playTapClick();
        } else {
            currentMood = BuddyMood.COOL;
            moodExpiresAtMs = 0L;
            showStatus("Cool mode on 😎", 2400L);
            soundEffects.playCoolChime();
        }
        invalidate();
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
            showStatus("Taking a nap... Zzz", 2200L);
            soundEffects.playSleepyYawn();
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
                touchStartedOnHud = isOnHudButton(x, y);
                if (!touchStartedOnHud) {
                    fingerActive = true;
                    updateLookTowardFinger(x, y);
                }
                return true;

            case MotionEvent.ACTION_MOVE:
                if (touchStartedOnHud) {
                    return true;
                }
                updateLookTowardFinger(x, y);
                float dist = (float) Math.hypot(x - downX, y - downY);
                if (dist > touchSlop) {
                    draggedDuringTouch = true;
                    handleDragReaction(x, y, now);
                }
                return true;

            case MotionEvent.ACTION_UP:
                fingerActive = false;
                if (touchStartedOnHud) {
                    if (isOnHudButton(x, y)) {
                        handleHudTap(x, y);
                    }
                    touchStartedOnHud = false;
                    return true;
                }
                if (!draggedDuringTouch) {
                    handleTapReaction(x, y);
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                fingerActive = false;
                touchStartedOnHud = false;
                return true;
        }
        return super.onTouchEvent(event);
    }

    private void updateLookTowardFinger(float x, float y) {
        int w = getWidth();
        int h = getHeight();
        if (w > 0 && h > 0) {
            targetLookX = clamp((x - w * 0.5f) / (w * 0.35f), -1f, 1f);
            targetLookY = clamp((y - h * 0.46f) / (h * 0.35f), -1f, 1f);
        }
    }

    private void handleDragReaction(float x, float y, long now) {
        if (currentMood == BuddyMood.COOL || now - lastPetSoundMs < 1100L) {
            return;
        }
        lastPetSoundMs = now;
        int h = getHeight();
        if (y < h * 0.34f) {
            setMoodTemporary(BuddyMood.LOVE, MOOD_RECOVER_MS);
            showStatus("Purr... forehead pets feel nice!", 2400L);
            soundEffects.playLovePurr();
        } else if (y > h * 0.68f) {
            setMoodTemporary(BuddyMood.GIGGLE, MOOD_RECOVER_MS);
            showStatus("Hehe, that tickles!", 2400L);
            soundEffects.playGiggle();
        } else {
            setMoodTemporary(BuddyMood.HAPPY, MOOD_RECOVER_MS);
            showStatus("Happy Buddy!", 2200L);
            soundEffects.playHappyChirp();
        }
    }

    private void handleTapReaction(float x, float y) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        if (currentMood == BuddyMood.SLEEPY) {
            setMoodTemporary(BuddyMood.HAPPY, 2600L);
            showStatus("Good to see you!", 2400L);
            soundEffects.playHappyChirp();
            return;
        }

        if (currentMood == BuddyMood.COOL) {
            showStatus("Double-tap to take shades off!", 2000L);
            soundEffects.playTapClick();
            return;
        }

        float base = Math.min(w, h);
        float centerX = w * 0.5f;
        float eyeCenterY = h * 0.46f;
        float eyeSpacing = base * 0.36f;
        float eyeW = base * 0.27f;
        float eyeH = base * 0.33f;

        boolean hitLeftEye = Math.abs(x - (centerX - eyeSpacing)) < eyeW * 0.65f
                && Math.abs(y - eyeCenterY) < eyeH * 0.62f;
        boolean hitRightEye = Math.abs(x - (centerX + eyeSpacing)) < eyeW * 0.65f
                && Math.abs(y - eyeCenterY) < eyeH * 0.62f;

        if (hitLeftEye || hitRightEye) {
            setMoodTemporary(BuddyMood.ANNOYED, 2400L);
            showStatus("Hey! Careful with the eyes!", 2300L);
            soundEffects.playAnnoyedBuzz();
        } else if (y < eyeCenterY - eyeH * 0.5f) {
            setMoodTemporary(BuddyMood.LOVE, MOOD_RECOVER_MS);
            showStatus("Aww, thanks for the head pat!", 2400L);
            soundEffects.playLovePurr();
        } else if (y > eyeCenterY + eyeH * 0.6f) {
            setMoodTemporary(BuddyMood.GIGGLE, MOOD_RECOVER_MS);
            showStatus("Hehe! Chin tickles!", 2400L);
            soundEffects.playGiggle();
        } else {
            setMoodTemporary(BuddyMood.HAPPY, MOOD_RECOVER_MS);
            showStatus("Hello there!", 2000L);
            soundEffects.playHappyChirp();
        }
    }

    private void setMoodTemporary(BuddyMood mood, long durationMs) {
        this.currentMood = mood;
        this.moodExpiresAtMs = SystemClock.uptimeMillis() + durationMs;
        invalidate();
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
