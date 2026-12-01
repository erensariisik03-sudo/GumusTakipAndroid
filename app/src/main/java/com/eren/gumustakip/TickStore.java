package com.eren.gumustakip;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.RandomAccessFile;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fiyat geçmişi diske satır satır eklenir ve ASLA SİLİNMEZ / kısaltılmaz: ts,buy,sell,kaynak
 * (kaynak: G = GetirFinans, K = Kuveyt Türk; eski satırlarda sütun yoktur ve G sayılır).
 * Algoritma ve grafik yalnızca seçili kaynağın kayıtlarını görür, böylece iki kaynak karışmaz.
 */
public final class TickStore {
    public static final String FILE_NAME = "gumus_ticks.csv";
    public static final long KEEP_MEMORY_MS = 8L * 3600_000L;
    private static final int TAIL_READ_BYTES = 1_000_000; // dosyanın sonundan en fazla ~1 MB okunur

    private TickStore() {}

    public static File file(Context c) { return new File(c.getFilesDir(), FILE_NAME); }

    /** Algoritma için belleğe son 8 saati yükler (yalnızca verilen kaynak). Dosyaya DOKUNMAZ. */
    public static synchronized List<TradingAlgorithm.Tick> load(Context c, long now, String sourceCode) {
        List<TradingAlgorithm.Tick> mem = new ArrayList<>();
        for (TradingAlgorithm.Tick t : tail(c, 20_000, sourceCode)) {
            if (t.ts >= now - KEEP_MEMORY_MS && t.ts <= now + 60_000L) mem.add(t);
        }
        return mem;
    }

    /** Grafik için: 'fromTs'den bu yana olan kayıtlar (eskiden yeniye, yalnızca verilen kaynak). */
    public static synchronized List<TradingAlgorithm.Tick> since(Context c, long fromTs, String sourceCode) {
        List<TradingAlgorithm.Tick> out = new ArrayList<>();
        for (TradingAlgorithm.Tick t : tail(c, Integer.MAX_VALUE, sourceCode)) if (t.ts >= fromTs) out.add(t);
        return out;
    }

    /** Dosyadaki SON n kaydı (eskiden yeniye) döndürür. sourceCode null ise tüm kaynaklar. */
    public static synchronized List<TradingAlgorithm.Tick> tail(Context c, int n, String sourceCode) {
        List<TradingAlgorithm.Tick> out = new ArrayList<>();
        File f = file(c);
        if (!f.exists() || f.length() == 0) return out;
        try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
            long len = raf.length();
            long start = Math.max(0, len - TAIL_READ_BYTES);
            raf.seek(start);
            byte[] buf = new byte[(int) (len - start)];
            raf.readFully(buf);
            String[] lines = new String(buf, StandardCharsets.UTF_8).split("\n");
            int first = start > 0 ? 1 : 0; // yarım kalan ilk satırı atla
            for (int i = first; i < lines.length; i++) {
                String[] a = lines[i].split(",");
                if (a.length < 3) continue;
                String src = a.length >= 4 ? a[3].trim() : "G";
                if (sourceCode != null && !sourceCode.equals(src)) continue;
                try {
                    out.add(new TradingAlgorithm.Tick(Long.parseLong(a[0].trim()),
                            Double.parseDouble(a[1].trim()), Double.parseDouble(a[2].trim())));
                } catch (NumberFormatException ignored) { }
            }
        } catch (Exception ignored) { }
        if (out.size() > n) return new ArrayList<>(out.subList(out.size() - n, out.size()));
        return out;
    }

    public static synchronized void append(Context c, TradingAlgorithm.Tick t, String sourceCode) {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(file(c), true), StandardCharsets.UTF_8)) {
            w.write(String.format(Locale.US, "%d,%.4f,%.4f,%s\n", t.ts, t.buy, t.sell, sourceCode));
        } catch (Exception ignored) { }
    }
}
