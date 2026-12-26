package com.autotech.model;

import com.autotech.exception.GecersizAracVerisiException;
import com.autotech.exception.UyumsuzParcaVeLiftException;

import java.util.Locale;

/**
 * OBD-II diyagnostik tarama, beyin (ECU) yazılım güncellemesi, sensör kalibrasyonu
 * ve elektrikli araç yüksek voltaj (BMS/inverter) arıza iş emirlerini temsil eder.
 */
public class ElektronikArizaIslemi extends ServisIslemi {

    private static final double DIYAGNOSTIK_CIHAZ_UCRETI = 450.0;
    private static final double YAZILIM_GUNCELLEME_UCRETI = 650.0;
    private static final double YUKSEK_VOLTAJ_TEST_UCRETI = 500.0;

    private String obdArizaKodu;
    private boolean yazilimGuncellemesiYapildiMi;
    private final boolean yuksekVoltajTestiGerekliMi;

    public ElektronikArizaIslemi(Tasit tasit, String aciklama, UzmanlikAlani gerekenUzmanlik,
                                 String atananUstaAdi, double tahminiSureSaat,
                                 String obdArizaKodu, boolean yazilimGuncellemesiYapildiMi,
                                 boolean yuksekVoltajTestiGerekliMi)
            throws GecersizAracVerisiException, UyumsuzParcaVeLiftException {
        super(tasit, aciklama, gerekenUzmanlik, atananUstaAdi, tahminiSureSaat);
        dogrulaYuksekVoltajYetkisi(tasit, gerekenUzmanlik, yuksekVoltajTestiGerekliMi);
        setObdArizaKodu(obdArizaKodu);
        setYazilimGuncellemesiYapildiMi(yazilimGuncellemesiYapildiMi);
        this.yuksekVoltajTestiGerekliMi = yuksekVoltajTestiGerekliMi;
    }

    public ElektronikArizaIslemi(String isEmriNo, Tasit tasit, String aciklama, UzmanlikAlani gerekenUzmanlik,
                                 String atananUstaAdi, double tahminiSureSaat,
                                 String obdArizaKodu, boolean yazilimGuncellemesiYapildiMi,
                                 boolean yuksekVoltajTestiGerekliMi)
            throws GecersizAracVerisiException, UyumsuzParcaVeLiftException {
        super(isEmriNo, tasit, aciklama, gerekenUzmanlik, atananUstaAdi, tahminiSureSaat);
        dogrulaYuksekVoltajYetkisi(tasit, gerekenUzmanlik, yuksekVoltajTestiGerekliMi);
        setObdArizaKodu(obdArizaKodu);
        setYazilimGuncellemesiYapildiMi(yazilimGuncellemesiYapildiMi);
        this.yuksekVoltajTestiGerekliMi = yuksekVoltajTestiGerekliMi;
    }

    private static void dogrulaYuksekVoltajYetkisi(Tasit tasit, UzmanlikAlani uzmanlik,
                                                   boolean yuksekVoltajTestiGerekliMi)
            throws UyumsuzParcaVeLiftException {
        if (yuksekVoltajTestiGerekliMi && !tasit.getYakitVeMotorTipi().isYuksekVoltajIcerir()) {
            throw new UyumsuzParcaVeLiftException(
                    "HV_TEST_UYUMSUZLUGU",
                    tasit.getPlaka(),
                    String.format("%s (%s) yüksek voltaj sistemi içermediği için HV testi uygulanamaz.",
                            tasit.getPlaka(), tasit.getYakitVeMotorTipi().getAciklama())
            );
        }
        if (yuksekVoltajTestiGerekliMi && uzmanlik != UzmanlikAlani.YUKSEK_VOLTAJ_EV) {
            throw new UyumsuzParcaVeLiftException(
                    "USTA_YETKI_UYUMSUZLUGU",
                    tasit.getPlaka(),
                    "Yüksek voltaj (HV) testi yalnızca 'Elektrikli Araç ve Yüksek Voltaj Sistemleri' uzmanıyla yapılabilir!"
            );
        }
    }

    @Override
    public String getIslemTuru() {
        return "Elektronik Arıza ve Diyagnostik İşlemi";
    }

    @Override
    public double ekHizmetUcretiHesapla() {
        double toplam = DIYAGNOSTIK_CIHAZ_UCRETI;
        if (yazilimGuncellemesiYapildiMi) {
            toplam += YAZILIM_GUNCELLEME_UCRETI;
        }
        if (yuksekVoltajTestiGerekliMi) {
            toplam += YUKSEK_VOLTAJ_TEST_UCRETI;
        }
        return toplam;
    }

    @Override
    public String faturaDetayiOlustur() {
        String ekDetay = String.format(
                "%n[Elektronik Detay] OBD Kodu: %s | ECU Yazılım Güncelleme: %s | HV Testi: %s",
                obdArizaKodu,
                yazilimGuncellemesiYapildiMi ? "Yapıldı" : "Yapılmadı",
                yuksekVoltajTestiGerekliMi ? "Uygulandı" : "Gerekmedi");
        return super.faturaDetayiOlustur() + ekDetay;
    }

    public String getObdArizaKodu() {
        return obdArizaKodu;
    }

    public final void setObdArizaKodu(String obdArizaKodu) throws GecersizAracVerisiException {
        if (obdArizaKodu == null || obdArizaKodu.isBlank()) {
            throw new GecersizAracVerisiException("obdArizaKodu", obdArizaKodu,
                    "OBD arıza kodu boş olamaz (ör. P0300, U0100).");
        }
        this.obdArizaKodu = obdArizaKodu.trim().toUpperCase(Locale.ROOT);
    }

    public boolean isYazilimGuncellemesiYapildiMi() {
        return yazilimGuncellemesiYapildiMi;
    }

    public void setYazilimGuncellemesiYapildiMi(boolean yazilimGuncellemesiYapildiMi) {
        this.yazilimGuncellemesiYapildiMi = yazilimGuncellemesiYapildiMi;
    }

    public boolean isYuksekVoltajTestiGerekliMi() {
        return yuksekVoltajTestiGerekliMi;
    }

    @Override
    public String toString() {
        return super.toString() + " [OBD: " + obdArizaKodu + "]";
    }
}

