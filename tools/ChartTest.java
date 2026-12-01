import com.eren.gumustakip.*;
import java.util.*;

/** Android gerektirmeyen küçük testler: Kuveyt ayrıştırıcı + mum üretimi. */
public class ChartTest {
    static int fail = 0;
    static void check(boolean ok, String name) { System.out.println((ok ? "OK   " : "FAIL ") + name); if (!ok) fail++; }

    public static void main(String[] a) {
        // doviz.com sayfa metni (gerçek sayfadan)
        String page = "Gram Gümüş Kuveyt Türk Gram Gümüş Son (11:25) 69,92 %-3,30 (-2,39) Alış / Satış 68,13 / 69,92 "
                + "1 yıl önce ... Banka Alış Satış Makas Makas(%) Harem 65,70 73,97 8,27 %12,60 Kuveyt Türk 68,13 69,92 1,79 %2,63 Misyon Bank 67,93 69,48 1,55 %2,28";
        double[] p = KuveytParser.parse(page);
        check(p != null && p[0] == 68.13 && p[1] == 69.92, "baslik blogu");
        String rowOnly = "Harem 65,70 73,97 8,27 %12,60 Kuveyt Türk 68,13 69,92 1,79 %2,63";
        p = KuveytParser.parse(rowOnly);
        check(p != null && p[0] == 68.13 && p[1] == 69.92, "tablo satiri (yedek)");
        check(KuveytParser.parse("alakasiz metin 12,34") == null, "bulunamazsa null");
        p = KuveytParser.parse("Alış / Satış 1.234,50 / 1.240,75");
        check(p != null && p[0] == 1234.50 && p[1] == 1240.75, "binlik ayraci");

        // 3 saatlik sentetik veri, 1 dk aralik
        List<TradingAlgorithm.Tick> t = new ArrayList<>();
        long t0 = 1_700_000_000_000L; double pr = 80;
        for (int i = 0; i < 180; i++) { pr += (i < 90 ? 0.02 : -0.03); t.add(new TradingAlgorithm.Tick(t0 + i * 60_000L, pr + 1, pr)); }
        long iv = ChartData.pickInterval(3 * 3600_000L, 100);
        check(iv == 2 * 60_000L, "aralik secimi 3s -> 2 dk (" + iv / 60000 + ")");
        List<ChartData.Candle> cs = ChartData.build(t, t0, 15 * 60_000L);
        check(cs.size() >= 12 && cs.size() <= 13, "15 dk mum sayisi " + cs.size());
        boolean ohlc = true;
        for (ChartData.Candle k : cs) ohlc &= k.h >= Math.max(k.o, k.c) - 1e-9 && k.l <= Math.min(k.o, k.c) + 1e-9;
        check(ohlc, "OHLC tutarli (high>=max(o,c), low<=min(o,c))");
        check(cs.get(0).dir > 0 && cs.get(cs.size() - 1).dir < 0, "ilk mum yesil, son mum kirmizi");
        boolean linked = true;
        for (int i = 1; i < cs.size(); i++) linked &= Math.abs(cs.get(i).o - cs.get(i - 1).c) < 1e-9;
        check(linked, "her mum oncekinin kapanisindan acilir");
        List<TradingAlgorithm.Tick> flat = new ArrayList<>();
        for (int i = 0; i < 30; i++) flat.add(new TradingAlgorithm.Tick(t0 + i * 60_000L, 81, 80));
        List<ChartData.Candle> fc = ChartData.build(flat, t0, 10 * 60_000L);
        check(fc.size() >= 3 && fc.get(1).dir == 0 && fc.get(2).dir == 0, "degismeyen mum gri (dir=0)");
        List<TradingAlgorithm.Tick> jump = new ArrayList<>();
        jump.add(new TradingAlgorithm.Tick(t0, 81, 80)); jump.add(new TradingAlgorithm.Tick(t0 + 15 * 60_000L, 82, 81));
        List<ChartData.Candle> jc = ChartData.build(jump, t0, 10 * 60_000L);
        check(jc.size() == 2 && jc.get(1).o == 80 && jc.get(1).c == 81 && jc.get(1).dir > 0 && jc.get(1).l == 80, "sicrama govdede gorunur, yesil");
        ChartData.Stats s = ChartData.stats(cs);
        check(s != null && Math.abs(s.close - t.get(179).sell) < 1e-9 && s.high >= s.low, "istatistik");
        check(ChartData.build(new ArrayList<>(), 0, 60000).isEmpty() && ChartData.stats(new ArrayList<>()) == null, "bos veri");
        // bosluk (piyasa kapali) atlanir
        List<TradingAlgorithm.Tick> g = new ArrayList<>();
        g.add(new TradingAlgorithm.Tick(t0, 81, 80)); g.add(new TradingAlgorithm.Tick(t0 + 5 * 3600_000L, 82, 81));
        check(ChartData.build(g, 0, 15 * 60_000L).size() == 2, "bosluk atlanir");
        System.out.println(fail == 0 ? "TUM TESTLER GECTI" : fail + " TEST BASARISIZ");
        System.exit(fail == 0 ? 0 : 1);
    }
}
