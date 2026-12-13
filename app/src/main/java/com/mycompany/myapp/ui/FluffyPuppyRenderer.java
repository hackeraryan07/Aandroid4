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

/**
 * Custom 60 FPS renderer for "Fluffy Pup":
 * pastel sky-blue watercolor backdrop with drifting clouds and twinkling butter-yellow stars,
 * sitting chubby cream-white puppy with front paws (with pink paw pads when waving),
 * wagging fluffy tail, floppy animated ears, expressive eyes across 22 emotions,
 * and per-body-part touch hitboxes + independent spring physics.
 */
public class FluffyPuppyRenderer {

    /** Interactive touch zones on the puppy and sky scene. */
    public enum TouchZone {
        NONE,
        LEFT_EAR,
        RIGHT_EAR,
        HEAD_TOP,
        EYES,
        NOSE,
        LEFT_CHEEK,
        RIGHT_CHEEK,
        BELLY,
        LEFT_PAW,
        RIGHT_PAW,
        TAIL,
        LEFT_STAR,
        RIGHT_STAR
    }

    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cloudShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cloudPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dustPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint groundShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint furFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint furShadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bellyPatchPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint furOutlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint furWispPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint blushGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blushStripePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint eyeBasePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyeWarmPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint noseFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint featureStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tonguePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glassesPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint goldStarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path headPath = new Path();
    private final Path leftEarPath = new Path();
    private final Path rightEarPath = new Path();
    private final Path bodyPath = new Path();
    private final Path tailPath = new Path();
    private final Path nosePath = new Path();
    private final Path mouthPath = new Path();
    private final Path starPath = new Path();
    private final Path heartPath = new Path();
    private final Path spiralPath = new Path();
    private final RectF tempRect = new RectF();
    private final RectF tempRect2 = new RectF();

    // Screen-space hitboxes updated each frame (zero allocations)
    private final RectF leftEarHit = new RectF();
    private final RectF rightEarHit = new RectF();
    private final RectF headTopHit = new RectF();
    private final RectF eyesHit = new RectF();
    private final RectF noseHit = new RectF();
    private final RectF leftCheekHit = new RectF();
    private final RectF rightCheekHit = new RectF();
    private final RectF bellyHit = new RectF();
    private final RectF leftPawHit = new RectF();
    private final RectF rightPawHit = new RectF();
    private final RectF tailHit = new RectF();
    private final RectF leftStarHit = new RectF();
    private final RectF rightStarHit = new RectF();

    private int cachedSkyH = -1;
    private float cachedHeadR = -1f;

    // Independent damped spring physics per body part
    private float springSquash = 0f;
    private float springVel = 0f;
    private float leftEarSpring = 0f;
    private float leftEarVel = 0f;
    private float rightEarSpring = 0f;
    private float rightEarVel = 0f;
    private float leftPawSpring = 0f;
    private float leftPawVel = 0f;
    private float rightPawSpring = 0f;
    private float rightPawVel = 0f;
    private float noseBoopSpring = 0f;
    private float noseBoopVel = 0f;
    private float cheekPulseSpring = 0f;
    private float cheekPulseVel = 0f;

    private float tailWagBoost = 0f;
    private float leftStarSpin = 0f;
    private float rightStarSpin = 0f;

    private static final float[][] SKY_SPARKLES = {
            {0.08f, 0.24f, 0.2f}, {0.16f, 0.14f, 1.4f}, {0.26f, 0.20f, 2.5f},
            {0.73f, 0.17f, 0.9f}, {0.84f, 0.25f, 2.1f}, {0.92f, 0.13f, 3.3f},
            {0.19f, 0.68f, 1.7f}, {0.81f, 0.66f, 2.9f}
    };

    public FluffyPuppyRenderer() {
        skyPaint.setStyle(Paint.Style.FILL);
        cloudShadowPaint.setStyle(Paint.Style.FILL);
        cloudShadowPaint.setColor(Color.parseColor("#EFE4D6"));
        cloudPaint.setStyle(Paint.Style.FILL);
        cloudPaint.setColor(Color.parseColor("#FFFDF7"));

        starGlowPaint.setStyle(Paint.Style.FILL);
        starFillPaint.setStyle(Paint.Style.FILL);
        starFillPaint.setColor(Color.parseColor("#FFE999"));
        starStrokePaint.setStyle(Paint.Style.STROKE);
        starStrokePaint.setStrokeCap(Paint.Cap.ROUND);
        starStrokePaint.setStrokeJoin(Paint.Join.ROUND);
        starStrokePaint.setColor(Color.parseColor("#E3B252"));

        dustPaint.setStyle(Paint.Style.FILL);
        dustPaint.setColor(Color.WHITE);

        groundShadowPaint.setStyle(Paint.Style.FILL);
        groundShadowPaint.setColor(Color.argb(38, 108, 148, 178));

        furFillPaint.setStyle(Paint.Style.FILL);
        furShadePaint.setStyle(Paint.Style.FILL);
        bellyPatchPaint.setStyle(Paint.Style.FILL);
        bellyPatchPaint.setColor(Color.parseColor("#FFFCF7"));

        furOutlinePaint.setStyle(Paint.Style.STROKE);
        furOutlinePaint.setStrokeCap(Paint.Cap.ROUND);
        furOutlinePaint.setStrokeJoin(Paint.Join.ROUND);
        furOutlinePaint.setColor(Color.parseColor("#9C857A"));

        furWispPaint.setStyle(Paint.Style.STROKE);
        furWispPaint.setStrokeCap(Paint.Cap.ROUND);
        furWispPaint.setColor(Color.parseColor("#DCCBC0"));

        blushGlowPaint.setStyle(Paint.Style.FILL);
        blushStripePaint.setStyle(Paint.Style.STROKE);
        blushStripePaint.setStrokeCap(Paint.Cap.ROUND);
        blushStripePaint.setColor(Color.parseColor("#F2928D"));

        eyeBasePaint.setStyle(Paint.Style.FILL);
        eyeBasePaint.setColor(Color.parseColor("#2A1812"));
        eyeWarmPaint.setStyle(Paint.Style.FILL);
        eyeWarmPaint.setColor(Color.parseColor("#6A402D"));

        highlightPaint.setStyle(Paint.Style.FILL);
        highlightPaint.setColor(Color.WHITE);

        noseFillPaint.setStyle(Paint.Style.FILL);
        noseFillPaint.setColor(Color.parseColor("#ED9396"));

        featureStrokePaint.setStyle(Paint.Style.STROKE);
        featureStrokePaint.setStrokeCap(Paint.Cap.ROUND);
        featureStrokePaint.setStrokeJoin(Paint.Join.ROUND);

        tonguePaint.setStyle(Paint.Style.FILL);
        tonguePaint.setColor(Color.parseColor("#FB7185"));

        glassesPaint.setStyle(Paint.Style.FILL);
        glassesPaint.setColor(Color.argb(232, 32, 24, 28));

        goldStarPaint.setStyle(Paint.Style.FILL);
        goldStarPaint.setColor(Color.parseColor("#FDE047"));
    }

    public void triggerBounce(float strength) {
        springVel += strength;
    }

    public void triggerZoneReaction(TouchZone zone) {
        switch (zone) {
            case LEFT_EAR:
                leftEarVel += 8.5f;
                springVel += 1.2f;
                break;
            case RIGHT_EAR:
                rightEarVel += 8.5f;
                springVel += 1.2f;
                break;
            case HEAD_TOP:
                springVel -= 3.2f;
                leftEarVel += 3.0f;
                rightEarVel += 3.0f;
                tailWagBoost = Math.max(tailWagBoost, 1.0f);
                break;
            case NOSE:
                noseBoopVel += 9.5f;
                springVel -= 2.2f;
                leftEarVel += 4.5f;
                rightEarVel += 4.5f;
                break;
            case LEFT_CHEEK:
            case RIGHT_CHEEK:
                cheekPulseVel += 7.5f;
                springVel += 1.6f;
                break;
            case LEFT_PAW:
                leftPawVel += 11.0f;
                tailWagBoost = Math.max(tailWagBoost, 1.0f);
                break;
            case RIGHT_PAW:
                rightPawVel += 11.0f;
                tailWagBoost = Math.max(tailWagBoost, 1.0f);
                break;
            case BELLY:
                springVel += 3.0f;
                leftPawVel += 7.0f;
                rightPawVel += 7.0f;
                tailWagBoost = 1.6f;
                break;
            case TAIL:
                tailWagBoost = 2.0f;
                springVel += 3.2f;
                leftEarVel += 4.0f;
                rightEarVel += 4.0f;
                break;
            case LEFT_STAR:
                leftStarSpin += 240f;
                springVel += 1.5f;
                break;
            case RIGHT_STAR:
                rightStarSpin += 240f;
                springVel += 1.5f;
                break;
            case EYES:
            default:
                springVel += 2.0f;
                break;
        }
    }

    public TouchZone hitTest(float x, float y) {
        if (noseHit.contains(x, y)) return TouchZone.NOSE;
        if (eyesHit.contains(x, y)) return TouchZone.EYES;
        if (leftPawHit.contains(x, y)) return TouchZone.LEFT_PAW;
        if (rightPawHit.contains(x, y)) return TouchZone.RIGHT_PAW;
        if (leftCheekHit.contains(x, y)) return TouchZone.LEFT_CHEEK;
        if (rightCheekHit.contains(x, y)) return TouchZone.RIGHT_CHEEK;
        if (leftEarHit.contains(x, y)) return TouchZone.LEFT_EAR;
        if (rightEarHit.contains(x, y)) return TouchZone.RIGHT_EAR;
        if (tailHit.contains(x, y)) return TouchZone.TAIL;
        if (leftStarHit.contains(x, y)) return TouchZone.LEFT_STAR;
        if (rightStarHit.contains(x, y)) return TouchZone.RIGHT_STAR;
        if (headTopHit.contains(x, y)) return TouchZone.HEAD_TOP;
        if (bellyHit.contains(x, y)) return TouchZone.BELLY;
        return TouchZone.NONE;
    }

    public void stepSpring(float dt) {
        float accel = -145f * springSquash - 11.5f * springVel;
        springVel += accel * dt;
        springSquash += springVel * dt;

        float lEarAcc = -190f * leftEarSpring - 9.5f * leftEarVel;
        leftEarVel += lEarAcc * dt;
        leftEarSpring += leftEarVel * dt;

        float rEarAcc = -190f * rightEarSpring - 9.5f * rightEarVel;
        rightEarVel += rEarAcc * dt;
        rightEarSpring += rightEarVel * dt;

        float lPawAcc = -210f * leftPawSpring - 11.0f * leftPawVel;
        leftPawVel += lPawAcc * dt;
        leftPawSpring += leftPawVel * dt;

        float rPawAcc = -210f * rightPawSpring - 11.0f * rightPawVel;
        rightPawVel += rPawAcc * dt;
        rightPawSpring += rightPawVel * dt;

        float noseAcc = -260f * noseBoopSpring - 12.0f * noseBoopVel;
        noseBoopVel += noseAcc * dt;
        noseBoopSpring += noseBoopVel * dt;

        float cheekAcc = -180f * cheekPulseSpring - 10.0f * cheekPulseVel;
        cheekPulseVel += cheekAcc * dt;
        cheekPulseSpring += cheekPulseVel * dt;

        tailWagBoost = Math.max(0f, tailWagBoost - dt * 0.75f);
        leftStarSpin = Math.max(0f, leftStarSpin - dt * 210f);
        rightStarSpin = Math.max(0f, rightStarSpin - dt * 210f);
    }

    public void drawSkyBackdrop(Canvas canvas, int w, int h, float elapsedSec, float dp) {
        if (cachedSkyH != h) {
            cachedSkyH = h;
            skyPaint.setShader(new LinearGradient(
                    0, 0, 0, h,
                    new int[]{
                            Color.parseColor("#B3DCEE"),
                            Color.parseColor("#CBE8F5"),
                            Color.parseColor("#E3F3FB")
                    },
                    new float[]{0f, 0.52f, 1f},
                    Shader.TileMode.CLAMP
            ));
        }
        canvas.drawRect(0, 0, w, h, skyPaint);

        float driftSlow = (float) Math.sin(elapsedSec * 0.22f) * 8f * dp;
        float driftOpp = (float) Math.cos(elapsedSec * 0.18f) * 7f * dp;
        float minDim = Math.min(w, h);

        drawFluffyCloud(canvas, w * 0.06f + driftSlow, h * 0.22f, minDim * 0.15f);
        drawFluffyCloud(canvas, w * 0.94f + driftOpp, h * 0.24f, minDim * 0.16f);
        drawFluffyCloud(canvas, w * 0.05f - driftOpp * 0.6f, h * 0.89f, minDim * 0.22f);
        drawFluffyCloud(canvas, w * 0.95f - driftSlow * 0.6f, h * 0.88f, minDim * 0.23f);

        for (float[] sp : SKY_SPARKLES) {
            float sx = sp[0] * w;
            float sy = sp[1] * h;
            float alpha = 100f + 120f * (0.5f + 0.5f * (float) Math.sin(elapsedSec * 2.1f + sp[2]));
            dustPaint.setAlpha(Math.round(alpha));
            canvas.drawCircle(sx, sy, 1.9f * dp, dustPaint);
        }
        dustPaint.setAlpha(255);

        float starR = minDim * 0.048f;
        float leftBob = (float) Math.sin(elapsedSec * 1.6f) * 4.5f * dp;
        float rightBob = (float) Math.cos(elapsedSec * 1.45f) * 4.5f * dp;
        float lx = w * 0.09f;
        float ly = h * 0.56f + leftBob;
        float rx = w * 0.91f;
        float ry = h * 0.51f + rightBob;

        drawPastelStar(canvas, lx, ly, starR * 0.90f, -10f + leftStarSpin, dp, elapsedSec);
        drawPastelStar(canvas, rx, ry, starR * 1.04f, 12f + rightStarSpin, dp, elapsedSec + 1.3f);

        float starHitR = starR * 2.1f;
        leftStarHit.set(lx - starHitR, ly - starHitR, lx + starHitR, ly + starHitR);
        rightStarHit.set(rx - starHitR, ry - starHitR, rx + starHitR, ry + starHitR);
    }

    private void drawFluffyCloud(Canvas canvas, float cx, float cy, float size) {
        canvas.drawCircle(cx, cy + size * 0.14f, size * 0.56f, cloudShadowPaint);
        canvas.drawCircle(cx - size * 0.45f, cy + size * 0.20f, size * 0.42f, cloudShadowPaint);
        canvas.drawCircle(cx + size * 0.45f, cy + size * 0.20f, size * 0.40f, cloudShadowPaint);

        canvas.drawCircle(cx, cy - size * 0.10f, size * 0.54f, cloudPaint);
        canvas.drawCircle(cx - size * 0.46f, cy + size * 0.08f, size * 0.42f, cloudPaint);
        canvas.drawCircle(cx + size * 0.46f, cy + size * 0.08f, size * 0.40f, cloudPaint);
        canvas.drawCircle(cx - size * 0.22f, cy + size * 0.18f, size * 0.36f, cloudPaint);
        canvas.drawCircle(cx + size * 0.22f, cy + size * 0.18f, size * 0.36f, cloudPaint);
    }

    private void drawPastelStar(Canvas canvas, float cx, float cy, float outerR, float tiltDeg, float dp, float phase) {
        float pulse = 0.88f + 0.12f * (float) Math.sin(phase * 2.4f);
        starGlowPaint.setColor(Color.argb(Math.round(78 * pulse), 255, 232, 130));
        canvas.drawCircle(cx, cy, outerR * 1.95f, starGlowPaint);

        starPath.reset();
        float innerR = outerR * 0.56f;
        for (int i = 0; i < 10; i++) {
            double ang = Math.toRadians(-90 + tiltDeg + i * 36);
            float r = (i % 2 == 0) ? outerR : innerR;
            float px = cx + (float) Math.cos(ang) * r;
            float py = cy + (float) Math.sin(ang) * r;
            if (i == 0) starPath.moveTo(px, py);
            else starPath.lineTo(px, py);
        }
        starPath.close();

        canvas.drawPath(starPath, starFillPaint);
        starStrokePaint.setStrokeWidth(Math.max(1.5f * dp, outerR * 0.11f));
        canvas.drawPath(starPath, starStrokePaint);
    }

    public void draw(Canvas canvas, BuddyMood mood, BuddyTheme theme,
                     float cx, float cy, float base,
                     float lookX, float lookY, boolean blinking, float blinkProgress,
                     float elapsedSec, boolean musicPlaying, float dp) {

        // Balanced proportions so full sitting puppy (head + ears + chubby torso + paws + tail) fits nicely
        float headR = base * 0.275f;
        float anchorX = cx;
        float anchorY = cy - base * 0.045f;

        float scaleX = 1f - springSquash * 0.10f;
        float scaleY = 1f + springSquash * 0.10f;

        float breathY = (float) Math.sin(elapsedSec * 2.0f) * (base * 0.011f);
        float swayDeg = (float) Math.sin(elapsedSec * 1.25f) * 1.4f;
        if (mood == BuddyMood.CURIOUS || mood == BuddyMood.CONFUSED) {
            swayDeg += 6.0f;
        } else if (mood == BuddyMood.SHY) {
            swayDeg -= 4.5f;
        } else if (mood == BuddyMood.DIZZY) {
            swayDeg += (float) Math.sin(elapsedSec * 7.5f) * 7.5f;
        }
        if (musicPlaying && mood != BuddyMood.SLEEPY) {
            swayDeg = (float) Math.sin(elapsedSec * 3.4f) * 4.5f;
            breathY += (float) Math.abs(Math.sin(elapsedSec * 3.4f)) * (-base * 0.022f);
        }
        if (mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE || mood == BuddyMood.EXCITED) {
            breathY += (float) Math.abs(Math.sin(elapsedSec * 10.5f)) * (-base * 0.036f);
        }

        if (Math.abs(cachedHeadR - headR) > 0.5f) {
            cachedHeadR = headR;
            furFillPaint.setShader(new RadialGradient(
                    0f, -headR * 0.18f, headR * 1.35f,
                    new int[]{
                            Color.parseColor("#FFFFFF"),
                            Color.parseColor("#FFF9F0"),
                            Color.parseColor("#F5EADB")
                    },
                    new float[]{0f, 0.68f, 1f},
                    Shader.TileMode.CLAMP
            ));
            furShadePaint.setShader(new LinearGradient(
                    0f, -headR * 0.25f, 0f, headR * 1.45f,
                    Color.parseColor("#FAF2E7"),
                    Color.parseColor("#EDE0D1"),
                    Shader.TileMode.CLAMP
            ));
        }

        // Update accurate screen-space hitboxes for touch reactions
        updateHitboxes(anchorX, anchorY + breathY, headR);

        // 0. Soft plush ground shadow under the sitting puppy
        float groundY = anchorY + headR * 1.56f;
        tempRect.set(anchorX - headR * 0.92f, groundY - headR * 0.14f, anchorX + headR * 0.92f, groundY + headR * 0.18f);
        canvas.drawOval(tempRect, groundShadowPaint);

        // 1. Wagging fluffy tail peeking behind the right hip
        drawWaggingTail(canvas, anchorX + headR * 0.56f, anchorY + headR * 1.24f + breathY * 0.4f,
                headR, mood, elapsedSec, dp);

        // 2. Chubby sitting puppy torso & cute front paws (with pink toe beans when waving)
        canvas.save();
        canvas.translate(anchorX, anchorY + breathY * 0.45f);
        canvas.scale(1f - springSquash * 0.05f, 1f + springSquash * 0.05f);
        drawSittingTorso(canvas, headR, dp);
        drawFrontPaws(canvas, headR, mood, elapsedSec, dp);
        canvas.restore();

        // 3. Floppy shaggy puppy ears + fluffy head + expressive face
        float earWiggleDeg = (float) Math.sin(elapsedSec * 2.0f - 0.5f) * 2.0f;
        if (mood == BuddyMood.HAPPY || mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE
                || mood == BuddyMood.LOVE || mood == BuddyMood.EXCITED) {
            earWiggleDeg += (float) Math.sin(elapsedSec * 7.8f) * 5.0f;
        } else if (mood == BuddyMood.SURPRISED || mood == BuddyMood.STARRY) {
            earWiggleDeg -= 6.5f;
        } else if (mood == BuddyMood.SLEEPY || mood == BuddyMood.SAD || mood == BuddyMood.POUTY) {
            earWiggleDeg += 4.5f;
        }

        float leftEarTotalDeg = earWiggleDeg - springSquash * 9f + leftEarSpring * 9.5f;
        float rightEarTotalDeg = -earWiggleDeg + springSquash * 9f - rightEarSpring * 9.5f;

        canvas.save();
        canvas.translate(anchorX, anchorY + breathY);
        canvas.rotate(swayDeg);
        canvas.scale(scaleX, scaleY);

        drawFloppyEar(canvas, -headR * 0.85f, -headR * 0.40f, headR, true, leftEarTotalDeg, dp);
        drawFloppyEar(canvas, headR * 0.85f, -headR * 0.40f, headR, false, rightEarTotalDeg, dp);

        drawFluffyHead(canvas, headR, dp);

        float gazeX = lookX * (headR * 0.085f);
        float gazeY = lookY * (headR * 0.065f);
        if (mood == BuddyMood.SHY) {
            gazeX = -headR * 0.07f;
            gazeY = headR * 0.06f;
        } else if (mood == BuddyMood.POUTY) {
            gazeX = headR * 0.06f;
            gazeY = -headR * 0.03f;
        }
        float muzzleX = gazeX * 0.26f;
        float muzzleY = gazeY * 0.22f;

        drawMuzzleTufts(canvas, muzzleX, muzzleY, headR, dp);
        drawBlushCheeks(canvas, muzzleX, muzzleY, headR, mood, elapsedSec, dp);
        drawFluffyBrows(canvas, muzzleX, muzzleY, headR, mood, dp);
        drawPuppyEyes(canvas, gazeX, gazeY, headR, mood, blinking, blinkProgress, elapsedSec, dp);
        drawNoseAndMouth(canvas, muzzleX, muzzleY, headR, mood, elapsedSec, dp);

        canvas.restore();
    }

    private void updateHitboxes(float ax, float ay, float r) {
        noseHit.set(ax - r * 0.22f, ay - r * 0.04f, ax + r * 0.22f, ay + r * 0.34f);
        eyesHit.set(ax - r * 0.60f, ay - r * 0.24f, ax + r * 0.60f, ay + r * 0.16f);
        leftCheekHit.set(ax - r * 0.84f, ay + r * 0.06f, ax - r * 0.28f, ay + r * 0.48f);
        rightCheekHit.set(ax + r * 0.28f, ay + r * 0.06f, ax + r * 0.84f, ay + r * 0.48f);
        leftEarHit.set(ax - r * 1.65f, ay - r * 0.62f, ax - r * 0.78f, ay + r * 0.56f);
        rightEarHit.set(ax + r * 0.78f, ay - r * 0.62f, ax + r * 1.65f, ay + r * 0.56f);
        headTopHit.set(ax - r * 0.82f, ay - r * 1.10f, ax + r * 0.82f, ay - r * 0.24f);
        leftPawHit.set(ax - r * 0.58f, ay + r * 1.14f, ax - r * 0.06f, ay + r * 1.64f);
        rightPawHit.set(ax + r * 0.06f, ay + r * 1.14f, ax + r * 0.58f, ay + r * 1.64f);
        bellyHit.set(ax - r * 0.68f, ay + r * 0.66f, ax + r * 0.68f, ay + r * 1.56f);
        tailHit.set(ax + r * 0.55f, ay + r * 0.78f, ax + r * 1.25f, ay + r * 1.52f);
    }

    private void drawWaggingTail(Canvas canvas, float pivotX, float pivotY, float r,
                                 BuddyMood mood, float elapsedSec, float dp) {
        float wagSpeed = 4.2f + tailWagBoost * 8.5f;
        float wagAmp = 10f + tailWagBoost * 16f;
        if (mood == BuddyMood.HAPPY || mood == BuddyMood.EXCITED || mood == BuddyMood.GIGGLE
                || mood == BuddyMood.CELEBRATE || mood == BuddyMood.LOVE) {
            wagSpeed = 10.5f;
            wagAmp = 22f;
        } else if (mood == BuddyMood.SLEEPY || mood == BuddyMood.SAD || mood == BuddyMood.POUTY) {
            wagSpeed = 1.8f;
            wagAmp = 4.5f;
        }

        float wagDeg = (float) Math.sin(elapsedSec * wagSpeed) * wagAmp;

        canvas.save();
        canvas.translate(pivotX, pivotY);
        canvas.rotate(wagDeg);

        tailPath.reset();
        tailPath.moveTo(0f, r * 0.08f);
        tailPath.cubicTo(r * 0.26f, r * 0.04f, r * 0.46f, -r * 0.16f, r * 0.44f, -r * 0.36f);
        tailPath.quadTo(r * 0.42f, -r * 0.50f, r * 0.26f, -r * 0.46f);
        tailPath.quadTo(r * 0.10f, -r * 0.40f, r * 0.08f, -r * 0.18f);
        tailPath.quadTo(r * 0.04f, -r * 0.05f, -r * 0.04f, r * 0.02f);
        tailPath.close();

        canvas.drawPath(tailPath, furShadePaint);
        furOutlinePaint.setStrokeWidth(Math.max(1.7f * dp, r * 0.021f));
        canvas.drawPath(tailPath, furOutlinePaint);
        canvas.restore();
    }

    private void drawSittingTorso(Canvas canvas, float r, float dp) {
        bodyPath.reset();
        float neckY = r * 0.68f;
        float hipY = r * 1.48f;

        // Cute chubby plush pear-shaped sitting puppy body
        bodyPath.moveTo(-r * 0.46f, neckY);
        bodyPath.cubicTo(-r * 0.64f, neckY + r * 0.18f, -r * 0.72f, neckY + r * 0.52f, -r * 0.64f, hipY - r * 0.04f);
        // Rounded left haunch tucking smoothly across tummy floor
        bodyPath.quadTo(-r * 0.60f, hipY + r * 0.10f, -r * 0.22f, hipY + r * 0.08f);
        bodyPath.lineTo(r * 0.22f, hipY + r * 0.08f);
        bodyPath.quadTo(r * 0.60f, hipY + r * 0.10f, r * 0.64f, hipY - r * 0.04f);
        bodyPath.cubicTo(r * 0.72f, neckY + r * 0.52f, r * 0.64f, neckY + r * 0.18f, r * 0.46f, neckY);
        bodyPath.close();

        canvas.drawPath(bodyPath, furShadePaint);
        furOutlinePaint.setStrokeWidth(Math.max(1.8f * dp, r * 0.021f));
        canvas.drawPath(bodyPath, furOutlinePaint);

        // Fluffy lighter chest/belly patch
        tempRect.set(-r * 0.36f, neckY + r * 0.12f, r * 0.36f, hipY + r * 0.04f);
        canvas.drawOval(tempRect, bellyPatchPaint);

        // Subtle warm shadow under the chin
        blushGlowPaint.setShader(new RadialGradient(
                0f, neckY + r * 0.08f, r * 0.46f,
                Color.argb(62, 165, 132, 114),
                Color.argb(0, 165, 132, 114),
                Shader.TileMode.CLAMP
        ));
        tempRect.set(-r * 0.46f, neckY - r * 0.08f, r * 0.46f, neckY + r * 0.30f);
        canvas.drawOval(tempRect, blushGlowPaint);
        blushGlowPaint.setShader(null);

        // Delicate chest fur tuft curves
        furWispPaint.setStrokeWidth(Math.max(1.2f * dp, r * 0.014f));
        tempRect.set(-r * 0.20f, neckY + r * 0.18f, 0f, neckY + r * 0.44f);
        canvas.drawArc(tempRect, 25f, 95f, false, furWispPaint);
        tempRect.set(0f, neckY + r * 0.18f, r * 0.20f, neckY + r * 0.44f);
        canvas.drawArc(tempRect, 60f, 95f, false, furWispPaint);
    }

    private void drawFrontPaws(Canvas canvas, float r, BuddyMood mood, float elapsedSec, float dp) {
        float happyWave = 0f;
        if (mood == BuddyMood.EXCITED || mood == BuddyMood.CELEBRATE) {
            happyWave = Math.abs((float) Math.sin(elapsedSec * 9.5f)) * 0.18f;
        }
        float leftLift = Math.max(0f, leftPawSpring * 0.16f + happyWave);
        float rightLift = Math.max(0f, rightPawSpring * 0.16f + happyWave);

        drawSinglePaw(canvas, -r * 0.31f, r * 1.40f - r * leftLift, r, true, leftLift > 0.10f, dp);
        drawSinglePaw(canvas, r * 0.31f, r * 1.40f - r * rightLift, r, false, rightLift > 0.10f, dp);
    }

    private void drawSinglePaw(Canvas canvas, float px, float py, float r, boolean isLeft, boolean showPads, float dp) {
        float pw = r * 0.22f;
        float ph = r * 0.16f;
        canvas.save();
        canvas.translate(px, py);
        canvas.rotate(isLeft ? -8f : 8f);

        tempRect.set(-pw, -ph, pw, ph);
        canvas.drawOval(tempRect, furFillPaint);
        furOutlinePaint.setStrokeWidth(Math.max(1.6f * dp, r * 0.019f));
        canvas.drawOval(tempRect, furOutlinePaint);

        if (showPads) {
            // Cute tiny pink paw toe-beans when waving!
            canvas.drawCircle(0f, ph * 0.15f, pw * 0.34f, noseFillPaint);
            canvas.drawCircle(-pw * 0.42f, -ph * 0.34f, pw * 0.15f, noseFillPaint);
            canvas.drawCircle(0f, -ph * 0.48f, pw * 0.16f, noseFillPaint);
            canvas.drawCircle(pw * 0.42f, -ph * 0.34f, pw * 0.15f, noseFillPaint);
        } else {
            // Subtle cute puppy toe lines
            furOutlinePaint.setStrokeWidth(Math.max(1.2f * dp, r * 0.014f));
            canvas.drawLine(-pw * 0.30f, ph * 0.15f, -pw * 0.36f, ph * 0.85f, furOutlinePaint);
            canvas.drawLine(pw * 0.30f, ph * 0.15f, pw * 0.36f, ph * 0.85f, furOutlinePaint);
        }
        canvas.restore();
    }

    private void drawFloppyEar(Canvas canvas, float pivotX, float pivotY, float r, boolean isLeft, float wiggleDeg, float dp) {
        float dir = isLeft ? -1f : 1f;
        canvas.save();
        canvas.translate(pivotX, pivotY);
        canvas.rotate(wiggleDeg);

        Path p = isLeft ? leftEarPath : rightEarPath;
        p.reset();
        p.moveTo(0f, -r * 0.16f);
        p.cubicTo(dir * r * 0.34f, -r * 0.24f, dir * r * 0.60f, r * 0.02f, dir * r * 0.69f, r * 0.36f);
        p.quadTo(dir * r * 0.75f, r * 0.50f, dir * r * 0.64f, r * 0.56f);
        p.quadTo(dir * r * 0.68f, r * 0.71f, dir * r * 0.51f, r * 0.72f);
        p.quadTo(dir * r * 0.42f, r * 0.84f, dir * r * 0.26f, r * 0.72f);
        p.quadTo(dir * r * 0.10f, r * 0.56f, -dir * r * 0.02f, r * 0.18f);
        p.close();

        canvas.drawPath(p, furShadePaint);
        furOutlinePaint.setStrokeWidth(Math.max(1.7f * dp, r * 0.021f));
        canvas.drawPath(p, furOutlinePaint);

        furWispPaint.setStrokeWidth(Math.max(1.2f * dp, r * 0.014f));
        canvas.drawLine(dir * r * 0.24f, r * 0.02f, dir * r * 0.44f, r * 0.44f, furWispPaint);
        canvas.drawLine(dir * r * 0.18f, r * 0.24f, dir * r * 0.34f, r * 0.60f, furWispPaint);

        canvas.restore();
    }

    private void drawFluffyHead(Canvas canvas, float r, float dp) {
        headPath.reset();
        float rx = r * 1.07f;
        float ry = r * 0.90f;

        headPath.moveTo(-rx * 0.95f, -ry * 0.12f);
        headPath.quadTo(-rx * 0.96f, -ry * 0.46f, -rx * 0.76f, -ry * 0.70f);
        headPath.quadTo(-rx * 0.70f, -ry * 0.86f, -rx * 0.54f, -ry * 0.82f);
        headPath.quadTo(-rx * 0.46f, -ry * 0.99f, -rx * 0.28f, -ry * 0.93f);
        headPath.quadTo(-rx * 0.18f, -ry * 1.08f, -rx * 0.02f, -ry * 0.98f);
        headPath.quadTo(rx * 0.14f, -ry * 1.09f, rx * 0.26f, -ry * 0.94f);
        headPath.quadTo(rx * 0.44f, -ry * 1.00f, rx * 0.53f, -ry * 0.82f);
        headPath.quadTo(rx * 0.70f, -ry * 0.86f, rx * 0.76f, -ry * 0.70f);
        headPath.quadTo(rx * 0.96f, -ry * 0.46f, rx * 0.95f, -ry * 0.12f);
        headPath.quadTo(rx * 1.06f, ry * 0.12f, rx * 0.99f, ry * 0.28f);
        headPath.quadTo(rx * 1.06f, ry * 0.40f, rx * 0.94f, ry * 0.48f);
        headPath.quadTo(rx * 0.96f, ry * 0.62f, rx * 0.80f, ry * 0.72f);
        headPath.cubicTo(rx * 0.54f, ry * 0.98f, rx * 0.26f, ry * 1.02f, 0f, ry * 1.01f);
        headPath.cubicTo(-rx * 0.26f, ry * 1.02f, -rx * 0.54f, ry * 0.98f, -rx * 0.80f, ry * 0.72f);
        headPath.quadTo(-rx * 0.96f, ry * 0.62f, -rx * 0.94f, ry * 0.48f);
        headPath.quadTo(-rx * 1.06f, ry * 0.40f, -rx * 0.99f, ry * 0.28f);
        headPath.quadTo(-rx * 1.06f, ry * 0.12f, -rx * 0.95f, -ry * 0.12f);
        headPath.close();

        canvas.drawPath(headPath, furFillPaint);
        furOutlinePaint.setStrokeWidth(Math.max(1.8f * dp, r * 0.022f));
        canvas.drawPath(headPath, furOutlinePaint);

        furWispPaint.setStrokeWidth(Math.max(1.2f * dp, r * 0.014f));
        tempRect.set(-r * 0.22f, -r * 0.70f, r * 0.04f, -r * 0.40f);
        canvas.drawArc(tempRect, 200f, 85f, false, furWispPaint);
        tempRect.set(0f, -r * 0.68f, r * 0.24f, -r * 0.38f);
        canvas.drawArc(tempRect, 250f, 85f, false, furWispPaint);
        tempRect.set(-r * 0.84f, r * 0.04f, -r * 0.54f, r * 0.40f);
        canvas.drawArc(tempRect, 125f, 90f, false, furWispPaint);
        tempRect.set(r * 0.54f, r * 0.04f, r * 0.84f, r * 0.40f);
        canvas.drawArc(tempRect, -35f, 90f, false, furWispPaint);
    }

    private void drawMuzzleTufts(Canvas canvas, float mx, float my, float r, float dp) {
        furWispPaint.setStrokeWidth(Math.max(1.25f * dp, r * 0.016f));
        tempRect.set(mx - r * 0.40f, my + r * 0.06f, mx - r * 0.14f, my + r * 0.54f);
        canvas.drawArc(tempRect, 120f, 115f, false, furWispPaint);

        tempRect.set(mx + r * 0.14f, my + r * 0.06f, mx + r * 0.40f, my + r * 0.54f);
        canvas.drawArc(tempRect, -55f, 115f, false, furWispPaint);
    }

    private void drawBlushCheeks(Canvas canvas, float mx, float my, float r, BuddyMood mood, float elapsedSec, float dp) {
        float blushIntensity = 1.0f + Math.max(0f, cheekPulseSpring * 0.45f);
        if (mood == BuddyMood.LOVE || mood == BuddyMood.HAPPY || mood == BuddyMood.GIGGLE
                || mood == BuddyMood.CELEBRATE || mood == BuddyMood.EXCITED || mood == BuddyMood.STARRY) {
            blushIntensity += 0.28f + 0.10f * (float) Math.sin(elapsedSec * 6f);
        } else if (mood == BuddyMood.SHY || mood == BuddyMood.COZY) {
            blushIntensity += 0.48f;
        } else if (mood == BuddyMood.SLEEPY || mood == BuddyMood.SAD) {
            blushIntensity = 0.72f;
        }

        float cheekX = r * 0.56f;
        float cheekY = my + r * 0.25f;
        float cheekRx = r * 0.22f * (1f + Math.max(0f, cheekPulseSpring * 0.10f));
        float cheekRy = r * 0.135f * (1f + Math.max(0f, cheekPulseSpring * 0.10f));

        int centerAlpha = Math.min(235, Math.round(145 * blushIntensity));
        blushGlowPaint.setShader(new RadialGradient(
                0f, 0f, cheekRx,
                Color.argb(centerAlpha, 255, 152, 148),
                Color.argb(0, 255, 152, 148),
                Shader.TileMode.CLAMP
        ));

        blushStripePaint.setStrokeWidth(Math.max(1.1f * dp, r * 0.013f));
        blushStripePaint.setAlpha(Math.min(210, Math.round(115 * blushIntensity)));

        for (int side = -1; side <= 1; side += 2) {
            float cx = mx + side * cheekX;
            canvas.save();
            canvas.translate(cx, cheekY);
            tempRect.set(-cheekRx, -cheekRy, cheekRx, cheekRy);
            canvas.drawOval(tempRect, blushGlowPaint);

            for (int k = -1; k <= 2; k++) {
                float sx = (k - 0.5f) * (cheekRx * 0.34f);
                canvas.drawLine(sx - cheekRx * 0.10f, cheekRy * 0.35f,
                        sx + cheekRx * 0.12f, -cheekRy * 0.35f, blushStripePaint);
            }
            canvas.restore();
        }
        blushGlowPaint.setShader(null);
    }

    private void drawFluffyBrows(Canvas canvas, float mx, float my, float r, BuddyMood mood, float dp) {
        if (mood == BuddyMood.COOL) return;

        featureStrokePaint.setColor(Color.parseColor("#9B8277"));
        featureStrokePaint.setStrokeWidth(Math.max(1.4f * dp, r * 0.017f));

        float browY = my - r * 0.24f;
        float eyeDist = r * 0.39f;
        float bw = r * 0.12f;

        if (mood == BuddyMood.SURPRISED || mood == BuddyMood.CURIOUS || mood == BuddyMood.CONFUSED || mood == BuddyMood.STARRY) {
            browY -= r * 0.06f;
        }

        if (mood == BuddyMood.ANNOYED || mood == BuddyMood.POUTY) {
            canvas.drawLine(mx - eyeDist - bw, browY - r * 0.02f, mx - eyeDist + bw, browY + r * 0.05f, featureStrokePaint);
            canvas.drawLine(mx + eyeDist - bw, browY + r * 0.05f, mx + eyeDist + bw, browY - r * 0.02f, featureStrokePaint);
        } else if (mood == BuddyMood.SAD || mood == BuddyMood.SHY) {
            canvas.drawLine(mx - eyeDist - bw, browY + r * 0.05f, mx - eyeDist + bw, browY - r * 0.03f, featureStrokePaint);
            canvas.drawLine(mx + eyeDist - bw, browY - r * 0.03f, mx + eyeDist + bw, browY + r * 0.05f, featureStrokePaint);
        } else {
            tempRect.set(mx - eyeDist - bw, browY - r * 0.04f, mx - eyeDist + bw, browY + r * 0.06f);
            canvas.drawArc(tempRect, 200f, 140f, false, featureStrokePaint);
            tempRect.set(mx + eyeDist - bw, browY - r * 0.04f, mx + eyeDist + bw, browY + r * 0.06f);
            canvas.drawArc(tempRect, 200f, 140f, false, featureStrokePaint);
        }
    }

    private void drawPuppyEyes(Canvas canvas, float gazeX, float gazeY, float r,
                               BuddyMood mood, boolean blinking, float blinkProgress,
                               float elapsedSec, float dp) {
        float eyeDist = r * 0.39f;
        float eyeY = gazeY - r * 0.01f;
        float leftX = gazeX - eyeDist;
        float rightX = gazeX + eyeDist;
        float eyeRx = r * 0.118f;
        float eyeRy = r * 0.132f;

        if (mood == BuddyMood.SURPRISED || mood == BuddyMood.EXCITED || mood == BuddyMood.STARRY) {
            eyeRx *= 1.14f;
            eyeRy *= 1.16f;
        }

        if (mood == BuddyMood.COOL) {
            drawCoolSunglasses(canvas, gazeX * 0.5f, eyeY, eyeDist, eyeRx, eyeRy, r, dp);
            return;
        }

        if (mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE) {
            drawHappyEyeArch(canvas, leftX, eyeY, eyeRx, eyeRy, r, dp);
            drawHappyEyeArch(canvas, rightX, eyeY, eyeRx, eyeRy, r, dp);
            return;
        }

        if (mood == BuddyMood.COZY) {
            drawCozyEyeArch(canvas, leftX, eyeY, eyeRx, eyeRy, r, dp);
            drawCozyEyeArch(canvas, rightX, eyeY, eyeRx, eyeRy, r, dp);
            return;
        }

        if (mood == BuddyMood.DIZZY) {
            drawDizzySpiralEye(canvas, leftX, eyeY, eyeRx * 1.15f, elapsedSec, r, dp);
            drawDizzySpiralEye(canvas, rightX, eyeY, eyeRx * 1.15f, -elapsedSec, r, dp);
            return;
        }

        if (mood == BuddyMood.WINK) {
            drawHappyEyeArch(canvas, leftX, eyeY, eyeRx, eyeRy, r, dp);
            drawSingleGlossyEye(canvas, rightX, eyeY, eyeRx, eyeRy, 1f, false, false, dp);
            return;
        }

        if (mood == BuddyMood.SLEEPY) {
            drawSleepyEyeCurve(canvas, leftX, eyeY, eyeRx, r, dp);
            drawSleepyEyeCurve(canvas, rightX, eyeY, eyeRx, r, dp);
            return;
        }

        if (mood == BuddyMood.LOVE) {
            float beat = 1f + 0.08f * (float) Math.sin(elapsedSec * 7.5f);
            drawHeartEye(canvas, leftX, eyeY, eyeRx * 1.12f * beat);
            drawHeartEye(canvas, rightX, eyeY, eyeRx * 1.12f * beat);
            return;
        }

        if (blinking) {
            float openFrac = Math.min(1f, Math.abs(1f - blinkProgress));
            if (openFrac < 0.22f) {
                drawSleepyEyeCurve(canvas, leftX, eyeY, eyeRx, r, dp);
                drawSleepyEyeCurve(canvas, rightX, eyeY, eyeRx, r, dp);
                return;
            }
            eyeRy *= openFrac;
        }

        boolean watery = (mood == BuddyMood.SAD);
        boolean starry = (mood == BuddyMood.STARRY || mood == BuddyMood.EXCITED);
        float lidRatio = (mood == BuddyMood.ANNOYED) ? 0.55f
                : ((mood == BuddyMood.FOCUSED || mood == BuddyMood.POUTY) ? 0.74f : 1f);
        drawSingleGlossyEye(canvas, leftX, eyeY, eyeRx, eyeRy, lidRatio, watery, starry, dp);
        drawSingleGlossyEye(canvas, rightX, eyeY, eyeRx, eyeRy, lidRatio, watery, starry, dp);
    }

    private void drawSingleGlossyEye(Canvas canvas, float ex, float ey, float rx, float ry,
                                     float lidRatio, boolean watery, boolean starry, float dp) {
        canvas.save();
        tempRect.set(ex - rx, ey - ry, ex + rx, ey + ry);
        canvas.drawOval(tempRect, eyeBasePaint);

        tempRect2.set(ex - rx * 0.78f, ey - ry * 0.25f, ex + rx * 0.78f, ey + ry * 0.86f);
        canvas.drawOval(tempRect2, eyeWarmPaint);

        float shineRx = rx * 0.31f;
        float shineRy = Math.min(shineRx, ry * 0.31f);
        highlightPaint.setAlpha(248);
        tempRect.set(
                ex - rx * 0.34f - shineRx, ey - ry * 0.34f - shineRy,
                ex - rx * 0.34f + shineRx, ey - ry * 0.34f + shineRy
        );
        canvas.drawOval(tempRect, highlightPaint);

        float miniRx = rx * 0.13f;
        float miniRy = Math.min(miniRx, ry * 0.13f);
        highlightPaint.setAlpha(155);
        tempRect.set(
                ex + rx * 0.32f - miniRx, ey + ry * 0.38f - miniRy,
                ex + rx * 0.32f + miniRx, ey + ry * 0.38f + miniRy
        );
        canvas.drawOval(tempRect, highlightPaint);
        highlightPaint.setAlpha(255);

        if (starry && ry > rx * 0.45f) {
            drawFourPointStar(canvas, ex + rx * 0.12f, ey + ry * 0.10f, rx * 0.42f);
        }

        if (watery) {
            highlightPaint.setAlpha(210);
            canvas.drawCircle(ex, ey + ry * 0.62f, Math.min(rx, ry) * 0.24f, highlightPaint);
            highlightPaint.setAlpha(255);
        }

        if (lidRatio < 0.99f) {
            float cutY = ey - ry + (ry * 2f) * (1f - lidRatio);
            tempRect.set(ex - rx * 1.05f, ey - ry * 1.08f, ex + rx * 1.05f, cutY);
            canvas.drawRect(tempRect, furFillPaint);
            canvas.restore();
            featureStrokePaint.setColor(Color.parseColor("#6D4E45"));
            featureStrokePaint.setStrokeWidth(Math.max(1.8f * dp, rx * 0.18f));
            canvas.drawLine(ex - rx, cutY, ex + rx, cutY, featureStrokePaint);
        } else {
            canvas.restore();
        }
    }

    private void drawFourPointStar(Canvas canvas, float cx, float cy, float sr) {
        starPath.reset();
        starPath.moveTo(cx, cy - sr);
        starPath.quadTo(cx + sr * 0.15f, cy - sr * 0.15f, cx + sr, cy);
        starPath.quadTo(cx + sr * 0.15f, cy + sr * 0.15f, cx, cy + sr);
        starPath.quadTo(cx - sr * 0.15f, cy + sr * 0.15f, cx - sr, cy);
        starPath.quadTo(cx - sr * 0.15f, cy - sr * 0.15f, cx, cy - sr);
        starPath.close();
        canvas.drawPath(starPath, goldStarPaint);
    }

    private void drawHappyEyeArch(Canvas canvas, float ex, float ey, float rx, float ry, float r, float dp) {
        featureStrokePaint.setColor(Color.parseColor("#4E332B"));
        featureStrokePaint.setStrokeWidth(Math.max(2.6f * dp, r * 0.032f));
        tempRect.set(ex - rx * 1.05f, ey - ry * 0.45f, ex + rx * 1.05f, ey + ry * 0.85f);
        canvas.drawArc(tempRect, 195f, 150f, false, featureStrokePaint);
    }

    private void drawCozyEyeArch(Canvas canvas, float ex, float ey, float rx, float ry, float r, float dp) {
        featureStrokePaint.setColor(Color.parseColor("#5C3F37"));
        featureStrokePaint.setStrokeWidth(Math.max(2.4f * dp, r * 0.029f));
        tempRect.set(ex - rx * 1.02f, ey - ry * 0.60f, ex + rx * 1.02f, ey + ry * 0.65f);
        canvas.drawArc(tempRect, 15f, 150f, false, featureStrokePaint);
    }

    private void drawDizzySpiralEye(Canvas canvas, float ex, float ey, float maxR, float spinSec, float r, float dp) {
        featureStrokePaint.setColor(Color.parseColor("#4E332B"));
        featureStrokePaint.setStrokeWidth(Math.max(2.1f * dp, r * 0.024f));
        spiralPath.reset();
        float startAngle = spinSec * 8f;
        int steps = 26;
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            float rad = t * maxR;
            double ang = startAngle + t * Math.PI * 4.5;
            float px = ex + (float) Math.cos(ang) * rad;
            float py = ey + (float) Math.sin(ang) * rad;
            if (i == 0) spiralPath.moveTo(px, py);
            else spiralPath.lineTo(px, py);
        }
        canvas.drawPath(spiralPath, featureStrokePaint);
    }

    private void drawSleepyEyeCurve(Canvas canvas, float ex, float ey, float rx, float r, float dp) {
        featureStrokePaint.setColor(Color.parseColor("#6D4E45"));
        featureStrokePaint.setStrokeWidth(Math.max(2.2f * dp, r * 0.026f));
        tempRect.set(ex - rx, ey - rx * 0.45f, ex + rx, ey + rx * 0.55f);
        canvas.drawArc(tempRect, 20f, 140f, false, featureStrokePaint);
    }

    private void drawHeartEye(Canvas canvas, float cx, float cy, float size) {
        heartPath.reset();
        float topY = cy - size * 0.28f;
        heartPath.moveTo(cx, cy + size * 0.92f);
        heartPath.cubicTo(cx - size * 1.25f, cy + size * 0.18f, cx - size * 0.95f, topY - size * 0.65f, cx, topY + size * 0.25f);
        heartPath.cubicTo(cx + size * 0.95f, topY - size * 0.65f, cx + size * 1.25f, cy + size * 0.18f, cx, cy + size * 0.92f);
        heartPath.close();

        tonguePaint.setColor(Color.parseColor("#F43F5E"));
        canvas.drawPath(heartPath, tonguePaint);
        tonguePaint.setColor(Color.parseColor("#FB7185"));
        highlightPaint.setAlpha(220);
        canvas.drawCircle(cx - size * 0.34f, cy - size * 0.22f, size * 0.20f, highlightPaint);
        highlightPaint.setAlpha(255);
    }

    private void drawCoolSunglasses(Canvas canvas, float cx, float ey, float eyeDist, float eyeRx, float eyeRy, float r, float dp) {
        float lensW = eyeRx * 2.7f;
        float lensH = eyeRy * 2.0f;
        float corner = lensH * 0.36f;

        tempRect.set(cx - eyeDist - lensW * 0.5f, ey - lensH * 0.5f, cx - eyeDist + lensW * 0.5f, ey + lensH * 0.5f);
        tempRect2.set(cx + eyeDist - lensW * 0.5f, ey - lensH * 0.5f, cx + eyeDist + lensW * 0.5f, ey + lensH * 0.5f);

        featureStrokePaint.setColor(Color.parseColor("#475569"));
        featureStrokePaint.setStrokeWidth(Math.max(2.6f * dp, r * 0.03f));
        canvas.drawLine(tempRect.right - 2f * dp, ey - lensH * 0.15f, tempRect2.left + 2f * dp, ey - lensH * 0.15f, featureStrokePaint);

        canvas.drawRoundRect(tempRect, corner, corner, glassesPaint);
        canvas.drawRoundRect(tempRect2, corner, corner, glassesPaint);
        canvas.drawRoundRect(tempRect, corner, corner, featureStrokePaint);
        canvas.drawRoundRect(tempRect2, corner, corner, featureStrokePaint);
    }

    private void drawNoseAndMouth(Canvas canvas, float mx, float my, float r, BuddyMood mood, float elapsedSec, float dp) {
        float noseScale = 1f + Math.max(-0.22f, Math.min(0.28f, noseBoopSpring * 0.16f));
        float noseY = my + r * 0.12f - Math.max(0f, noseBoopSpring * r * 0.015f);
        float nw = r * 0.088f * noseScale;
        float nh = r * 0.058f / Math.max(0.75f, noseScale);

        nosePath.reset();
        nosePath.moveTo(mx, noseY + nh * 0.85f);
        nosePath.cubicTo(mx - nw * 1.15f, noseY + nh * 0.15f, mx - nw, noseY - nh * 0.85f, mx, noseY - nh * 0.72f);
        nosePath.cubicTo(mx + nw, noseY - nh * 0.85f, mx + nw * 1.15f, noseY + nh * 0.15f, mx, noseY + nh * 0.85f);
        nosePath.close();

        canvas.drawPath(nosePath, noseFillPaint);
        featureStrokePaint.setColor(Color.parseColor("#7D5B53"));
        featureStrokePaint.setStrokeWidth(Math.max(1.4f * dp, r * 0.017f));
        canvas.drawPath(nosePath, featureStrokePaint);

        highlightPaint.setAlpha(200);
        tempRect.set(mx - nw * 0.42f, noseY - nh * 0.52f, mx + nw * 0.25f, noseY - nh * 0.10f);
        canvas.drawOval(tempRect, highlightPaint);
        highlightPaint.setAlpha(255);

        float mouthTopY = noseY + nh * 0.85f;
        float stemBotY = mouthTopY + r * 0.072f;
        float archW = r * 0.135f;
        float archH = r * 0.095f;

        featureStrokePaint.setColor(Color.parseColor("#573D35"));
        featureStrokePaint.setStrokeWidth(Math.max(1.9f * dp, r * 0.023f));
        canvas.drawLine(mx, mouthTopY, mx, stemBotY, featureStrokePaint);

        if (mood == BuddyMood.SURPRISED || mood == BuddyMood.STARRY) {
            tempRect.set(mx - r * 0.06f, stemBotY, mx + r * 0.06f, stemBotY + r * 0.12f);
            canvas.drawOval(tempRect, noseFillPaint);
            canvas.drawOval(tempRect, featureStrokePaint);
            return;
        }

        if (mood == BuddyMood.SAD || mood == BuddyMood.ANNOYED || mood == BuddyMood.POUTY) {
            tempRect.set(mx - archW * 0.82f, stemBotY + r * 0.02f, mx + archW * 0.82f, stemBotY + archH * 1.45f);
            canvas.drawArc(tempRect, 200f, 140f, false, featureStrokePaint);
            return;
        }

        if (mood == BuddyMood.DIZZY || mood == BuddyMood.CONFUSED || mood == BuddyMood.SHY) {
            mouthPath.reset();
            mouthPath.moveTo(mx - archW * 0.9f, stemBotY + archH * 0.2f);
            mouthPath.quadTo(mx - archW * 0.45f, stemBotY - archH * 0.35f, mx, stemBotY + archH * 0.2f);
            mouthPath.quadTo(mx + archW * 0.45f, stemBotY + archH * 0.75f, mx + archW * 0.9f, stemBotY + archH * 0.2f);
            canvas.drawPath(mouthPath, featureStrokePaint);
            return;
        }

        if (mood == BuddyMood.HAPPY || mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE
                || mood == BuddyMood.EXCITED || mood == BuddyMood.SILLY) {
            float tongueWave = (float) Math.sin(elapsedSec * 9f) * (r * 0.014f);
            tempRect.set(mx - archW * 0.46f, stemBotY + r * 0.01f, mx + archW * 0.46f, stemBotY + r * 0.16f + tongueWave);
            canvas.drawRoundRect(tempRect, archW * 0.42f, archW * 0.42f, tonguePaint);
            canvas.drawRoundRect(tempRect, archW * 0.42f, archW * 0.42f, featureStrokePaint);
        }

        mouthPath.reset();
        mouthPath.moveTo(mx - archW, stemBotY - archH * 0.18f);
        mouthPath.quadTo(mx - archW * 0.50f, stemBotY + archH * 0.92f, mx, stemBotY);
        mouthPath.quadTo(mx + archW * 0.50f, stemBotY + archH * 0.92f, mx + archW, stemBotY - archH * 0.18f);
        canvas.drawPath(mouthPath, featureStrokePaint);
    }
}
