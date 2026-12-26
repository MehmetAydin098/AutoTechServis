package com.autotech.exception;

/**
 * Taşıt tipine/motoruna uyumsuz yedek parça kullanımı, ağırlık/boyut kapasitesi
 * yetersiz lift istasyonu tahsisi veya yetkisiz usta ataması durumlarında fırlatılır.
 */
public class UyumsuzParcaVeLiftException extends Exception {

    private final String uyumsuzlukTuru;
    private final String aracPlakasi;

    public UyumsuzParcaVeLiftException(String uyumsuzlukTuru, String aracPlakasi, String mesaj) {
        super(String.format("[%s | Plaka: %s] %s",
                uyumsuzlukTuru,
                aracPlakasi != null ? aracPlakasi : "Bilinmiyor",
                mesaj));
        this.uyumsuzlukTuru = uyumsuzlukTuru;
        this.aracPlakasi = aracPlakasi;
    }

    public String getUyumsuzlukTuru() {
        return uyumsuzlukTuru;
    }

    public String getAracPlakasi() {
        return aracPlakasi;
    }
}

