package com.mycompany.myapp.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.mycompany.myapp.buddy.BuddyMood;
import com.mycompany.myapp.buddy.BuddyTheme;

/**
 * 60 FPS Java port of Bloub (jeremy-prt/bloub, MIT License):
 * 3D sphere-tangent eye projection, 64-sample morphing blob silhouettes,
 * and depth-sorted 3D rainbow orbital ribbons.
 */
public class BloubRenderer {

    private static final float TAU = (float) (Math.PI * 2.0);
    private static final int SAMPLES = 64;
    private static final int ARC_SEGMENTS = 18;

    private static final float[] PROFILE_EGG = {
            0.8369f,0.8424f,0.8497f,0.8585f,0.8674f,0.8775f,0.8878f,0.8983f,0.9089f,0.9185f,
            0.9288f,0.9374f,0.9445f,0.9504f,0.9543f,0.9559f,0.9555f,0.9519f,0.9466f,0.9389f,
            0.9302f,0.9193f,0.9085f,0.8969f,0.8852f,0.8734f,0.8625f,0.8513f,0.8411f,0.8325f,
            0.8243f,0.8179f,0.8137f,0.8112f,0.8102f,0.8128f,0.8178f,0.8262f,0.8374f,0.8518f,
            0.8702f,0.8922f,0.9169f,0.9446f,0.9741f,1.0023f,1.0267f,1.0433f,1.0481f,1.0393f,
            1.0216f,0.9970f,0.9697f,0.9418f,0.9169f,0.8949f,0.8760f,0.8604f,0.8490f,0.8394f,
            0.8337f,0.8314f,0.8305f,0.8326f
    };

    private static final float[] PROFILE_HEXAGON = {
            0.9210f,0.9282f,0.9441f,0.9706f,0.9984f,1.0059f,0.9896f,0.9562f,0.9290f,0.9124f,
            0.9047f,0.9058f,0.9157f,0.9349f,0.9642f,0.9873f,0.9882f,0.9665f,0.9336f,0.9105f,
            0.8968f,0.8918f,0.8955f,0.9080f,0.9293f,0.9611f,0.9820f,0.9812f,0.9590f,0.9282f,
            0.9089f,0.8978f,0.8964f,0.9026f,0.9189f,0.9439f,0.9778f,0.9990f,0.9964f,0.9713f,
            0.9439f,0.9274f,0.9196f,0.9206f,0.9308f,0.9502f,0.9799f,1.0121f,1.0226f,1.0071f,
            0.9752f,0.9510f,0.9366f,0.9316f,0.9351f,0.9485f,0.9711f,1.0026f,1.0213f,1.0155f,
            0.9863f,0.9547f,0.9347f,0.9232f
    };

    private static final float[] PROFILE_TRIANGLE = {
            0.7819f,0.8211f,0.8747f,0.9440f,1.0223f,1.0960f,1.1401f,1.1340f,1.0808f,1.0047f,
            0.9265f,0.8603f,0.8104f,0.7730f,0.7450f,0.7273f,0.7151f,0.7118f,0.7148f,0.7245f,
            0.7427f,0.7680f,0.8037f,0.8518f,0.9148f,0.9876f,1.0583f,1.1073f,1.1109f,1.0667f,
            0.9940f,0.9164f,0.8482f,0.7948f,0.7555f,0.7261f,0.7056f,0.6925f,0.6859f,0.6869f,
            0.6938f,0.7084f,0.7305f,0.7615f,0.8040f,0.8595f,0.9311f,1.0092f,1.0791f,1.1171f,
            1.1054f,1.0501f,0.9779f,0.9050f,0.8450f,0.7990f,0.7656f,0.7413f,0.7258f,0.7160f,
            0.7146f,0.7204f,0.7330f,0.7528f
    };

    // {a, k, tilt, speed, phase, sweep, hue, hueSpan, width}
    private static final float[][] RINGS = {
            {1.374f, 0.275f, 0.112f, 2.2f, 3.52f, 0.72f, 4.5f, 63f, 0.052f},
            {1.348f, 0.317f, 1.009f, 2.1f, 6.15f, 0.65f, 81.6f, 66f, 0.058f},
            {1.396f, 0.407f, 1.104f, 2.3f, 1.06f, 0.80f, 149.8f, 61f, 0.056f},
            {1.385f, 0.396f, 1.996f, 1.9f, 1.12f, 0.67f, 185.8f, 108f, 0.052f},
            {1.375f, 0.413f, 2.554f, 2.0f, 5.34f, 0.80f, 269.8f, 73f, 0.052f},
            {1.304f, 0.360f, 3.016f, 2.0f, 2.67f, 0.67f, 327.1f, 87f, 0.055f}
    };

    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint auraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ribbonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path bodyPath = new Path();
    private final Path heartPath = new Path();
    private final RectF eyeRect = new RectF();
    private final float[] hsvTmp = {0f, 0.85f, 1.0f};

    // Smoothed 3D head gaze
    private float curYaw = 14f;
    private float curPitch = 10f;
    private float curRoll = -8f;
    private float curBodyScale = 1f;
    private float curEggWeight = 0f;
    private float curHexWeight = 0f;
    private float curTriWeight = 0f;
    private float curRibbonAlpha = 0f;

    public BloubRenderer() {
        bodyPaint.setStyle(Paint.Style.FILL);
        bodyPaint.setColor(Color.parseColor("#0E1525"));

        rimPaint.setStyle(Paint.Style.STROKE);
        auraPaint.setStyle(Paint.Style.FILL);

        eyePaint.setStyle(Paint.Style.FILL);
        eyePaint.setStrokeCap(Paint.Cap.ROUND);

        ribbonPaint.setStyle(Paint.Style.STROKE);
        ribbonPaint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void draw(Canvas canvas, BuddyMood mood, BuddyTheme theme,
                     float cx, float cy, float sizePx,
                     float lookX, float lookY, boolean blinking, float blinkProgress,
                     float elapsedSec, float dt) {
        float targetYaw = lookX * 34f;
        float targetPitch = lookY * 22f;
        float targetRoll = -lookX * 12f;
        float targetScale = 1f;
        float targetEgg = 0f;
        float targetHex = 0f;
        float targetTri = 0f;
        float targetRibbon = 0f;

        switch (mood) {
            case HAPPY:
                targetEgg = 1f;
                targetRibbon = 0.65f;
                break;
            case GIGGLE:
                targetHex = 1f;
                targetRibbon = 1f;
                break;
            case CELEBRATE:
                targetTri = 1f;
                targetRibbon = 1f;
                break;
            case CHARGING:
                targetEgg = 0.5f;
                targetRibbon = 0.85f;
                break;
            case SLEEPY:
                targetScale = 0.56f;
                targetYaw = 0f;
                targetPitch = 16f;
                targetRoll = 0f;
                break;
            case CURIOUS:
                targetRoll = lookX >= 0 ? 15f : -15f;
                break;
            case CONFUSED:
                targetHex = 0.45f;
                targetRoll = (float) Math.sin(elapsedSec * 4f) * 16f;
                break;
            case SURPRISED:
                targetScale = 1.08f;
                targetYaw = 0f;
                targetPitch = 0f;
                targetRoll = 0f;
                break;
            default:
                break;
        }

        float rate = Math.min(1f, dt * 8.5f);
        curYaw += (targetYaw - curYaw) * rate;
        curPitch += (targetPitch - curPitch) * rate;
        curRoll += (targetRoll - curRoll) * rate;
        curBodyScale += (targetScale - curBodyScale) * rate;
        curEggWeight += (targetEgg - curEggWeight) * rate;
        curHexWeight += (targetHex - curHexWeight) * rate;
        curTriWeight += (targetTri - curTriWeight) * rate;
        curRibbonAlpha += (targetRibbon - curRibbonAlpha) * Math.min(1f, dt * 4.5f);

        float bobY = (float) Math.sin(elapsedSec * 2.4f) * (sizePx * 0.02f);
        if (mood == BuddyMood.GIGGLE || mood == BuddyMood.CELEBRATE) {
            bobY += (float) Math.abs(Math.sin(elapsedSec * 10f)) * (-sizePx * 0.04f);
        }
        float drawCy = cy + bobY;
        float radius = sizePx * 0.36f * curBodyScale;

        int accentColor = (mood == BuddyMood.LOVE) ? theme.blushColor : theme.primaryColor;

        // Soft glowing aura behind Bloub
        auraPaint.setColor(accentColor);
        auraPaint.setAlpha(42);
        canvas.drawCircle(cx, drawCy, radius * 1.24f, auraPaint);

        // Back half of 3D rainbow orbit ribbons (z < 0)
        if (curRibbonAlpha > 0.03f) {
            drawOrbitRibbons(canvas, cx, drawCy, radius, elapsedSec, curRibbonAlpha, false);
        }

        // Morphing dark body + glowing theme rim
        buildBodyPath(cx, drawCy, radius);
        bodyPaint.setColor(Color.parseColor("#0D1526"));
        canvas.drawPath(bodyPath, bodyPaint);

        rimPaint.setColor(accentColor);
        rimPaint.setAlpha(205);
        rimPaint.setStrokeWidth(Math.max(3f, sizePx * 0.014f));
        canvas.drawPath(bodyPath, rimPaint);

        // Special Bloub state visuals or 3D sphere-projected eyes
        if (mood == BuddyMood.SURPRISED) {
            drawExclamation(canvas, cx, drawCy, radius, theme.brightColor);
        } else if (mood == BuddyMood.SLEEPY) {
            drawSleepyDots(canvas, cx, drawCy, radius, elapsedSec, theme.brightColor);
        } else {
            draw3DEyes(canvas, mood, theme, cx, drawCy, radius, blinking, blinkProgress, elapsedSec);
        }

        // Front half of 3D rainbow orbit ribbons (z >= 0)
        if (curRibbonAlpha > 0.03f) {
            drawOrbitRibbons(canvas, cx, drawCy, radius, elapsedSec, curRibbonAlpha, true);
        }
    }

    private void buildBodyPath(float cx, float cy, float baseR) {
        bodyPath.reset();
        float totalMorph = curEggWeight + curHexWeight + curTriWeight;
        float circleWeight = Math.max(0f, 1f - totalMorph);

        for (int i = 0; i < SAMPLES; i++) {
            float rScale = circleWeight
                    + curEggWeight * PROFILE_EGG[i]
                    + curHexWeight * PROFILE_HEXAGON[i]
                    + curTriWeight * PROFILE_TRIANGLE[i];
            if (totalMorph > 1f) {
                rScale /= totalMorph;
            }
            float angle = (i / (float) SAMPLES) * TAU;
            float px = cx + (float) Math.cos(angle) * baseR * rScale;
            float py = cy + (float) Math.sin(angle) * baseR * rScale;
            if (i == 0) {
                bodyPath.moveTo(px, py);
            } else {
                bodyPath.lineTo(px, py);
            }
        }
        bodyPath.close();
    }

    private void draw3DEyes(Canvas canvas, BuddyMood mood, BuddyTheme theme,
                            float cx, float cy, float radius,
                            boolean blinking, float blinkProgress, float elapsedSec) {
        double yaw = Math.toRadians(curYaw);
        double pitch = Math.toRadians(curPitch);
        double roll = Math.toRadians(curRoll);

        // 3D orthonormal head basis vectors
        float fx = 0f, fy = 0f, fz = 1f;
        float rx = 1f, ry = 0f, rz = 0f;
        float dx = 0f, dy = 1f, dz = 0f;

        // Spin yaw (f, right)
        float cyaw = (float) Math.cos(yaw), syaw = (float) Math.sin(yaw);
        float nfx = fx * cyaw + rx * syaw, nfy = fy * cyaw + ry * syaw, nfz = fz * cyaw + rz * syaw;
        float nrx = rx * cyaw - fx * syaw, nry = ry * cyaw - fy * syaw, nrz = rz * cyaw - fz * syaw;
        fx = nfx; fy = nfy; fz = nfz; rx = nrx; ry = nry; rz = nrz;

        // Spin pitch (down, f)
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float ndx = dx * cp + fx * sp, ndy = dy * cp + fy * sp, ndz = dz * cp + fz * sp;
        nfx = fx * cp - dx * sp; nfy = fy * cp - dy * sp; nfz = fz * cp - dz * sp;
        dx = ndx; dy = ndy; dz = ndz; fx = nfx; fy = nfy; fz = nfz;

        // Spin roll (right, down)
        float cr = (float) Math.cos(roll), sr = (float) Math.sin(roll);
        nrx = rx * cr + dx * sr; nry = ry * cr + dy * sr; nrz = rz * cr + dz * sr;
        ndx = dx * cr - rx * sr; ndy = dy * cr - ry * sr; ndz = dz * cr - rz * sr;
        rx = nrx; ry = nry; rz = nrz; dx = ndx; dy = ndy; dz = ndz;

        float eyeRadiusBase = radius * 0.84f;
        double splitRad = Math.toRadians(17.5);
        float cSplit = (float) Math.cos(splitRad);
        float sSplit = (float) Math.sin(splitRad);

        float eyeW = radius * 0.21f;
        float eyeH = radius * 0.44f;

        for (int side = -1; side <= 1; side += 2) {
            float s = side * sSplit;
            float ex = fx * cSplit + rx * s;
            float ey = fy * cSplit + ry * s;
            float ez = fz * cSplit + rz * s;
            if (ez < 0.05f) continue;

            float erx = rx * cSplit - fx * s;
            float ery = ry * cSplit - fy * s;

            float screenX = cx + ex * eyeRadiusBase;
            float screenY = cy + ey * eyeRadiusBase;

            float curEyeW = eyeW;
            float curEyeH = eyeH;
            if (blinking) {
                curEyeH *= Math.max(0.14f, Math.abs(1f - blinkProgress));
            }
            if (mood == BuddyMood.WINK && side == -1) {
                curEyeH = eyeW * 0.55f;
                curEyeW = eyeW * 1.35f;
            } else if ((mood == BuddyMood.CONFUSED || mood == BuddyMood.CURIOUS) && side == 1) {
                curEyeW *= 1.35f;
                curEyeH *= 1.12f;
            } else if (mood == BuddyMood.ANNOYED) {
                curEyeH *= 0.52f;
            }

            // Use local sphere-tangent rotation angle for authentic leaning eyes
            float tiltDeg = (float) Math.toDegrees(Math.atan2(ery, erx));

            canvas.save();
            canvas.translate(screenX, screenY);
            canvas.rotate(tiltDeg);

            if (mood == BuddyMood.LOVE) {
                eyePaint.setColor(theme.blushColor);
                float hr = curEyeW * 0.95f * (1f + 0.08f * (float) Math.sin(elapsedSec * 8f));
                heartPath.reset();
                heartPath.moveTo(0f, hr * 0.85f);
                heartPath.cubicTo(-hr * 1.35f, -hr * 0.05f, -hr * 0.72f, -hr * 1.05f, 0f, -hr * 0.35f);
                heartPath.cubicTo(hr * 0.72f, -hr * 1.05f, hr * 1.35f, -hr * 0.05f, 0f, hr * 0.85f);
                heartPath.close();
                canvas.drawPath(heartPath, eyePaint);
            } else if (mood == BuddyMood.COOL) {
                eyePaint.setColor(Color.parseColor("#22D3EE"));
                eyeRect.set(-curEyeW * 1.05f, -curEyeH * 0.45f, curEyeW * 1.05f, curEyeH * 0.45f);
                canvas.drawRoundRect(eyeRect, curEyeW * 0.4f, curEyeW * 0.4f, eyePaint);
            } else {
                eyePaint.setColor(mood == BuddyMood.CHARGING
                        ? Color.parseColor("#34D399")
                        : theme.brightColor);
                eyeRect.set(-curEyeW * 0.5f, -curEyeH * 0.5f, curEyeW * 0.5f, curEyeH * 0.5f);
                canvas.drawRoundRect(eyeRect, curEyeW * 0.48f, curEyeW * 0.48f, eyePaint);
            }
            canvas.restore();
        }
    }

    private void drawExclamation(Canvas canvas, float cx, float cy, float radius, int color) {
        eyePaint.setColor(color);
        float w = radius * 0.16f;
        eyeRect.set(cx - w, cy - radius * 0.46f, cx + w, cy + radius * 0.12f);
        canvas.drawRoundRect(eyeRect, w, w, eyePaint);
        canvas.drawCircle(cx, cy + radius * 0.36f, w, eyePaint);
    }

    private void drawSleepyDots(Canvas canvas, float cx, float cy, float radius, float t, int color) {
        eyePaint.setColor(color);
        for (int i = -1; i <= 1; i++) {
            float pulse = 0.65f + 0.35f * (float) Math.sin(t * 2.6f - i * 0.9f);
            eyePaint.setAlpha((int) (150 + 95 * pulse));
            canvas.drawCircle(cx + i * radius * 0.36f, cy, radius * 0.11f * pulse, eyePaint);
        }
        eyePaint.setAlpha(255);
    }

    private void drawOrbitRibbons(Canvas canvas, float cx, float cy, float radius,
                                  float t, float opacity, boolean frontHalf) {
        for (float[] seed : RINGS) {
            float a = seed[0];
            float k = seed[1];
            float tilt = seed[2];
            float speed = seed[3];
            float phase = seed[4];
            float sweep = seed[5];
            float hue = seed[6];
            float hueSpan = seed[7];
            float width = seed[8];

            float spin = phase + t * speed * TAU;
            float cu = (float) Math.cos(tilt);
            float su = (float) Math.sin(tilt);
            float kz = (float) Math.sqrt(Math.max(0f, 1f - k * k));
            float span = sweep * TAU;

            ribbonPaint.setStrokeWidth(Math.max(2.5f, width * radius));

            float prevX = 0f, prevY = 0f, prevZ = 0f;
            for (int i = 0; i <= ARC_SEGMENTS; i++) {
                float u = i / (float) ARC_SEGMENTS;
                float th = spin + u * span;
                float c = (float) Math.cos(th);
                float s = (float) Math.sin(th);

                float x = (c * cu - k * s * su) * radius * a;
                float y = (c * su + k * s * cu) * radius * a;
                float z = kz * s * radius * a;

                if (i > 0) {
                    boolean isFront = ((prevZ + z) * 0.5f) >= 0f;
                    if (isFront == frontHalf) {
                        hsvTmp[0] = (hue + u * hueSpan + t * 40f) % 360f;
                        int col = Color.HSVToColor((int) (opacity * 235), hsvTmp);
                        ribbonPaint.setColor(col);
                        canvas.drawLine(cx + prevX, cy + prevY, cx + x, cy + y, ribbonPaint);
                    }
                }
                prevX = x;
                prevY = y;
                prevZ = z;
            }
        }
    }
}
