package com.eren.gumustakip;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Borsa tarzı fiyat grafiği: mum (OHLC) veya çizgi. Artış YEŞİL, düşüş KIRMIZI.
 * Ekrana ve PNG'ye aynı kodla çizilir (ölçek çarpanı 's' ile). Dokununca mumun değerleri görünür.
 */
public class ChartView extends View {
    public static final int UP = Color.rgb(38, 194, 129);
    public static final int DOWN = Color.rgb(239, 83, 80);
    private static final int BG = Color.rgb(16, 22, 32);
    public static final int FLAT = Color.rgb(140, 150, 165);
    private static final int GRID = Color.rgb(40, 50, 64);
    private static final int TEXT = Color.rgb(170, 180, 195);

    private List<ChartData.Candle> candles = new ArrayList<>();
    private boolean lineMode = false;
    private int sel = -1;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ChartView(Context c) { super(c); }

    public void setData(List<ChartData.Candle> data, boolean line) {
        candles = data == null ? new ArrayList<ChartData.Candle>() : data;
        lineMode = line;
        sel = -1;
        invalidate();
    }

    // ------------------------------------------------------------------ ekran

    @Override protected void onDraw(Canvas cv) {
        float d = getResources().getDisplayMetrics().density;
        draw(cv, 0, 0, getWidth(), getHeight(), d, sel);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (candles.isEmpty()) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE: {
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                float d = getResources().getDisplayMetrics().density;
                float left = 8 * d, right = getWidth() - 54 * d;
                float slot = (right - left) / candles.size();
                int i = (int) ((e.getX() - left) / slot);
                sel = Math.max(0, Math.min(candles.size() - 1, i));
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                sel = -1;
                invalidate();
                return true;
        }
        return super.onTouchEvent(e);
    }

    // ------------------------------------------------------------------ PNG

    /**
     * Başlık + istatistik + grafik içeren paylaşılabilir görsel üretir. Yapay zekâ gibi araçlar
     * için sayılar görselin üstüne de yazılır.
     */
    public Bitmap export(String title, String statsLine1, String statsLine2, String rangeLine, int widthPx) {
        float s = widthPx / 360f;
        int headerH = (int) (86 * s), chartH = (int) (300 * s);
        Bitmap bmp = Bitmap.createBitmap(widthPx, headerH + chartH, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        p.setStyle(Paint.Style.FILL);
        p.setColor(BG);
        cv.drawRect(0, 0, widthPx, headerH + chartH, p);

        ChartData.Stats st = ChartData.stats(candles);
        int dirColor = st == null || st.change >= 0 ? UP : DOWN;
        p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setColor(Color.WHITE);
        p.setTextSize(14 * s);
        cv.drawText(title, 10 * s, 24 * s, p);
        p.setTextSize(11 * s);
        p.setColor(dirColor);
        cv.drawText(statsLine1, 10 * s, 44 * s, p);
        p.setTypeface(Typeface.DEFAULT);
        p.setColor(TEXT);
        cv.drawText(statsLine2, 10 * s, 62 * s, p);
        p.setTextSize(9.5f * s);
        cv.drawText(rangeLine, 10 * s, 78 * s, p);

        draw(cv, 0, headerH, widthPx, chartH, s, -1);
        return bmp;
    }

    // ------------------------------------------------------------------ çizim

    /** (x0,y0) köşesinden w×h alana çizer. s: dp→px çarpanı. */
    private void draw(Canvas cv, float x0, float y0, float w, float h, float s, int selIdx) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(BG);
        cv.drawRect(x0, y0, x0 + w, y0 + h, p);

        float L = x0 + 8 * s, R = x0 + w - 54 * s, T = y0 + 10 * s, B = y0 + h - 22 * s;
        if (candles.isEmpty()) {
            p.setColor(TEXT);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(13 * s);
            p.setTypeface(Typeface.DEFAULT);
            cv.drawText("Bu aralıkta veri yok.", x0 + w / 2, y0 + h / 2, p);
            return;
        }

        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (ChartData.Candle c : candles) { if (c.l < lo) lo = c.l; if (c.h > hi) hi = c.h; }
        if (hi - lo < 0.02) { hi += 0.5; lo -= 0.5; }
        double pad = (hi - lo) * 0.06;
        lo -= pad; hi += pad;

        // ızgara + fiyat etiketleri (sağda)
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(10 * s);
        p.setStrokeWidth(Math.max(1f, 0.6f * s));
        for (int i = 0; i <= 4; i++) {
            float y = T + (B - T) * i / 4f;
            p.setColor(GRID);
            cv.drawLine(L, y, R, y, p);
            p.setColor(TEXT);
            p.setTextAlign(Paint.Align.LEFT);
            cv.drawText(Fmt.n2(hi - (hi - lo) * i / 4.0), R + 4 * s, y + 3.5f * s, p);
        }

        int n = candles.size();
        float slot = (R - L) / n;

        if (lineMode) {
            p.setStrokeWidth(2f * s);
            p.setStrokeCap(Paint.Cap.ROUND);
            if (n == 1) {
                p.setColor(UP);
                cv.drawCircle(L + slot / 2, yOf(candles.get(0).c, lo, hi, T, B), 2.5f * s, p);
            }
            for (int i = 1; i < n; i++) {
                ChartData.Candle a = candles.get(i - 1), b = candles.get(i);
                p.setColor(b.c >= a.c ? UP : DOWN); // her çizgi parçası: yükseldiyse yeşil, düştüyse kırmızı
                cv.drawLine(L + slot * (i - 0.5f), yOf(a.c, lo, hi, T, B), L + slot * (i + 0.5f), yOf(b.c, lo, hi, T, B), p);
            }
            p.setStrokeCap(Paint.Cap.BUTT);
        } else {
            float bw = Math.min(Math.max(1.5f * s, slot * 0.7f), 14 * s);
            for (int i = 0; i < n; i++) {
                ChartData.Candle c = candles.get(i);
                float xc = L + slot * (i + 0.5f);
                p.setColor(colorOf(c));
                p.setStrokeWidth(Math.max(1f, 1f * s));
                cv.drawLine(xc, yOf(c.h, lo, hi, T, B), xc, yOf(c.l, lo, hi, T, B), p);
                float yo = yOf(c.o, lo, hi, T, B), yc = yOf(c.c, lo, hi, T, B);
                float top = Math.min(yo, yc), bot = Math.max(yo, yc);
                if (bot - top < 1.5f * s) { float m = (top + bot) / 2; top = m - 0.75f * s; bot = m + 0.75f * s; }
                p.setStyle(Paint.Style.FILL);
                cv.drawRect(xc - bw / 2, top, xc + bw / 2, bot, p);
            }
        }

        // son fiyat çizgisi + etiket (genel yöne göre renk)
        ChartData.Candle last = candles.get(n - 1);
        int dir = last.c >= candles.get(0).o ? UP : DOWN;
        float yl = yOf(last.c, lo, hi, T, B);
        p.setColor(dir);
        p.setStrokeWidth(Math.max(1f, 0.8f * s));
        p.setPathEffect(new DashPathEffect(new float[]{4 * s, 3 * s}, 0));
        cv.drawLine(L, yl, R, yl, p);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        cv.drawRect(R + 1 * s, yl - 7 * s, x0 + w - 1 * s, yl + 7 * s, p);
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.LEFT);
        cv.drawText(Fmt.n2(last.c), R + 4 * s, yl + 3.5f * s, p);

        // zaman etiketleri
        p.setTypeface(Typeface.DEFAULT);
        p.setColor(TEXT);
        p.setTextAlign(Paint.Align.CENTER);
        boolean multiDay = candles.get(n - 1).ts - candles.get(0).ts > 26L * 3600_000L;
        SimpleDateFormat tf = new SimpleDateFormat(multiDay ? "dd.MM HH:mm" : "HH:mm", Locale.getDefault());
        int labels = Math.min(4, n);
        for (int k = 0; k < labels; k++) {
            int i = labels == 1 ? 0 : Math.round((n - 1) * k / (float) (labels - 1));
            float xc = L + slot * (i + 0.5f);
            float half = (multiDay ? 30 : 16) * s;
            xc = Math.max(L + half, Math.min(R - half, xc));
            cv.drawText(tf.format(new Date(candles.get(i).ts)), xc, B + 14 * s, p);
        }

        // dokunulan mum: dikey çizgi + değerler
        if (selIdx >= 0 && selIdx < n) {
            ChartData.Candle c = candles.get(selIdx);
            float xc = L + slot * (selIdx + 0.5f);
            p.setColor(Color.argb(160, 255, 255, 255));
            p.setStrokeWidth(Math.max(1f, 0.8f * s));
            cv.drawLine(xc, T, xc, B, p);

            String l1 = new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(new Date(c.ts));
            String l2 = lineMode ? "Fiyat " + Fmt.n2(c.c)
                    : "A " + Fmt.n2(c.o) + "  Y " + Fmt.n2(c.h) + "  D " + Fmt.n2(c.l) + "  K " + Fmt.n2(c.c);
            p.setTextSize(10.5f * s);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            float bw2 = Math.max(p.measureText(l1), p.measureText(l2)) + 12 * s;
            float bx = xc < (L + R) / 2 ? R - bw2 : L; // çizginin karşı tarafına koy
            float by = T + 2 * s;
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(220, 30, 40, 55));
            cv.drawRect(bx, by, bx + bw2, by + 34 * s, p);
            p.setTextAlign(Paint.Align.LEFT);
            p.setColor(Color.WHITE);
            cv.drawText(l1, bx + 6 * s, by + 13 * s, p);
            p.setColor(colorOf(c));
            cv.drawText(l2, bx + 6 * s, by + 27 * s, p);
        }
        p.setTypeface(Typeface.DEFAULT);
    }

    private static int colorOf(ChartData.Candle c) { return c.dir > 0 ? UP : c.dir < 0 ? DOWN : FLAT; }

    private static float yOf(double v, double lo, double hi, float T, float B) {
        return (float) (B - (v - lo) / (hi - lo) * (B - T));
    }
}
