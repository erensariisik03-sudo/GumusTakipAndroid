package com.eren.gumustakip;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GetirFinans XAG fiyat çekicisi.
 * Python scraper ile aynı temel yaklaşımı kullanır:
 * XAG/Gümüş içeren satır -> belirli span'lerdeki ilk iki fiyat -> büyük ALIŞ, küçük SATIŞ.
 */
public final class PriceTracker {
    private static final String URL_STR = "https://www.getirfinans.com/doviz-islemleri/";
    private static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    private static final Pattern PRICE_PATTERN = Pattern.compile("\\d{2,3}[\\.,]\\d{2,4}");
    private static final Pattern PRICE_RANGE_PATTERN = Pattern.compile("^\\d{2,3}(?:[\\.,]\\d{2,4})?$");

    /** Gram gümüş için makul fiyat aralığı (TL). Yüzde değişimi gibi sayıları fiyat sanmamak için sınırlıdır. */
    public static final double PRICE_MIN = 30.0;
    public static final double PRICE_MAX = 500.0;
    private static final String KUVEYT_URL = "https://altin.doviz.com/kuveyt-turk/gumus";

    /** Alış-satış farkı bundan büyükse (TL) bu gerçek fiyat değil, piyasa kapalıyken görünen anormal değerdir. */
    public static final double MAX_SPREAD_TL = 10.0;

    private PriceTracker() {}

    /** Seçili kaynaktan (PriceSource.GETIR / KUVEYT) güncel alış-satış fiyatını çeker. */
    public static Result fetch(String source) throws Exception {
        return PriceSource.KUVEYT.equals(source) ? fetchKuveyt() : fetchGetir();
    }

    private static Document download(String url) throws Exception {
        return Jsoup.connect(url)
                .userAgent(USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8")
                .header("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7")
                .header("Cache-Control", "no-cache")
                .header("Pragma", "no-cache")
                .timeout(15000)
                .get();
    }

    /** Kuveyt Türk gram gümüş (doviz.com sayfasından). Sayfa metninden okunur, sınıf adlarına bağlı değildir. */
    private static Result fetchKuveyt() throws Exception {
        Document doc = download(KUVEYT_URL);
        String text = doc.body() != null ? doc.body().text() : doc.text();
        double[] p = KuveytParser.parse(text);
        if (p == null) throw new Exception("Kuveyt Türk gümüş fiyatı sayfada bulunamadı.");
        double hi = Math.max(p[0], p[1]), lo = Math.min(p[0], p[1]);
        if (hi - lo > MAX_SPREAD_TL) throw new MarketClosedException("site " + Fmt.n2(hi) + " / " + Fmt.n2(lo) + " gösteriyor");
        if (lo <= PRICE_MIN || hi >= PRICE_MAX || hi == lo) throw new Exception("Kuveyt Türk fiyatı makul aralık dışında: " + hi + " / " + lo);
        return new Result(hi, lo);
    }

    private static Result fetchGetir() throws Exception {
        Document doc = download(URL_STR);

        // XAG/Gümüş geçen ELEMENTLERİN İÇİNDEN EN KÜÇÜĞÜNÜ (satırın kendisini) seç.
        // Eski sürüm belge sırasındaki ilk (en dıştaki) div'i alıyordu; o div tüm sayfayı kapsadığı için
        // sayfadaki ilk iki fiyat (başka bir döviz/emtia) yanlışlıkla gümüş sanılabiliyordu.
        Result bestResult = null;
        int bestLen = Integer.MAX_VALUE;
        for (Element row : doc.select("div, tr, li, a, section, article")) {
            String rowText = row.text();
            int len = rowText.length();
            if (len >= bestLen) continue;
            String lower = rowText.toLowerCase(Locale.ROOT);
            if (!(rowText.contains("XAG") || lower.contains("gümüş"))) continue;

            Elements spans = row.select("span[class*=text-b2], span[class*=font-semibold]");
            List<Double> prices = extractValidPrices(spans, 2);
            Result result = normalizeFirstTwo(prices);
            if (result != null) { bestResult = result; bestLen = len; }
        }
        if (bestResult != null) return bestResult;

        // Geçerli fiyat çifti yok: piyasa kapalıyken site anormal bir çift gösterebilir (ör. 150 / 50).
        // Gümüş satırındaki iki sayı birbirinden MAX_SPREAD_TL'den fazla farklıysa bunu hata değil "piyasa kapalı" say.
        int closedLen = Integer.MAX_VALUE;
        double closedLo = 0, closedHi = 0;
        for (Element row : doc.select("div, tr, li, a, section, article")) {
            String rowText = row.text();
            int len = rowText.length();
            if (len >= closedLen) continue;
            if (!(rowText.contains("XAG") || rowText.toLowerCase(Locale.ROOT).contains("gümüş"))) continue;
            List<Double> any = extractAnyNumbers(row.select("span[class*=text-b2], span[class*=font-semibold]"), 2);
            if (any.size() == 2 && any.get(0) > 0 && any.get(1) > 0) {
                closedLen = len;
                closedHi = Math.max(any.get(0), any.get(1));
                closedLo = Math.min(any.get(0), any.get(1));
            }
        }
        if (closedLen != Integer.MAX_VALUE && closedHi - closedLo > MAX_SPREAD_TL) {
            throw new MarketClosedException("site " + Fmt.n2(closedHi) + " / " + Fmt.n2(closedLo) + " gösteriyor");
        }

        // Yedek: Python kodundaki genel metin taramasına benzer şekilde Gümüş/XAG'den sonra gelen ilk iki sayı.
        String bodyText = doc.body() != null ? doc.body().text() : doc.text();
        List<String> textList = new ArrayList<>();
        for (String token : bodyText.split("\\s+")) {
            if (token != null && !token.trim().isEmpty()) textList.add(token.trim());
        }
        for (int i = 0; i < textList.size(); i++) {
            String token = textList.get(i) == null ? "" : textList.get(i).trim();
            String upper = token.toUpperCase(Locale.ROOT);
            if (!(upper.equals("GÜMÜŞ") || upper.equals("XAG"))) continue;

            List<Double> prices = new ArrayList<>();
            for (int j = 1; j <= 14 && i + j < textList.size(); j++) {
                Matcher matcher = PRICE_PATTERN.matcher(textList.get(i + j) == null ? "" : textList.get(i + j));
                if (matcher.find()) {
                    Double value = parsePrice(matcher.group());
                    if (value != null) {
                        prices.add(value);
                        if (prices.size() == 2) break;
                    }
                }
            }
            Result result = normalizeFirstTwo(prices);
            if (result != null) return result;
        }

        throw new Exception("Sayfada Gümüş/XAG için iki geçerli fiyat bulunamadı.");
    }

    private static List<Double> extractValidPrices(Elements elements, int maxCount) {
        List<Double> prices = new ArrayList<>();
        for (Element element : elements) {
            Matcher matcher = PRICE_PATTERN.matcher(element.text());
            while (matcher.find()) {
                Double value = parsePrice(matcher.group());
                if (value != null) {
                    prices.add(value);
                    if (prices.size() >= maxCount) return prices;
                }
            }
        }
        return prices;
    }

    /** Aralık kontrolü yapmadan ilk sayıları okur (yalnızca piyasa-kapalı tespiti için). */
    private static List<Double> extractAnyNumbers(Elements elements, int maxCount) {
        List<Double> out = new ArrayList<>();
        for (Element element : elements) {
            Matcher matcher = PRICE_PATTERN.matcher(element.text());
            while (matcher.find()) {
                try {
                    String n = matcher.group();
                    if (n.contains(",")) n = n.replace(".", "").replace(',', '.');
                    out.add(Double.parseDouble(n));
                    if (out.size() >= maxCount) return out;
                } catch (NumberFormatException ignored) { }
            }
        }
        return out;
    }

    /** Büyük sayı ALIŞ, küçük sayı SATIŞ. Sıralama kaynağın sırasından bağımsızdır. */
    private static Result normalizeFirstTwo(List<Double> prices) {
        if (prices == null || prices.size() < 2) return null;
        double first = prices.get(0);
        double second = prices.get(1);
        if (first == second) return null;
        return first >= second ? new Result(first, second) : new Result(second, first);
    }

    private static Double parsePrice(String raw) {
        try {
            String normalized = raw.trim();
            // Türkçe biçim: 123,4567 -> 123.4567. Binlik ayraçlı format da güvenli şekilde ele alınır.
            if (normalized.contains(",")) {
                normalized = normalized.replace(".", "").replace(',', '.');
            }
            double value = Double.parseDouble(normalized);
            if (value > PRICE_MIN && value < PRICE_MAX && PRICE_RANGE_PATTERN.matcher(raw.trim()).find()) {
                return value;
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /** Site piyasa kapalıyken gösterdiği anormal fiyat çiftini verdi. Hata değildir. */
    public static final class MarketClosedException extends Exception {
        public MarketClosedException(String message) { super(message); }
    }

    public static final class Result {
        public final double buy;  // Her zaman yüksek olan fiyat.
        public final double sell; // Her zaman düşük olan fiyat.

        public Result(double buy, double sell) {
            this.buy = buy;
            this.sell = sell;
        }
    }
}
