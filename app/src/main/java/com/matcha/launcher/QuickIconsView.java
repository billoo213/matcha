package com.matcha.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 6 emplacements d'icônes personnalisables. */
final class QuickIconsView extends LinearLayout {
    static final int COUNT = 6;

    interface Host {
        void pickApp(String title, AppPickerView.OnPick cb);

        void launch(AppInfo app);
    }

    private static final String[][] DEFAULTS = {
            {"com.google.android.dialer", "com.android.contacts", "com.samsung.android.dialer", "com.android.dialer"},
            {"com.google.android.apps.messaging", "com.android.mms", "com.samsung.android.messaging"},
            {"com.android.camera", "com.google.android.GoogleCamera", "com.sec.android.app.camera", "com.android.camera2"},
            {"com.android.chrome", "com.mi.globalbrowser", "com.sec.android.app.sbrowser", "org.mozilla.firefox"},
            {"com.google.android.apps.photos", "com.miui.gallery", "com.sec.android.gallery3d"},
            {"com.android.settings"}
    };

    private final SharedPreferences prefs;
    private final AppRepository repo;
    private final Host host;
    private final int cell;

    QuickIconsView(Context c, AppRepository repo, int cellPx, Host host) {
        super(c);
        this.prefs = U.prefs(c);
        this.repo = repo;
        this.host = host;
        this.cell = cellPx;
        setOrientation(VERTICAL);
        refresh();
    }

    private void applyDefaultsOnce() {
        if (!repo.isLoaded() || prefs.getBoolean("defaults_done", false)) return;
        SharedPreferences.Editor e = prefs.edit();
        for (int i = 0; i < COUNT; i++) {
            String key = "";
            for (String pkg : DEFAULTS[i]) {
                AppInfo a = repo.findByPackage(pkg);
                if (a != null) {
                    key = a.key;
                    break;
                }
            }
            e.putString("slot_" + i, key);
        }
        e.putBoolean("defaults_done", true).apply();
    }

    void refresh() {
        applyDefaultsOnce();
        removeAllViews();
        for (int i = 0; i < COUNT; i++) {
            LayoutParams lp = new LayoutParams(cell, cell);
            lp.topMargin = i == 0 ? 0 : U.dp(getContext(), 4);
            addView(makeSlot(i), lp);
        }
    }

    private FrameLayout makeSlot(final int i) {
        final Context c = getContext();
        FrameLayout f = new FrameLayout(c);
        if (!repo.isLoaded()) return f;

        String key = prefs.getString("slot_" + i, "");
        final AppInfo app = key.isEmpty() ? null : repo.find(key);
        int iconSize = (int) (cell * 0.86f);

        if (app != null) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(app.newIcon());
            iv.setContentDescription(app.label);
            f.addView(iv, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
            f.setOnClickListener(v -> host.launch(app));
            f.setOnLongClickListener(v -> {
                showEditDialog(i, app);
                return true;
            });
        } else {
            if (!key.isEmpty()) prefs.edit().putString("slot_" + i, "").apply();
            TextView plus = new TextView(c);
            plus.setText("+");
            plus.setGravity(Gravity.CENTER);
            plus.setTextSize(24);
            plus.setTextColor(U.DARK);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            g.setColor(0x55FFFFFF);
            g.setStroke(U.dp(c, 2), 0xAAFFFFFF);
            plus.setBackground(g);
            f.addView(plus, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
            f.setOnClickListener(v -> pickFor(i));
        }
        return f;
    }

    private void pickFor(final int i) {
        host.pickApp("Choisir une application", a -> {
            prefs.edit().putString("slot_" + i, a.key).apply();
            refresh();
        });
    }

    private void showEditDialog(final int i, AppInfo app) {
        new AlertDialog.Builder(getContext(), android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle(app.label)
                .setMessage("Voulez-vous retirer ou remplacer cette icône ?")
                .setPositiveButton("Remplacer", (d, w) -> pickFor(i))
                .setNegativeButton("Retirer", (d, w) -> {
                    prefs.edit().putString("slot_" + i, "").apply();
                    refresh();
                })
                .setNeutralButton("Annuler", null)
                .show();
    }
}
