package com.mycompany.myapp.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import com.mycompany.myapp.buddy.BuddyMood;
import com.mycompany.myapp.buddy.BuddyTheme;

/**
 * Custom 60 FPS Desk Buddy face renderer crafted directly from our generated
 * kawaii-tech OLED concept art: glowing cat-ear visor border, layered luminous
 * anime-robot eyes with dark pupil depth, specular highlights, 4-point star
 * twinkles, soft radial coral blush with anime lines, and a glowing ':3' mouth.
 */
public class CuteBuddyRenderer {

    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint radialBlushPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint irisGradPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sparklePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path visorPath = new Path();
    private final Path earPath = new Path();
    private final Path tempPath = new Path();
    private final RectF tempRect = new RectF();
    private final RectF tempRect2 = new RectF();

    private int cachedBlushColor = 0;
    private float cachedBlushRadius = -1f;
    private RadialGradient leftBlushShader;
    private RadialGradient rightBlushShader;

    private int cachedIrisColor = 0;
    private int cachedIrisBright = 0;
    private float cachedEyeR = -1f;

    // Jelly squash-and-stretch spring state
    private float springSquash = 0f;
    private float springVel = 0f;

    public CuteBuddyRenderer() {
        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeCap(Paint.Cap.ROUND);
        glowPaint.setStrokeJoin(Paint.Join.ROUND);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        fillPaint.setStyle(Paint.Style.FILL);
        sparklePaint.setStyle(Paint.Style.FILL);
        sparklePaint.setColor(Color.WHITE);
    }

    public void triggerBounce(float strength) {
        springVel += strength;
    }

    public void stepSpring(float dt) {
        float stiffness = 140f;
        float damping = 12f;
        float accel = -stiffness * springSquash - damping * springVel;
        springVel += accel * dt;
        springSquash += springVel * dt;
    }

    /**
     * Draws the signature glowing cat-ear visor border seen in the concept art.
     */
    public void drawCatVisorFrame(Canvas canvas, int w, int h, BuddyTheme theme,
                                  BuddyMood mood, float elapsedSec, float dp) {
        if (w <= 0 || h <= 0) return;

        int accent = (mood == BuddyMood.LOVE) ? theme.blushColor
                : (mood == BuddyMood.CHARGING ? Color.parseColor("#34D399") : theme.primaryColor);

        float marginX = 14f * dp;
        float topY = 18f * dp;
        float bottomY = h - 14f * dp;
        float rightX = w - marginX;
        float cornerR = Math.min(w, h) * 0.14f;

        float earSpan = Math.min(w, h) * 0.14f;
        float earPeakY = 4f * dp;
        float earPeakOffset = 6f * dp;

        visorPath.reset();
        // Start after top-left ear
        visorPath.moveTo(marginX + earSpan, topY);
        // Top edge to top-right ear base
        visorPath.lineTo(rightX - earSpan, topY);
        // Top-right cat ear sweep
        visorPath.quadTo(rightX - earPeakOffset, earPeakY, rightX, topY + earSpan * 0.72f);
        // Right edge down
        visorPath.lineTo(rightX, bottomY - cornerR);
        // Bottom-right corner
        visorPath.quadTo(rightX, bottomY, rightX - cornerR, bottomY);
        // Bottom edge
        visorPath.lineTo(marginX + cornerR, bottomY);
        // Bottom-left corner
        visorPath.quadTo(marginX, bottomY, marginX, bottomY - cornerR);
        // Left edge up to top-left ear base
        visorPath.lineTo(marginX, topY + earSpan * 0.72f);
        // Top-left cat ear sweep
        visorPath.quadTo(marginX + earPeakOffset, earPeakY, marginX + earSpan, topY);
        visorPath.close();

        float pulseAlpha = mood == BuddyMood.SLEEPY ? 0.45f
                : (0.85f + 0.15f * (float) Math.sin(elapsedSec * 2.2f));

        // Soft neon outer bloom
        glowPaint.setColor(accent);
        glowPaint.setAlpha(Math.round(52 * pulseAlpha));
        glowPaint.setStrokeWidth(9f * dp);
        canvas.drawPath(visorPath, glowPaint);

        glowPaint.setAlpha(Math.round(115 * pulseAlpha));
        glowPaint.setStrokeWidth(4.5f * dp);
        canvas.drawPath(visorPath, glowPaint);

        // Crisp glowing visor outline
        strokePaint.setColor(theme.brightColor);
        strokePaint.setAlpha(Math.round(215 * pulseAlpha));
        strokePaint.setStrokeWidth(2.2f * dp);
        canvas.drawPath(visorPath, strokePaint);

        // Inner glowing cat-ear triangles
        fillPaint.setColor(theme.brightColor);
        fillPaint.setAlpha(Math.round(185 * pulseAlpha));

        // Left inner ear triangle
        earPath.reset();
        earPath.moveTo(marginX + earSpan * 0.18f, topY + earSpan * 0.42f);
        earPath.quadTo(marginX + earSpan * 0.16f, earPeakY + 8f * dp,
                marginX + earSpan * 0.64f, topY + earSpan * 0.12f);
        earPath.quadTo(marginX + earSpan * 0.40f, topY + earSpan * 0.34f,
                marginX + earSpan * 0.18f, topY + earSpan * 0.42f);
        earPath.close();
        canvas.drawPath(earPath, fillPaint);

        // Right inner ear triangle
        earPath.reset();
        earPath.moveTo(rightX - earSpan * 0.18f, topY + earSpan * 0.42f);
        earPath.quadTo(rightX - earSpan * 0.16f, earPeakY + 8f * dp,
                rightX - earSpan * 0.64f, topY + earSpan * 0.12f);
        earPath.quadTo(rightX - earSpan * 0.40f, topY + earSpan * 0.34f,
                rightX - earSpan * 0.18f, topY + earSpan * 0.42f);
        earPath.close();
        canvas.drawPath(earPath, fillPaint);

        fillPaint.setAlpha(255);
        strokePaint.setAlpha(255);
    }

    public void draw(Canvas canvas, BuddyMood mood, BuddyTheme theme,
                     float cx, float cy, float base,
                     float lookX, float lookY, boolean blinking, float blinkProgress,
                     float elapsedSec, boolean ambientMusicPlaying, float dp) {
        float scaleX = 1f - springSquash * 0.12f;
        float scaleY = 1f + springSquash * 0.12f;

        float bobY = (float) Math.sin(elapsedSec * 2.3f) * 3.5f * dp;
        float swayDeg = 0f;
        if (ambientMusicPlaying && mood != BuddyMood.SLEEPY) {
            swayDeg = (float) Math.sin(elapsedSec * 3.2f) * 3.5f;
            bobY += (float) Math.abs(Math.sin(elapsedSec * 3.2f)) * -4.5f * dp;
        }
        if (mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE) {
            bobY += (float) Math.abs(Math.sin(elapsedSec * 12f)) * -7f * dp;
        } else if (mood == BuddyMood.HAPPY || mood == BuddyMood.LOVE) {
            bobY += (float) Math.sin(elapsedSec * 5.2f) * 3.5f * dp;
        }

        float eyeSpacing = base * 0.285f;
        float eyeR = base * 0.175f;
        float eyeY = cy - base * 0.045f + bobY;
        float mouthY = eyeY + eyeR * 1.18f;

        float gazeShiftX = lookX * (eyeR * 0.22f);
        float gazeShiftY = lookY * (eyeR * 0.16f);

        float lx = cx - eyeSpacing + gazeShiftX * 0.55f;
        float rx = cx + eyeSpacing + gazeShiftX * 0.55f;
        float eyesY = eyeY + gazeShiftY * 0.55f;

        canvas.save();
        canvas.translate(cx, cy);
        canvas.rotate(swayDeg);
        canvas.scale(scaleX, scaleY);
        canvas.translate(-cx, -cy);

        // 1. Soft glowing coral-pink radial cheek blushes + anime '///' strokes
        float blushIntensity = (mood == BuddyMood.LOVE || mood == BuddyMood.SILLY) ? 1.0f
                : (mood == BuddyMood.SLEEPY ? 0.35f : 0.78f);
        drawSoftCheekBlush(canvas, cx - eyeSpacing * 1.24f, eyeY + eyeR * 0.96f, eyeR * 0.85f,
                theme.blushColor, blushIntensity, dp);
        drawSoftCheekBlush(canvas, cx + eyeSpacing * 1.24f, eyeY + eyeR * 0.96f, eyeR * 0.85f,
                theme.blushColor, blushIntensity, dp);

        // 2. Layered luminous anime-robot eyes
        int accent = (mood == BuddyMood.LOVE) ? theme.blushColor
                : (mood == BuddyMood.CHARGING ? Color.parseColor("#34D399") : theme.primaryColor);

        switch (mood) {
            case HAPPY:
            case GIGGLE:
            case CELEBRATE:
                drawHappyCrescentEye(canvas, lx, eyesY, eyeR, accent, theme.brightColor, elapsedSec, dp);
                drawHappyCrescentEye(canvas, rx, eyesY, eyeR, accent, theme.brightColor, elapsedSec, dp);
                break;

            case WINK:
                drawHappyCrescentEye(canvas, lx, eyesY, eyeR, accent, theme.brightColor, elapsedSec, dp);
                drawSoulfulAnimeEye(canvas, rx, eyesY, eyeR, accent, theme.brightColor,
                        lookX, lookY, 1f, false, false, elapsedSec, dp);
                break;

            case LOVE:
                float hScale = 1f + 0.08f * (float) Math.sin(elapsedSec * 7.5f);
                drawHeartAnimeEye(canvas, lx, eyesY, eyeR * 0.92f * hScale, theme.blushColor, dp);
                drawHeartAnimeEye(canvas, rx, eyesY, eyeR * 0.92f * hScale, theme.blushColor, dp);
                break;

            case SLEEPY:
                drawSleepyCurveEye(canvas, lx, eyesY + eyeR * 0.15f, eyeR, accent, dp);
                drawSleepyCurveEye(canvas, rx, eyesY + eyeR * 0.15f, eyeR, accent, dp);
                break;

            case COOL:
                drawNeonShades(canvas, cx + gazeShiftX * 0.4f, eyesY, eyeSpacing, eyeR, theme.brightColor, elapsedSec, dp);
                break;

            case FOCUSED:
                drawSoulfulAnimeEye(canvas, lx, eyesY, eyeR * 0.92f, accent, theme.brightColor,
                        lookX, lookY, 0.86f, false, false, elapsedSec, dp);
                drawSoulfulAnimeEye(canvas, rx, eyesY, eyeR * 0.92f, accent, theme.brightColor,
                        lookX, lookY, 0.86f, false, false, elapsedSec, dp);
                drawStudyGlasses(canvas, lx, rx, eyesY, eyeR, dp);
                break;

            case ANNOYED:
                drawSoulfulAnimeEye(canvas, lx, eyesY, eyeR * 0.95f, accent, theme.brightColor,
                        lookX, lookY, 0.72f, false, false, elapsedSec, dp);
                drawSoulfulAnimeEye(canvas, rx, eyesY, eyeR * 0.95f, accent, theme.brightColor,
                        lookX, lookY, 0.72f, false, false, elapsedSec, dp);
                drawAngryBrows(canvas, lx, rx, eyesY, eyeR, theme.bgColor, theme.brightColor, dp);
                break;

            case SURPRISED:
                drawSoulfulAnimeEye(canvas, lx, eyesY, eyeR * 1.12f, accent, theme.brightColor,
                        lookX, lookY, 1f, false, true, elapsedSec, dp);
                drawSoulfulAnimeEye(canvas, rx, eyesY, eyeR * 1.12f, accent, theme.brightColor,
                        lookX, lookY, 1f, false, true, elapsedSec, dp);
                break;

            case CONFUSED:
                drawSoulfulAnimeEye(canvas, lx, eyesY, eyeR * 1.06f, accent, theme.brightColor,
                        lookX, lookY, 1f, blinking, false, elapsedSec, dp);
                drawSoulfulAnimeEye(canvas, rx, eyesY, eyeR * 0.86f, accent, theme.brightColor,
                        lookX, lookY, 0.88f, blinking, false, elapsedSec, dp);
                break;

            case CURIOUS:
            case SILLY:
            case CHARGING:
            case SAD:
            case NEUTRAL:
            default:
                float leftScale = (lookX < -0.25f) ? 1.08f : (lookX > 0.25f ? 0.95f : 1f);
                float rightScale = (lookX > 0.25f) ? 1.08f : (lookX < -0.25f ? 0.95f : 1f);
                float openFactor = blinking ? Math.max(0.08f, Math.abs(1f - blinkProgress)) : 1f;
                drawSoulfulAnimeEye(canvas, lx, eyesY, eyeR * leftScale, accent, theme.brightColor,
                        lookX, lookY, openFactor, blinking, false, elapsedSec, dp);
                drawSoulfulAnimeEye(canvas, rx, eyesY, eyeR * rightScale, accent, theme.brightColor,
                        lookX, lookY, openFactor, blinking, false, elapsedSec, dp);
                break;
        }

        // 3. Cute glowing ':3' / expressive mouth
        drawCuteMouth(canvas, cx + gazeShiftX * 0.35f, mouthY, eyeR * 0.85f, mood, accent, theme.brightColor,
                theme.blushColor, elapsedSec, dp);

        // 4. Floating music notes when ambient soundscape is playing
        if (ambientMusicPlaying && mood != BuddyMood.SLEEPY) {
            drawFloatingMusicNotes(canvas, cx, eyeY - eyeR * 1.25f, base, theme.brightColor, elapsedSec, dp);
        }

        canvas.restore();
    }

    private void drawSoulfulAnimeEye(Canvas canvas, float cx, float cy, float r,
                                     int accentColor, int brightColor,
                                     float lookX, float lookY, float openY,
                                     boolean blinking, boolean surprised, float elapsedSec, float dp) {
        float rx = r * 0.96f;
        float ry = r * 1.06f * openY;
        float pupilOffsetX = lookX * r * 0.16f;
        float pupilOffsetY = lookY * r * 0.14f;

        // 1. Soft outer neon bloom around eye
        fillPaint.setColor(accentColor);
        fillPaint.setAlpha(46);
        tempRect.set(cx - rx * 1.18f, cy - ry * 1.18f, cx + rx * 1.18f, cy + ry * 1.18f);
        canvas.drawOval(tempRect, fillPaint);

        // 2. Bright glowing outer rim
        fillPaint.setColor(brightColor);
        fillPaint.setAlpha(240);
        tempRect.set(cx - rx, cy - ry, cx + rx, cy + ry);
        canvas.drawOval(tempRect, fillPaint);

        if (openY < 0.25f) {
            // Closed blink line
            fillPaint.setAlpha(255);
            return;
        }

        // 3. Deep midnight iris/pupil body (gives rich anime eye depth!)
        fillPaint.setColor(Color.parseColor("#061322"));
        fillPaint.setAlpha(255);
        float innerRx = rx * 0.86f;
        float innerRy = ry * 0.88f;
        tempRect.set(cx - innerRx + pupilOffsetX * 0.25f, cy - innerRy + pupilOffsetY * 0.25f,
                cx + innerRx + pupilOffsetX * 0.25f, cy + innerRy + pupilOffsetY * 0.25f);
        canvas.drawOval(tempRect, fillPaint);

        // 4. Glowing lower aqua iris crescent (signature from concept image!)
        if (cachedIrisColor != accentColor || cachedIrisBright != brightColor || Math.abs(cachedEyeR - r) > 2f) {
            cachedIrisColor = accentColor;
            cachedIrisBright = brightColor;
            cachedEyeR = r;
        }
        irisGradPaint.setStyle(Paint.Style.FILL);
        irisGradPaint.setColor(accentColor);
        irisGradPaint.setAlpha(185);

        canvas.save();
        tempPath.reset();
        tempPath.addOval(tempRect, Path.Direction.CW);
        canvas.clipPath(tempPath);

        // Bright curved lower glow crescent
        tempRect2.set(cx - innerRx * 0.95f + pupilOffsetX * 0.35f,
                cy + innerRy * 0.08f + pupilOffsetY * 0.35f,
                cx + innerRx * 0.95f + pupilOffsetX * 0.35f,
                cy + innerRy * 1.45f + pupilOffsetY * 0.35f);
        canvas.drawOval(tempRect2, irisGradPaint);

        // Dark central pupil orb overlapping upper part of crescent
        fillPaint.setColor(Color.parseColor("#040D18"));
        float pupilScale = surprised ? 0.44f : 0.62f;
        tempRect2.set(cx - innerRx * pupilScale + pupilOffsetX * 0.55f,
                cy - innerRy * (pupilScale + 0.10f) + pupilOffsetY * 0.55f,
                cx + innerRx * pupilScale + pupilOffsetX * 0.55f,
                cy + innerRy * (pupilScale - 0.14f) + pupilOffsetY * 0.55f);
        canvas.drawOval(tempRect2, fillPaint);

        // Inner bright highlight arc at very bottom of iris
        strokePaint.setColor(brightColor);
        strokePaint.setAlpha(215);
        strokePaint.setStrokeWidth(Math.max(3f * dp, r * 0.08f));
        tempRect2.set(cx - innerRx * 0.72f + pupilOffsetX * 0.3f,
                cy - innerRy * 0.45f + pupilOffsetY * 0.3f,
                cx + innerRx * 0.72f + pupilOffsetX * 0.3f,
                cy + innerRy * 0.88f + pupilOffsetY * 0.3f);
        canvas.drawArc(tempRect2, 22f, 136f, false, strokePaint);

        // 5. Big glossy white specular highlight + secondary dot (top-left)
        sparklePaint.setAlpha(245);
        float hiCx = cx - innerRx * 0.34f + pupilOffsetX * 0.5f;
        float hiCy = cy - innerRy * 0.34f + pupilOffsetY * 0.5f;
        canvas.save();
        canvas.rotate(-22f, hiCx, hiCy);
        tempRect2.set(hiCx - r * 0.24f, hiCy - r * 0.17f, hiCx + r * 0.24f, hiCy + r * 0.17f);
        canvas.drawOval(tempRect2, sparklePaint);
        canvas.restore();

        sparklePaint.setAlpha(235);
        canvas.drawCircle(hiCx + r * 0.28f, hiCy + r * 0.18f, r * 0.09f, sparklePaint);

        // 6. Twin 4-point star twinkles inside lower iris
        float twinkle1 = 0.75f + 0.25f * (float) Math.sin(elapsedSec * 4.5f);
        float twinkle2 = 0.70f + 0.30f * (float) Math.cos(elapsedSec * 3.8f);
        drawFourPointStar(canvas, cx + innerRx * 0.42f + pupilOffsetX * 0.3f,
                cy + innerRy * 0.44f + pupilOffsetY * 0.3f, r * 0.17f * twinkle1);
        drawFourPointStar(canvas, cx - innerRx * 0.46f + pupilOffsetX * 0.3f,
                cy + innerRy * 0.48f + pupilOffsetY * 0.3f, r * 0.10f * twinkle2);

        canvas.restore();
        strokePaint.setAlpha(255);
        fillPaint.setAlpha(255);
    }

    private void drawFourPointStar(Canvas canvas, float cx, float cy, float size) {
        sparklePaint.setAlpha(240);
        tempPath.reset();
        tempPath.moveTo(cx, cy - size);
        tempPath.quadTo(cx, cy, cx + size, cy);
        tempPath.quadTo(cx, cy, cx, cy + size);
        tempPath.quadTo(cx, cy, cx - size, cy);
        tempPath.quadTo(cx, cy, cx, cy - size);
        tempPath.close();
        canvas.drawPath(tempPath, sparklePaint);
    }

    private void drawHappyCrescentEye(Canvas canvas, float cx, float cy, float r,
                                      int accentColor, int brightColor, float elapsedSec, float dp) {
        glowPaint.setColor(accentColor);
        glowPaint.setAlpha(65);
        glowPaint.setStrokeWidth(Math.max(12f * dp, r * 0.28f));
        tempRect.set(cx - r * 0.85f, cy - r * 0.35f, cx + r * 0.85f, cy + r * 0.85f);
        canvas.drawArc(tempRect, 195f, 150f, false, glowPaint);

        strokePaint.setColor(brightColor);
        strokePaint.setAlpha(255);
        strokePaint.setStrokeWidth(Math.max(7f * dp, r * 0.18f));
        canvas.drawArc(tempRect, 195f, 150f, false, strokePaint);

        float twinkle = 0.8f + 0.2f * (float) Math.sin(elapsedSec * 7f);
        drawFourPointStar(canvas, cx + r * 0.72f, cy - r * 0.45f, r * 0.20f * twinkle);
    }

    private void drawHeartAnimeEye(Canvas canvas, float cx, float cy, float r, int pinkColor, float dp) {
        fillPaint.setColor(pinkColor);
        fillPaint.setAlpha(55);
        canvas.drawCircle(cx, cy, r * 1.25f, fillPaint);

        fillPaint.setAlpha(255);
        tempPath.reset();
        tempPath.moveTo(cx, cy + r * 0.84f);
        tempPath.cubicTo(cx - r * 1.38f, cy - r * 0.05f, cx - r * 0.74f, cy - r * 1.06f, cx, cy - r * 0.35f);
        tempPath.cubicTo(cx + r * 0.74f, cy - r * 1.06f, cx + r * 1.38f, cy - r * 0.05f, cx, cy + r * 0.84f);
        tempPath.close();
        canvas.drawPath(tempPath, fillPaint);

        sparklePaint.setAlpha(220);
        canvas.drawCircle(cx - r * 0.36f, cy - r * 0.32f, r * 0.16f, sparklePaint);
        drawFourPointStar(canvas, cx + r * 0.35f, cy + r * 0.18f, r * 0.15f);
    }

    private void drawSleepyCurveEye(Canvas canvas, float cx, float cy, float r, int accentColor, float dp) {
        glowPaint.setColor(accentColor);
        glowPaint.setAlpha(45);
        glowPaint.setStrokeWidth(9f * dp);
        tempRect.set(cx - r * 0.80f, cy - r * 0.45f, cx + r * 0.80f, cy + r * 0.35f);
        canvas.drawArc(tempRect, 18f, 144f, false, glowPaint);

        strokePaint.setColor(accentColor);
        strokePaint.setAlpha(210);
        strokePaint.setStrokeWidth(Math.max(4.5f * dp, r * 0.12f));
        canvas.drawArc(tempRect, 18f, 144f, false, strokePaint);
        strokePaint.setAlpha(255);
    }

    private void drawNeonShades(Canvas canvas, float cx, float cy, float spacing, float r,
                                int brightColor, float elapsedSec, float dp) {
        float w = r * 2.15f;
        float h = r * 1.35f;
        float corner = h * 0.32f;

        tempRect.set(cx - spacing - w * 0.5f, cy - h * 0.5f, cx - spacing + w * 0.5f, cy + h * 0.5f);
        tempRect2.set(cx + spacing - w * 0.5f, cy - h * 0.5f, cx + spacing + w * 0.5f, cy + h * 0.5f);

        fillPaint.setColor(Color.parseColor("#0B1324"));
        fillPaint.setAlpha(245);
        canvas.drawRoundRect(tempRect, corner, corner, fillPaint);
        canvas.drawRoundRect(tempRect2, corner, corner, fillPaint);

        strokePaint.setColor(brightColor);
        strokePaint.setStrokeWidth(4.5f * dp);
        canvas.drawLine(tempRect.right - 2f * dp, cy - h * 0.15f,
                tempRect2.left + 2f * dp, cy - h * 0.15f, strokePaint);
        canvas.drawRoundRect(tempRect, corner, corner, strokePaint);
        canvas.drawRoundRect(tempRect2, corner, corner, strokePaint);

        float shine = ((elapsedSec * 0.65f) % 1.8f) - 0.4f;
        if (shine >= 0f && shine <= 1f) {
            strokePaint.setColor(Color.WHITE);
            strokePaint.setAlpha(115);
            float sx1 = tempRect.left + w * shine;
            float sx2 = tempRect2.left + w * shine;
            canvas.drawLine(sx1 - 10f * dp, tempRect.bottom - 8f * dp, sx1 + 10f * dp, tempRect.top + 8f * dp, strokePaint);
            canvas.drawLine(sx2 - 10f * dp, tempRect2.bottom - 8f * dp, sx2 + 10f * dp, tempRect2.top + 8f * dp, strokePaint);
            strokePaint.setAlpha(255);
        }
    }

    private void drawStudyGlasses(Canvas canvas, float lx, float rx, float y, float r, float dp) {
        strokePaint.setColor(Color.parseColor("#FBBF24"));
        strokePaint.setStrokeWidth(4f * dp);
        float gr = r * 1.12f;
        canvas.drawCircle(lx, y, gr, strokePaint);
        canvas.drawCircle(rx, y, gr, strokePaint);
        canvas.drawLine(lx + gr, y - 2f * dp, rx - gr, y - 2f * dp, strokePaint);
    }

    private void drawAngryBrows(Canvas canvas, float lx, float rx, float y, float r,
                                int bgColor, int brightColor, float dp) {
        strokePaint.setColor(bgColor);
        strokePaint.setStrokeWidth(14f * dp);
        canvas.drawLine(lx - r, y - r * 0.82f, lx + r, y - r * 0.25f, strokePaint);
        canvas.drawLine(rx - r, y - r * 0.25f, rx + r, y - r * 0.82f, strokePaint);

        strokePaint.setColor(brightColor);
        strokePaint.setStrokeWidth(5f * dp);
        canvas.drawLine(lx - r * 0.85f, y - r * 0.72f, lx + r * 0.85f, y - r * 0.18f, strokePaint);
        canvas.drawLine(rx - r * 0.85f, y - r * 0.18f, rx + r * 0.85f, y - r * 0.72f, strokePaint);
    }

    private void drawSoftCheekBlush(Canvas canvas, float cx, float cy, float radius,
                                    int blushColor, float intensity, float dp) {
        if (cachedBlushColor != blushColor || Math.abs(cachedBlushRadius - radius) > 2f
                || leftBlushShader == null) {
            cachedBlushColor = blushColor;
            cachedBlushRadius = radius;
            int centerCol = Color.argb(135, Color.red(blushColor), Color.green(blushColor), Color.blue(blushColor));
            int edgeCol = Color.argb(0, Color.red(blushColor), Color.green(blushColor), Color.blue(blushColor));
            leftBlushShader = new RadialGradient(0f, 0f, radius, centerCol, edgeCol, Shader.TileMode.CLAMP);
            rightBlushShader = leftBlushShader;
        }

        canvas.save();
        canvas.translate(cx, cy);
        canvas.scale(1.25f, 0.78f);
        radialBlushPaint.setShader(leftBlushShader);
        radialBlushPaint.setAlpha(Math.round(255 * intensity));
        canvas.drawCircle(0f, 0f, radius, radialBlushPaint);
        canvas.restore();

        // 3 cute anime diagonal blush strokes ('///')
        strokePaint.setColor(blushColor);
        strokePaint.setAlpha(Math.round(205 * intensity));
        strokePaint.setStrokeWidth(Math.max(2.5f * dp, radius * 0.09f));
        float step = radius * 0.28f;
        float h = radius * 0.22f;
        for (int i = -1; i <= 1; i++) {
            float sx = cx + i * step;
            canvas.drawLine(sx - h * 0.45f, cy + h * 0.55f, sx + h * 0.45f, cy - h * 0.55f, strokePaint);
        }
        strokePaint.setAlpha(255);
    }

    private void drawCuteMouth(Canvas canvas, float cx, float cy, float w,
                               BuddyMood mood, int accentColor, int brightColor,
                               int blushColor, float elapsedSec, float dp) {
        glowPaint.setColor(accentColor);
        glowPaint.setAlpha(65);
        glowPaint.setStrokeWidth(Math.max(8f * dp, w * 0.22f));

        strokePaint.setColor(brightColor);
        strokePaint.setAlpha(255);
        strokePaint.setStrokeWidth(Math.max(4f * dp, w * 0.11f));

        switch (mood) {
            case GIGGLE:
            case CELEBRATE:
                fillPaint.setColor(blushColor);
                fillPaint.setAlpha(225);
                tempRect.set(cx - w * 0.55f, cy - w * 0.22f, cx + w * 0.55f, cy + w * 0.55f);
                canvas.drawArc(tempRect, 0f, 180f, true, fillPaint);
                canvas.drawArc(tempRect, 0f, 180f, false, strokePaint);
                break;

            case SILLY:
                // ':3' smile + adorable pink wagging blep tongue
                drawCatWSmile(canvas, cx, cy, w);
                float wag = (float) Math.sin(elapsedSec * 11f) * 3f * dp;
                fillPaint.setColor(blushColor);
                fillPaint.setAlpha(235);
                tempRect.set(cx - w * 0.22f + wag, cy + w * 0.08f, cx + w * 0.22f + wag, cy + w * 0.58f);
                canvas.drawRoundRect(tempRect, w * 0.22f, w * 0.22f, fillPaint);
                break;

            case ANNOYED:
                canvas.drawLine(cx - w * 0.36f, cy + w * 0.08f, cx + w * 0.36f, cy - w * 0.04f, strokePaint);
                break;

            case SAD:
                tempRect.set(cx - w * 0.40f, cy + w * 0.05f, cx + w * 0.40f, cy + w * 0.55f);
                canvas.drawArc(tempRect, 200f, 140f, false, strokePaint);
                break;

            case SURPRISED:
            case SLEEPY:
                float mr = mood == BuddyMood.SURPRISED ? w * 0.22f
                        : w * (0.14f + 0.04f * (float) Math.sin(elapsedSec * 2.2f));
                canvas.drawCircle(cx, cy + w * 0.12f, mr, glowPaint);
                canvas.drawCircle(cx, cy + w * 0.12f, mr, strokePaint);
                break;

            case CONFUSED:
                tempPath.reset();
                tempPath.moveTo(cx - w * 0.35f, cy + w * 0.10f);
                tempPath.quadTo(cx - w * 0.12f, cy - w * 0.10f, cx, cy + w * 0.10f);
                tempPath.quadTo(cx + w * 0.12f, cy + w * 0.30f, cx + w * 0.35f, cy + w * 0.10f);
                canvas.drawPath(tempPath, strokePaint);
                break;

            case FOCUSED:
                canvas.drawLine(cx - w * 0.25f, cy + w * 0.10f, cx + w * 0.25f, cy + w * 0.10f, strokePaint);
                break;

            default:
                drawCatWSmile(canvas, cx, cy, w);
                break;
        }
    }

    private void drawCatWSmile(Canvas canvas, float cx, float cy, float w) {
        tempRect.set(cx - w * 0.52f, cy - w * 0.22f, cx, cy + w * 0.26f);
        canvas.drawArc(tempRect, 12f, 158f, false, glowPaint);
        canvas.drawArc(tempRect, 12f, 158f, false, strokePaint);

        tempRect.set(cx, cy - w * 0.22f, cx + w * 0.52f, cy + w * 0.26f);
        canvas.drawArc(tempRect, 10f, 158f, false, glowPaint);
        canvas.drawArc(tempRect, 10f, 158f, false, strokePaint);
    }

    private void drawFloatingMusicNotes(Canvas canvas, float cx, float topY, float base,
                                        int color, float elapsedSec, float dp) {
        sparklePaint.setColor(color);
        sparklePaint.setTextAlign(Paint.Align.CENTER);
        sparklePaint.setTextSize(17f * dp);
        for (int i = 0; i < 2; i++) {
            float cycle = (elapsedSec * 0.45f + i * 0.5f) % 1.0f;
            float nx = cx + (i == 0 ? -base * 0.42f : base * 0.42f) + (float) Math.sin(cycle * 6f) * 8f * dp;
            float ny = topY - cycle * 32f * dp;
            sparklePaint.setAlpha(Math.max(0, (int) (Math.sin(cycle * Math.PI) * 220)));
            canvas.drawText(i == 0 ? "♪" : "♫", nx, ny, sparklePaint);
        }
        sparklePaint.setColor(Color.WHITE);
    }
}
