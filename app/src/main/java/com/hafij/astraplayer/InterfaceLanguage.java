package com.hafij.astraplayer;

import android.app.Application;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class InterfaceLanguage extends Application {
    static final String[] CODES = {
        "", "en", "es", "zh-CN", "hi", "ar", "pt-BR", "bn", "ru", "ja", "fr", "de", "id", "tr", "ko", "it"
    };
    static final String[] NAMES = {
        "System default", "English", "Español", "简体中文", "हिन्दी", "العربية",
        "Português (Brasil)", "বাংলা", "Русский", "日本語", "Français", "Deutsch",
        "Bahasa Indonesia", "Türkçe", "한국어", "Italiano"
    };
    private static volatile JSONObject messages = new JSONObject();
    private static String loadedCode;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(wrap(base));
    }

    static String preference(Context context) {
        return context.getSharedPreferences("settings", MODE_PRIVATE).getString("interface_language", "");
    }

    static void save(Context context, String code) {
        context.getSharedPreferences("settings", MODE_PRIVATE).edit().putString("interface_language", code).apply();
    }

    static Context wrap(Context base) {
        String code = preference(base);
        if (code.isEmpty()) {
            for (int i = 0; i < Resources.getSystem().getConfiguration().getLocales().size(); i++) {
                String language = Resources.getSystem().getConfiguration().getLocales().get(i).getLanguage();
                if (language.equals("zh")) language = "zh-CN";
                if (language.equals("pt")) language = "pt-BR";
                if (language.equals("in")) language = "id";
                if (java.util.Arrays.asList(CODES).contains(language)) {
                    code = language;
                    break;
                }
            }
        }
        if (code.isEmpty()) code = "en";
        load(base, code);
        Locale selected = Locale.forLanguageTag(code);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocales(new LocaleList(selected));
        config.setLayoutDirection(selected);
        return base.createConfigurationContext(config);
    }

    private static synchronized void load(Context context, String code) {
        if (code.equals(loadedCode)) return;
        JSONObject catalog = new JSONObject();
        if (!code.equals("en")) {
            try (InputStream input = context.getAssets().open("locales/" + code + ".json");
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int size;
                while ((size = input.read(buffer)) != -1) output.write(buffer, 0, size);
                catalog = new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
            } catch (Exception exception) {
                android.util.Log.w("AstraPlayer", "Could not load interface language " + code, exception);
            }
        }
        messages = catalog;
        loadedCode = code;
    }

    static String tr(String source) {
        return source == null ? null : messages.optString(source, source);
    }

    static String[] translated(String[] choices) {
        String[] labels = choices.clone();
        for (int i = 0; i < labels.length; i++) labels[i] = tr(labels[i]);
        return labels;
    }
}
