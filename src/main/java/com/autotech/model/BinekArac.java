package com.autotech.model;

import com.autotech.exception.GecersizAracVerisiException;

/**
 * Standart binek otomobillerin (Sedan, Hatchback, SUV vb.) ortak özelliklerini
 * ve ekspertiz yapısını tanımlayan sınıf.
 */
public class BinekArac extends Tasit {

    private String kasaTipi;
    private int kapiSayisi;
    private boolean otomatikVites;

    public BinekArac(String plaka, String sasiNo, String marka, String model,
                     int uretimYili, int kilometre, String musteriAdi,
                     YakitVeMotorTipi yakitVeMotorTipi,
                     String kasaTipi, int kapiSayisi, boolean otomatikVites)
            throws GecersizAracVerisiException {
        super(plaka, sasiNo, marka, model, uretimYili, kilometre, musteriAdi,
                dogrulaBinekMotorTipi(yakitVeMotorTipi));
        setKasaTipi(kasaTipi);
        setKapiSayisi(kapiSayisi);
        setOtomatikVites(otomatikVites);
    }

    private static YakitVeMotorTipi dogrulaBinekMotorTipi(YakitVeMotorTipi motorTipi)
            throws GecersizAracVerisiException {
        if (motorTipi == null) {
            throw new GecersizAracVerisiException("yakitVeMotorTipi", null, "Yakıt/motor tipi boş olamaz.");
        }
        if (motorTipi.isAgirVasitaMotoruMu()) {
            throw new GecersizAracVerisiException("yakitVeMotorTipi", motorTipi,
                    "Binek araç için ağır vasıta motor tipi seçilemez.");
        }
        return motorTipi;
    }

    @Override
    public String getTasitKategorisi() {
        return "Binek Araç (" + kasaTipi + ")";
    }

    @Override
    public boolean agirVasitaLiftiGerekliMi() {
        return false;
    }

    @Override
    public double bakimZorlukKatsayisi() {
        return otomatikVites ? 1.05 : 1.0;
    }

    @Override
    public String ekspertizOzetiniGetir() {
        return String.format("Kasa: %s | Kapı: %d | Şanzıman: %s | Motor: %s | Ekspertiz: %s",
                kasaTipi,
                kapiSayisi,
                otomatikVites ? "Otomatik" : "Manuel",
                getYakitVeMotorTipi().getAciklama(),
                getEkspertizNotu());
    }

    public String getKasaTipi() {
        return kasaTipi;
    }

    public final void setKasaTipi(String kasaTipi) throws GecersizAracVerisiException {
        if (kasaTipi == null || kasaTipi.isBlank()) {
            throw new GecersizAracVerisiException("kasaTipi", kasaTipi, "Kasa tipi boş olamaz.");
        }
        this.kasaTipi = kasaTipi.trim();
    }

    public int getKapiSayisi() {
        return kapiSayisi;
    }

    public final void setKapiSayisi(int kapiSayisi) throws GecersizAracVerisiException {
        if (kapiSayisi < 2 || kapiSayisi > 6) {
            throw new GecersizAracVerisiException("kapiSayisi", kapiSayisi,
                    "Kapı sayısı 2 ile 6 arasında olmalıdır.");
        }
        this.kapiSayisi = kapiSayisi;
    }

    public boolean isOtomatikVites() {
        return otomatikVites;
    }

    public void setOtomatikVites(boolean otomatikVites) {
        this.otomatikVites = otomatikVites;
    }

    @Override
    public String toString() {
        return super.toString() + " | Kasa: " + kasaTipi + " (" + (otomatikVites ? "Otomatik" : "Manuel") + ")";
    }
}

