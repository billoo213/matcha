package com.matcha.launcher;

import android.content.ComponentName;
import android.graphics.drawable.Drawable;

final class AppInfo {
    final String label;
    final ComponentName component;
    final String key;
    final String search;
    private final Drawable icon;

    AppInfo(String label, ComponentName component, Drawable icon) {
        this.label = label;
        this.component = component;
        this.icon = icon;
        this.key = component.flattenToString();
        this.search = U.normalize(label);
    }

    String packageName() {
        return component.getPackageName();
    }

    /** Nouvelle instance pour chaque ImageView (évite de partager les bounds). */
    Drawable newIcon() {
        Drawable.ConstantState cs = icon.getConstantState();
        return cs != null ? cs.newDrawable().mutate() : icon;
    }
}
