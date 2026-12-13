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
 * Custom 60 FPS renderer for "Fluffy Pup", inspired by the user's fluffy white puppy artwork:
 * pastel sky-blue watercolor backdrop with drifting clouds and twinkling butter-yellow stars,
 * ultra-fluffy cream-white puppy with shaggy floppy ears, subtle fur tufts, glossy espresso eyes,
 * striped coral-pink blush cheeks, pink button nose, and sweet animated ':3' puppy smile.
 */
public class FluffyPuppyRenderer {

    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cloudShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cloudPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dustPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint furFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint furShadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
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

    private final Path headPath = new Path();
    private final Path leftEarPath = new Path();
    private final Path rightEarPath = new Path();
    private final Path chestPath = new Path();
    private final Path nosePath = new Path();
    private final Path mouthPath = new Path();
    private final Path starPath = new Path();
    private final Path heartPath = new Path();
    private final RectF tempRect = new RectF();
    private final RectF tempRect2 = new RectF();

    private int cachedSkyH = -1;
    private float cachedHeadR = -1f;

    private float springSquash = 0f;
    private float springVel = 0f;

    // Precomputed sky sparkle locations (xFrac, yFrac, phase)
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

        furFillPaint.setStyle(Paint.Style.FILL);
        furShadePaint.setStyle(Paint.Style.FILL);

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
    }

    public void triggerBounce(float strength) {
        springVel += strength;
    }

    public void stepSpring(float dt) {
        float stiffness = 145f;
        float damping = 11.5f;
        float accel = -stiffness * springSquash - damping * springVel;
        springVel += accel * dt;
        springSquash += springVel * dt;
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

        // Soft drifting clouds matching the corners of the uploaded illustration
        drawFluffyCloud(canvas, w * 0.06f + driftSlow, h * 0.22f, minDim * 0.16f);
        drawFluffyCloud(canvas, w * 0.94f + driftOpp, h * 0.24f, minDim * 0.17f);
        drawFluffyCloud(canvas, w * 0.04f - driftOpp * 0.6f, h * 0.90f, minDim * 0.24f);
        drawFluffyCloud(canvas, w * 0.96f - driftSlow * 0.6f, h * 0.89f, minDim * 0.25f);

        // Subtle tiny white sky sparkles
        for (float[] sp : SKY_SPARKLES) {
            float sx = sp[0] * w;
            float sy = sp[1] * h;
            float alpha = 100f + 120f * (0.5f + 0.5f * (float) Math.sin(elapsedSec * 2.1f + sp[2]));
            dustPaint.setAlpha(Math.round(alpha));
            canvas.drawCircle(sx, sy, 1.9f * dp, dustPaint);
        }
        dustPaint.setAlpha(255);

        // Left & right pastel butter-yellow stars
        float starR = minDim * 0.048f;
        float leftBob = (float) Math.sin(elapsedSec * 1.6f) * 4.5f * dp;
        float rightBob = (float) Math.cos(elapsedSec * 1.45f) * 4.5f * dp;
        drawPastelStar(canvas, w * 0.075f, h * 0.57f + leftBob, starR * 0.86f, -10f, dp, elapsedSec);
        drawPastelStar(canvas, w * 0.925f, h * 0.52f + rightBob, starR * 1.04f, 12f, dp, elapsedSec + 1.3f);
    }

    private void drawFluffyCloud(Canvas canvas, float cx, float cy, float size) {
        // Warm cream under-shadow
        canvas.drawCircle(cx, cy + size * 0.14f, size * 0.56f, cloudShadowPaint);
        canvas.drawCircle(cx - size * 0.45f, cy + size * 0.20f, size * 0.42f, cloudShadowPaint);
        canvas.drawCircle(cx + size * 0.45f, cy + size * 0.20f, size * 0.40f, cloudShadowPaint);

        // Crisp cream-white cloud puffs
        canvas.drawCircle(cx, cy - size * 0.10f, size * 0.54f, cloudPaint);
        canvas.drawCircle(cx - size * 0.46f, cy + size * 0.08f, size * 0.42f, cloudPaint);
        canvas.drawCircle(cx + size * 0.46f, cy + size * 0.08f, size * 0.40f, cloudPaint);
        canvas.drawCircle(cx - size * 0.22f, cy + size * 0.18f, size * 0.36f, cloudPaint);
        canvas.drawCircle(cx + size * 0.22f, cy + size * 0.18f, size * 0.36f, cloudPaint);
    }

    private void drawPastelStar(Canvas canvas, float cx, float cy, float outerR, float tiltDeg, float dp, float phase) {
        float pulse = 0.88f + 0.12f * (float) Math.sin(phase * 2.4f);
        starGlowPaint.setColor(Color.argb(Math.round(75 * pulse), 255, 232, 130));
        canvas.drawCircle(cx, cy, outerR * 1.9f, starGlowPaint);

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

        float headR = base * 0.365f;
        // Position puppy generously in the lower-center like the reference portrait
        float anchorX = cx;
        float anchorY = cy + base * 0.08f;

        float scaleX = 1f - springSquash * 0.10f;
        float scaleY = 1f + springSquash * 0.10f;

        float breathY = (float) Math.sin(elapsedSec * 2.0f) * (base * 0.012f);
        float swayDeg = (float) Math.sin(elapsedSec * 1.25f) * 1.4f;
        if (mood == BuddyMood.CURIOUS || mood == BuddyMood.CONFUSED) {
            swayDeg += 5.5f;
        }
        if (musicPlaying && mood != BuddyMood.SLEEPY) {
            swayDeg = (float) Math.sin(elapsedSec * 3.4f) * 4.2f;
            breathY += (float) Math.abs(Math.sin(elapsedSec * 3.4f)) * (-base * 0.025f);
        }
        if (mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE) {
            breathY += (float) Math.abs(Math.sin(elapsedSec * 10.5f)) * (-base * 0.040f);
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
                    0f, -headR * 0.25f, 0f, headR * 1.25f,
                    Color.parseColor("#FAF2E7"),
                    Color.parseColor("#EDE0D1"),
                    Shader.TileMode.CLAMP
            ));
        }

        // Draw shoulders/chest first (staying grounded at bottom)
        canvas.save();
        canvas.translate(anchorX, anchorY + breathY * 0.45f);
        canvas.scale(1f - springSquash * 0.04f, 1f + springSquash * 0.04f);
        drawChestShoulders(canvas, headR, dp);
        canvas.restore();

        // Draw whole fluffy head + ears with gentle sway & squash-bounce
        float earWiggleDeg = (float) Math.sin(elapsedSec * 2.0f - 0.5f) * 2.0f;
        if (mood == BuddyMood.HAPPY || mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE || mood == BuddyMood.LOVE) {
            earWiggleDeg += (float) Math.sin(elapsedSec * 7.5f) * 4.5f;
        } else if (mood == BuddyMood.SURPRISED) {
            earWiggleDeg -= 5.0f;
        } else if (mood == BuddyMood.SLEEPY || mood == BuddyMood.SAD) {
            earWiggleDeg += 3.5f;
        }

        canvas.save();
        canvas.translate(anchorX, anchorY + breathY);
        canvas.rotate(swayDeg);
        canvas.scale(scaleX, scaleY);

        // 1. Floppy shaggy puppy ears drooping gracefully from the upper sides
        drawFloppyEar(canvas, -headR * 0.84f, -headR * 0.44f, headR, true, earWiggleDeg - springSquash * 10f, dp);
        drawFloppyEar(canvas, headR * 0.84f, -headR * 0.44f, headR, false, -earWiggleDeg + springSquash * 10f, dp);

        // 2. Fluffy tufted head base
        drawFluffyHead(canvas, headR, dp);

        // 3. Soft muzzle puff shift + face features
        float gazeX = lookX * (headR * 0.085f);
        float gazeY = lookY * (headR * 0.065f);
        float muzzleX = gazeX * 0.28f;
        float muzzleY = gazeY * 0.22f;

        // Soft cream muzzle puff shadow arc
        drawMuzzleTufts(canvas, muzzleX, muzzleY, headR, dp);

        // Blush cheeks (with delicate diagonal stripe lines)
        drawBlushCheeks(canvas, muzzleX, muzzleY, headR, mood, elapsedSec, dp);

        // Subtle fluffy eyebrow strokes
        drawFluffyBrows(canvas, muzzleX, muzzleY, headR, mood, dp);

        // Expressive glossy puppy eyes
        drawPuppyEyes(canvas, gazeX, gazeY, headR, mood, blinking, blinkProgress, elapsedSec, dp);

        // Pink button nose + sweet ':3' smile
        drawNoseAndMouth(canvas, muzzleX, muzzleY, headR, mood, elapsedSec, dp);

        canvas.restore();
    }

    private void drawChestShoulders(Canvas canvas, float r, float dp) {
        chestPath.reset();
        float neckY = r * 0.68f;
        float bottomY = r * 1.65f;

        // Clean, smooth, cuddly puppy chest & gentle outward shoulders (no pinched segments)
        chestPath.moveTo(-r * 0.43f, neckY);
        chestPath.quadTo(-r * 0.46f, neckY + r * 0.16f, -r * 0.56f, neckY + r * 0.28f);
        // One subtle soft shoulder fur tuft flare
        chestPath.quadTo(-r * 0.62f, neckY + r * 0.33f, -r * 0.58f, neckY + r * 0.38f);
        chestPath.cubicTo(-r * 0.66f, neckY + r * 0.54f, -r * 0.68f, neckY + r * 0.78f, -r * 0.70f, bottomY);
        chestPath.lineTo(r * 0.70f, bottomY);
        chestPath.cubicTo(r * 0.68f, neckY + r * 0.78f, r * 0.66f, neckY + r * 0.54f, r * 0.58f, neckY + r * 0.38f);
        chestPath.quadTo(r * 0.62f, neckY + r * 0.33f, r * 0.56f, neckY + r * 0.28f);
        chestPath.quadTo(r * 0.46f, neckY + r * 0.16f, r * 0.43f, neckY);
        chestPath.close();

        canvas.drawPath(chestPath, furShadePaint);
        furOutlinePaint.setStrokeWidth(Math.max(1.8f * dp, r * 0.021f));
        canvas.drawPath(chestPath, furOutlinePaint);

        // Soft warm neck shadow right under the puppy's chin for plush depth
        blushGlowPaint.setShader(new RadialGradient(
                0f, neckY + r * 0.06f, r * 0.48f,
                Color.argb(65, 165, 132, 114),
                Color.argb(0, 165, 132, 114),
                Shader.TileMode.CLAMP
        ));
        tempRect.set(-r * 0.48f, neckY - r * 0.10f, r * 0.48f, neckY + r * 0.34f);
        canvas.drawOval(tempRect, blushGlowPaint);
        blushGlowPaint.setShader(null);

        // Delicate chest fur wisps
        furWispPaint.setStrokeWidth(Math.max(1.2f * dp, r * 0.014f));
        tempRect.set(-r * 0.24f, neckY + r * 0.18f, -r * 0.02f, neckY + r * 0.48f);
        canvas.drawArc(tempRect, 25f, 95f, false, furWispPaint);
        tempRect.set(r * 0.02f, neckY + r * 0.18f, r * 0.24f, neckY + r * 0.48f);
        canvas.drawArc(tempRect, 60f, 95f, false, furWispPaint);
    }

    private void drawFloppyEar(Canvas canvas, float pivotX, float pivotY, float r, boolean isLeft, float wiggleDeg, float dp) {
        float dir = isLeft ? -1f : 1f;
        canvas.save();
        canvas.translate(pivotX, pivotY);
        canvas.rotate(wiggleDeg);

        Path p = isLeft ? leftEarPath : rightEarPath;
        p.reset();
        // Smooth teardrop puppy ear drooping gracefully down past the cheeks with soft wispy tip curls
        p.moveTo(0f, -r * 0.16f);
        p.cubicTo(dir * r * 0.34f, -r * 0.24f, dir * r * 0.60f, r * 0.02f, dir * r * 0.69f, r * 0.36f);
        p.quadTo(dir * r * 0.75f, r * 0.50f, dir * r * 0.64f, r * 0.56f);
        p.quadTo(dir * r * 0.68f, r * 0.71f, dir * r * 0.51f, r * 0.72f);
        p.quadTo(dir * r * 0.42f, r * 0.84f, dir * r * 0.26f, r * 0.72f);
        p.quadTo(dir * r * 0.10f, r * 0.56f, -dir * r * 0.02f, r * 0.18f);
        p.close();

        canvas.drawPath(p, furShadePaint);
        furOutlinePaint.setStrokeWidth(Math.max(1.8f * dp, r * 0.021f));
        canvas.drawPath(p, furOutlinePaint);

        // Soft internal hair strands inside floppy ear
        furWispPaint.setStrokeWidth(Math.max(1.2f * dp, r * 0.014f));
        canvas.drawLine(dir * r * 0.24f, r * 0.02f, dir * r * 0.44f, r * 0.44f, furWispPaint);
        canvas.drawLine(dir * r * 0.18f, r * 0.24f, dir * r * 0.34f, r * 0.60f, furWispPaint);

        canvas.restore();
    }

    private void drawFluffyHead(Canvas canvas, float r, float dp) {
        headPath.reset();
        float rx = r * 1.07f;
        float ry = r * 0.90f;

        // Smooth plump cheeks + gentle chin + natural pointed puppy crown tufts (no repetitive scallops!)
        headPath.moveTo(-rx * 0.95f, -ry * 0.12f);
        // Left crown hair tufts sweeping gently up-left
        headPath.quadTo(-rx * 0.96f, -ry * 0.46f, -rx * 0.76f, -ry * 0.70f);
        headPath.quadTo(-rx * 0.70f, -ry * 0.86f, -rx * 0.54f, -ry * 0.82f);
        headPath.quadTo(-rx * 0.46f, -ry * 0.99f, -rx * 0.28f, -ry * 0.93f);
        headPath.quadTo(-rx * 0.18f, -ry * 1.08f, -rx * 0.02f, -ry * 0.98f);
        // Top-center crest & right crown hair tufts sweeping gently up-right
        headPath.quadTo(rx * 0.14f, -ry * 1.09f, rx * 0.26f, -ry * 0.94f);
        headPath.quadTo(rx * 0.44f, -ry * 1.00f, rx * 0.53f, -ry * 0.82f);
        headPath.quadTo(rx * 0.70f, -ry * 0.86f, rx * 0.76f, -ry * 0.70f);
        headPath.quadTo(rx * 0.96f, -ry * 0.46f, rx * 0.95f, -ry * 0.12f);
        // Plump right cheek with two subtle fluffy whisker-fur flicks
        headPath.quadTo(rx * 1.06f, ry * 0.12f, rx * 0.99f, ry * 0.28f);
        headPath.quadTo(rx * 1.06f, ry * 0.40f, rx * 0.94f, ry * 0.48f);
        headPath.quadTo(rx * 0.96f, ry * 0.62f, rx * 0.80f, ry * 0.72f);
        // Soft round puppy chin
        headPath.cubicTo(rx * 0.54f, ry * 0.98f, rx * 0.26f, ry * 1.02f, 0f, ry * 1.01f);
        headPath.cubicTo(-rx * 0.26f, ry * 1.02f, -rx * 0.54f, ry * 0.98f, -rx * 0.80f, ry * 0.72f);
        // Plump left cheek with matching subtle fur flicks
        headPath.quadTo(-rx * 0.96f, ry * 0.62f, -rx * 0.94f, ry * 0.48f);
        headPath.quadTo(-rx * 1.06f, ry * 0.40f, -rx * 0.99f, ry * 0.28f);
        headPath.quadTo(-rx * 1.06f, ry * 0.12f, -rx * 0.95f, -ry * 0.12f);
        headPath.close();

        canvas.drawPath(headPath, furFillPaint);
        furOutlinePaint.setStrokeWidth(Math.max(1.9f * dp, r * 0.022f));
        canvas.drawPath(headPath, furOutlinePaint);

        // Delicate wispy hair curves across forehead and cheek puffs
        furWispPaint.setStrokeWidth(Math.max(1.2f * dp, r * 0.014f));
        // Forehead wisps
        tempRect.set(-r * 0.22f, -r * 0.70f, r * 0.04f, -r * 0.40f);
        canvas.drawArc(tempRect, 200f, 85f, false, furWispPaint);
        tempRect.set(0f, -r * 0.68f, r * 0.24f, -r * 0.38f);
        canvas.drawArc(tempRect, 250f, 85f, false, furWispPaint);
        // Side cheek fur wisps
        tempRect.set(-r * 0.84f, r * 0.04f, -r * 0.54f, r * 0.40f);
        canvas.drawArc(tempRect, 125f, 90f, false, furWispPaint);
        tempRect.set(r * 0.54f, r * 0.04f, r * 0.84f, r * 0.40f);
        canvas.drawArc(tempRect, -35f, 90f, false, furWispPaint);
    }

    private void drawMuzzleTufts(Canvas canvas, float mx, float my, float r, float dp) {
        // Subtle fluffy muzzle curves around the nose/mouth just like the uploaded art
        furWispPaint.setStrokeWidth(Math.max(1.25f * dp, r * 0.016f));
        tempRect.set(mx - r * 0.40f, my + r * 0.06f, mx - r * 0.14f, my + r * 0.54f);
        canvas.drawArc(tempRect, 120f, 115f, false, furWispPaint);

        tempRect.set(mx + r * 0.14f, my + r * 0.06f, mx + r * 0.40f, my + r * 0.54f);
        canvas.drawArc(tempRect, -55f, 115f, false, furWispPaint);
    }

    private void drawBlushCheeks(Canvas canvas, float mx, float my, float r, BuddyMood mood, float elapsedSec, float dp) {
        float blushIntensity = 1.0f;
        if (mood == BuddyMood.LOVE || mood == BuddyMood.HAPPY || mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE) {
            blushIntensity = 1.25f + 0.10f * (float) Math.sin(elapsedSec * 6f);
        } else if (mood == BuddyMood.SLEEPY || mood == BuddyMood.SAD) {
            blushIntensity = 0.72f;
        }

        float cheekX = r * 0.56f;
        float cheekY = my + r * 0.25f;
        float cheekRx = r * 0.22f;
        float cheekRy = r * 0.135f;

        int centerAlpha = Math.min(220, Math.round(145 * blushIntensity));
        blushGlowPaint.setShader(new RadialGradient(
                0f, 0f, cheekRx,
                Color.argb(centerAlpha, 255, 162, 156),
                Color.argb(0, 255, 162, 156),
                Shader.TileMode.CLAMP
        ));

        blushStripePaint.setStrokeWidth(Math.max(1.1f * dp, r * 0.013f));
        blushStripePaint.setAlpha(Math.min(185, Math.round(115 * blushIntensity)));

        for (int side = -1; side <= 1; side += 2) {
            float cx = mx + side * cheekX;
            canvas.save();
            canvas.translate(cx, cheekY);
            tempRect.set(-cheekRx, -cheekRy, cheekRx, cheekRy);
            canvas.drawOval(tempRect, blushGlowPaint);

            // 4 delicate diagonal blush whisker stripes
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

        if (mood == BuddyMood.SURPRISED || mood == BuddyMood.CURIOUS || mood == BuddyMood.CONFUSED) {
            browY -= r * 0.06f;
        }

        if (mood == BuddyMood.ANNOYED) {
            canvas.drawLine(mx - eyeDist - bw, browY - r * 0.02f, mx - eyeDist + bw, browY + r * 0.05f, featureStrokePaint);
            canvas.drawLine(mx + eyeDist - bw, browY + r * 0.05f, mx + eyeDist + bw, browY - r * 0.02f, featureStrokePaint);
        } else if (mood == BuddyMood.SAD) {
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

        if (mood == BuddyMood.SURPRISED) {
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

        if (mood == BuddyMood.WINK) {
            drawHappyEyeArch(canvas, leftX, eyeY, eyeRx, eyeRy, r, dp);
            drawSingleGlossyEye(canvas, rightX, eyeY, eyeRx, eyeRy, 1f, false, mood, dp);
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
        float lidRatio = (mood == BuddyMood.ANNOYED) ? 0.55f : (mood == BuddyMood.FOCUSED ? 0.78f : 1f);
        drawSingleGlossyEye(canvas, leftX, eyeY, eyeRx, eyeRy, lidRatio, watery, mood, dp);
        drawSingleGlossyEye(canvas, rightX, eyeY, eyeRx, eyeRy, lidRatio, watery, mood, dp);
    }

    private void drawSingleGlossyEye(Canvas canvas, float ex, float ey, float rx, float ry,
                                     float lidRatio, boolean watery, BuddyMood mood, float dp) {
        canvas.save();
        tempRect.set(ex - rx, ey - ry, ex + rx, ey + ry);
        canvas.drawOval(tempRect, eyeBasePaint);

        // Warm chestnut lower inner crescent matching the photo's warm glossy brown eyes
        tempRect2.set(ex - rx * 0.78f, ey - ry * 0.25f, ex + rx * 0.78f, ey + ry * 0.86f);
        canvas.drawOval(tempRect2, eyeWarmPaint);

        // Main crisp white catchlight at upper-left (scaled cleanly during blinks)
        float shineRx = rx * 0.31f;
        float shineRy = Math.min(shineRx, ry * 0.31f);
        highlightPaint.setAlpha(248);
        tempRect.set(
                ex - rx * 0.34f - shineRx, ey - ry * 0.34f - shineRy,
                ex - rx * 0.34f + shineRx, ey - ry * 0.34f + shineRy
        );
        canvas.drawOval(tempRect, highlightPaint);

        // Subtle secondary micro sparkle dot at lower-right
        float miniRx = rx * 0.13f;
        float miniRy = Math.min(miniRx, ry * 0.13f);
        highlightPaint.setAlpha(155);
        tempRect.set(
                ex + rx * 0.32f - miniRx, ey + ry * 0.38f - miniRy,
                ex + rx * 0.32f + miniRx, ey + ry * 0.38f + miniRy
        );
        canvas.drawOval(tempRect, highlightPaint);
        highlightPaint.setAlpha(255);

        if (watery) {
            highlightPaint.setAlpha(210);
            canvas.drawCircle(ex, ey + ry * 0.62f, Math.min(rx, ry) * 0.24f, highlightPaint);
            highlightPaint.setAlpha(255);
        }

        // Upper lid mask when annoyed or focused
        if (lidRatio < 0.99f) {
            float cutY = ey - ry + (ry * 2f) * (1f - lidRatio);
            tempRect.set(ex - rx * 1.15f, ey - ry * 1.2f, ex + rx * 1.15f, cutY);
            canvas.drawRect(tempRect, furFillPaint);
            canvas.restore();
            featureStrokePaint.setColor(Color.parseColor("#6D4E45"));
            featureStrokePaint.setStrokeWidth(Math.max(1.8f * dp, rx * 0.18f));
            canvas.drawLine(ex - rx, cutY, ex + rx, cutY, featureStrokePaint);
        } else {
            canvas.restore();
        }
    }

    private void drawHappyEyeArch(Canvas canvas, float ex, float ey, float rx, float ry, float r, float dp) {
        featureStrokePaint.setColor(Color.parseColor("#4E332B"));
        featureStrokePaint.setStrokeWidth(Math.max(2.6f * dp, r * 0.032f));
        tempRect.set(ex - rx * 1.05f, ey - ry * 0.45f, ex + rx * 1.05f, ey + ry * 0.85f);
        canvas.drawArc(tempRect, 195f, 150f, false, featureStrokePaint);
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

        Paint p = tonguePaint;
        p.setColor(Color.parseColor("#F43F5E"));
        canvas.drawPath(heartPath, p);
        p.setColor(Color.parseColor("#FB7185"));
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
        // Tiny adorable rounded pink nose
        float noseY = my + r * 0.12f;
        float nw = r * 0.088f;
        float nh = r * 0.058f;

        nosePath.reset();
        nosePath.moveTo(mx, noseY + nh * 0.85f);
        nosePath.cubicTo(mx - nw * 1.15f, noseY + nh * 0.15f, mx - nw, noseY - nh * 0.85f, mx, noseY - nh * 0.72f);
        nosePath.cubicTo(mx + nw, noseY - nh * 0.85f, mx + nw * 1.15f, noseY + nh * 0.15f, mx, noseY + nh * 0.85f);
        nosePath.close();

        canvas.drawPath(nosePath, noseFillPaint);
        featureStrokePaint.setColor(Color.parseColor("#7D5B53"));
        featureStrokePaint.setStrokeWidth(Math.max(1.4f * dp, r * 0.017f));
        canvas.drawPath(nosePath, featureStrokePaint);

        // Soft glossy highlight on top of pink nose
        highlightPaint.setAlpha(200);
        tempRect.set(mx - nw * 0.42f, noseY - nh * 0.52f, mx + nw * 0.25f, noseY - nh * 0.10f);
        canvas.drawOval(tempRect, highlightPaint);
        highlightPaint.setAlpha(255);

        // Mouth line below nose
        float mouthTopY = noseY + nh * 0.85f;
        float stemBotY = mouthTopY + r * 0.072f;
        float archW = r * 0.135f;
        float archH = r * 0.095f;

        featureStrokePaint.setColor(Color.parseColor("#573D35"));
        featureStrokePaint.setStrokeWidth(Math.max(1.9f * dp, r * 0.023f));
        canvas.drawLine(mx, mouthTopY, mx, stemBotY, featureStrokePaint);

        if (mood == BuddyMood.SURPRISED) {
            tempRect.set(mx - r * 0.06f, stemBotY, mx + r * 0.06f, stemBotY + r * 0.12f);
            canvas.drawOval(tempRect, noseFillPaint);
            canvas.drawOval(tempRect, featureStrokePaint);
            return;
        }

        if (mood == BuddyMood.SAD || mood == BuddyMood.ANNOYED) {
            tempRect.set(mx - archW * 0.8f, stemBotY + r * 0.02f, mx + archW * 0.8f, stemBotY + archH * 1.3f);
            canvas.drawArc(tempRect, 200f, 140f, false, featureStrokePaint);
            return;
        }

        if (mood == BuddyMood.HAPPY || mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE) {
            // Happy open puppy panting tongue!
            float tongueWave = (float) Math.sin(elapsedSec * 9f) * (r * 0.014f);
            tempRect.set(mx - archW * 0.46f, stemBotY + r * 0.01f, mx + archW * 0.46f, stemBotY + r * 0.16f + tongueWave);
            canvas.drawRoundRect(tempRect, archW * 0.42f, archW * 0.42f, tonguePaint);
            canvas.drawRoundRect(tempRect, archW * 0.42f, archW * 0.42f, featureStrokePaint);
        }

        // Classic sweet ':3' ('w') puppy smile curves
        mouthPath.reset();
        mouthPath.moveTo(mx - archW, stemBotY - archH * 0.18f);
        mouthPath.quadTo(mx - archW * 0.50f, stemBotY + archH * 0.92f, mx, stemBotY);
        mouthPath.quadTo(mx + archW * 0.50f, stemBotY + archH * 0.92f, mx + archW, stemBotY - archH * 0.18f);
        canvas.drawPath(mouthPath, featureStrokePaint);
    }
}
