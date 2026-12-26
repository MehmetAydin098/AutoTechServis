package com.autotech.model;

/**
 * Atölye personelinin (teknisyen ve ustaların) yetkinlik alanlarını,
 * saatlik işçilik ücretlerini ve araç/motor uyumluluk kurallarını tanımlar.
 */
public enum UzmanlikAlani {
    MEKANIK_MOTOR("Mekanik ve Motor Onarımı", 850.0, false),
    ELEKTRONIK_DIAGNOSTIK("Oto Elektronik ve Diyagnostik", 950.0, false),
    YUKSEK_VOLTAJ_EV("Elektrikli Araç ve Yüksek Voltaj Sistemleri", 1200.0, false),
    AGIR_VASITA_MEKANIK("Ağır Vasıta ve Tır Şasi/Motor Uzmanlığı", 1100.0, true),
    KAPORTA_EKSPERTIZ("Kaporta, Boya ve Ekspertiz", 800.0, false);

    private final String aciklama;
    private final double saatlikIscilikUcreti;
    private final boolean agirVasitaYetkiliMi;

    UzmanlikAlani(String aciklama, double saatlikIscilikUcreti, boolean agirVasitaYetkiliMi) {
        this.aciklama = aciklama;
        this.saatlikIscilikUcreti = saatlikIscilikUcreti;
        this.agirVasitaYetkiliMi = agirVasitaYetkiliMi;
    }

    public String getAciklama() {
        return aciklama;
    }

    public double getSaatlikIscilikUcreti() {
        return saatlikIscilikUcreti;
    }

    public boolean isAgirVasitaYetkiliMi() {
        return agirVasitaYetkiliMi;
    }

    /**
     * Bu uzmanlık alanının verilen motor tipine müdahale etmeye yetkili olup olmadığını kontrol eder.
     */
    public boolean motorTipiIleUyumluMu(YakitVeMotorTipi motorTipi) {
        if (motorTipi == null) {
            return false;
        }
        return switch (this) {
            case MEKANIK_MOTOR -> !motorTipi.isAgirVasitaMotoruMu() && motorTipi.ictenYanmaliMi();
            case YUKSEK_VOLTAJ_EV -> motorTipi.isYuksekVoltajIcerir();
            case AGIR_VASITA_MEKANIK -> isAgirVasitaYetkiliMi() && motorTipi.isAgirVasitaMotoruMu();
            case ELEKTRONIK_DIAGNOSTIK, KAPORTA_EKSPERTIZ -> true;
        };
    }

    /**
     * Enum sabit adından veya açıklamadan UzmanlikAlani bulur.
     */
    public static UzmanlikAlani metindenBul(String metin) {
        if (metin == null || metin.isBlank()) {
            throw new IllegalArgumentException("Uzmanlık alanı boş olamaz.");
        }
        String aranan = metin.trim();
        for (UzmanlikAlani alan : values()) {
            if (alan.name().equalsIgnoreCase(aranan) || alan.aciklama.equalsIgnoreCase(aranan)) {
                return alan;
            }
        }
        throw new IllegalArgumentException("Geçersiz uzmanlık alanı: " + metin);
    }

    @Override
    public String toString() {
        return aciklama;
    }
}

