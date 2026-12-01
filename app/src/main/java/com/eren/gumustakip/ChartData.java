package com.eren.gumustakip;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/** Fiyat kayıtlarından mum (OHLC) verisi üretir. Satış fiyatı esas alınır. Android'e bağımlı değildir. */
public final class ChartData {
    private ChartData() {}

    public static final class Candle {
        public final long ts; public final double o, h, l, c;
        /** +1: bir önceki kapanıştan yüksek (yeşil), -1: düşük (kırmızı), 0: değişmedi (gri). İlk mumda kendi açılışına göre. */
        public final int dir;
        public Candle(long ts, double o, double h, double l, double c, int dir) { this.ts = ts; this.o = o; this.h = h; this.l = l; this.c = c; this.dir = dir; }
    }

    public static final class Stats {
        public final double open, close, high, low, change, pct; public final long from, to;
        Stats(double open, double close, double high, double low, long from, long to) {
            this.open = open; this.close = close; this.high = high; this.low = low; this.from = from; this.to = to;
            this.change = close - open; this.pct = open > 0 ? change / open * 100.0 : 0;
        }
    }

    private static final long[] STEPS_MIN = {1, 2, 5, 10, 15, 30, 60, 120, 240, 480, 1440};

    /** Aralığa yaklaşık 'target' mum sığacak en küçük uygun mum süresi (ms). */
    public static long pickInterval(long rangeMs, int target) {
        double need = rangeMs / 60_000.0 / Math.max(1, target);
        for (long m : STEPS_MIN) if (m >= need) return m * 60_000L;
        return STEPS_MIN[STEPS_MIN.length - 1] * 60_000L;
    }

    /** Boş dilimler atlanır (borsa grafiklerindeki gibi); mumlar yerel saate hizalanır. */
    public static List<Candle> build(List<TradingAlgorithm.Tick> ticks, long fromTs, long intervalMs) {
        List<Candle> out = new ArrayList<>();
        if (ticks == null || ticks.isEmpty() || intervalMs <= 0) return out;
        long curBucket = Long.MIN_VALUE; double o = 0, h = 0, l = 0, c = 0;
        for (TradingAlgorithm.Tick t : ticks) {
            if (t.ts < fromTs) continue;
            long off = TimeZone.getDefault().getOffset(t.ts);
            long b = Math.floorDiv(t.ts + off, intervalMs) * intervalMs - off;
            double p = t.sell;
            if (b != curBucket) {
                if (curBucket != Long.MIN_VALUE) out.add(new Candle(curBucket, o, h, l, c, 0));
                curBucket = b; o = h = l = c = p;
            } else {
                if (p > h) h = p;
                if (p < l) l = p;
                c = p;
            }
        }
        if (curBucket != Long.MIN_VALUE) out.add(new Candle(curBucket, o, h, l, c, 0));
        return link(out);
    }

    /**
     * Borsa grafiklerindeki gibi: her mum bir öncekinin kapanışından açılır (aradaki sıçramalar gövdede görünür)
     * ve rengi, kapanışın bir önceki kapanışa göre durumundan gelir.
     */
    private static List<Candle> link(List<Candle> raw) {
        List<Candle> out = new ArrayList<>();
        double prevClose = Double.NaN;
        for (Candle k : raw) {
            double o = Double.isNaN(prevClose) ? k.o : prevClose;
            double h = Math.max(k.h, o), l = Math.min(k.l, o);
            double ref = Double.isNaN(prevClose) ? k.o : prevClose;
            int dir = k.c > ref + 1e-9 ? 1 : k.c < ref - 1e-9 ? -1 : 0;
            out.add(new Candle(k.ts, o, h, l, k.c, dir));
            prevClose = k.c;
        }
        return out;
    }

    public static Stats stats(List<Candle> cs) {
        if (cs == null || cs.isEmpty()) return null;
        double hi = -1e18, lo = 1e18;
        for (Candle k : cs) { if (k.h > hi) hi = k.h; if (k.l < lo) lo = k.l; }
        return new Stats(cs.get(0).o, cs.get(cs.size() - 1).c, hi, lo, cs.get(0).ts, cs.get(cs.size() - 1).ts);
    }
}
