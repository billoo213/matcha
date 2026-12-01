package com.matcha.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Un chiffre "flip" : la moitié haute bascule vers le bas. */
final class FlipDigitView extends View {
    private int digit = 0, prev = 0;
    private float progress = 1f;
    private ValueAnimator anim;
    private final Paint top = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bottom = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hinge = new Paint();
    private final RectF rect = new RectF();

    FlipDigitView(Context c) {
        super(c);
        top.setColor(0xFF3C4A1A);
        bottom.setColor(0xFF2E3A13);
        text.setColor(U.CREAM);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        hinge.setColor(0xCC000000);
    }

    void setDigit(int d, boolean animate) {
        if (d == digit) return;
        if (anim != null) anim.cancel();
        prev = digit;
        digit = d;
        if (!animate) {
            progress = 1f;
            invalidate();
            return;
        }
        progress = 0f;
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(650);
        anim.addUpdateListener(a -> {
            progress = (float) a.getAnimatedValue();
            invalidate();
        });
        anim.start();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        text.setTextSize(h * 0.78f);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        drawHalf(c, digit, true, 1f, w, h);
        drawHalf(c, progress < 1f ? prev : digit, false, 1f, w, h);
        if (progress < 1f) {
            if (progress < 0.5f) drawHalf(c, prev, true, 1f - progress * 2f, w, h);
            else drawHalf(c, digit, false, (progress - 0.5f) * 2f, w, h);
        }
        float t = Math.max(2f, h * 0.022f);
        c.drawRect(0, h / 2f - t / 2f, w, h / 2f + t / 2f, hinge);
    }

    private void drawHalf(Canvas c, int d, boolean upper, float sy, float w, float h) {
        if (sy <= 0.01f) return;
        float r = w * 0.12f;
        c.save();
        c.scale(1f, sy, w / 2f, h / 2f);
        c.clipRect(0, upper ? 0 : h / 2f, w, upper ? h / 2f : h);
        rect.set(0, 0, w, h);
        c.drawRoundRect(rect, r, r, upper ? top : bottom);
        Paint.FontMetrics fm = text.getFontMetrics();
        c.drawText(String.valueOf(d), w / 2f, h / 2f - (fm.ascent + fm.descent) / 2f, text);
        c.restore();
    }
}
