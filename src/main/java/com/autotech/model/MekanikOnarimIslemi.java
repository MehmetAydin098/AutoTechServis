package com.autotech.model;

import com.autotech.exception.GecersizAracVerisiException;
import com.autotech.exception.UyumsuzParcaVeLiftException;

import java.util.Locale;

/**
 * Motor, şanzıman, fren, süspansiyon ve yürüyen aksam gibi mekanik onarım
 * iş emirlerini temsil eder. Ağır lift gereksinimi ve sarf malzeme maliyetini yönetir.
 */
public class MekanikOnarimIslemi extends ServisIslemi implements Comparable<MekanikOnarimIslemi> {

    private static final double STANDART_LIFT_KULLANIM_UCRETI = 200.0;
    private static final double AGIR_LIFT_KULLANIM_UCRETI = 600.0;

    private final boolean agirLiftKullanimi;
    private boolean sarfMalzemeKullanildiMi;
    private double sarfMalzemeUcreti;

    public MekanikOnarimIslemi(Tasit tasit, String aciklama, UzmanlikAlani gerekenUzmanlik,
                               String atananUstaAdi, double tahminiSureSaat,
                               boolean agirLiftKullanimi, boolean sarfMalzemeKullanildiMi,
                               double sarfMalzemeUcreti)
            throws GecersizAracVerisiException, UyumsuzParcaVeLiftException {
        super(tasit, aciklama, gerekenUzmanlik, atananUstaAdi, tahminiSureSaat);
        dogrulaLiftUyumlulugu(tasit, agirLiftKullanimi);
        this.agirLiftKullanimi = agirLiftKullanimi;
        setSarfMalzemeKullanildiMi(sarfMalzemeKullanildiMi);
        setSarfMalzemeUcreti(sarfMalzemeUcreti);
    }

    public MekanikOnarimIslemi(String isEmriNo, Tasit tasit, String aciklama, UzmanlikAlani gerekenUzmanlik,
                               String atananUstaAdi, double tahminiSureSaat,
                               boolean agirLiftKullanimi, boolean sarfMalzemeKullanildiMi,
                               double sarfMalzemeUcreti)
            throws GecersizAracVerisiException, UyumsuzParcaVeLiftException {
        super(isEmriNo, tasit, aciklama, gerekenUzmanlik, atananUstaAdi, tahminiSureSaat);
        dogrulaLiftUyumlulugu(tasit, agirLiftKullanimi);
        this.agirLiftKullanimi = agirLiftKullanimi;
        setSarfMalzemeKullanildiMi(sarfMalzemeKullanildiMi);
        setSarfMalzemeUcreti(sarfMalzemeUcreti);
    }

    private static void dogrulaLiftUyumlulugu(Tasit tasit, boolean agirLiftKullanimi)
            throws UyumsuzParcaVeLiftException {
        if (tasit.agirVasitaLiftiGerekliMi() && !agirLiftKullanimi) {
            throw new UyumsuzParcaVeLiftException(
                    "LIFT_UYUMSUZLUGU",
                    tasit.getPlaka(),
                    String.format("%s (%s) için mekanik onarım yalnızca ağır vasıta liftinde yapılabilir!",
                            tasit.getPlaka(), tasit.getTasitKategorisi())
            );
        }
    }

    /**
     * Verilen taşıtın motor tipine göre en uygun mekanik uzmanlık alanını önerir.
     */
    public static UzmanlikAlani uygunUzmanlikOner(Tasit tasit) {
        if (tasit == null) {
            return UzmanlikAlani.MEKANIK_MOTOR;
        }
        if (tasit.agirVasitaLiftiGerekliMi()) {
            return UzmanlikAlani.AGIR_VASITA_MEKANIK;
        }
        if (tasit.getYakitVeMotorTipi() == YakitVeMotorTipi.ELEKTRIKLI) {
            return UzmanlikAlani.YUKSEK_VOLTAJ_EV;
        }
        return UzmanlikAlani.MEKANIK_MOTOR;
    }

    @Override
    public String getIslemTuru() {
        return "Mekanik Onarım İşlemi";
    }

    @Override
    public double ekHizmetUcretiHesapla() {
        double liftBedeli = agirLiftKullanimi ? AGIR_LIFT_KULLANIM_UCRETI : STANDART_LIFT_KULLANIM_UCRETI;
        double sarfBedeli = sarfMalzemeKullanildiMi ? sarfMalzemeUcreti : 0.0;
        return liftBedeli + sarfBedeli;
    }

    @Override
    public String faturaDetayiOlustur() {
        Locale tr = Locale.forLanguageTag("tr-TR");
        String ekDetay = String.format(tr,
                "%n[Mekanik Detay] Lift Tipi: %s | Sarf Malzeme: %s",
                agirLiftKullanimi ? "Ağır Vasıta Lifti" : "Standart Binek Lifti",
                sarfMalzemeKullanildiMi ? String.format(tr, "Var (%.2f TL)", sarfMalzemeUcreti) : "Yok");
        return super.faturaDetayiOlustur() + ekDetay;
    }

    public boolean isAgirLiftKullanimi() {
        return agirLiftKullanimi;
    }

    public boolean isSarfMalzemeKullanildiMi() {
        return sarfMalzemeKullanildiMi;
    }

    public void setSarfMalzemeKullanildiMi(boolean sarfMalzemeKullanildiMi) {
        this.sarfMalzemeKullanildiMi = sarfMalzemeKullanildiMi;
    }

    public double getSarfMalzemeUcreti() {
        return sarfMalzemeUcreti;
    }

    public final void setSarfMalzemeUcreti(double sarfMalzemeUcreti) throws GecersizAracVerisiException {
        if (sarfMalzemeUcreti < 0) {
            throw new GecersizAracVerisiException("sarfMalzemeUcreti", sarfMalzemeUcreti,
                    "Sarf malzeme ücreti negatif olamaz.");
        }
        this.sarfMalzemeUcreti = sarfMalzemeUcreti;
    }

    @Override
    public int compareTo(MekanikOnarimIslemi diger) {
        if (diger == null) {
            return 1;
        }
        int tutarFarki = Double.compare(this.genelToplamHesapla(), diger.genelToplamHesapla());
        if (tutarFarki != 0) {
            return tutarFarki;
        }
        return this.getIsEmriNo().compareToIgnoreCase(diger.getIsEmriNo());
    }

    @Override
    public String toString() {
        return super.toString() + (agirLiftKullanimi ? " [Ağır Lift]" : " [Standart Lift]");
    }
}

