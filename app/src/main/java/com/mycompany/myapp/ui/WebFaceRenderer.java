package com.mycompany.myapp.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.Movie;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;

import com.airbnb.lottie.LottieComposition;
import com.airbnb.lottie.LottieCompositionFactory;
import com.airbnb.lottie.LottieDrawable;
import com.airbnb.lottie.LottieResult;
import com.mycompany.myapp.buddy.BuddyMood;
import com.mycompany.myapp.buddy.BuddyTheme;
import com.mycompany.myapp.buddy.FacePack;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Unified renderer for all downloadable/animated face packs:
 * - Google Noto Kawaii & Cat Lottie vectors
 * - Otto Robot 21 GIFs
 * - Dasai Mochi 10 GIFs
 * - Bloub 3D sphere-projected blob
 */
public class WebFaceRenderer {

    private static final int BUFFER_W = 360;
    private static final int BUFFER_H = 240;

    private final Context appContext;
    private final BloubRenderer bloubRenderer = new BloubRenderer();
    private final Map<String, LottieComposition> lottieCache = new HashMap<>();
    private final Map<String, Movie> movieCache = new HashMap<>();
    private final LottieDrawable lottieDrawable = new LottieDrawable();

    private final Bitmap gifBufferBitmap;
    private final Canvas gifBufferCanvas;
    private final Paint gifPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF dstRect = new RectF();

    private String lastLottieAsset = "";
    private int lastTintColor = 0;

    public WebFaceRenderer(Context context) {
        this.appContext = context.getApplicationContext();
        this.gifBufferBitmap = Bitmap.createBitmap(BUFFER_W, BUFFER_H, Bitmap.Config.ARGB_8888);
        this.gifBufferCanvas = new Canvas(gifBufferBitmap);
        this.gifPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
    }

    public boolean drawFacePack(Canvas canvas, FacePack pack, BuddyMood mood, BuddyTheme theme,
                                float centerX, float centerY, float sizePx,
                                float lookX, float lookY, boolean blinking, float blinkProgress,
                                float elapsedSec, float dt, long moodTimeMs) {
        if (pack == FacePack.BLOUB) {
            bloubRenderer.draw(canvas, mood, theme, centerX, centerY, sizePx,
                    lookX, lookY, blinking, blinkProgress, elapsedSec, dt);
            return true;
        }
        if (pack == FacePack.KAWAII_EMOJI || pack == FacePack.CUTE_CAT) {
            String asset = (pack == FacePack.CUTE_CAT) ? mapCatLottie(mood) : mapKawaiiLottie(mood);
            return drawLottieFace(canvas, asset, centerX, centerY, sizePx * 0.82f, moodTimeMs);
        }
        if (pack == FacePack.OTTO_BOT) {
            return drawGif(canvas, mapOttoAsset(mood), centerX, centerY,
                    sizePx * 0.92f, sizePx * 0.92f, theme.primaryColor, moodTimeMs);
        }
        if (pack == FacePack.DASAI_MOCHI) {
            return drawGif(canvas, mapMochiAsset(mood), centerX, centerY,
                    sizePx * 1.48f, sizePx * 0.94f, Color.WHITE, moodTimeMs);
        }
        return false;
    }

    private boolean drawLottieFace(Canvas canvas, String assetPath,
                                   float centerX, float centerY, float sizePx, long timeMs) {
        LottieComposition comp = getOrLoadLottie(assetPath);
        if (comp == null) {
            return false;
        }
        if (!assetPath.equals(lastLottieAsset)) {
            lastLottieAsset = assetPath;
            lottieDrawable.setComposition(comp);
            lottieDrawable.setRepeatCount(LottieDrawable.INFINITE);
        }

        int intrinsicW = comp.getBounds().width();
        int intrinsicH = comp.getBounds().height();
        if (intrinsicW <= 0 || intrinsicH <= 0) {
            return false;
        }
        lottieDrawable.setBounds(0, 0, intrinsicW, intrinsicH);

        float durationMs = comp.getDuration();
        if (durationMs > 0f) {
            float progress = (timeMs % (long) durationMs) / durationMs;
            lottieDrawable.setProgress(progress);
        }

        float scale = sizePx / Math.max(intrinsicW, intrinsicH);
        canvas.save();
        canvas.translate(centerX - (intrinsicW * scale) * 0.5f, centerY - (intrinsicH * scale) * 0.5f);
        canvas.scale(scale, scale);
        lottieDrawable.draw(canvas);
        canvas.restore();
        return true;
    }

    private boolean drawGif(Canvas canvas, String assetPath,
                            float centerX, float centerY, float drawW, float drawH,
                            int tintColor, long timeMs) {
        Movie movie = getOrLoadMovie(assetPath);
        if (movie == null) {
            return false;
        }
        int dur = movie.duration();
        if (dur <= 0) {
            dur = 2500;
        }
        movie.setTime((int) (timeMs % dur));

        gifBufferCanvas.drawColor(Color.BLACK);
        int mw = Math.max(1, movie.width());
        int mh = Math.max(1, movie.height());
        float sx = BUFFER_W / (float) mw;
        float sy = BUFFER_H / (float) mh;
        float s = Math.min(sx, sy);
        float ox = (BUFFER_W - mw * s) * 0.5f;
        float oy = (BUFFER_H - mh * s) * 0.5f;

        gifBufferCanvas.save();
        gifBufferCanvas.translate(ox, oy);
        gifBufferCanvas.scale(s, s);
        movie.draw(gifBufferCanvas, 0f, 0f);
        gifBufferCanvas.restore();

        if (tintColor == Color.WHITE) {
            if (lastTintColor != Color.WHITE) {
                lastTintColor = Color.WHITE;
                gifPaint.setColorFilter(null);
            }
        } else if (tintColor != lastTintColor) {
            lastTintColor = tintColor;
            gifPaint.setColorFilter(new LightingColorFilter(tintColor, 0));
        }

        dstRect.set(centerX - drawW * 0.5f, centerY - drawH * 0.5f,
                centerX + drawW * 0.5f, centerY + drawH * 0.5f);
        canvas.drawBitmap(gifBufferBitmap, null, dstRect, gifPaint);
        return true;
    }

    private LottieComposition getOrLoadLottie(String assetPath) {
        LottieComposition cached = lottieCache.get(assetPath);
        if (cached != null) {
            return cached;
        }
        try {
            LottieResult<LottieComposition> res = LottieCompositionFactory.fromAssetSync(appContext, assetPath);
            LottieComposition comp = res.getValue();
            if (comp != null) {
                lottieCache.put(assetPath, comp);
            }
            return comp;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Movie getOrLoadMovie(String assetPath) {
        Movie cached = movieCache.get(assetPath);
        if (cached != null) {
            return cached;
        }
        try (InputStream is = appContext.getAssets().open(assetPath)) {
            @SuppressWarnings("deprecation")
            Movie movie = Movie.decodeStream(is);
            if (movie != null) {
                movieCache.put(assetPath, movie);
            }
            return movie;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String mapKawaiiLottie(BuddyMood mood) {
        switch (mood) {
            case LOVE:
                return "faces/noto/1f970.json";
            case HAPPY:
                return "faces/noto/1f929.json";
            case GIGGLE:
            case CELEBRATE:
                return "faces/noto/1f973.json";
            case SILLY:
                return "faces/noto/1f92a.json";
            case WINK:
                return "faces/noto/1f609.json";
            case COOL:
                return "faces/noto/1f60e.json";
            case SLEEPY:
                return "faces/noto/1f634.json";
            case CURIOUS:
                return "faces/noto/1f97a.json";
            case CONFUSED:
                return "faces/noto/1f914.json";
            case SURPRISED:
                return "faces/noto/1f632.json";
            case ANNOYED:
                return "faces/noto/1f621.json";
            case SAD:
                return "faces/noto/1f62d.json";
            case FOCUSED:
                return "faces/noto/1f913.json";
            case CHARGING:
                return "faces/noto/1f916.json";
            case NEUTRAL:
            default:
                return "faces/noto/1f60a.json";
        }
    }

    private static String mapCatLottie(BuddyMood mood) {
        switch (mood) {
            case LOVE:
                return "faces/noto/1f63b.json";
            case HAPPY:
                return "faces/noto/1f638.json";
            case GIGGLE:
            case CELEBRATE:
                return "faces/noto/1f639.json";
            case WINK:
            case SILLY:
                return "faces/noto/1f63d.json";
            case COOL:
            case FOCUSED:
                return "faces/noto/1f63c.json";
            case SLEEPY:
                return "faces/noto/1f634.json";
            case ANNOYED:
                return "faces/noto/1f63e.json";
            case SAD:
                return "faces/noto/1f63f.json";
            case SURPRISED:
            case CONFUSED:
                return "faces/noto/1f640.json";
            case CHARGING:
                return "faces/noto/1f638.json";
            case CURIOUS:
            case NEUTRAL:
            default:
                return "faces/noto/1f63a.json";
        }
    }

    private static String mapOttoAsset(BuddyMood mood) {
        switch (mood) {
            case LOVE:
                return "faces/otto/loving.gif";
            case HAPPY:
                return "faces/otto/happy.gif";
            case GIGGLE:
            case CELEBRATE:
                return "faces/otto/laughing.gif";
            case SILLY:
                return "faces/otto/silly.gif";
            case WINK:
                return "faces/otto/winking.gif";
            case COOL:
                return "faces/otto/cool.gif";
            case SLEEPY:
                return "faces/otto/sleepy.gif";
            case CURIOUS:
                return "faces/otto/relaxed.gif";
            case CONFUSED:
                return "faces/otto/confused.gif";
            case SURPRISED:
                return "faces/otto/surprised.gif";
            case ANNOYED:
                return "faces/otto/angry.gif";
            case SAD:
                return "faces/otto/sad.gif";
            case FOCUSED:
                return "faces/otto/thinking.gif";
            case CHARGING:
                return "faces/otto/confident.gif";
            case NEUTRAL:
            default:
                return "faces/otto/neutral.gif";
        }
    }

    private static String mapMochiAsset(BuddyMood mood) {
        switch (mood) {
            case LOVE:
                return "faces/mochi/love.gif";
            case GIGGLE:
            case CELEBRATE:
                return "faces/mochi/laugh.gif";
            case HAPPY:
                return "faces/mochi/happy.gif";
            case SILLY:
            case WINK:
                return "faces/mochi/excited_2.gif";
            case COOL:
            case CHARGING:
                return "faces/mochi/music.gif";
            case SLEEPY:
                return "faces/mochi/sleepy.gif";
            case ANNOYED:
            case SAD:
                return "faces/mochi/angry.gif";
            case CONFUSED:
            case SURPRISED:
                return "faces/mochi/confused_2.gif";
            case FOCUSED:
                return "faces/mochi/proud.gif";
            case CURIOUS:
            case NEUTRAL:
            default:
                return "faces/mochi/relaxed.gif";
        }
    }

    public void release() {
        gifBufferBitmap.recycle();
        lottieCache.clear();
        movieCache.clear();
    }
}
