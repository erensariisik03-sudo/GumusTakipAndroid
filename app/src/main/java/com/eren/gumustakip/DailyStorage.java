package com.eren.gumustakip;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Günlük TXT kaydını yönetir. Gün değişince dosya SİLİNMEZ, tarihli arşive taşınır
 * (gumus_fiyat_YYYY-MM-DD.txt) ve arşivler ASLA temizlenmez.
 * Fiyat geçmişi (TickStore) ve portföy ayarları gün değişiminden etkilenmez.
 */
public final class DailyStorage {
    private static final String PREFS = "gumus";
    private static final String DAY_KEY = "data_day";
    private static final String HISTORY_FILE = "gumus_fiyat_gecmisi.txt";

    private DailyStorage() {}

    public static synchronized void ensureToday(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        String savedDay = prefs.getString(DAY_KEY, "");
        if (today.equals(savedDay)) return;

        prefs.edit().putString(DAY_KEY, today).apply();

        File history = new File(context.getFilesDir(), HISTORY_FILE);
        if (history.exists() && history.length() > 0) {
            // Kayıt hangi güne aitse o tarihle arşivlenir (ilk kurulumda dosyanın son değişme günü).
            String day = savedDay.isEmpty()
                    ? new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(history.lastModified()))
                    : savedDay;
            File archive = new File(context.getFilesDir(), "gumus_fiyat_" + day + ".txt");
            if (archive.exists()) archive = new File(context.getFilesDir(), "gumus_fiyat_" + day + "_" + System.currentTimeMillis() + ".txt");
            //noinspection ResultOfMethodCallIgnored
            history.renameTo(archive);
        }
    }

    public static File getHistoryFile(Context context) {
        return new File(context.getFilesDir(), HISTORY_FILE);
    }
}
