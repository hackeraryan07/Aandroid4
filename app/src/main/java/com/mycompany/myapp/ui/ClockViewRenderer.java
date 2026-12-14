package com.mycompany.myapp.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import com.mycompany.myapp.buddy.BuddyTheme;

/**
 * Renders an aesthetic, StandBy-inspired landscape Split-Flap (Flip Clock) + Bento desk view,
 * featuring matte charcoal split-flap tiles with mechanical flip animation, crisp off-white
 * typography, minimal date/weather/focus bento pills, and a soft companion stage glow.
 */
public class ClockViewRenderer {

    private final Paint backdropWashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardTopPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardBottomPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cardRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint seamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hingePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint digitPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelLeftPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelRightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bentoBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bentoBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stageGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF hourRect = new RectF();
    private final RectF minRect = new RectF();
    private final RectF leftPillRect = new RectF();
    private final RectF rightPillRect = new RectF();
    private final RectF tempRect = new RectF();
    private final RectF flipClockBounds = new RectF();
    private final Paint.FontMetrics fm = new Paint.FontMetrics();
    private final Path clipPath = new Path();

    private float cachedCardTop = -1f;
    private float cachedCardBottom = -1f;

    // Mechanical split-flap flip animation state
    private String lastMinStr = "";
    private String prevMinStr = "";
    private float minFlipProgress = 1f;

    private String lastHourStr = "";
    private String prevHourStr = "";
    private float hourFlipProgress = 1f;

    public ClockViewRenderer() {
        backdropWashPaint.setStyle(Paint.Style.FILL);
        cardShadowPaint.setStyle(Paint.Style.FILL);
        cardShadowPaint.setColor(Color.argb(95, 0, 0, 0));

        cardTopPaint.setStyle(Paint.Style.FILL);
        cardBottomPaint.setStyle(Paint.Style.FILL);

        cardRimPaint.setStyle(Paint.Style.STROKE);
        seamPaint.setStyle(Paint.Style.STROKE);
        hingePaint.setStyle(Paint.Style.FILL);
        hingePaint.setColor(Color.parseColor("#323642"));

        digitPaint.setColor(Color.parseColor("#F1F5F9"));
        digitPaint.setTextAlign(Paint.Align.CENTER);
        digitPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        labelLeftPaint.setTextAlign(Paint.Align.LEFT);
        labelLeftPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        labelRightPaint.setTextAlign(Paint.Align.RIGHT);
        labelRightPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        bentoBgPaint.setStyle(Paint.Style.FILL);
        bentoBorderPaint.setStyle(Paint.Style.STROKE);

        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setStrokeJoin(Paint.Join.ROUND);

        stageGlowPaint.setStyle(Paint.Style.FILL);
    }

    public void step(float dt, String hourStr, String minStr) {
        if (!hourStr.isEmpty() && !hourStr.equals(lastHourStr)) {
            if (!lastHourStr.isEmpty()) {
                prevHourStr = lastHourStr;
                hourFlipProgress = 0f;
            } else {
                prevHourStr = hourStr;
            }
            lastHourStr = hourStr;
        }
        if (!minStr.isEmpty() && !minStr.equals(lastMinStr)) {
            if (!lastMinStr.isEmpty()) {
                prevMinStr = lastMinStr;
                minFlipProgress = 0f;
            } else {
                prevMinStr = minStr;
            }
            lastMinStr = minStr;
        }

        if (hourFlipProgress < 1f) {
            hourFlipProgress = Math.min(1f, hourFlipProgress + dt * 2.5f);
        }
        if (minFlipProgress < 1f) {
            minFlipProgress = Math.min(1f, minFlipProgress + dt * 2.5f);
        }
    }

    public void triggerManualFlip() {
        if (!lastMinStr.isEmpty()) {
            prevMinStr = lastMinStr;
            minFlipProgress = 0f;
        }
    }

    public boolean hitTestClockCards(float x, float y) {
        return flipClockBounds.contains(x, y);
    }

    public void drawStageSpotlight(Canvas canvas, BuddyTheme theme, float buddyCx, float buddyCy,
                                   float buddyScale, float ease) {
        if (ease <= 0.02f) return;
        float glowR = buddyScale * 0.85f;
        int col = theme.primaryColor;
        stageGlowPaint.setShader(new RadialGradient(
                buddyCx, buddyCy + buddyScale * 0.08f, glowR,
                Color.argb(Math.round(52f * ease), Color.red(col), Color.green(col), Color.blue(col)),
                Color.argb(0, Color.red(col), Color.green(col), Color.blue(col)),
                Shader.TileMode.CLAMP
        ));
        canvas.drawCircle(buddyCx, buddyCy + buddyScale * 0.08f, glowR, stageGlowPaint);
        stageGlowPaint.setShader(null);
    }

    public void draw(Canvas canvas, BuddyTheme theme, int w, int h, float dp, float ease,
                     float elapsedSec, String hourStr, String minStr, String secStr,
                     String amPmStr, String dateUpperStr, String weatherSummary,
                     boolean weatherRainy, boolean weatherCold, int batteryPercent,
                     boolean isCharging, boolean focusRunning, int todayFocusMinutes,
                     String ambientLabel) {
        if (ease <= 0.01f) return;

        int masterAlpha = Math.max(0, Math.min(255, Math.round(255f * ease)));
        float slideX = -(1f - ease) * w * 0.12f;

        // 60/40 Landscape Desk Grid
        float colLeft = w * 0.06f;
        float colRight = w * 0.585f;
        float colW = colRight - colLeft;
        float cardGap = Math.max(10f * dp, colW * 0.042f);
        float cardW = (colW - cardGap) * 0.5f;
        float cardH = Math.min(h * 0.48f, cardW * 0.96f);

        float headerH = 18f * dp;
        float headerGap = 10f * dp;
        float bentoGap = 13f * dp;
        float bentoH = Math.max(30f * dp, Math.min(38f * dp, h * 0.095f));
        float totalH = headerH + headerGap + cardH + bentoGap + bentoH;

        float stackTop = Math.max(54f * dp, h * 0.525f - totalH * 0.5f);
        float cardsTop = stackTop + headerH + headerGap;
        float cardsBot = cardsTop + cardH;
        float bentoTop = cardsBot + bentoGap;

        hourRect.set(colLeft, cardsTop, colLeft + cardW, cardsBot);
        minRect.set(hourRect.right + cardGap, cardsTop, colRight, cardsBot);
        leftPillRect.set(colLeft, bentoTop, colLeft + cardW, bentoTop + bentoH);
        rightPillRect.set(leftPillRect.right + cardGap, bentoTop, colRight, bentoTop + bentoH);
        flipClockBounds.set(colLeft, cardsTop, colRight, cardsBot);

        if (Math.abs(cachedCardTop - cardsTop) > 1f || Math.abs(cachedCardBottom - cardsBot) > 1f) {
            cachedCardTop = cardsTop;
            cachedCardBottom = cardsBot;
            float midY = (cardsTop + cardsBot) * 0.5f;
            cardTopPaint.setShader(new LinearGradient(
                    0, cardsTop, 0, midY,
                    Color.parseColor("#262933"),
                    Color.parseColor("#1B1D24"),
                    Shader.TileMode.CLAMP
            ));
            cardBottomPaint.setShader(new LinearGradient(
                    0, midY, 0, cardsBot,
                    Color.parseColor("#16181E"),
                    Color.parseColor("#111217"),
                    Shader.TileMode.CLAMP
            ));
        }

        canvas.save();
        canvas.translate(slideX, 0f);

        // 1. Minimalist spaced header line above the Split-Flap cards
        labelLeftPaint.setColor(Color.parseColor("#CBD5E1"));
        labelLeftPaint.setAlpha(Math.round(215f * ease));
        labelLeftPaint.setTextSize(Math.min(13.5f * dp, colW * 0.045f));
        canvas.drawText(dateUpperStr, colLeft + 2f * dp, stackTop + 13f * dp, labelLeftPaint);

        // Subtle live status on right header (battery or "CHARGING")
        float pulse = 0.65f + 0.35f * (float) Math.sin(elapsedSec * 3.0f);
        hingePaint.setColor(theme.primaryColor);
        hingePaint.setAlpha(Math.round(220f * ease * pulse));
        String rightTag = isCharging ? ("CHARGING  " + batteryPercent + "%") : ("BAT  " + batteryPercent + "%");
        labelRightPaint.setColor(Color.parseColor("#94A3B8"));
        labelRightPaint.setAlpha(Math.round(195f * ease));
        labelRightPaint.setTextSize(10.5f * dp);
        float tagW = labelRightPaint.measureText(rightTag);
        canvas.drawText(rightTag, colRight - 2f * dp, stackTop + 12.5f * dp, labelRightPaint);
        canvas.drawCircle(colRight - tagW - 10f * dp, stackTop + 8.5f * dp, 2.6f * dp, hingePaint);
        hingePaint.setColor(Color.parseColor("#323642"));
        hingePaint.setAlpha(255);

        // 2. Hour & Minute Split-Flap Tiles
        drawSplitFlapTile(canvas, hourRect, prevHourStr, hourStr, hourFlipProgress,
                amPmStr, null, theme, dp, ease, masterAlpha);
        drawSplitFlapTile(canvas, minRect, prevMinStr, minStr, minFlipProgress,
                null, secStr, theme, dp, ease, masterAlpha);

        // 3. Bento Bottom Pills (Weather + Focus/Seconds Bar)
        drawWeatherBentoPill(canvas, leftPillRect, theme, dp, ease,
                weatherSummary, weatherRainy, weatherCold);
        drawStatusBentoPill(canvas, rightPillRect, theme, dp, ease,
                focusRunning, todayFocusMinutes, ambientLabel);

        canvas.restore();
    }

    private void drawSplitFlapTile(Canvas canvas, RectF rect, String oldText, String newText,
                                   float flipProgress, String topLeftTag, String topRightTag,
                                   BuddyTheme theme, float dp, float ease, int masterAlpha) {
        float w = rect.width();
        float h = rect.height();
        float radius = Math.min(w, h) * 0.14f;
        float midY = rect.centerY();

        // Soft drop shadow
        cardShadowPaint.setAlpha(Math.round(95f * ease));
        tempRect.set(rect.left + 2f * dp, rect.top + 5f * dp, rect.right + 2f * dp, rect.bottom + 7f * dp);
        canvas.drawRoundRect(tempRect, radius, radius, cardShadowPaint);

        // Auto-fit digit size symmetrically
        float digitSize = Math.min(h * 0.72f, w * 0.62f);
        digitPaint.setTextSize(digitSize);
        float sampleW = digitPaint.measureText("00");
        if (sampleW > w * 0.80f && sampleW > 1f) {
            digitSize *= (w * 0.80f) / sampleW;
            digitPaint.setTextSize(digitSize);
        }
        digitPaint.getFontMetrics(fm);
        float textBaseline = midY - (fm.ascent + fm.descent) * 0.5f;

        String activeText = (newText == null || newText.isEmpty()) ? "00" : newText;
        String previousText = (oldText == null || oldText.isEmpty()) ? activeText : oldText;

        // Top half background (new digit waiting beneath folding flap)
        canvas.save();
        clipPath.reset();
        clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW);
        canvas.clipPath(clipPath);

        canvas.save();
        canvas.clipRect(rect.left, rect.top, rect.right, midY);
        cardTopPaint.setAlpha(Math.round(244f * ease));
        canvas.drawRect(rect.left, rect.top, rect.right, midY, cardTopPaint);
        digitPaint.setAlpha(masterAlpha);
        canvas.drawText(activeText, rect.centerX(), textBaseline, digitPaint);
        canvas.restore();

        // Bottom half background (shows old digit during first half of flip, new digit after)
        canvas.save();
        canvas.clipRect(rect.left, midY, rect.right, rect.bottom);
        cardBottomPaint.setAlpha(Math.round(244f * ease));
        canvas.drawRect(rect.left, midY, rect.right, rect.bottom, cardBottomPaint);
        digitPaint.setAlpha(masterAlpha);
        canvas.drawText(flipProgress < 0.5f ? previousText : activeText, rect.centerX(), textBaseline, digitPaint);
        canvas.restore();

        // Mechanical folding flap animation
        if (flipProgress < 1f) {
            if (flipProgress < 0.5f) {
                float foldScaleY = (float) Math.cos(flipProgress * Math.PI);
                if (foldScaleY > 0.04f) {
                    canvas.save();
                    canvas.clipRect(rect.left, rect.top, rect.right, midY);
                    canvas.scale(1f, foldScaleY, rect.centerX(), midY);
                    cardTopPaint.setAlpha(Math.round(244f * ease));
                    canvas.drawRect(rect.left, rect.top, rect.right, midY, cardTopPaint);
                    digitPaint.setAlpha(masterAlpha);
                    canvas.drawText(previousText, rect.centerX(), textBaseline, digitPaint);
                    canvas.restore();
                }
            } else {
                float unfoldScaleY = (float) Math.sin((flipProgress - 0.5f) * Math.PI);
                if (unfoldScaleY > 0.04f) {
                    canvas.save();
                    canvas.clipRect(rect.left, midY, rect.right, rect.bottom);
                    canvas.scale(1f, unfoldScaleY, rect.centerX(), midY);
                    cardBottomPaint.setAlpha(Math.round(244f * ease));
                    canvas.drawRect(rect.left, midY, rect.right, rect.bottom, cardBottomPaint);
                    digitPaint.setAlpha(masterAlpha);
                    canvas.drawText(activeText, rect.centerX(), textBaseline, digitPaint);
                    canvas.restore();
                }
            }
        }

        // Micro corner labels (AM/PM on Hour card, ticking seconds on Minute card)
        if (topLeftTag != null && !topLeftTag.isEmpty()) {
            labelLeftPaint.setColor(theme.primaryColor);
            labelLeftPaint.setAlpha(Math.round(230f * ease));
            labelLeftPaint.setTextSize(Math.max(9.5f * dp, h * 0.095f));
            canvas.drawText(topLeftTag, rect.left + 10f * dp, rect.top + 16f * dp, labelLeftPaint);
        }
        if (topRightTag != null && !topRightTag.isEmpty()) {
            labelRightPaint.setColor(Color.parseColor("#94A3B8"));
            labelRightPaint.setAlpha(Math.round(225f * ease));
            labelRightPaint.setTextSize(Math.max(10.5f * dp, h * 0.11f));
            canvas.drawText(topRightTag, rect.right - 10f * dp, rect.bottom - 10f * dp, labelRightPaint);
        }

        // Split-flap mechanical horizontal seam + tiny side hinges
        seamPaint.setColor(Color.argb(Math.round(215f * ease), 7, 8, 12));
        seamPaint.setStrokeWidth(Math.max(1.6f * dp, h * 0.016f));
        canvas.drawLine(rect.left, midY, rect.right, midY, seamPaint);

        seamPaint.setColor(Color.argb(Math.round(30f * ease), 255, 255, 255));
        seamPaint.setStrokeWidth(1f * dp);
        canvas.drawLine(rect.left, midY + 1.5f * dp, rect.right, midY + 1.5f * dp, seamPaint);

        hingePaint.setAlpha(Math.round(210f * ease));
        float hw = 3.2f * dp;
        float hh = Math.max(7f * dp, h * 0.09f);
        canvas.drawRect(rect.left, midY - hh * 0.5f, rect.left + hw, midY + hh * 0.5f, hingePaint);
        canvas.drawRect(rect.right - hw, midY - hh * 0.5f, rect.right, midY + hh * 0.5f, hingePaint);

        canvas.restore(); // end round-rect clip

        // Subtle glass top border rim
        cardRimPaint.setColor(Color.argb(Math.round(38f * ease), 255, 255, 255));
        cardRimPaint.setStrokeWidth(1.1f * dp);
        canvas.drawRoundRect(rect, radius, radius, cardRimPaint);
    }

    private void drawWeatherBentoPill(Canvas canvas, RectF rect, BuddyTheme theme, float dp, float ease,
                                      String weatherSummary, boolean rainy, boolean cold) {
        float rad = rect.height() * 0.38f;
        bentoBgPaint.setColor(Color.argb(Math.round(190f * ease), 20, 23, 31));
        canvas.drawRoundRect(rect, rad, rad, bentoBgPaint);

        bentoBorderPaint.setColor(Color.argb(Math.round(34f * ease), 255, 255, 255));
        bentoBorderPaint.setStrokeWidth(1.0f * dp);
        canvas.drawRoundRect(rect, rad, rad, bentoBorderPaint);

        // Minimalist vector weather icon
        float iconCx = rect.left + 16f * dp;
        float iconCy = rect.centerY();
        iconPaint.setColor(rainy ? Color.parseColor("#60A5FA")
                : (cold ? Color.parseColor("#93C5FD") : theme.primaryColor));
        iconPaint.setAlpha(Math.round(230f * ease));
        iconPaint.setStrokeWidth(1.6f * dp);
        if (rainy) {
            tempRect.set(iconCx - 5f * dp, iconCy - 4f * dp, iconCx + 5f * dp, iconCy + 2f * dp);
            canvas.drawRoundRect(tempRect, 3f * dp, 3f * dp, iconPaint);
            canvas.drawLine(iconCx - 2.5f * dp, iconCy + 4f * dp, iconCx - 3.5f * dp, iconCy + 7f * dp, iconPaint);
            canvas.drawLine(iconCx + 2.5f * dp, iconCy + 4f * dp, iconCx + 1.5f * dp, iconCy + 7f * dp, iconPaint);
        } else {
            canvas.drawCircle(iconCx, iconCy, 4.0f * dp, iconPaint);
            for (int i = 0; i < 4; i++) {
                double ang = Math.toRadians(i * 45);
                float dx = (float) Math.cos(ang) * 6.5f * dp;
                float dy = (float) Math.sin(ang) * 6.5f * dp;
                canvas.drawLine(iconCx - dx, iconCy - dy, iconCx + dx, iconCy + dy, iconPaint);
            }
        }

        String text = (weatherSummary != null && !weatherSummary.isEmpty()) ? weatherSummary : "Desk Ready";
        labelLeftPaint.setColor(Color.parseColor("#E2E8F0"));
        labelLeftPaint.setAlpha(Math.round(220f * ease));
        float textSize = 11.0f * dp;
        labelLeftPaint.setTextSize(textSize);
        float maxTextW = rect.width() - 36f * dp;
        float tw = labelLeftPaint.measureText(text);
        if (tw > maxTextW && tw > 1f) {
            labelLeftPaint.setTextSize(textSize * Math.max(0.75f, maxTextW / tw));
        }
        labelLeftPaint.getFontMetrics(fm);
        float ty = rect.centerY() - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(text, rect.left + 29f * dp, ty, labelLeftPaint);
    }

    private void drawStatusBentoPill(Canvas canvas, RectF rect, BuddyTheme theme, float dp, float ease,
                                     boolean focusRunning, int todayFocusMinutes, String ambientLabel) {
        float rad = rect.height() * 0.38f;
        bentoBgPaint.setColor(Color.argb(Math.round(190f * ease), 20, 23, 31));
        canvas.drawRoundRect(rect, rad, rad, bentoBgPaint);

        bentoBorderPaint.setColor(Color.argb(Math.round(34f * ease), 255, 255, 255));
        bentoBorderPaint.setStrokeWidth(1.0f * dp);
        canvas.drawRoundRect(rect, rad, rad, bentoBorderPaint);

        // Smooth 60 FPS sweep minute progress bar subtly embedded along bottom of pill
        float secFrac = (System.currentTimeMillis() % 60_000L) / 60_000f;
        float barPad = 10f * dp;
        float barLeft = rect.left + barPad;
        float barRight = rect.right - barPad;
        float barY = rect.bottom - 5.5f * dp;
        bentoBgPaint.setColor(theme.primaryColor);
        bentoBgPaint.setAlpha(Math.round(215f * ease));
        tempRect.set(barLeft, barY, barLeft + Math.max(4f * dp, (barRight - barLeft) * secFrac), barY + 2.2f * dp);
        canvas.drawRoundRect(tempRect, 1.1f * dp, 1.1f * dp, bentoBgPaint);

        String label;
        if (focusRunning) {
            label = "Focusing Now";
        } else if (todayFocusMinutes > 0) {
            label = "Focus " + todayFocusMinutes + "m";
        } else if (ambientLabel != null && !ambientLabel.isEmpty() && !"Off".equalsIgnoreCase(ambientLabel)) {
            label = "Audio: " + ambientLabel;
        } else {
            label = "Tap Clock to Flip";
        }

        labelLeftPaint.setColor(Color.parseColor("#CBD5E1"));
        labelLeftPaint.setAlpha(Math.round(215f * ease));
        labelLeftPaint.setTextSize(10.5f * dp);
        labelLeftPaint.getFontMetrics(fm);
        float ty = (rect.top + rect.bottom - 4f * dp) * 0.5f - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(label, rect.left + 12f * dp, ty, labelLeftPaint);
    }
}
