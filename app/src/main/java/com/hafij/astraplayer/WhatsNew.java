package com.hafij.astraplayer;

import static com.hafij.astraplayer.InterfaceLanguage.tr;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Offline release notes and update tracking. */
final class WhatsNew {
    private static final String PREFS = "release_notes";
    private static final long THREE_DAYS = 3L * 24 * 60 * 60 * 1000;

    static void showIfUpdated(Activity activity) {
        SharedPreferences preferences = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!BuildConfig.VERSION_NAME.equals(preferences.getString("version", ""))) {
            preferences.edit().putString("version", BuildConfig.VERSION_NAME)
                    .putLong("first_seen", System.currentTimeMillis()).apply();
            activity.getWindow().getDecorView().post(() -> {
                if (!activity.isFinishing() && !activity.isDestroyed()) show(activity);
            });
        }
    }

    static void show(Activity activity) {
        try (InputStream input = activity.getAssets().open("changelog.json");
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            JSONArray releases = new JSONArray(output.toString(StandardCharsets.UTF_8.name()));
            long since = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("first_seen", 0);
            long age = System.currentTimeMillis() - since;
            boolean isNew = since > 0 && age >= 0 && age < THREE_DAYS;
            LinearLayout cards = new LinearLayout(activity);
            cards.setOrientation(LinearLayout.VERTICAL);
            int pad = Ui.dp(activity, 12);
            cards.setPadding(pad, pad, pad, pad);
            for (int i = 0; i < Math.min(4, releases.length()); i++) {
                JSONObject release = releases.getJSONObject(i);
                LinearLayout card = new LinearLayout(activity);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(pad, pad, pad, pad);
                card.setBackgroundResource(R.drawable.bg_card);
                TextView heading = Ui.text(activity, release.getString("version") + "  ·  " + release.getString("date"), 16, activity.getColor(R.color.text));
                heading.setTypeface(Typeface.DEFAULT_BOLD);
                card.addView(heading);
                LinearLayout changes = new LinearLayout(activity);
                changes.setOrientation(LinearLayout.VERTICAL);
                JSONArray entries = release.getJSONArray("changes");
                for (int j = 0; j < entries.length(); j++) {
                    JSONObject entry = entries.getJSONObject(j);
                    LinearLayout row = new LinearLayout(activity);
                    TextView label = Ui.text(activity, tr(entry.getString("type")) + "  ", 14, activity.getColor(R.color.text));
                    label.setTypeface(Typeface.DEFAULT_BOLD);
                    row.addView(label);
                    if (i == 0 && isNew) {
                        TextView badge = Ui.text(activity, tr("NEW") + "  ", 12, Color.rgb(229, 57, 53));
                        badge.setTypeface(Typeface.DEFAULT_BOLD);
                        row.addView(badge);
                    }
                    row.addView(Ui.text(activity, tr(entry.getString("text")), 14, activity.getColor(R.color.text)),
                            new LinearLayout.LayoutParams(0, -2, 1));
                    changes.addView(row);
                }
                changes.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
                heading.setOnClickListener(v -> changes.setVisibility(changes.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
                card.addView(changes);
                LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
                layout.bottomMargin = pad;
                cards.addView(card, layout);
            }
            ScrollView scroll = new ScrollView(activity);
            scroll.addView(cards);
            Ui.dialog(activity).setTitle(tr("What’s new")).setView(scroll).setPositiveButton(tr("Close"), null).show();
        } catch (Exception ex) {
            android.util.Log.e("AstraPlayer", "Cannot show release notes", ex);
        }
    }
}
