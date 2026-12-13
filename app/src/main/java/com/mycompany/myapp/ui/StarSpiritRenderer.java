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
 * Custom 60 FPS renderer for Option 4 — Star Spirit ("Mochi Boo"),
 * built directly from the generated midnight star-spirit concept artwork:
 * crescent moon, floating pastel lavender-white spirit with gentle waving arms
 * and flowing hem, glossy starry button eyes, pink cheeks, and sweet smile.
 */
public class StarSpiritRenderer {

    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint moonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint auraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint starPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blushPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path bodyPath = new Path();
    private final Path moonPath = new Path();
    private final Path starPath = new Path();
    private final Path heartPath = new Path();
    private final RectF tempRect = new RectF();
    private final RectF tempRect2 = new RectF();

    private float cachedBodyCy = -1f;
    private float cachedBodyR = -1f;
    private int cachedTopColor = 0;

    private float springSquash = 0f;
    private float springVel = 0f;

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
    }

    public void triggerBounce(float strength) {
        springVel += strength;
    }

    public void stepSpring(float dt) {
        float stiffness = 135f;
        float damping = 11f;
        float accel = -stiffness * springSquash - damping * springVel;
        springVel += accel * dt;
        springSquash += springVel * dt;
    }

    public void drawNightBackdrop(Canvas canvas, int w, int h, float elapsedSec, float dp) {
        // Subtle midnight-indigo sky glow
        skyPaint.setColor(Color.parseColor("#060818"));
        canvas.drawRect(0, 0, w, h, skyPaint);

        // Crescent moon in upper-left sky (positioned cleanly below clock area)
        float moonCx = w * 0.14f;
        float moonCy = h * 0.28f;
        float moonR = Math.min(w, h) * 0.068f;
        float pulse = 0.85f + 0.15f * (float) Math.sin(elapsedSec * 1.4f);

        moonPaint.setColor(Color.parseColor("#FDE6C4"));
        moonPaint.setAlpha(Math.round(36 * pulse));
        canvas.drawCircle(moonCx, moonCy, moonR * 1.9f, moonPaint);

        moonPaint.setAlpha(Math.round(235 * pulse));
        moonPath.reset();
        moonPath.addCircle(moonCx, moonCy, moonR, Path.Direction.CW);
        Path cutPath = new Path();
        cutPath.addCircle(moonCx + moonR * 0.48f, moonCy - moonR * 0.22f, moonR * 0.86f, Path.Direction.CW);
        moonPath.op(cutPath, Path.Op.DIFFERENCE);
        canvas.drawPath(moonPath, moonPaint);
        moonPaint.setAlpha(255);
    }

    public void draw(Canvas canvas, BuddyMood mood, BuddyTheme theme,
                     float cx, float cy, float base,
                     float lookX, float lookY, boolean blinking, float blinkProgress,
                     float elapsedSec, boolean musicPlaying, float dp) {
        float scaleX = 1f - springSquash * 0.12f;
        float scaleY = 1f + springSquash * 0.12f;

        float floatY = (float) Math.sin(elapsedSec * 2.1f) * (base * 0.032f);
        float swayDeg = (float) Math.sin(elapsedSec * 1.4f) * 2.2f;
        if (musicPlaying && mood != BuddyMood.SLEEPY) {
            swayDeg = (float) Math.sin(elapsedSec * 3.4f) * 5.0f;
            floatY += (float) Math.abs(Math.sin(elapsedSec * 3.4f)) * (-base * 0.035f);
        }
        if (mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE) {
            floatY += (float) Math.abs(Math.sin(elapsedSec * 11f)) * (-base * 0.055f);
        }

        float drawCy = cy + floatY;
        float r = base * 0.27f;

        canvas.save();
        canvas.translate(cx, drawCy);
        canvas.rotate(swayDeg);
        canvas.scale(scaleX, scaleY);
        canvas.translate(-cx, -drawCy);

        // 1. Soft pastel halo behind Mochi Boo
        int auraCol = (mood == BuddyMood.LOVE) ? Color.parseColor("#F472B6")
                : (mood == BuddyMood.CHARGING ? Color.parseColor("#6EE7B7") : Color.parseColor("#C4B5FD"));
        auraPaint.setShader(new RadialGradient(
                cx, drawCy, r * 1.75f,
                Color.argb(88, Color.red(auraCol), Color.green(auraCol), Color.blue(auraCol)),
                Color.argb(0, Color.red(auraCol), Color.green(auraCol), Color.blue(auraCol)),
                Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(cx, drawCy, r * 1.75f, auraPaint);
        auraPaint.setShader(null);

        // 2. Ghost body silhouette with stubby arms & flowing wavy bottom
        float armLift = 0f;
        if (mood == BuddyMood.HAPPY || mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE) {
            armLift = -r * 0.26f;
        } else if (mood == BuddyMood.SURPRISED) {
            armLift = -r * 0.18f;
        } else if (mood == BuddyMood.SAD || mood == BuddyMood.SLEEPY) {
            armLift = r * 0.14f;
        } else {
            armLift = (float) Math.sin(elapsedSec * 2.1f + 0.6f) * (r * 0.07f);
        }

        buildSpiritBody(cx, drawCy, r, armLift, elapsedSec);

        int topCol = Color.parseColor("#FFFFFF");
        int botCol = (mood == BuddyMood.LOVE) ? Color.parseColor("#FBCFE8")
                : (mood == BuddyMood.CHARGING ? Color.parseColor("#D1FAE5") : Color.parseColor("#DDD6FE"));
        if (Math.abs(cachedBodyCy - drawCy) > 1f || Math.abs(cachedBodyR - r) > 1f || cachedTopColor != botCol) {
            cachedBodyCy = drawCy;
            cachedBodyR = r;
            cachedTopColor = botCol;
            bodyPaint.setShader(new LinearGradient(
                    cx - r * 0.4f, drawCy - r,
                    cx + r * 0.5f, drawCy + r * 1.15f,
                    topCol, botCol, Shader.TileMode.CLAMP
            ));
        }
        canvas.drawPath(bodyPath, bodyPaint);

        // Glossy top-left highlight crescent on forehead
        highlightPaint.setAlpha(155);
        canvas.save();
        canvas.rotate(-28f, cx - r * 0.34f, drawCy - r * 0.52f);
        tempRect.set(cx - r * 0.54f, drawCy - r * 0.65f, cx - r * 0.14f, drawCy - r * 0.42f);
        canvas.drawOval(tempRect, highlightPaint);
        canvas.restore();

        // 3. Cute facial features slightly shifted with gaze
        float gazeX = lookX * (r * 0.14f);
        float gazeY = lookY * (r * 0.10f);
        float faceCx = cx + gazeX;
        float eyeY = drawCy - r * 0.04f + gazeY;
        float eyeSpacing = r * 0.46f;
        float eyeR = r * 0.21f;

        // Soft pink oval cheeks
        blushPaint.setColor(Color.parseColor("#FDA4AF"));
        blushPaint.setAlpha(mood == BuddyMood.LOVE ? 225 : 175);
        tempRect.set(faceCx - eyeSpacing - eyeR * 0.95f, eyeY + eyeR * 0.92f,
                faceCx - eyeSpacing + eyeR * 0.35f, eyeY + eyeR * 1.52f);
        canvas.drawOval(tempRect, blushPaint);
        tempRect.set(faceCx + eyeSpacing - eyeR * 0.35f, eyeY + eyeR * 0.92f,
                faceCx + eyeSpacing + eyeR * 0.95f, eyeY + eyeR * 1.52f);
        canvas.drawOval(tempRect, blushPaint);

        // Starry button eyes
        drawSpiritEyes(canvas, mood, faceCx, eyeY, eyeSpacing, eyeR, lookX, lookY,
                blinking, blinkProgress, elapsedSec, dp);

        // Sweet tiny mouth
        drawSpiritMouth(canvas, mood, faceCx, eyeY + eyeR * 1.12f, eyeR * 0.72f, elapsedSec, dp);

        // Floating companion stars around Mochi Boo
        drawOrbitStars(canvas, cx, drawCy, r, elapsedSec, dp);

        canvas.restore();
    }

    private void buildSpiritBody(float cx, float cy, float r, float armLift, float t) {
        bodyPath.reset();
        float headTopY = cy - r * 1.02f;
        float shoulderY = cy - r * 0.08f;
        float armTipY = cy + r * 0.36f + armLift;
        float armOutX = r * 1.24f;
        float skirtY = cy + r * 0.96f;
        float wave = (float) Math.sin(t * 2.8f) * (r * 0.055f);

        // Start at top-center of head
        bodyPath.moveTo(cx, headTopY);
        // Right head dome to right shoulder
        bodyPath.cubicTo(cx + r * 0.72f, headTopY,
                cx + r * 0.86f, cy - r * 0.52f,
                cx + r * 0.88f, shoulderY);
        // Right stubby arm out & back in
        bodyPath.cubicTo(cx + r * 1.08f, shoulderY + r * 0.14f,
                cx + armOutX, armTipY - r * 0.05f,
                cx + armOutX * 0.96f, armTipY + r * 0.08f);
        bodyPath.cubicTo(cx + r * 1.06f, armTipY + r * 0.24f,
                cx + r * 0.88f, cy + r * 0.42f,
                cx + r * 0.88f, cy + r * 0.56f);
        // Right side down to wavy skirt corner
        bodyPath.cubicTo(cx + r * 0.90f, cy + r * 0.78f,
                cx + r * 0.98f, skirtY + wave,
                cx + r * 0.68f, skirtY + r * 0.08f + wave);
        // Flowing 3-lobe ghostly bottom hem (right -> middle -> left)
        bodyPath.cubicTo(cx + r * 0.46f, skirtY + r * 0.16f + wave,
                cx + r * 0.34f, skirtY - r * 0.08f - wave * 0.6f,
                cx + r * 0.18f, skirtY + r * 0.05f);
        bodyPath.cubicTo(cx, skirtY + r * 0.18f - wave,
                cx - r * 0.22f, skirtY + r * 0.14f,
                cx - r * 0.38f, skirtY + wave * 0.7f);
        bodyPath.cubicTo(cx - r * 0.58f, skirtY - r * 0.08f,
                cx - r * 0.86f, skirtY + r * 0.08f - wave,
                cx - r * 0.88f, cy + r * 0.56f);
        // Left stubby arm
        bodyPath.cubicTo(cx - r * 0.88f, cy + r * 0.42f,
                cx - r * 1.06f, armTipY + r * 0.24f,
                cx - armOutX * 0.96f, armTipY + r * 0.08f);
        bodyPath.cubicTo(cx - armOutX, armTipY - r * 0.05f,
                cx - r * 1.08f, shoulderY + r * 0.14f,
                cx - r * 0.88f, shoulderY);
        // Left head dome back to top-center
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

            case WINK:
                strokePaint.setColor(Color.parseColor("#1E1B4B"));
                strokePaint.setStrokeWidth(Math.max(4f * dp, eyeR * 0.26f));
                tempRect.set(lx - eyeR * 0.85f, eyeY - eyeR * 0.35f, lx + eyeR * 0.85f, eyeY + eyeR * 0.65f);
                canvas.drawArc(tempRect, 195f, 150f, false, strokePaint);
                drawStarButtonEye(canvas, rx, eyeY, eyeR, lookX, lookY, 1f, elapsedSec);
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
                drawStarButtonEye(canvas, lx, eyeY, eyeR * 0.92f, lookX, lookY, 0.90f, elapsedSec);
                drawStarButtonEye(canvas, rx, eyeY, eyeR * 0.92f, lookX, lookY, 0.90f, elapsedSec);
                strokePaint.setColor(Color.parseColor("#D97706"));
                strokePaint.setStrokeWidth(3.5f * dp);
                float gr = eyeR * 1.24f;
                canvas.drawCircle(lx, eyeY, gr, strokePaint);
                canvas.drawCircle(rx, eyeY, gr, strokePaint);
                canvas.drawLine(lx + gr, eyeY, rx - gr, eyeY, strokePaint);
                break;

            case ANNOYED:
                drawStarButtonEye(canvas, lx, eyeY, eyeR, lookX, lookY, 0.70f, elapsedSec);
                drawStarButtonEye(canvas, rx, eyeY, eyeR, lookX, lookY, 0.70f, elapsedSec);
                strokePaint.setColor(Color.parseColor("#1E1B4B"));
                strokePaint.setStrokeWidth(4f * dp);
                canvas.drawLine(lx - eyeR * 0.9f, eyeY - eyeR * 0.95f, lx + eyeR * 0.8f, eyeY - eyeR * 0.45f, strokePaint);
                canvas.drawLine(rx - eyeR * 0.8f, eyeY - eyeR * 0.45f, rx + eyeR * 0.9f, eyeY - eyeR * 0.95f, strokePaint);
                break;

            case SURPRISED:
                drawStarButtonEye(canvas, lx, eyeY, eyeR * 1.15f, lookX, lookY, 1f, elapsedSec);
                drawStarButtonEye(canvas, rx, eyeY, eyeR * 1.15f, lookX, lookY, 1f, elapsedSec);
                break;

            case CONFUSED:
                drawStarButtonEye(canvas, lx, eyeY, eyeR * 1.10f, lookX, lookY, 1f, elapsedSec);
                drawStarButtonEye(canvas, rx, eyeY, eyeR * 0.82f, lookX, lookY, 0.88f, elapsedSec);
                break;

            default:
                float open = blinking ? Math.max(0.08f, Math.abs(1f - blinkProgress)) : 1f;
                drawStarButtonEye(canvas, lx, eyeY, eyeR, lookX, lookY, open, elapsedSec);
                drawStarButtonEye(canvas, rx, eyeY, eyeR, lookX, lookY, open, elapsedSec);
                break;
        }
    }

    private void drawStarButtonEye(Canvas canvas, float cx, float cy, float r,
                                   float lookX, float lookY, float openY, float t) {
        float rx = r;
        float ry = r * openY;

        eyePaint.setColor(Color.parseColor("#1E1B4B"));
        tempRect.set(cx - rx, cy - ry, cx + rx, cy + ry);
        canvas.drawOval(tempRect, eyePaint);

        if (openY < 0.3f) return;

        // Soft purple iris tint inside lower half
        eyePaint.setColor(Color.parseColor("#4338CA"));
        eyePaint.setAlpha(115);
        tempRect.set(cx - rx * 0.78f + lookX * r * 0.14f, cy - ry * 0.25f + lookY * r * 0.12f,
                cx + rx * 0.78f + lookX * r * 0.14f, cy + ry * 0.85f + lookY * r * 0.12f);
        canvas.drawOval(tempRect, eyePaint);
        eyePaint.setAlpha(255);

        // Signature 4-point star sparkle + smaller twinkle inside button eye
        float sx = cx - rx * 0.24f + lookX * r * 0.18f;
        float sy = cy - ry * 0.26f + lookY * r * 0.15f;
        float pulse = 0.88f + 0.12f * (float) Math.sin(t * 4.5f);
        drawFourPointStar(canvas, sx, sy, r * 0.34f * pulse, 250);
        drawFourPointStar(canvas, cx + rx * 0.32f + lookX * r * 0.12f,
                cy + ry * 0.30f + lookY * r * 0.10f, r * 0.18f, 225);
    }

    private void drawSpiritMouth(Canvas canvas, BuddyMood mood, float cx, float cy,
                                 float w, float t, float dp) {
        strokePaint.setColor(Color.parseColor("#312E81"));
        strokePaint.setStrokeWidth(Math.max(3.5f * dp, w * 0.18f));

        switch (mood) {
            case GIGGLE:
            case CELEBRATE:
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
                float mr = mood == BuddyMood.SURPRISED ? w * 0.30f
                        : w * (0.18f + 0.05f * (float) Math.sin(t * 2.2f));
                canvas.drawCircle(cx, cy + w * 0.15f, mr, strokePaint);
                break;

            case ANNOYED:
            case SAD:
                tempRect.set(cx - w * 0.55f, cy + w * 0.08f, cx + w * 0.55f, cy + w * 0.68f);
                canvas.drawArc(tempRect, 200f, 140f, false, strokePaint);
                break;

            default:
                tempRect.set(cx - w * 0.65f, cy - w * 0.35f, cx + w * 0.65f, cy + w * 0.36f);
                canvas.drawArc(tempRect, 18f, 144f, false, strokePaint);
                break;
        }
    }

    private void drawOrbitStars(Canvas canvas, float cx, float cy, float r, float t, float dp) {
        float s1x = cx + r * 1.18f;
        float s1y = cy - r * 0.62f + (float) Math.sin(t * 2.4f) * 6f * dp;
        drawFourPointStar(canvas, s1x, s1y, 7.5f * dp, 210);

        float s2x = cx - r * 1.25f;
        float s2y = cy + r * 0.10f + (float) Math.cos(t * 2.0f) * 5f * dp;
        drawFourPointStar(canvas, s2x, s2y, 5.5f * dp, 175);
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
