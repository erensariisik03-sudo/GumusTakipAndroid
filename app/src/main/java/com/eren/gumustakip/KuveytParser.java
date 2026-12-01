package com.eren.gumustakip;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Kuveyt Türk gram gümüş fiyatını sayfa METNİNDEN okur (HTML sınıf adlarına bağlı değildir).
 * Android ve Jsoup'a bağımlı değildir, kolay test edilir.
 */
public final class KuveytParser {
    private static final String NUM = "(\\d{1,4}(?:\\.\\d{3})*,\\d{2,4})";
    /** Sayfanın ana başlığındaki "Alış / Satış 68,13 / 69,92" bloğu. */
    private static final Pattern HEADLINE = Pattern.compile("Alış\\s*/\\s*Satış\\s+" + NUM + "\\s*/\\s*" + NUM);
    /** Yedek: banka tablosundaki "Kuveyt Türk 68,13 69,92 1,79 %2,63" satırı. */
    private static final Pattern ROW = Pattern.compile("Kuveyt\\s*Türk\\s+" + NUM + "\\s+" + NUM + "\\s+\\d");

    private KuveytParser() {}

    /** {ilk sayı, ikinci sayı} döndürür; bulunamazsa null. Hangisinin alış/satış olduğu çağıran tarafça sıralanır. */
    public static double[] parse(String text) {
        if (text == null) return null;
        Matcher m = HEADLINE.matcher(text);
        if (!m.find()) { m = ROW.matcher(text); if (!m.find()) return null; }
        try {
            return new double[]{num(m.group(1)), num(m.group(2))};
        } catch (NumberFormatException e) { return null; }
    }

    private static double num(String s) { return Double.parseDouble(s.replace(".", "").replace(',', '.')); }
}
