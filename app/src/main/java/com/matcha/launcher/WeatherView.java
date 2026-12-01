package com.matcha.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Carte météo : touchez-la pour changer de ville. */
final class WeatherView extends LinearLayout {
    private static final long STALE_MS = 20 * 60 * 1000L;

    private final SharedPreferences prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final TextView tvCity, tvIcon, tvTemp, tvDesc, tvDetails;
    private final LinearLayout forecast;
    private Runnable pendingSearch;

    WeatherView(Context c) {
        super(c);
        prefs = U.prefs(c);
        setOrientation(VERTICAL);
        setPadding(U.dp(c, 16), U.dp(c, 12), U.dp(c, 16), U.dp(c, 12));
        setBackground(U.round(0xD9FFFFFF, U.dp(c, 24)));
        setClickable(true);
        setElevation(U.dp(c, 3));
        setOnClickListener(v -> showCityDialog());

        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        tvCity = text(c, 15, true, U.DARK);
        TextView hint = text(c, 11, false, U.OLIVE);
        hint.setText("Changer ▾");
        head.addView(tvCity, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(hint);
        addView(head);

        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        tvIcon = text(c, 40, false, U.DARK);
        row.addView(tvIcon);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(VERTICAL);
        col.setPadding(U.dp(c, 12), 0, 0, 0);
        tvTemp = text(c, 32, true, U.DARK);
        tvDesc = text(c, 14, false, U.DARK);
        col.addView(tvTemp);
        col.addView(tvDesc);
        row.addView(col);
        addView(row);

        tvDetails = text(c, 12, false, 0xFF4A5530);
        addView(tvDetails);

        View div = new View(c);
        div.setBackgroundColor(0x22000000);
        LayoutParams dl = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, U.dp(c, 1));
        dl.topMargin = U.dp(c, 8);
        dl.bottomMargin = U.dp(c, 6);
        addView(div, dl);

        forecast = new LinearLayout(c);
        addView(forecast, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        tvCity.setText("📍 " + prefs.getString("city_name", "Paris"));
        tvIcon.setText("⏳");
        tvTemp.setText("--°C");
        tvDesc.setText("Chargement…");
    }

    private TextView text(Context c, float sp, boolean bold, int color) {
        TextView t = new TextView(c);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setSingleLine(true);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    // ---------- Données ----------
    private String lat() { return prefs.getString("city_lat", "48.8566"); }
    private String lon() { return prefs.getString("city_lon", "2.3522"); }

    void refresh(boolean force) {
        tvCity.setText("📍 " + prefs.getString("city_name", "Paris"));
        String cached = prefs.getString("w_json", null);
        boolean sameCity = (lat() + "," + lon()).equals(prefs.getString("w_for", ""));
        boolean hasCache = cached != null && sameCity;
        if (hasCache) render(cached);
        long age = System.currentTimeMillis() - prefs.getLong("w_time", 0);
        if (force || !hasCache || age > STALE_MS) fetch();
    }

    private void fetch() {
        final String la = lat(), lo = lon();
        WeatherApi.EXEC.execute(() -> {
            try {
                String json = WeatherApi.forecast(la, lo);
                prefs.edit().putString("w_json", json)
                        .putLong("w_time", System.currentTimeMillis())
                        .putString("w_for", la + "," + lo).apply();
                main.post(() -> {
                    if ((lat() + "," + lon()).equals(la + "," + lo)) render(json);
                });
            } catch (Exception e) {
                main.post(() -> {
                    if (prefs.getString("w_json", null) == null
                            || !(lat() + "," + lon()).equals(prefs.getString("w_for", ""))) showError();
                });
            }
        });
    }

    private void showError() {
        tvIcon.setText("⚠️");
        tvTemp.setText("--°C");
        tvDesc.setText("Météo indisponible");
        tvDetails.setText("Vérifiez la connexion ou changez de ville");
        forecast.removeAllViews();
    }

    private void render(String json) {
        try {
            Context c = getContext();
            JSONObject o = new JSONObject(json);
            JSONObject cur = o.getJSONObject("current");
            int code = cur.getInt("weather_code");
            boolean day = cur.optInt("is_day", 1) == 1;
            tvIcon.setText(emoji(code, day));
            tvTemp.setText(Math.round(cur.getDouble("temperature_2m")) + "°C");
            tvDesc.setText(desc(code));
            tvDetails.setText("Ressenti " + Math.round(cur.getDouble("apparent_temperature")) + "°C  •  Humidité "
                    + Math.round(cur.getDouble("relative_humidity_2m")) + " %  •  Vent "
                    + Math.round(cur.getDouble("wind_speed_10m")) + " km/h");

            JSONObject d = o.getJSONObject("daily");
            JSONArray times = d.getJSONArray("time");
            JSONArray codes = d.getJSONArray("weather_code");
            JSONArray tmax = d.getJSONArray("temperature_2m_max");
            JSONArray tmin = d.getJSONArray("temperature_2m_min");
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            SimpleDateFormat outF = new SimpleDateFormat("EEE", U.LOCALE);
            forecast.removeAllViews();
            for (int i = 0; i < times.length(); i++) {
                LinearLayout col = new LinearLayout(c);
                col.setOrientation(VERTICAL);
                col.setGravity(Gravity.CENTER_HORIZONTAL);
                String name = i == 0 ? "Auj." : U.cap(outF.format(in.parse(times.getString(i))));
                TextView a = text(c, 11, true, U.DARK);
                a.setText(name);
                a.setGravity(Gravity.CENTER);
                TextView b = text(c, 20, false, U.DARK);
                b.setText(emoji(codes.getInt(i), true));
                TextView t = text(c, 11, false, U.DARK);
                t.setText(Math.round(tmax.getDouble(i)) + "°/" + Math.round(tmin.getDouble(i)) + "°");
                col.addView(a);
                col.addView(b);
                col.addView(t);
                forecast.addView(col, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
        } catch (Exception e) {
            showError();
        }
    }

    static String emoji(int c, boolean day) {
        switch (c) {
            case 0: return day ? "☀️" : "🌙";
            case 1: return day ? "🌤️" : "🌙";
            case 2: return "⛅";
            case 3: return "☁️";
            case 45: case 48: return "🌫️";
            case 51: case 53: case 55: case 56: case 57: return "🌦️";
            case 61: case 63: case 65: case 66: case 67: return "🌧️";
            case 71: case 73: case 75: case 77: case 85: case 86: return "❄️";
            case 80: case 81: case 82: return "🌦️";
            case 95: case 96: case 99: return "⛈️";
            default: return "🌡️";
        }
    }

    static String desc(int c) {
        switch (c) {
            case 0: return "Ciel dégagé";
            case 1: return "Plutôt dégagé";
            case 2: return "Partiellement nuageux";
            case 3: return "Couvert";
            case 45: case 48: return "Brouillard";
            case 51: case 53: case 55: return "Bruine";
            case 56: case 57: return "Bruine verglaçante";
            case 61: return "Pluie faible";
            case 63: return "Pluie modérée";
            case 65: return "Pluie forte";
            case 66: case 67: return "Pluie verglaçante";
            case 71: return "Neige faible";
            case 73: return "Neige modérée";
            case 75: return "Forte neige";
            case 77: return "Grains de neige";
            case 80: case 81: case 82: return "Averses";
            case 85: case 86: return "Averses de neige";
            case 95: return "Orage";
            case 96: case 99: return "Orage avec grêle";
            default: return "Conditions variables";
        }
    }

    // ---------- Choix de la ville ----------
    private void showCityDialog() {
        final Context c = getContext();
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(VERTICAL);
        box.setPadding(U.dp(c, 20), U.dp(c, 8), U.dp(c, 20), 0);

        final EditText et = new EditText(c);
        et.setHint("Rechercher une ville…");
        et.setSingleLine(true);
        box.addView(et);

        final TextView status = new TextView(c);
        status.setText("Ville actuelle : " + prefs.getString("city_name", "Paris")
                + "\nTapez au moins 2 lettres.");
        status.setPadding(0, U.dp(c, 8), 0, U.dp(c, 8));
        box.addView(status);

        final List<WeatherApi.City> results = new ArrayList<>();
        final List<String> labels = new ArrayList<>();
        final ArrayAdapter<String> ad = new ArrayAdapter<>(c, android.R.layout.simple_list_item_1, labels);
        ListView lv = new ListView(c);
        lv.setAdapter(ad);
        box.addView(lv, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, U.dp(c, 250)));

        final AlertDialog d = new AlertDialog.Builder(c, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert)
                .setTitle("Choisir une ville")
                .setView(box)
                .setNegativeButton("Annuler", null)
                .create();

        lv.setOnItemClickListener((p, v, pos, id) -> {
            WeatherApi.City ct = results.get(pos);
            prefs.edit().putString("city_name", ct.name)
                    .putString("city_lat", WeatherApi.fmt(ct.lat))
                    .putString("city_lon", WeatherApi.fmt(ct.lon)).apply();
            d.dismiss();
            tvIcon.setText("⏳");
            tvDesc.setText("Chargement…");
            refresh(true);
        });

        et.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c2) {}
            public void onTextChanged(CharSequence s, int a, int b, int c2) {}

            public void afterTextChanged(Editable s) {
                if (pendingSearch != null) main.removeCallbacks(pendingSearch);
                final String q = s.toString().trim();
                if (q.length() < 2) return;
                pendingSearch = () -> WeatherApi.EXEC.execute(() -> {
                    try {
                        List<WeatherApi.City> r = WeatherApi.searchCities(q);
                        main.post(() -> {
                            if (!q.equals(et.getText().toString().trim())) return;
                            results.clear();
                            results.addAll(r);
                            labels.clear();
                            for (WeatherApi.City x : r) labels.add(x.label());
                            ad.notifyDataSetChanged();
                            status.setText(r.isEmpty() ? "Aucun résultat." : r.size() + " résultat(s)");
                        });
                    } catch (Exception e) {
                        main.post(() -> status.setText("Erreur réseau."));
                    }
                });
                main.postDelayed(pendingSearch, 400);
            }
        });

        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }
        et.requestFocus();
    }
}
