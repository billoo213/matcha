package com.matcha.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.LinearLayout;

import java.util.Calendar;

/** Horloge digitale type "flip clock" HH:MM. */
final class FlipClockView extends LinearLayout {
    private final FlipDigitView[] d = new FlipDigitView[4];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean first = true;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            update();
            handler.postDelayed(this, 1000);
        }
    };

    FlipClockView(Context c, int cardW, int cardH) {
        super(c);
        setOrientation(HORIZONTAL);
        setGravity(android.view.Gravity.CENTER_VERTICAL);
        int gap = Math.max(U.dp(c, 4), cardW / 10);
        for (int i = 0; i < 4; i++) {
            d[i] = new FlipDigitView(c);
            LayoutParams lp = new LayoutParams(cardW, cardH);
            if (i == 1 || i == 3) lp.leftMargin = gap;
            if (i == 2) {
                LayoutParams cl = new LayoutParams((int) (cardW * 0.42f), cardH);
                addView(new Colon(c, cardW), cl);
            }
            addView(d[i], lp);
        }
    }

    private void update() {
        Calendar cal = Calendar.getInstance();
        int h = cal.get(Calendar.HOUR_OF_DAY);
        if (!DateFormat.is24HourFormat(getContext())) {
            h = h % 12;
            if (h == 0) h = 12;
        }
        int m = cal.get(Calendar.MINUTE);
        boolean anim = !first && isAttachedToWindow();
        d[0].setDigit(h / 10, anim);
        d[1].setDigit(h % 10, anim);
        d[2].setDigit(m / 10, anim);
        d[3].setDigit(m % 10, anim);
        first = false;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        first = true;
        ticker.run();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        handler.removeCallbacks(ticker);
    }

    private static final class Colon extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float r;

        Colon(Context c, int cardW) {
            super(c);
            p.setColor(U.CREAM);
            r = cardW * 0.065f;
        }

        @Override
        protected void onDraw(Canvas c) {
            float cx = getWidth() / 2f;
            c.drawCircle(cx, getHeight() * 0.36f, r, p);
            c.drawCircle(cx, getHeight() * 0.64f, r, p);
        }
    }
}
