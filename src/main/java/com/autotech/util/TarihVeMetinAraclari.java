package com.autotech.util;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/**
 * Tarih-saat biçimlendirme/çözümleme, teslim süresi ve gecikme metni üretimi,
 * para birimi formatlama ve plaka/şasi/dosya metin temizleme araçlarını sağlar.
 */
public final class TarihVeMetinAraclari {

    public static final Locale TR_LOCALE = Locale.forLanguageTag("tr-TR");
    public static final DateTimeFormatter EKRAN_TARIH_SAAT_FORMATI = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    public static final DateTimeFormatter ISO_TARIH_SAAT_FORMATI = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    public static final DateTimeFormatter DOSYA_AD_TARIH_FORMATI = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private TarihVeMetinAraclari() {
        // Utility sınıfı doğrudan örneklenmez.
    }

    /**
     * LocalDateTime değerini kullanıcı dostu "dd.MM.yyyy HH:mm" biçiminde döndürür.
     */
    public static String tarihSaatFormatla(LocalDateTime tarihSaat) {
        return tarihSaat == null ? "-" : tarihSaat.format(EKRAN_TARIH_SAAT_FORMATI);
    }

    /**
     * LocalDateTime değerini dosya/veritabanı saklama için ISO-8601 metnine çevirir.
     */
    public static String isoTarihSaatFormatla(LocalDateTime tarihSaat) {
        return tarihSaat == null ? "" : tarihSaat.format(ISO_TARIH_SAAT_FORMATI);
    }

    /**
     * ISO-8601 veya "dd.MM.yyyy HH:mm" formatındaki metni LocalDateTime nesnesine çevirir.
     */
    public static LocalDateTime tarihSaatCozumle(String metin) {
        if (metinBosMu(metin) || "-".equals(metin.trim())) {
            return null;
        }
        String temiz = metin.trim();
        try {
            return LocalDateTime.parse(temiz, ISO_TARIH_SAAT_FORMATI);
        } catch (DateTimeParseException ilkHata) {
            return LocalDateTime.parse(temiz, EKRAN_TARIH_SAAT_FORMATI);
        }
    }

    /**
     * Tahmini teslim tarihine göre kalan süreyi veya gecikme süresini okunabilir Türkçe metin olarak döndürür.
     */
    public static String kalanVeyaGecikmeMetni(LocalDateTime tahminiTeslim, boolean gecikmeKontroluneTabi) {
        if (!gecikmeKontroluneTabi) {
            return "Tamamlandı / Kapalı";
        }
        if (tahminiTeslim == null) {
            return "Teslim tarihi belirlenmedi";
        }
        LocalDateTime simdi = LocalDateTime.now();
        if (simdi.isAfter(tahminiTeslim)) {
            Duration gecikme = Duration.between(tahminiTeslim, simdi);
            return "GECİKTİ (" + sureMetni(gecikme) + ")";
        }
        Duration kalan = Duration.between(simdi, tahminiTeslim);
        return "Kalan: " + sureMetni(kalan);
    }

    private static String sureMetni(Duration sure) {
        long toplamDakika = Math.max(0, sure.toMinutes());
        long gun = toplamDakika / (24 * 60);
        long saat = (toplamDakika % (24 * 60)) / 60;
        long dakika = toplamDakika % 60;

        StringBuilder sb = new StringBuilder();
        if (gun > 0) {
            sb.append(gun).append(" gün ");
        }
        if (saat > 0 || gun > 0) {
            sb.append(saat).append(" sa ");
        }
        sb.append(dakika).append(" dk");
        return sb.toString().trim();
    }

    /**
     * Tutarı Türk Lirası biçiminde (ör. "12.450,00 TL") formatlar.
     */
    public static String paraFormatla(double tutar) {
        return paraFormatla(tutar, "TL");
    }

    /**
     * Tutarı belirtilen para birimi sembolüyle formatlayan overloaded yardımcı metot.
     */
    public static String paraFormatla(double tutar, String paraBirimi) {
        String birim = metinBosMu(paraBirimi) ? "TL" : paraBirimi.trim();
        return String.format(TR_LOCALE, "%,.2f %s", tutar, birim);
    }

    /**
     * Plakayı arama ve karşılaştırma için standart büyük harf ve tek boşluk biçimine getirir.
     */
    public static String plakaNormalizeEt(String plaka) {
        if (metinBosMu(plaka)) {
            return "";
        }
        return plaka.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    /**
     * Şasi numarasını arama için standart büyük harf biçimine getirir.
     */
    public static String sasiNormalizeEt(String sasiNo) {
        if (metinBosMu(sasiNo)) {
            return "";
        }
        return sasiNo.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * Dosya adlarında güvenle kullanılacak biçimde metni temizler.
     */
    public static String dosyaAdiTemizle(String metin) {
        if (metinBosMu(metin)) {
            return "bilinmiyor";
        }
        return metin.trim().replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    /**
     * Ayraç tabanlı metin dosyalarında formatı bozabilecek karakterleri (';', '|', satır sonu) temizler.
     */
    public static String dosyaAlaniTemizle(String metin) {
        if (metin == null) {
            return "";
        }
        return metin.replace(";", ",")
                .replace("||", " / ")
                .replace("\r", " ")
                .replace("\n", " ")
                .trim();
    }

    public static boolean metinBosMu(String metin) {
        return metin == null || metin.isBlank();
    }

    /**
     * Konsol ekranlarında okunabilir bölüm başlığı oluşturur.
     */
    public static String baslikCizgisi(String baslik) {
        String cizgi = "=".repeat(60);
        return cizgi + "\n  " + baslik + "\n" + cizgi;
    }
}

