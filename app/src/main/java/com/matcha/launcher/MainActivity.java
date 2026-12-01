package com.matcha.launcher;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.view.GestureDetector;

public class MainActivity extends Activity {
    private AppRepository repo;
    private AppPickerView picker;
    private QuickIconsView quick;
    private WeatherView weather;
    private FrameLayout content;
    private GestureDetector gesture;

    private final BroadcastReceiver pkgReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            repo.reload();
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setupWindow();

        repo = new AppRepository(this);

        FrameLayout root = new FrameLayout(this);
        root.addView(background(), new FrameLayout.LayoutParams(-1, -1));
        content = new FrameLayout(this);
        root.addView(content, new FrameLayout.LayoutParams(-1, -1));
        buildHome();

        picker = new AppPickerView(this, repo, this::launch);
        picker.setVisibility(View.GONE);
        root.addView(picker, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        root.setOnApplyWindowInsetsListener((v, ins) -> {
            int top, navBottom, imeBottom;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                Insets ime = ins.getInsets(WindowInsets.Type.ime());
                top = bars.top;
                navBottom = bars.bottom;
                imeBottom = Math.max(bars.bottom, ime.bottom);
            } else {
                top = ins.getSystemWindowInsetTop();
                navBottom = ins.getSystemWindowInsetBottom();
                imeBottom = navBottom;
            }
            content.setPadding(0, top, 0, navBottom);
            picker.setInsets(top, imeBottom);
            return ins;
        });

        repo.addListener(() -> {
            quick.refresh();
            picker.refreshData();
        });

        gesture = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 != null && !picker.isOpen() && vy < -900 && Math.abs(vy) > Math.abs(vx)
                        && e1.getY() - e2.getY() > U.dp(MainActivity.this, 80)) {
                    picker.openDrawer();
                }
                return false;
            }
        });

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(pkgReceiver, f, Context.RECEIVER_EXPORTED);
        else registerReceiver(pkgReceiver, f);

        repo.reload();
    }

    @SuppressWarnings("deprecation")
    private void setupWindow() {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULL_SCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        w.setStatusBarColor(0);
        w.setNavigationBarColor(0);
    }

    private View background() {
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int id = getResources().getIdentifier("fond1", "drawable", getPackageName());
        if (id != 0) {
            iv.setImageResource(id);
        } else {
            // Secours si fond1.png est absent : bandes Matcha
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{
                    0xFF6B7A2C, 0xFF6B7A2C, 0xFFC8DB80, 0xFFC8DB80, 0xFFF8F8F8, 0xFFF8F8F8,
                    0xFFF2A592, 0xFFF2A592, 0xFFF0668A, 0xFFF0668A});
            iv.setImageDrawable(g);
        }
        return iv;
    }

    private void buildHome() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        int W = dm.widthPixels;
        int H = dm.heightPixels;

        // ---- Date verticale (tout à gauche) ----
        VerticalDateView date = new VerticalDateView(this);
        FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(U.dp(this, 62), (int) (H * 0.40f),
                Gravity.TOP | Gravity.START);
        dl.leftMargin = U.dp(this, 6);
        dl.topMargin = U.dp(this, 14);
        content.addView(date, dl);

        // ---- Colonne de droite : horloge, météo, icônes ----
        int rightW = W - U.dp(this, 78) - U.dp(this, 14);
        int cardW = Math.min(U.dp(this, 54), (int) (rightW * 0.19f));
        int cardH = (int) (cardW * 1.4f);

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams rl = new FrameLayout.LayoutParams(rightW, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        rl.topMargin = U.dp(this, 18);
        rl.rightMargin = U.dp(this, 14);
        content.addView(right, rl);

        FlipClockView clock = new FlipClockView(this, cardW, cardH);
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.gravity = Gravity.END;
        right.addView(clock, cl);

        weather = new WeatherView(this);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wl.topMargin = U.dp(this, 16);
        right.addView(weather, wl);

        // Taille des icônes adaptée à la hauteur de l'écran
        float hDp = H / dm.density;
        float cardHdp = cardH / dm.density;
        float avail = hDp - 46 - cardHdp - (16 + 185 + 18) - 70;
        int cell = (int) Math.max(U.dp(this, 38), Math.min(U.dp(this, 56), U.dp(this, avail / 6f)));

        quick = new QuickIconsView(this, repo, cell, new QuickIconsView.Host() {
            @Override
            public void pickApp(String title, AppPickerView.OnPick cb) {
                picker.openPicker(title, cb);
            }

            @Override
            public void launch(AppInfo app) {
                MainActivity.this.launch(app);
            }
        });
        LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ql.gravity = Gravity.END;
        ql.topMargin = U.dp(this, 18);
        right.addView(quick, ql);

        // ---- Bouton "Toutes les applications" (bas gauche) ----
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.HORIZONTAL);
        btn.setGravity(Gravity.CENTER_VERTICAL);
        btn.setBackground(U.round(0xEBFFFFFF, U.dp(this, 30)));
        btn.setPadding(U.dp(this, 16), U.dp(this, 11), U.dp(this, 20), U.dp(this, 11));
        btn.setElevation(U.dp(this, 4));
        btn.addView(new GridIconView(this), new LinearLayout.LayoutParams(U.dp(this, 22), U.dp(this, 22)));
        TextView t = new TextView(this);
        t.setText("Applications");
        t.setTextColor(U.DARK);
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.leftMargin = U.dp(this, 10);
        btn.addView(t, tl);
        btn.setOnClickListener(v -> picker.openDrawer());
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.START);
        bl.leftMargin = U.dp(this, 18);
        bl.bottomMargin = U.dp(this, 22);
        content.addView(btn, bl);
    }

    private void launch(AppInfo a) {
        Intent i = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(a.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        try {
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Impossible d'ouvrir " + a.label, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        gesture.onTouchEvent(ev);
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onResume() {
        super.onResume();
        weather.refresh(false);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (picker != null && picker.isOpen()) picker.close();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (picker.isOpen()) picker.close();
        // sinon : on reste sur l'accueil (comportement d'un launcher)
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(pkgReceiver);
        } catch (Exception ignored) {
        }
    }
}
