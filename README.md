# Gümüş Takip

Android uygulaması **GetirFinans XAG** veya **Kuveyt Türk gram gümüş** fiyatlarını (ekrandan seçilir) izler ve fiyat **hızına** dayalı, açıklanabilir, kural tabanlı al/sat önerileri üretir. Yapay zekâ / API anahtarı yoktur. İşlem otomatik yapılmaz.

## Fiyat kaynağı
- **GetirFinans:** getirfinans.com sayfasından okunur (eskisi gibi).
- **Kuveyt Türk:** `altin.doviz.com/kuveyt-turk/gumus` sayfasındaki Kuveyt Türk alış/satış değeri okunur (`KuveytParser.java`, sayfa metninden; HTML sınıf adlarına bağlı değildir). Değer doviz.com'un sağladığı banka kurudur; bankanın kendi ekranından saniyeler farklı olabilir.
- Kaynak değişince bekleyen öneri ve 1 TL çapası temizlenir. `gumus_ticks.csv` 4. sütunda kaynağı tutar (G / K, eski satırlar G sayılır); algoritma ve grafik yalnızca seçili kaynağın kayıtlarını kullanır.

## Grafik
Ana ekrandaki **FİYAT GRAFİĞİ** kartı: mum (OHLC) veya çizgi; **yeşil = artış, kırmızı = düşüş**. Aralıklar 1S / 4S / 1G / 3G / 7G, mum süresi otomatik seçilir. Dokununca mumun A/Y/D/K değerleri görünür. **GRAFİĞİ PNG PAYLAŞ** başlık ve sayılar (açılış, kapanış, en yüksek, en düşük, değişim) yazılı bir görsel üretir; bir yapay zekâya gönderip eğilim yorumlatılabilir. Grafik satış fiyatını çizer. Not: yapay zekâ grafiğin şeklini yorumlar, geleceği bilemez.

## Nasıl çalışır
- **1 TL bildirimi:** Son bildirimden bu yana fiyat 1 TL artar/azalırsa bildirim gelir (son 15 dk hızı + başlangıçtan K/Z ile).
- **Fiyat geçmişi:** Her fiyat `gumus_ticks.csv` dosyasına eklenir ve **hiç silinmez**. Ekrandaki tablo son 1000 kaydı gösterir, yeni satır en alta eklenir. Günlük TXT gün değişince tarihli arşive taşınır, arşivler silinmez.
- **Algoritma** (`TradingAlgorithm.java`): 10/30/60 dk eğimlerin (TL/saat) aynı yönde olmasını ister. Alış-satış farkını (spread) hesaba katar; hareket spread'i aşmıyorsa öneri üretmez.
  - **SAT:** teyitli düşüş + zirveden geri çekilme. Kârdayken daha erken çıkar, zarardayken yalnızca güçlü düşüşte önerir.
  - **AL:** teyitli yükseliş veya büyük düşüş sonrası toparlanma. Son 4 saatte sattığından pahalıya geri alım önermez.
  - **Miktar:** hiçbir zaman 1/4'ten küçük, 1/2'den büyük değil. Hız yüksekse 1/2, değilse 1/4. AL miktarı girilen nakdin 1/4 veya 1/2'si üzerinden gram olarak yazılır.
  - İki işlem arasında en az 60 dk beklenir (spread kaybını sınırlamak için).
- **Öneri akışı:** Bildirim gelir → uygulamada "işlemi yaptın mı?" sorulur.
  - *Evet:* gerçek miktar ve fiyat girilir, 5 dk sonra yeni miktarla algoritma yeniden devreye girer.
  - *Hayır:* 20 dk sonra güncel duruma göre yeniden değerlendirilir.
  - *Cevap yok:* öneri hâlâ geçerliyse 15 dk'da bir hatırlatılır; 10 dk boyunca geçersizse iptal edilir.
- **K/Z:** Eldeki miktarın K/Z'si, gerçekleşmiş K/Z, **başlangıçtan beri toplam K/Z** (ilk girilen miktar ve maliyet + tüm al/satlar) ve "hiç satmasaydın" karşılaştırması gösterilir.

## Piyasa saatleri (`MarketSchedule.java`, Türkiye saati)
- **Hafta sonu dahil takip hiç durmaz.** Piyasanın kapalı olduğu takvimden değil fiyattan anlaşılır (aşağıya bak).
- **Hafta içi gece (00:00-07:00):** 5 dakikada bir kontrol, öneri ve bildirim yok (fiyatlar yine kaydedilir). Gece de öneri istersen `NIGHT_SIGNALS = true`.
- **Fiyattan tespit:** Site piyasa kapalıyken anormal fiyat gösterirse (ör. 150 / 50, alış-satış farkı 10 TL'den büyük) uygulama bunu hata saymaz, "piyasa kapalı" durumuna geçer ve 10 dakikada bir tekrar bakar. Resmî açılış/kapanış saatleri takvimde yoktur; bu yüzden Cuma akşamı ve Pazar gecesi bu tespit devreye girer.

## Bildirim denemesi
Ana ekrandaki **TEST BİLDİRİMİ GÖNDER** düğmesi, bildirim sisteminin çalıştığını gerçek öneri beklemeden kontrol eder (hiçbir şey kaydedilmez).

## Ayarlar
Eşikler `TradingAlgorithm.java` en üstündeki sabitlerdedir (`SPREAD_FACTOR`, `DIST_*`, `MIN_TRADE_GAP_MIN`, `FRACTION_*`).

## Test / simülasyon
`tools/ChartTest.java` Kuveyt ayrıştırıcıyı ve mum üretimini Android olmadan dener:
```
javac -d out app/src/main/java/com/eren/gumustakip/{TradingAlgorithm,Fmt,PriceSource,KuveytParser,ChartData}.java tools/ChartTest.java
java -cp out ChartTest
```
`tools/Sim.java` algoritmayı sentetik fiyat serilerinde dener (Android gerekmez):
```
javac -d out app/src/main/java/com/eren/gumustakip/TradingAlgorithm.java app/src/main/java/com/eren/gumustakip/Fmt.java tools/Sim.java
java -cp out Sim
```
Gerçek veriyle denemek için uygulamadan paylaşılan `gumus_ticks.csv` kullanılabilir.

## Not
Bu bir sezgisel kural sistemidir; geçmiş fiyatlar geleceği garanti etmez ve **kâr garantisi vermez**. Önerilerin yatırım tavsiyesi niteliği yoktur. Fiyat sağlayıcının alış/satış değerleri kullanılır; gerçek kuyumcu/banka makası ve ücretler sonucu değiştirebilir.

## Simge / kapak
`python3 tools/make_art.py` (Pillow + numpy) kapak görselini ve uygulama simgelerini yeniden üretir.
