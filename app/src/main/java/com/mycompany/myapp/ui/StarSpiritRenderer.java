package com.mycompany.myapp.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import com.mycompany.myapp.buddy.BuddyMood;
import com.mycompany.myapp.buddy.BuddyTheme;

import java.util.Random;

/**
 * Custom 60 FPS renderer for "Mochi Boo" (Star Spirit):
 * animated night sky with drifting constellations, shooting stars, and glowing crescent moon;
 * autonomous sky roaming & ghostly peek-a-boo shimmer; stardust trail; expressive starry eyes
 * tracking gaze and roaming direction across 22 emotions; and per-part touch reactions.
 */
public class StarSpiritRenderer {

    /** Interactive touch zones on Mochi Boo and the night sky. */
    public enum TouchZone {
        NONE,
        HEAD,
        EYES,
        ARMS,
        SKIRT,
        MOON
    }

    private final Random random = new Random();

    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint moonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint auraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blushPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wandPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path bodyPath = new Path();
    private final Path moonPath = new Path();
    private final Path moonCutPath = new Path();
    private final Path starPath = new Path();
    private final Path heartPath = new Path();
    private final Path spiralPath = new Path();
    private final RectF tempRect = new RectF();
    private final RectF tempRect2 = new RectF();

    // Hitboxes in screen coordinates
    private final RectF headHit = new RectF();
    private final RectF eyesHit = new RectF();
    private final RectF armsHit = new RectF();
    private final RectF skirtHit = new RectF();
    private final RectF moonHit = new RectF();

    private int cachedSkyH = -1;
    private float cachedBodyCy = -1f;
    private float cachedBodyR = -1f;
    private int cachedTopColor = 0;

    // Bounce spring
    private float springSquash = 0f;
    private float springVel = 0f;

    // Autonomous sky roaming state (normalized offsets from screen center)
    private float roamX = 0f;
    private float roamY = 0f;
    private float targetRoamX = 0f;
    private float targetRoamY = 0f;
    private float roamVelX = 0f;
    private float roamVelY = 0f;
    private float roamTimerSec = 2.6f;

    // Autonomous cheeky glance inside sky
    private float autoLookX = 0f;
    private float autoLookY = 0f;
    private float targetAutoLookX = 0f;
    private float targetAutoLookY = 0f;
    private float autoLookTimerSec = 1.9f;

    // Peek-a-boo ghost vanish/reappear effect
    private float peekCooldownSec = 16.0f;
    private float peekPhaseSec = -1f; // >= 0 while shimmering
    private boolean peekTeleported = false;
    private float ghostAlpha = 1.0f;

    // Shooting star state
    private float shootCooldownSec = 6.5f;
    private float shootProgress = -1f;
    private float shootStartX = 0.8f;
    private float shootStartY = 0.14f;
    private float shootDirX = -0.35f;
    private float shootDirY = 0.22f;

    // Moon reaction pulse
    private float moonPulseTimer = 0f;

    // Fixed ring buffer of trailing stardust sparkles (zero allocations)
    private static final int TRAIL_COUNT = 16;
    private final float[] trailX = new float[TRAIL_COUNT];
    private final float[] trailY = new float[TRAIL_COUNT];
    private final float[] trailLife = new float[TRAIL_COUNT];
    private int trailCursor = 0;
    private float trailSpawnTimer = 0f;

    // Subtle background constellation sparkles
    private static final float[][] NIGHT_STARS = {
            {0.08f, 0.14f, 0.3f}, {0.23f, 0.19f, 1.1f}, {0.36f, 0.11f, 2.2f},
            {0.58f, 0.13f, 0.7f}, {0.74f, 0.18f, 1.8f}, {0.89f, 0.15f, 2.9f},
            {0.12f, 0.72f, 1.5f}, {0.29f, 0.84f, 2.6f}, {0.72f, 0.81f, 0.5f},
            {0.88f, 0.69f, 2.0f}, {0.93f, 0.41f, 1.3f}, {0.06f, 0.48f, 2.7f}
    };

    public StarSpiritRenderer() {
        skyPaint.setStyle(Paint.Style.FILL);
        moonPaint.setStyle(Paint.Style.FILL);
        auraPaint.setStyle(Paint.Style.FILL);
        bodyPaint.setStyle(Paint.Style.FILL);

        highlightPaint.setStyle(Paint.Style.FILL);
        highlightPaint.setColor(Color.WHITE);

        eyePaint.setStyle(Paint.Style.FILL);
        starPaint.setStyle(Paint.Style.FILL);
        starPaint.setColor(Color.WHITE);

        blushPaint.setStyle(Paint.Style.FILL);
        blushPaint.setColor(Color.parseColor("#FDA4AF"));

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        trailPaint.setStyle(Paint.Style.FILL);
        wandPaint.setStyle(Paint.Style.FILL);
    }

    public void triggerBounce(float strength) {
        springVel += strength;
    }

    public void triggerPeekABoo() {
        if (peekPhaseSec < 0f) {
            peekPhaseSec = 0f;
            peekTeleported = false;
        }
    }

    public void triggerMoonPulse() {
        moonPulseTimer = 1.6f;
        shootProgress = 0f;
        shootStartX = 0.24f + random.nextFloat() * 0.55f;
        shootStartY = 0.10f + random.nextFloat() * 0.20f;
        shootDirX = (random.nextBoolean() ? 0.34f : -0.34f);
        shootDirY = 0.18f + random.nextFloat() * 0.12f;
    }

    public TouchZone hitTest(float x, float y) {
        if (moonHit.contains(x, y)) return TouchZone.MOON;
        if (eyesHit.contains(x, y)) return TouchZone.EYES;
        if (headHit.contains(x, y)) return TouchZone.HEAD;
        if (armsHit.contains(x, y)) return TouchZone.ARMS;
        if (skirtHit.contains(x, y)) return TouchZone.SKIRT;
        return TouchZone.NONE;
    }

    public void stepSpring(float dt, boolean freeRoamAllowed) {
        float stiffness = 135f;
        float damping = 11f;
        float accel = -stiffness * springSquash - damping * springVel;
        springVel += accel * dt;
        springSquash += springVel * dt;

        if (moonPulseTimer > 0f) {
            moonPulseTimer = Math.max(0f, moonPulseTimer - dt);
        }

        // Autonomous shooting star timer
        if (shootProgress >= 0f) {
            shootProgress += dt * 1.35f;
            if (shootProgress >= 1f) {
                shootProgress = -1f;
            }
        } else {
            shootCooldownSec -= dt;
            if (shootCooldownSec <= 0f) {
                shootProgress = 0f;
                shootCooldownSec = 9f + random.nextFloat() * 11f;
                shootStartX = 0.20f + random.nextFloat() * 0.65f;
                shootStartY = 0.08f + random.nextFloat() * 0.18f;
                shootDirX = (shootStartX > 0.5f ? -1f : 1f) * (0.28f + random.nextFloat() * 0.14f);
                shootDirY = 0.16f + random.nextFloat() * 0.10f;
            }
        }

        // Autonomous looking around
        autoLookTimerSec -= dt;
        if (autoLookTimerSec <= 0f) {
            autoLookTimerSec = 1.5f + random.nextFloat() * 2.3f;
            float roll = random.nextFloat();
            if (roll < 0.22f) {
                // Peek up toward the crescent moon
                targetAutoLookX = -0.82f;
                targetAutoLookY = -0.55f;
            } else if (roll < 0.45f) {
                // Look forward at user
                targetAutoLookX = 0f;
                targetAutoLookY = 0f;
            } else {
                targetAutoLookX = (random.nextFloat() * 2f - 1f) * 0.88f;
                targetAutoLookY = (random.nextFloat() * 2f - 1f) * 0.52f;
            }
        }
        float lookSmooth = Math.min(1f, dt * 4.5f);
        autoLookX += (targetAutoLookX - autoLookX) * lookSmooth;
        autoLookY += (targetAutoLookY - autoLookY) * lookSmooth;

        // Autonomous sky roaming (disabled cleanly during Clock/Focus side-view so Boo stays on stage)
        if (!freeRoamAllowed) {
            targetRoamX = 0f;
            targetRoamY = 0f;
            peekPhaseSec = -1f;
            ghostAlpha = Math.min(1f, ghostAlpha + dt * 4f);
        } else {
            roamTimerSec -= dt;
            if (roamTimerSec <= 0f) {
                roamTimerSec = 3.2f + random.nextFloat() * 3.4f;
                targetRoamX = (random.nextFloat() * 2f - 1f) * 0.25f;
                targetRoamY = (random.nextFloat() * 2f - 1f) * 0.14f;
            }

            // Periodic playful ghost peek-a-boo vanish & pop into new spot
            if (peekPhaseSec >= 0f) {
                peekPhaseSec += dt;
                if (peekPhaseSec < 0.45f) {
                    ghostAlpha = 1f - (peekPhaseSec / 0.45f) * 0.88f;
                } else if (peekPhaseSec < 0.65f) {
                    ghostAlpha = 0.12f;
                    if (!peekTeleported) {
                        peekTeleported = true;
                        targetRoamX = (random.nextFloat() * 2f - 1f) * 0.26f;
                        targetRoamY = (random.nextFloat() * 2f - 1f) * 0.14f;
                        roamX = targetRoamX;
                        roamY = targetRoamY;
                        roamVelX = 0f;
                        roamVelY = 0f;
                        springVel += 2.8f;
                    }
                } else if (peekPhaseSec < 1.10f) {
                    ghostAlpha = 0.12f + ((peekPhaseSec - 0.65f) / 0.45f) * 0.88f;
                } else {
                    ghostAlpha = 1.0f;
                    peekPhaseSec = -1f;
                }
            } else {
                peekCooldownSec -= dt;
                if (peekCooldownSec <= 0f) {
                    peekCooldownSec = 20f + random.nextFloat() * 14f;
                    peekPhaseSec = 0f;
                    peekTeleported = false;
                }
            }
        }

        float springK = freeRoamAllowed ? 3.2f : 9.5f;
        float dampK = freeRoamAllowed ? 2.9f : 5.2f;
        float ax = springK * (targetRoamX - roamX) - dampK * roamVelX;
        float ay = springK * (targetRoamY - roamY) - dampK * roamVelY;
        roamVelX += ax * dt;
        roamVelY += ay * dt;
        roamX += roamVelX * dt;
        roamY += roamVelY * dt;

        // Age existing trail sparkles
        for (int i = 0; i < TRAIL_COUNT; i++) {
            if (trailLife[i] > 0f) {
                trailLife[i] = Math.max(0f, trailLife[i] - dt * 1.15f);
            }
        }
        trailSpawnTimer -= dt;
    }

    public void drawNightBackdrop(Canvas canvas, int w, int h, float elapsedSec, float dp) {
        if (cachedSkyH != h) {
            cachedSkyH = h;
            skyPaint.setShader(new LinearGradient(
                    0, 0, 0, h,
                    new int[]{
                            Color.parseColor("#050718"),
                            Color.parseColor("#0A102B"),
                            Color.parseColor("#0E1336")
                    },
                    new float[]{0f, 0.60f, 1f},
                    Shader.TileMode.CLAMP
            ));
        }
        canvas.drawRect(0, 0, w, h, skyPaint);

        // Twinkling constellation dots
        for (float[] st : NIGHT_STARS) {
            float sx = st[0] * w;
            float sy = st[1] * h;
            float tw = 0.4f + 0.6f * (0.5f + 0.5f * (float) Math.sin(elapsedSec * 2.2f + st[2]));
            drawFourPointStar(canvas, sx, sy, (3.2f + 1.8f * tw) * dp, Math.round(160 * tw));
        }

        // Occasional shooting star streak
        if (shootProgress >= 0f && shootProgress <= 1f) {
            float headX = (shootStartX + shootDirX * shootProgress) * w;
            float headY = (shootStartY + shootDirY * shootProgress) * h;
            float tailLen = Math.min(0.14f, shootProgress * 0.45f);
            float tailX = (shootStartX + shootDirX * (shootProgress - tailLen)) * w;
            float tailY = (shootStartY + shootDirY * (shootProgress - tailLen)) * h;
            int sAlpha = Math.round(230f * (1f - Math.abs(shootProgress * 2f - 1f)));
            strokePaint.setColor(Color.argb(Math.max(0, sAlpha), 224, 242, 254));
            strokePaint.setStrokeWidth(2.4f * dp);
            canvas.drawLine(tailX, tailY, headX, headY, strokePaint);
            drawFourPointStar(canvas, headX, headY, 5.5f * dp, Math.max(0, sAlpha));
        }

        // Crescent moon in upper-left sky (interactive!)
        float moonCx = w * 0.135f;
        float moonCy = h * 0.27f;
        float minDim = Math.min(w, h);
        float moonScale = 1f + (moonPulseTimer > 0f ? (float) Math.sin(moonPulseTimer * 10f) * 0.08f : 0f);
        float moonR = minDim * 0.068f * moonScale;
        float pulse = 0.85f + 0.15f * (float) Math.sin(elapsedSec * 1.4f);

        moonPaint.setColor(Color.parseColor("#FDE6C4"));
        moonPaint.setAlpha(Math.round((moonPulseTimer > 0f ? 68 : 38) * pulse));
        canvas.drawCircle(moonCx, moonCy, moonR * 2.0f, moonPaint);

        moonPaint.setAlpha(Math.round(240 * pulse));
        moonPath.reset();
        moonPath.addCircle(moonCx, moonCy, moonR, Path.Direction.CW);
        moonCutPath.reset();
        moonCutPath.addCircle(moonCx + moonR * 0.48f, moonCy - moonR * 0.22f, moonR * 0.86f, Path.Direction.CW);
        moonPath.op(moonCutPath, Path.Op.DIFFERENCE);
        canvas.drawPath(moonPath, moonPaint);
        moonPaint.setAlpha(255);

        float mh = moonR * 1.9f;
        moonHit.set(moonCx - mh, moonCy - mh, moonCx + mh, moonCy + mh);
    }

    public void draw(Canvas canvas, BuddyMood mood, BuddyTheme theme,
                     float cx, float cy, float base,
                     float lookX, float lookY, boolean blinking, float blinkProgress,
                     float elapsedSec, boolean musicPlaying, float dp,
                     boolean freeRoamAllowed, float clockControlFactor) {

        float floatY = (float) Math.sin(elapsedSec * 2.1f) * (base * 0.030f);
        float roamBlend = Math.max(0f, 1f - clockControlFactor * 2.5f);
        float drawCx = cx + roamX * base * 1.45f * roamBlend;
        float drawCy = cy + floatY + roamY * base * 0.95f * roamBlend;
        float r = base * 0.265f;

        // Emit soft trailing stardust sparkles as Boo floats around
        if (trailSpawnTimer <= 0f) {
            trailSpawnTimer = 0.085f;
            trailX[trailCursor] = drawCx - roamVelX * 14f * dp + (random.nextFloat() - 0.5f) * r * 0.7f;
            trailY[trailCursor] = drawCy + r * 0.65f + (random.nextFloat() - 0.5f) * r * 0.35f;
            trailLife[trailCursor] = 1.0f;
            trailCursor = (trailCursor + 1) % TRAIL_COUNT;
        }

        // Draw stardust trail particles behind Boo
        for (int i = 0; i < TRAIL_COUNT; i++) {
            if (trailLife[i] > 0f) {
                float life = trailLife[i];
                trailPaint.setColor(Color.argb(Math.round(165 * life * ghostAlpha), 196, 181, 253));
                canvas.drawCircle(trailX[i], trailY[i] + (1f - life) * 14f * dp, (2.8f * life + 0.8f) * dp, trailPaint);
            }
        }

        float scaleX = 1f - springSquash * 0.12f;
        float scaleY = 1f + springSquash * 0.12f;

        float flightTilt = freeRoamAllowed ? Math.max(-14f, Math.min(14f, roamVelX * 26f)) : 0f;
        float swayDeg = (float) Math.sin(elapsedSec * 1.4f) * 2.2f + flightTilt;
        if (mood == BuddyMood.SHY) swayDeg -= 5f;
        if (mood == BuddyMood.DIZZY) swayDeg += (float) Math.sin(elapsedSec * 8f) * 7f;
        if (musicPlaying && mood != BuddyMood.SLEEPY) {
            swayDeg += (float) Math.sin(elapsedSec * 3.4f) * 4.5f;
            drawCy += (float) Math.abs(Math.sin(elapsedSec * 3.4f)) * (-base * 0.032f);
        }
        if (mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE || mood == BuddyMood.EXCITED) {
            drawCy += (float) Math.abs(Math.sin(elapsedSec * 10.5f)) * (-base * 0.050f);
        }

        // Update screen-space interactive hitboxes
        headHit.set(drawCx - r * 0.90f, drawCy - r * 1.10f, drawCx + r * 0.90f, drawCy - r * 0.18f);
        eyesHit.set(drawCx - r * 0.82f, drawCy - r * 0.24f, drawCx + r * 0.82f, drawCy + r * 0.26f);
        armsHit.set(drawCx - r * 1.38f, drawCy - r * 0.08f, drawCx + r * 1.38f, drawCy + r * 0.60f);
        skirtHit.set(drawCx - r * 0.95f, drawCy + r * 0.56f, drawCx + r * 0.95f, drawCy + r * 1.25f);

        canvas.save();
        int layerAlpha = Math.max(20, Math.min(255, Math.round(ghostAlpha * 255f)));
        if (layerAlpha < 252) {
            canvas.saveLayerAlpha(drawCx - r * 2.1f, drawCy - r * 2.1f,
                    drawCx + r * 2.1f, drawCy + r * 2.1f, layerAlpha);
        }

        canvas.translate(drawCx, drawCy);
        canvas.rotate(swayDeg);
        canvas.scale(scaleX, scaleY);
        canvas.translate(-drawCx, -drawCy);

        // 1. Soft pastel halo behind Mochi Boo
        int auraCol = (mood == BuddyMood.LOVE || mood == BuddyMood.SHY) ? Color.parseColor("#F472B6")
                : (mood == BuddyMood.CHARGING ? Color.parseColor("#6EE7B7")
                : (mood == BuddyMood.STARRY || mood == BuddyMood.EXCITED ? Color.parseColor("#93C5FD")
                : Color.parseColor("#C4B5FD")));
        auraPaint.setShader(new RadialGradient(
                drawCx, drawCy, r * 1.80f,
                Color.argb(92, Color.red(auraCol), Color.green(auraCol), Color.blue(auraCol)),
                Color.argb(0, Color.red(auraCol), Color.green(auraCol), Color.blue(auraCol)),
                Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(drawCx, drawCy, r * 1.80f, auraPaint);
        auraPaint.setShader(null);

        // 2. Ghost body silhouette with stubby arms & trailing wavy skirt
        float armLiftLeft = (float) Math.sin(elapsedSec * 2.1f + 0.6f) * (r * 0.07f);
        float armLiftRight = (float) Math.cos(elapsedSec * 2.1f + 0.3f) * (r * 0.07f);
        if (mood == BuddyMood.HAPPY || mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE || mood == BuddyMood.EXCITED) {
            armLiftLeft = -r * 0.28f;
            armLiftRight = -r * 0.28f;
        } else if (mood == BuddyMood.SURPRISED || mood == BuddyMood.STARRY) {
            armLiftLeft = -r * 0.20f;
            armLiftRight = -r * 0.20f;
        } else if (mood == BuddyMood.SAD || mood == BuddyMood.SLEEPY || mood == BuddyMood.POUTY) {
            armLiftLeft = r * 0.14f;
            armLiftRight = r * 0.14f;
        } else if (clockControlFactor > 0.2f) {
            // Left arm lifted cheerfully pointing toward the Clock display!
            armLiftLeft = -r * 0.34f * clockControlFactor;
        }

        float skirtLagX = freeRoamAllowed ? Math.max(-r * 0.30f, Math.min(r * 0.30f, -roamVelX * r * 0.65f)) : 0f;
        buildSpiritBody(drawCx, drawCy, r, armLiftLeft, armLiftRight, skirtLagX, elapsedSec);

        int topCol = Color.parseColor("#FFFFFF");
        int botCol = (mood == BuddyMood.LOVE || mood == BuddyMood.SHY) ? Color.parseColor("#FBCFE8")
                : (mood == BuddyMood.CHARGING ? Color.parseColor("#D1FAE5") : Color.parseColor("#DDD6FE"));
        if (Math.abs(cachedBodyCy - drawCy) > 1f || Math.abs(cachedBodyR - r) > 1f || cachedTopColor != botCol) {
            cachedBodyCy = drawCy;
            cachedBodyR = r;
            cachedTopColor = botCol;
            bodyPaint.setShader(new LinearGradient(
                    drawCx - r * 0.4f, drawCy - r,
                    drawCx + r * 0.5f, drawCy + r * 1.15f,
                    topCol, botCol, Shader.TileMode.CLAMP
            ));
        }
        canvas.drawPath(bodyPath, bodyPaint);

        // Glossy top-left highlight crescent on forehead
        highlightPaint.setAlpha(155);
        canvas.save();
        canvas.rotate(-28f, drawCx - r * 0.34f, drawCy - r * 0.52f);
        tempRect.set(drawCx - r * 0.54f, drawCy - r * 0.65f, drawCx - r * 0.14f, drawCy - r * 0.42f);
        canvas.drawOval(tempRect, highlightPaint);
        canvas.restore();

        // Combine touch gaze with autonomous sky gaze & movement glance
        float effLookX = Math.max(-1f, Math.min(1f,
                lookX * 0.65f + autoLookX * 0.55f + (freeRoamAllowed ? roamVelX * 1.6f : 0f)));
        float effLookY = Math.max(-1f, Math.min(1f,
                lookY * 0.65f + autoLookY * 0.55f + (freeRoamAllowed ? roamVelY * 1.4f : 0f)));
        if (clockControlFactor > 0.35f) {
            effLookX = -0.82f;
            effLookY = -0.06f;
        } else if (mood == BuddyMood.SHY) {
            effLookX = -0.55f;
            effLookY = 0.45f;
        }

        float gazeX = effLookX * (r * 0.19f);
        float gazeY = effLookY * (r * 0.13f);
        float faceCx = drawCx + gazeX;
        float eyeY = drawCy - r * 0.04f + gazeY;
        float eyeSpacing = r * 0.46f;
        float eyeR = r * 0.21f;

        // Soft pink oval cheeks
        blushPaint.setColor(Color.parseColor("#FDA4AF"));
        int blushAlpha = (mood == BuddyMood.LOVE || mood == BuddyMood.SHY || mood == BuddyMood.COZY) ? 235 : 175;
        blushPaint.setAlpha(blushAlpha);
        tempRect.set(faceCx - eyeSpacing - eyeR * 0.95f, eyeY + eyeR * 0.92f,
                faceCx - eyeSpacing + eyeR * 0.35f, eyeY + eyeR * 1.52f);
        canvas.drawOval(tempRect, blushPaint);
        tempRect.set(faceCx + eyeSpacing - eyeR * 0.35f, eyeY + eyeR * 0.92f,
                faceCx + eyeSpacing + eyeR * 0.95f, eyeY + eyeR * 1.52f);
        canvas.drawOval(tempRect, blushPaint);

        // Starry button eyes across all 22 moods
        drawSpiritEyes(canvas, mood, faceCx, eyeY, eyeSpacing, eyeR, effLookX, effLookY,
                blinking, blinkProgress, elapsedSec, dp);

        // Sweet tiny mouth
        drawSpiritMouth(canvas, mood, faceCx, eyeY + eyeR * 1.12f, eyeR * 0.72f, elapsedSec, dp);

        // Orbiting wish-stars & tiny magic orb beside Boo's hand
        drawOrbitStars(canvas, drawCx, drawCy, r, armLiftLeft, clockControlFactor, elapsedSec, dp);

        if (layerAlpha < 252) {
            canvas.restore();
        }
        canvas.restore();
    }

    private void buildSpiritBody(float cx, float cy, float r, float armLiftL, float armLiftR,
                                 float skirtLagX, float t) {
        bodyPath.reset();
        float headTopY = cy - r * 1.02f;
        float shoulderY = cy - r * 0.08f;
        float armTipYL = cy + r * 0.36f + armLiftL;
        float armTipYR = cy + r * 0.36f + armLiftR;
        float armOutX = r * 1.24f;
        float skirtY = cy + r * 0.96f;
        float wave = (float) Math.sin(t * 2.9f) * (r * 0.065f);

        bodyPath.moveTo(cx, headTopY);
        bodyPath.cubicTo(cx + r * 0.72f, headTopY,
                cx + r * 0.86f, cy - r * 0.52f,
                cx + r * 0.88f, shoulderY);
        // Right stubby arm
        bodyPath.cubicTo(cx + r * 1.08f, shoulderY + r * 0.14f,
                cx + armOutX, armTipYR - r * 0.05f,
                cx + armOutX * 0.96f, armTipYR + r * 0.08f);
        bodyPath.cubicTo(cx + r * 1.06f, armTipYR + r * 0.24f,
                cx + r * 0.88f, cy + r * 0.42f,
                cx + r * 0.88f, cy + r * 0.56f);
        // Right side down to wavy skirt corner with gentle movement lag
        bodyPath.cubicTo(cx + r * 0.90f, cy + r * 0.78f,
                cx + r * 0.98f + skirtLagX, skirtY + wave,
                cx + r * 0.68f + skirtLagX, skirtY + r * 0.08f + wave);
        // Flowing 3-lobe ghostly bottom hem
        bodyPath.cubicTo(cx + r * 0.46f + skirtLagX, skirtY + r * 0.16f + wave,
                cx + r * 0.34f + skirtLagX * 0.8f, skirtY - r * 0.08f - wave * 0.6f,
                cx + r * 0.18f + skirtLagX * 0.7f, skirtY + r * 0.05f);
        bodyPath.cubicTo(cx + skirtLagX * 0.7f, skirtY + r * 0.18f - wave,
                cx - r * 0.22f + skirtLagX * 0.8f, skirtY + r * 0.14f,
                cx - r * 0.38f + skirtLagX * 0.9f, skirtY + wave * 0.7f);
        bodyPath.cubicTo(cx - r * 0.58f + skirtLagX, skirtY - r * 0.08f,
                cx - r * 0.86f + skirtLagX, skirtY + r * 0.08f - wave,
                cx - r * 0.88f, cy + r * 0.56f);
        // Left stubby arm
        bodyPath.cubicTo(cx - r * 0.88f, cy + r * 0.42f,
                cx - r * 1.06f, armTipYL + r * 0.24f,
                cx - armOutX * 0.96f, armTipYL + r * 0.08f);
        bodyPath.cubicTo(cx - armOutX, armTipYL - r * 0.05f,
                cx - r * 1.08f, shoulderY + r * 0.14f,
                cx - r * 0.88f, shoulderY);
        bodyPath.cubicTo(cx - r * 0.86f, cy - r * 0.52f,
                cx - r * 0.72f, headTopY,
                cx, headTopY);
        bodyPath.close();
    }

    private void drawSpiritEyes(Canvas canvas, BuddyMood mood, float faceCx, float eyeY,
                                float spacing, float eyeR, float lookX, float lookY,
                                boolean blinking, float blinkProgress, float elapsedSec, float dp) {
        float lx = faceCx - spacing;
        float rx = faceCx + spacing;

        switch (mood) {
            case HAPPY:
            case GIGGLE:
            case CELEBRATE:
                strokePaint.setColor(Color.parseColor("#1E1B4B"));
                strokePaint.setStrokeWidth(Math.max(4f * dp, eyeR * 0.26f));
                tempRect.set(lx - eyeR * 0.85f, eyeY - eyeR * 0.35f, lx + eyeR * 0.85f, eyeY + eyeR * 0.65f);
                canvas.drawArc(tempRect, 195f, 150f, false, strokePaint);
                tempRect.set(rx - eyeR * 0.85f, eyeY - eyeR * 0.35f, rx + eyeR * 0.85f, eyeY + eyeR * 0.65f);
                canvas.drawArc(tempRect, 195f, 150f, false, strokePaint);
                break;

            case COZY:
                strokePaint.setColor(Color.parseColor("#312E81"));
                strokePaint.setStrokeWidth(Math.max(3.6f * dp, eyeR * 0.24f));
                tempRect.set(lx - eyeR * 0.82f, eyeY - eyeR * 0.45f, lx + eyeR * 0.82f, eyeY + eyeR * 0.55f);
                canvas.drawArc(tempRect, 18f, 144f, false, strokePaint);
                tempRect.set(rx - eyeR * 0.82f, eyeY - eyeR * 0.45f, rx + eyeR * 0.82f, eyeY + eyeR * 0.55f);
                canvas.drawArc(tempRect, 18f, 144f, false, strokePaint);
                break;

            case DIZZY:
                drawSpiralEye(canvas, lx, eyeY, eyeR * 0.95f, elapsedSec, dp);
                drawSpiralEye(canvas, rx, eyeY, eyeR * 0.95f, -elapsedSec, dp);
                break;

            case WINK:
                strokePaint.setColor(Color.parseColor("#1E1B4B"));
                strokePaint.setStrokeWidth(Math.max(4f * dp, eyeR * 0.26f));
                tempRect.set(lx - eyeR * 0.85f, eyeY - eyeR * 0.35f, lx + eyeR * 0.85f, eyeY + eyeR * 0.65f);
                canvas.drawArc(tempRect, 195f, 150f, false, strokePaint);
                drawStarButtonEye(canvas, rx, eyeY, eyeR, lookX, lookY, 1f, false, elapsedSec);
                break;

            case LOVE:
                float hs = eyeR * (1.0f + 0.08f * (float) Math.sin(elapsedSec * 8f));
                drawHeart(canvas, lx, eyeY, hs, Color.parseColor("#FB7185"));
                drawHeart(canvas, rx, eyeY, hs, Color.parseColor("#FB7185"));
                break;

            case SLEEPY:
                strokePaint.setColor(Color.parseColor("#312E81"));
                strokePaint.setStrokeWidth(Math.max(3.5f * dp, eyeR * 0.22f));
                tempRect.set(lx - eyeR * 0.78f, eyeY - eyeR * 0.3f, lx + eyeR * 0.78f, eyeY + eyeR * 0.45f);
                canvas.drawArc(tempRect, 18f, 144f, false, strokePaint);
                tempRect.set(rx - eyeR * 0.78f, eyeY - eyeR * 0.3f, rx + eyeR * 0.78f, eyeY + eyeR * 0.45f);
                canvas.drawArc(tempRect, 18f, 144f, false, strokePaint);
                break;

            case COOL:
                eyePaint.setColor(Color.parseColor("#1E1B4B"));
                float w = eyeR * 2.15f;
                float h = eyeR * 1.45f;
                tempRect.set(lx - w * 0.5f, eyeY - h * 0.5f, lx + w * 0.5f, eyeY + h * 0.5f);
                tempRect2.set(rx - w * 0.5f, eyeY - h * 0.5f, rx + w * 0.5f, eyeY + h * 0.5f);
                canvas.drawRoundRect(tempRect, h * 0.35f, h * 0.35f, eyePaint);
                canvas.drawRoundRect(tempRect2, h * 0.35f, h * 0.35f, eyePaint);
                strokePaint.setColor(Color.parseColor("#312E81"));
                strokePaint.setStrokeWidth(4f * dp);
                canvas.drawLine(tempRect.right, eyeY - h * 0.15f, tempRect2.left, eyeY - h * 0.15f, strokePaint);
                break;

            case FOCUSED:
                drawStarButtonEye(canvas, lx, eyeY, eyeR * 0.92f, lookX, lookY, 0.90f, false, elapsedSec);
                drawStarButtonEye(canvas, rx, eyeY, eyeR * 0.92f, lookX, lookY, 0.90f, false, elapsedSec);
                strokePaint.setColor(Color.parseColor("#D97706"));
                strokePaint.setStrokeWidth(3.5f * dp);
                float gr = eyeR * 1.24f;
                canvas.drawCircle(lx, eyeY, gr, strokePaint);
                canvas.drawCircle(rx, eyeY, gr, strokePaint);
                canvas.drawLine(lx + gr, eyeY, rx - gr, eyeY, strokePaint);
                break;

            case ANNOYED:
            case POUTY:
                drawStarButtonEye(canvas, lx, eyeY, eyeR, lookX, lookY, 0.72f, false, elapsedSec);
                drawStarButtonEye(canvas, rx, eyeY, eyeR, lookX, lookY, 0.72f, false, elapsedSec);
                strokePaint.setColor(Color.parseColor("#1E1B4B"));
                strokePaint.setStrokeWidth(4f * dp);
                canvas.drawLine(lx - eyeR * 0.9f, eyeY - eyeR * 0.95f, lx + eyeR * 0.8f, eyeY - eyeR * 0.45f, strokePaint);
                canvas.drawLine(rx - eyeR * 0.8f, eyeY - eyeR * 0.45f, rx + eyeR * 0.9f, eyeY - eyeR * 0.95f, strokePaint);
                break;

            case SURPRISED:
            case STARRY:
            case EXCITED:
                drawStarButtonEye(canvas, lx, eyeY, eyeR * 1.15f, lookX, lookY, 1f, true, elapsedSec);
                drawStarButtonEye(canvas, rx, eyeY, eyeR * 1.15f, lookX, lookY, 1f, true, elapsedSec);
                break;

            case CONFUSED:
                drawStarButtonEye(canvas, lx, eyeY, eyeR * 1.10f, lookX, lookY, 1f, false, elapsedSec);
                drawStarButtonEye(canvas, rx, eyeY, eyeR * 0.82f, lookX, lookY, 0.88f, false, elapsedSec);
                break;

            default:
                float open = blinking ? Math.max(0.08f, Math.min(1f, Math.abs(1f - blinkProgress))) : 1f;
                drawStarButtonEye(canvas, lx, eyeY, eyeR, lookX, lookY, open, false, elapsedSec);
                drawStarButtonEye(canvas, rx, eyeY, eyeR, lookX, lookY, open, false, elapsedSec);
                break;
        }
    }

    private void drawStarButtonEye(Canvas canvas, float cx, float cy, float r,
                                   float lookX, float lookY, float openY, boolean extraGold, float t) {
        float rx = r;
        float ry = r * openY;

        eyePaint.setColor(Color.parseColor("#1E1B4B"));
        tempRect.set(cx - rx, cy - ry, cx + rx, cy + ry);
        canvas.drawOval(tempRect, eyePaint);

        if (openY < 0.3f) return;

        eyePaint.setColor(Color.parseColor("#4338CA"));
        eyePaint.setAlpha(115);
        tempRect.set(cx - rx * 0.78f + lookX * r * 0.16f, cy - ry * 0.25f + lookY * r * 0.14f,
                cx + rx * 0.78f + lookX * r * 0.16f, cy + ry * 0.85f + lookY * r * 0.14f);
        canvas.drawOval(tempRect, eyePaint);
        eyePaint.setAlpha(255);

        float sx = cx - rx * 0.24f + lookX * r * 0.22f;
        float sy = cy - ry * 0.26f + lookY * r * 0.18f;
        float pulse = 0.88f + 0.12f * (float) Math.sin(t * 4.5f);
        starPaint.setColor(extraGold ? Color.parseColor("#FDE047") : Color.WHITE);
        drawFourPointStar(canvas, sx, sy, r * (extraGold ? 0.42f : 0.34f) * pulse, 250);
        starPaint.setColor(Color.WHITE);
        drawFourPointStar(canvas, cx + rx * 0.32f + lookX * r * 0.14f,
                cy + ry * 0.30f + lookY * r * 0.12f, r * 0.18f, 225);
    }

    private void drawSpiralEye(Canvas canvas, float ex, float ey, float maxR, float spinSec, float dp) {
        strokePaint.setColor(Color.parseColor("#312E81"));
        strokePaint.setStrokeWidth(3.0f * dp);
        spiralPath.reset();
        float startAngle = spinSec * 8f;
        int steps = 24;
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            float rad = t * maxR;
            double ang = startAngle + t * Math.PI * 4.4;
            float px = ex + (float) Math.cos(ang) * rad;
            float py = ey + (float) Math.sin(ang) * rad;
            if (i == 0) spiralPath.moveTo(px, py);
            else spiralPath.lineTo(px, py);
        }
        canvas.drawPath(spiralPath, strokePaint);
    }

    private void drawSpiritMouth(Canvas canvas, BuddyMood mood, float cx, float cy,
                                 float w, float t, float dp) {
        strokePaint.setColor(Color.parseColor("#312E81"));
        strokePaint.setStrokeWidth(Math.max(3.5f * dp, w * 0.18f));

        switch (mood) {
            case GIGGLE:
            case CELEBRATE:
            case EXCITED:
                blushPaint.setColor(Color.parseColor("#FB7185"));
                blushPaint.setAlpha(235);
                tempRect.set(cx - w * 0.72f, cy - w * 0.25f, cx + w * 0.72f, cy + w * 0.75f);
                canvas.drawArc(tempRect, 0f, 180f, true, blushPaint);
                canvas.drawArc(tempRect, 0f, 180f, false, strokePaint);
                break;

            case SILLY:
                tempRect.set(cx - w * 0.65f, cy - w * 0.30f, cx + w * 0.65f, cy + w * 0.35f);
                canvas.drawArc(tempRect, 15f, 150f, false, strokePaint);
                float wag = (float) Math.sin(t * 11f) * 2.5f * dp;
                blushPaint.setColor(Color.parseColor("#FB7185"));
                blushPaint.setAlpha(235);
                tempRect.set(cx - w * 0.28f + wag, cy + w * 0.08f, cx + w * 0.28f + wag, cy + w * 0.72f);
                canvas.drawRoundRect(tempRect, w * 0.28f, w * 0.28f, blushPaint);
                break;

            case SURPRISED:
            case SLEEPY:
            case STARRY:
                float mr = (mood == BuddyMood.SURPRISED || mood == BuddyMood.STARRY) ? w * 0.30f
                        : w * (0.18f + 0.05f * (float) Math.sin(t * 2.2f));
                canvas.drawCircle(cx, cy + w * 0.15f, mr, strokePaint);
                break;

            case ANNOYED:
            case SAD:
            case POUTY:
                tempRect.set(cx - w * 0.55f, cy + w * 0.08f, cx + w * 0.55f, cy + w * 0.68f);
                canvas.drawArc(tempRect, 200f, 140f, false, strokePaint);
                break;

            case DIZZY:
            case SHY:
                tempRect.set(cx - w * 0.45f, cy - w * 0.1f, cx, cy + w * 0.22f);
                canvas.drawArc(tempRect, 10f, 160f, false, strokePaint);
                tempRect.set(cx, cy - w * 0.1f, cx + w * 0.45f, cy + w * 0.22f);
                canvas.drawArc(tempRect, 190f, 160f, false, strokePaint);
                break;

            default:
                tempRect.set(cx - w * 0.65f, cy - w * 0.35f, cx + w * 0.65f, cy + w * 0.36f);
                canvas.drawArc(tempRect, 18f, 144f, false, strokePaint);
                break;
        }
    }

    private void drawOrbitStars(Canvas canvas, float cx, float cy, float r,
                                float armLiftLeft, float clockControlFactor, float t, float dp) {
        float s1x = cx + r * 1.18f;
        float s1y = cy - r * 0.62f + (float) Math.sin(t * 2.4f) * 6f * dp;
        drawFourPointStar(canvas, s1x, s1y, 7.5f * dp, 210);

        float s2x = cx - r * 1.25f;
        float s2y = cy + r * 0.10f + (float) Math.cos(t * 2.0f) * 5f * dp;
        drawFourPointStar(canvas, s2x, s2y, 5.5f * dp, 175);

        // Glowing control orb floating right above Boo's left hand (shines brighter when controlling Clock!)
        float orbX = cx - r * 1.38f;
        float orbY = cy + r * 0.18f + armLiftLeft * 0.9f + (float) Math.sin(t * 3.1f) * 4f * dp;
        float orbPulse = 1f + 0.2f * (float) Math.sin(t * 5f);
        wandPaint.setColor(Color.argb(clockControlFactor > 0.2f ? 150 : 70, 147, 197, 253));
        canvas.drawCircle(orbX, orbY, (clockControlFactor > 0.2f ? 14f : 9f) * dp * orbPulse, wandPaint);
        drawFourPointStar(canvas, orbX, orbY, (clockControlFactor > 0.2f ? 8.5f : 5.5f) * dp, 240);
    }

    private void drawFourPointStar(Canvas canvas, float cx, float cy, float size, int alpha) {
        starPaint.setAlpha(alpha);
        starPath.reset();
        starPath.moveTo(cx, cy - size);
        starPath.quadTo(cx, cy, cx + size, cy);
        starPath.quadTo(cx, cy, cx, cy + size);
        starPath.quadTo(cx, cy, cx - size, cy);
        starPath.quadTo(cx, cy, cx, cy - size);
        starPath.close();
        canvas.drawPath(starPath, starPaint);
    }

    private void drawHeart(Canvas canvas, float cx, float cy, float r, int color) {
        eyePaint.setColor(color);
        heartPath.reset();
        heartPath.moveTo(cx, cy + r * 0.85f);
        heartPath.cubicTo(cx - r * 1.35f, cy - r * 0.05f, cx - r * 0.72f, cy - r * 1.05f, cx, cy - r * 0.35f);
        heartPath.cubicTo(cx + r * 0.72f, cy - r * 1.05f, cx + r * 1.35f, cy - r * 0.05f, cx, cy + r * 0.85f);
        heartPath.close();
        canvas.drawPath(heartPath, eyePaint);
    }
}
