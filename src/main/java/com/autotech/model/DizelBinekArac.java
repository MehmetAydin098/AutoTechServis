package com.autotech.model;

import com.autotech.exception.GecersizAracVerisiException;

import java.util.Locale;

/**
 * Dizel motorlu binek otomobillerin DPF (Dizel Partikül Filtresi), enjektör
 * ve AdBlue gibi kendine özgü ekspertiz verilerini yöneten sınıf.
 */
public class DizelBinekArac extends BinekArac {

    private double dpfDolulukOrani;
    private boolean enjektorArizasiVarMi;
    private boolean adBlueSistemiVarMi;

    public DizelBinekArac(String plaka, String sasiNo, String marka, String model,
                          int uretimYili, int kilometre, String musteriAdi,
                          String kasaTipi, int kapiSayisi, boolean otomatikVites,
                          double dpfDolulukOrani, boolean enjektorArizasiVarMi,
                          boolean adBlueSistemiVarMi)
            throws GecersizAracVerisiException {
        super(plaka, sasiNo, marka, model, uretimYili, kilometre, musteriAdi,
                YakitVeMotorTipi.DIZEL, kasaTipi, kapiSayisi, otomatikVites);
        setDpfDolulukOrani(dpfDolulukOrani);
        setEnjektorArizasiVarMi(enjektorArizasiVarMi);
        setAdBlueSistemiVarMi(adBlueSistemiVarMi);
    }

    /**
     * DPF doluluk oranı %75 ve üzerindeyse rejenerasyon/temizlik gerektiğini bildirir.
     */
    public boolean dpfTemizligiGerekliMi() {
        return dpfDolulukOrani >= 75.0;
    }

    @Override
    public String getTasitKategorisi() {
        return "Dizel Binek Araç";
    }

    @Override
    public double bakimZorlukKatsayisi() {
        double katsayi = super.bakimZorlukKatsayisi();
        if (dpfTemizligiGerekliMi() || enjektorArizasiVarMi) {
            return katsayi + 0.15;
        }
        return katsayi + 0.05;
    }

    @Override
    protected boolean parcaMotorTipiUyumluMu(YakitVeMotorTipi parcaMotorTipi) {
        return parcaMotorTipi == null || parcaMotorTipi == YakitVeMotorTipi.DIZEL;
    }

    @Override
    public String ekspertizOzetiniGetir() {
        Locale tr = Locale.forLanguageTag("tr-TR");
        String dpfDurum = dpfTemizligiGerekliMi() ? " (TEMİZLİK GEREKLİ!)" : " (Normal)";
        return super.ekspertizOzetiniGetir() + String.format(tr,
                " | DPF Doluluk: %%%.1f%s | Enjektör: %s | AdBlue: %s",
                dpfDolulukOrani,
                dpfDurum,
                enjektorArizasiVarMi ? "Arızalı" : "Sağlam",
                adBlueSistemiVarMi ? "Var" : "Yok");
    }

    public double getDpfDolulukOrani() {
        return dpfDolulukOrani;
    }

    public final void setDpfDolulukOrani(double dpfDolulukOrani) throws GecersizAracVerisiException {
        if (dpfDolulukOrani < 0 || dpfDolulukOrani > 100) {
            throw new GecersizAracVerisiException("dpfDolulukOrani", dpfDolulukOrani,
                    "DPF doluluk oranı 0 ile 100 arasında olmalıdır.");
        }
        this.dpfDolulukOrani = dpfDolulukOrani;
    }

    public boolean isEnjektorArizasiVarMi() {
        return enjektorArizasiVarMi;
    }

    public void setEnjektorArizasiVarMi(boolean enjektorArizasiVarMi) {
        this.enjektorArizasiVarMi = enjektorArizasiVarMi;
    }

    public boolean isAdBlueSistemiVarMi() {
        return adBlueSistemiVarMi;
    }

    public void setAdBlueSistemiVarMi(boolean adBlueSistemiVarMi) {
        this.adBlueSistemiVarMi = adBlueSistemiVarMi;
    }

    @Override
    public String toString() {
        return super.toString() + String.format(Locale.forLanguageTag("tr-TR"), " | DPF: %%%.1f", dpfDolulukOrani);
    }
}

