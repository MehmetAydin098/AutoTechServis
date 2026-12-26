package com.autotech.model;

import com.autotech.exception.GecersizAracVerisiException;

import java.util.Locale;

/**
 * Tam elektrikli (EV) binek araçların batarya kapasitesi, batarya sağlığı (SoH)
 * ve yüksek voltaj güvenlik izolasyon ekspertiz verilerini yöneten sınıf.
 */
public class ElektrikliBinekArac extends BinekArac {

    private double bataryaKapasitesiKwh;
    private double bataryaSaglikYuzdesi;
    private boolean yuksekVoltajIzolasyonUygunMu;

    public ElektrikliBinekArac(String plaka, String sasiNo, String marka, String model,
                               int uretimYili, int kilometre, String musteriAdi,
                               String kasaTipi, int kapiSayisi,
                               double bataryaKapasitesiKwh, double bataryaSaglikYuzdesi,
                               boolean yuksekVoltajIzolasyonUygunMu)
            throws GecersizAracVerisiException {
        super(plaka, sasiNo, marka, model, uretimYili, kilometre, musteriAdi,
                YakitVeMotorTipi.ELEKTRIKLI, kasaTipi, kapiSayisi, true);
        setBataryaKapasitesiKwh(bataryaKapasitesiKwh);
        setBataryaSaglikYuzdesi(bataryaSaglikYuzdesi);
        setYuksekVoltajIzolasyonUygunMu(yuksekVoltajIzolasyonUygunMu);
    }

    /**
     * Batarya sağlığı (SoH) %75'in altına indiyse hücre/batarya revizyonu önerir.
     */
    public boolean bataryaRevizyonuGerekliMi() {
        return bataryaSaglikYuzdesi < 75.0;
    }

    @Override
    public String getTasitKategorisi() {
        return "Elektrikli Binek Araç (EV)";
    }

    @Override
    public double bakimZorlukKatsayisi() {
        return yuksekVoltajIzolasyonUygunMu ? 1.25 : 1.40;
    }

    @Override
    protected boolean parcaMotorTipiUyumluMu(YakitVeMotorTipi parcaMotorTipi) {
        return parcaMotorTipi == null || parcaMotorTipi == YakitVeMotorTipi.ELEKTRIKLI;
    }

    @Override
    public String ekspertizOzetiniGetir() {
        Locale tr = Locale.forLanguageTag("tr-TR");
        String bataryaDurum = bataryaRevizyonuGerekliMi() ? " (REVİZYON ÖNERİLİR!)" : " (İyi)";
        return super.ekspertizOzetiniGetir() + String.format(tr,
                " | Batarya: %.1f kWh | Sağlık (SoH): %%%.1f%s | HV İzolasyon: %s",
                bataryaKapasitesiKwh,
                bataryaSaglikYuzdesi,
                bataryaDurum,
                yuksekVoltajIzolasyonUygunMu ? "Uygun" : "RİSKLİ - İZOLASYON HATASI");
    }

    public double getBataryaKapasitesiKwh() {
        return bataryaKapasitesiKwh;
    }

    public final void setBataryaKapasitesiKwh(double bataryaKapasitesiKwh) throws GecersizAracVerisiException {
        if (bataryaKapasitesiKwh <= 0 || bataryaKapasitesiKwh > 300) {
            throw new GecersizAracVerisiException("bataryaKapasitesiKwh", bataryaKapasitesiKwh,
                    "Batarya kapasitesi 0 ile 300 kWh arasında olmalıdır.");
        }
        this.bataryaKapasitesiKwh = bataryaKapasitesiKwh;
    }

    public double getBataryaSaglikYuzdesi() {
        return bataryaSaglikYuzdesi;
    }

    public final void setBataryaSaglikYuzdesi(double bataryaSaglikYuzdesi) throws GecersizAracVerisiException {
        if (bataryaSaglikYuzdesi < 0 || bataryaSaglikYuzdesi > 100) {
            throw new GecersizAracVerisiException("bataryaSaglikYuzdesi", bataryaSaglikYuzdesi,
                    "Batarya sağlığı (SoH) 0 ile 100 arasında olmalıdır.");
        }
        this.bataryaSaglikYuzdesi = bataryaSaglikYuzdesi;
    }

    public boolean isYuksekVoltajIzolasyonUygunMu() {
        return yuksekVoltajIzolasyonUygunMu;
    }

    public void setYuksekVoltajIzolasyonUygunMu(boolean yuksekVoltajIzolasyonUygunMu) {
        this.yuksekVoltajIzolasyonUygunMu = yuksekVoltajIzolasyonUygunMu;
    }

    @Override
    public String toString() {
        return super.toString() + String.format(Locale.forLanguageTag("tr-TR"), " | Batarya: %.0f kWh (SoH %%%.1f)",
                bataryaKapasitesiKwh, bataryaSaglikYuzdesi);
    }
}

