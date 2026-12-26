package com.autotech.model;

import com.autotech.exception.GecersizAracVerisiException;

import java.util.Locale;

/**
 * Ağır vasıta sınıfındaki araçların (kamyon, otobüs, çekici tır vb.) tonaj,
 * dingil sayısı, havalı fren basıncı ve ağır lift zorunluluğunu tanımlayan sınıf.
 */
public class AgirVasita extends Tasit {

    private double azamiYukTon;
    private int dingilSayisi;
    private double havaliFrenBasinciBar;

    public AgirVasita(String plaka, String sasiNo, String marka, String model,
                      int uretimYili, int kilometre, String musteriAdi,
                      double azamiYukTon, int dingilSayisi, double havaliFrenBasinciBar)
            throws GecersizAracVerisiException {
        super(plaka, sasiNo, marka, model, uretimYili, kilometre, musteriAdi,
                YakitVeMotorTipi.AGIR_DIZEL);
        setAzamiYukTon(azamiYukTon);
        setDingilSayisi(dingilSayisi);
        setHavaliFrenBasinciBar(havaliFrenBasinciBar);
    }

    /**
     * Havalı fren sistemi basıncının güvenli çalışma aralığında (6.5 - 10.5 bar) olup olmadığını döndürür.
     */
    public boolean frenBasinciNormalMi() {
        return havaliFrenBasinciBar >= 6.5 && havaliFrenBasinciBar <= 10.5;
    }

    @Override
    public String getTasitKategorisi() {
        return "Ağır Vasıta";
    }

    @Override
    public boolean agirVasitaLiftiGerekliMi() {
        return true;
    }

    @Override
    public double bakimZorlukKatsayisi() {
        return 1.40;
    }

    @Override
    protected boolean parcaMotorTipiUyumluMu(YakitVeMotorTipi parcaMotorTipi) {
        return parcaMotorTipi == null || parcaMotorTipi == YakitVeMotorTipi.AGIR_DIZEL;
    }

    @Override
    public String ekspertizOzetiniGetir() {
        Locale tr = Locale.forLanguageTag("tr-TR");
        String frenDurumu = frenBasinciNormalMi() ? "Normal" : "KRİTİK BASINÇ!";
        return String.format(tr,
                "Azami Yük: %.1f Ton | Dingil: %d | Havalı Fren: %.1f bar (%s) | Ağır Lift Zorunlu | Ekspertiz: %s",
                azamiYukTon, dingilSayisi, havaliFrenBasinciBar, frenDurumu, getEkspertizNotu());
    }

    public double getAzamiYukTon() {
        return azamiYukTon;
    }

    public final void setAzamiYukTon(double azamiYukTon) throws GecersizAracVerisiException {
        if (azamiYukTon <= 0 || azamiYukTon > 120) {
            throw new GecersizAracVerisiException("azamiYukTon", azamiYukTon,
                    "Azami yük kapasitesi 0 ile 120 ton arasında olmalıdır.");
        }
        this.azamiYukTon = azamiYukTon;
    }

    public int getDingilSayisi() {
        return dingilSayisi;
    }

    public final void setDingilSayisi(int dingilSayisi) throws GecersizAracVerisiException {
        if (dingilSayisi < 2 || dingilSayisi > 10) {
            throw new GecersizAracVerisiException("dingilSayisi", dingilSayisi,
                    "Dingil sayısı 2 ile 10 arasında olmalıdır.");
        }
        this.dingilSayisi = dingilSayisi;
    }

    public double getHavaliFrenBasinciBar() {
        return havaliFrenBasinciBar;
    }

    public final void setHavaliFrenBasinciBar(double havaliFrenBasinciBar) throws GecersizAracVerisiException {
        if (havaliFrenBasinciBar < 0 || havaliFrenBasinciBar > 15) {
            throw new GecersizAracVerisiException("havaliFrenBasinciBar", havaliFrenBasinciBar,
                    "Havalı fren basıncı 0 ile 15 bar arasında olmalıdır.");
        }
        this.havaliFrenBasinciBar = havaliFrenBasinciBar;
    }

    @Override
    public String toString() {
        return super.toString() + String.format(Locale.forLanguageTag("tr-TR"), " | %.1f Ton / %d Dingil",
                azamiYukTon, dingilSayisi);
    }
}

