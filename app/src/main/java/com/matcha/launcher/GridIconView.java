package com.matcha.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Icône "toutes les applications" : 3x3 points. */
final class GridIconView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    GridIconView(Context c) {
        super(c);
        p.setColor(U.DARK);
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight());
        float step = s / 3f;
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++)
                c.drawCircle(step * (i + 0.5f), step * (j + 0.5f), step * 0.2f, p);
    }
}
