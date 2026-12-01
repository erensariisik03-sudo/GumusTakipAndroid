package com.eren.gumustakip;

/** Fiyat kaynakları. Android'e bağımlı değildir. */
public final class PriceSource {
    public static final String GETIR = "GETIR";
    public static final String KUVEYT = "KUVEYT";
    public static final String PREF_KEY = "price_source";

    private PriceSource() {}

    public static String normalize(String s) { return KUVEYT.equals(s) ? KUVEYT : GETIR; }

    /** CSV'de saklanan kısa kod (eski kayıtlarda sütun yoktur = GetirFinans). */
    public static String code(String s) { return KUVEYT.equals(s) ? "K" : "G"; }

    public static String label(String s) { return KUVEYT.equals(s) ? "Kuveyt Türk" : "GetirFinans"; }
}
