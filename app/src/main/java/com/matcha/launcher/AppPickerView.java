package com.matcha.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Écran plein format avec barre de recherche + grille d'apps.
 * Sert de tiroir d'applications ET de sélecteur pour les icônes de l'accueil.
 */
final class AppPickerView extends FrameLayout {
    interface OnPick {
        void onPick(AppInfo a);
    }

    interface Host {
        void launch(AppInfo a);
    }

    private final AppRepository repo;
    private final Host host;
    private final LinearLayout column;
    private final TextView title, empty;
    private final EditText search;
    private final GridView grid;
    private final List<AppInfo> shown = new ArrayList<>();
    private OnPick pickCb;

    private final BaseAdapter adapter = new BaseAdapter() {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int p) { return shown.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int p, View convert, ViewGroup parent) {
            Context c = parent.getContext();
            LinearLayout cell;
            ImageView iv;
            TextView tv;
            if (convert == null) {
                cell = new LinearLayout(c);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(U.dp(c, 4), U.dp(c, 8), U.dp(c, 4), U.dp(c, 8));
                iv = new ImageView(c);
                cell.addView(iv, new LinearLayout.LayoutParams(U.dp(c, 54), U.dp(c, 54)));
                tv = new TextView(c);
                tv.setTextSize(12);
                tv.setTextColor(U.DARK);
                tv.setMaxLines(1);
                tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                tv.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                tl.topMargin = U.dp(c, 4);
                cell.addView(tv, tl);
                cell.setTag(new View[]{iv, tv});
            } else {
                cell = (LinearLayout) convert;
            }
            View[] h = (View[]) cell.getTag();
            AppInfo a = shown.get(p);
            ((ImageView) h[0]).setImageDrawable(a.newIcon());
            ((TextView) h[1]).setText(a.label);
            return cell;
        }
    };

    AppPickerView(Context c, AppRepository repo, Host host) {
        super(c);
        this.repo = repo;
        this.host = host;
        setBackgroundColor(0xF5F4F0E0);
        setClickable(true);

        column = new LinearLayout(c);
        column.setOrientation(LinearLayout.VERTICAL);
        addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        LinearLayout header = new LinearLayout(c);
        header.setGravity(Gravity.CENTER_VERTICAL);
        title = new TextView(c);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(U.DARK);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = new TextView(c);
        close.setText("✕");
        close.setTextSize(22);
        close.setTextColor(U.DARK);
        close.setGravity(Gravity.CENTER);
        close.setOnClickListener(v -> close());
        header.addView(close, new LinearLayout.LayoutParams(U.dp(c, 44), U.dp(c, 44)));
        column.addView(header);

        search = new EditText(c);
        search.setHint("🔍  Rechercher une application…");
        search.setHintTextColor(0xFF7B8466);
        search.setTextColor(U.DARK);
        search.setSingleLine(true);
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(U.dp(c, 20), U.dp(c, 12), U.dp(c, 20), U.dp(c, 12));
        android.graphics.drawable.GradientDrawable bg = U.round(0xFFFFFFFF, U.dp(c, 28));
        bg.setStroke(U.dp(c, 2), U.OLIVE);
        search.setBackground(bg);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.topMargin = U.dp(c, 8);
        column.addView(search, sl);

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {}
            public void onTextChanged(CharSequence s, int a, int b, int d) {}
            public void afterTextChanged(Editable s) { applyFilter(); }
        });
        search.setOnEditorActionListener((v, id, e) -> {
            if (!shown.isEmpty()) select(shown.get(0));
            return true;
        });

        FrameLayout body = new FrameLayout(c);
        grid = new GridView(c);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(U.dp(c, 80));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setVerticalSpacing(U.dp(c, 4));
        grid.setClipToPadding(false);
        grid.setSelector(android.R.color.transparent);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> select(shown.get(pos)));
        grid.setOnItemLongClickListener((p, v, pos, id) -> {
            if (pickCb == null) showAppMenu(shown.get(pos));
            return true;
        });
        body.addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        empty = new TextView(c);
        empty.setText("Aucune application trouvée");
        empty.setTextColor(U.OLIVE);
        empty.setTextSize(16);
        empty.setVisibility(GONE);
        body.addView(empty, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setInsets(0, 0);
    }

    void setInsets(int top, int bottom) {
        Context c = getContext();
        column.setPadding(U.dp(c, 16), top + U.dp(c, 12), U.dp(c, 16), 0);
        grid.setPadding(0, U.dp(c, 10), 0, bottom + U.dp(c, 8));
    }

    void refreshData() {
        applyFilter();
    }

    private void applyFilter() {
        String q = U.normalize(search.getText().toString().trim());
        shown.clear();
        for (AppInfo a : repo.getApps()) {
            if (q.isEmpty() || a.search.contains(q)) shown.add(a);
        }
        adapter.notifyDataSetChanged();
        empty.setVisibility(shown.isEmpty() && repo.isLoaded() ? VISIBLE : GONE);
    }

    boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    void openDrawer() {
        show("Applications", null);
    }

    void openPicker(String t, OnPick cb) {
        show(t, cb);
    }

    private void show(String t, OnPick cb) {
        pickCb = cb;
        title.setText(t);
        search.setText("");
        applyFilter();
        grid.setSelection(0);
        animate().cancel();
        if (!isOpen()) {
            setVisibility(VISIBLE);
            setAlpha(0f);
            setTranslationY(U.dp(getContext(), 48));
        }
        animate().alpha(1f).translationY(0f).setDuration(220).start();
    }

    void close() {
        hideKeyboard();
        animate().cancel();
        animate().alpha(0f).translationY(U.dp(getContext(), 48)).setDuration(180)
                .withEndAction(() -> setVisibility(GONE)).start();
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
    }

    private void select(AppInfo a) {
        OnPick cb = pickCb;
        close();
        if (cb != null) cb.onPick(a);
        else host.launch(a);
    }

    private void showAppMenu(final AppInfo a) {
        new AlertDialog.Builder(getContext(), android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle(a.label)
                .setItems(new String[]{"Infos de l'application", "Désinstaller"}, (d, which) -> {
                    Uri uri = Uri.parse("package:" + a.packageName());
                    Intent i = which == 0
                            ? new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri)
                            : new Intent(Intent.ACTION_DELETE, uri);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        getContext().startActivity(i);
                    } catch (Exception ignored) {
                    }
                })
                .setNegativeButton("Annuler", null)
                .show();
    }
}
