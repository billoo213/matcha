package com.matcha.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class AppRepository {
    private final Context ctx;
    private final PackageManager pm;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService ex = Executors.newSingleThreadExecutor();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private volatile List<AppInfo> apps = Collections.emptyList();
    private volatile boolean loaded = false;

    AppRepository(Context ctx) {
        this.ctx = ctx.getApplicationContext();
        this.pm = ctx.getPackageManager();
    }

    void addListener(Runnable r) {
        listeners.add(r);
    }

    boolean isLoaded() {
        return loaded;
    }

    List<AppInfo> getApps() {
        return apps;
    }

    AppInfo find(String key) {
        if (key == null) return null;
        for (AppInfo a : apps) if (a.key.equals(key)) return a;
        return null;
    }

    AppInfo findByPackage(String pkg) {
        for (AppInfo a : apps) if (a.packageName().equals(pkg)) return a;
        return null;
    }

    void reload() {
        ex.execute(() -> {
            Intent i = new Intent(Intent.ACTION_MAIN, null);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> list = pm.queryIntentActivities(i, 0);
            List<AppInfo> out = new ArrayList<>();
            for (ResolveInfo ri : list) {
                ActivityInfo ai = ri.activityInfo;
                if (ai == null || ai.packageName.equals(ctx.getPackageName())) continue;
                try {
                    out.add(new AppInfo(String.valueOf(ri.loadLabel(pm)),
                            new ComponentName(ai.packageName, ai.name),
                            ri.loadIcon(pm)));
                } catch (Throwable ignored) {
                }
            }
            Collections.sort(out, (a, b) -> a.search.compareTo(b.search));
            apps = out;
            loaded = true;
            main.post(() -> {
                for (Runnable r : listeners) r.run();
            });
        });
    }
}
