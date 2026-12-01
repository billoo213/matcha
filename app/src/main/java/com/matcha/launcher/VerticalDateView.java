package com.matcha.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Date verticale lue de bas en haut, collée à gauche.
 * "Lundi" (gras) | "1" (grand, serif) "décembre" (serif italique)
 */
final class VerticalDateView extends View {
    private final Paint pDay = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pNum = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pMonth = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pTick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String day = "", num = "", month = "";

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, 30000);
        }
    };

    VerticalDateView(Context c) {
        super(c);
        pDay.setColor(U.DARK);
        pDay.setTextSize(U.dp(c, 30));
        pDay.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));

        pNum.setColor(U.DARK);
        pNum.setTextSize(U.dp(c, 48));
        pNum.setTypeface(Typeface.create("serif", Typeface.BOLD));

        pMonth.setColor(U.DARK);
        pMonth.setTextSize(U.dp(c, 27));
        pMonth.setTypeface(Typeface.create("serif", Typeface.ITALIC));

        pTick.setColor(U.DARK);
        pTick.setStrokeWidth(U.dp(c, 2));
        pTick.setStrokeCap(Paint.Cap.ROUND);
    }
    void refresh() {
        Date now = new Date();
        String d = U.cap(new SimpleDateFormat("EEEE", U.LOCALE).format(now));
        String n = new SimpleDateFormat("d", U.LOCALE).format(now);
        String m = new SimpleDateFormat("MMMM", U.LOCALE).format(now);
        if (!d.equals(day) || !n.equals(num) || !m.equals(month)) {
            day = d;
            num = n;
            month = m;
            invalidate();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ticker.run();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        handler.removeCallbacks(ticker);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (day.isEmpty()) return;
        float g = U.dp(getContext(), 12);
        float small = U.dp(getContext(), 10);
        float wDay = pDay.measureText(day);
        float wNum = pNum.measureText(num);
        float wMonth = pMonth.measureText(month);
        float total = wDay + g + g + wNum + small + wMonth;
        float s = Math.min(1f, getHeight() / total);
        float base = -pNum.ascent();

        c.save();
        c.translate(0, getHeight());
        c.rotate(-90);
        if (s < 1f) c.scale(s, s);

        float x = 0;
        c.drawText(day, x, base, pDay);
        x += wDay + g;
        c.drawLine(x, base - U.dp(getContext(), 30), x, base - U.dp(getContext(), 4), pTick);
        x += g;
        c.drawText(num, x, base, pNum);
        x += wNum + small;
        c.drawText(month, x, base, pMonth);
        c.restore();
    }
}
