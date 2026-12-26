package com.autotech.model;

import com.autotech.exception.GecersizAracVerisiException;
import com.autotech.exception.UyumsuzParcaVeLiftException;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Bir taşıt için açılan servis iş emirlerinin ortak özelliklerini,
 * usta/uzmanlık uyumluluk kontrolünü, fiyatlandırma ve faturalandırma mantığını
 * tanımlayan soyut temel sınıf.
 */
public abstract class ServisIslemi implements Fiyatlandirilabilir {

    private static final DateTimeFormatter TARIH_FORMATI = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private static int isEmriSayaci = 1000;

    private final String isEmriNo;
    private final Tasit tasit;
    private final String aciklama;
    private final UzmanlikAlani gerekenUzmanlik;
    private String atananUstaAdi;
    private double tahminiSureSaat;
    private double parcaMaliyeti;
    private double iskontoYuzdesi;
    private ServisDurumu durum;
    private LocalDateTime olusturmaTarihi;
    private LocalDateTime tamamlanmaTarihi;
    private final List<String> kullanilanParcalar;

    protected ServisIslemi(Tasit tasit, String aciklama, UzmanlikAlani gerekenUzmanlik,
                           String atananUstaAdi, double tahminiSureSaat)
            throws GecersizAracVerisiException, UyumsuzParcaVeLiftException {
        this(yeniIsEmriNoUret(), tasit, aciklama, gerekenUzmanlik, atananUstaAdi, tahminiSureSaat);
    }

    protected ServisIslemi(String isEmriNo, Tasit tasit, String aciklama,
                           UzmanlikAlani gerekenUzmanlik, String atananUstaAdi,
                           double tahminiSureSaat)
            throws GecersizAracVerisiException, UyumsuzParcaVeLiftException {
        if (isEmriNo == null || isEmriNo.isBlank()) {
            throw new GecersizAracVerisiException("isEmriNo", isEmriNo, "İş emri numarası boş olamaz.");
        }
        if (tasit == null) {
            throw new GecersizAracVerisiException("tasit", null, "İş emri için geçerli bir taşıt seçilmelidir.");
        }
        if (aciklama == null || aciklama.isBlank()) {
            throw new GecersizAracVerisiException("aciklama", aciklama, "İş emri açıklaması boş olamaz.");
        }
        if (gerekenUzmanlik == null) {
            throw new GecersizAracVerisiException("gerekenUzmanlik", null, "Uzmanlık alanı boş olamaz.");
        }
        if (atananUstaAdi == null || atananUstaAdi.isBlank()) {
            throw new GecersizAracVerisiException("atananUstaAdi", atananUstaAdi, "Atanan usta adı boş olamaz.");
        }
        if (tahminiSureSaat <= 0) {
            throw new GecersizAracVerisiException("tahminiSureSaat", tahminiSureSaat,
                    "Tahmini işlem süresi 0'dan büyük olmalıdır.");
        }
        if (!gerekenUzmanlik.motorTipiIleUyumluMu(tasit.getYakitVeMotorTipi())) {
            throw new UyumsuzParcaVeLiftException(
                    "USTA_UZMANLIK_UYUMSUZLUGU",
                    tasit.getPlaka(),
                    String.format("'%s' uzmanlık alanı, '%s' motor tipine sahip %s aracı için yetkili değil!",
                            gerekenUzmanlik.getAciklama(),
                            tasit.getYakitVeMotorTipi().getAciklama(),
                            tasit.getPlaka())
            );
        }

        this.isEmriNo = isEmriNo.trim().toUpperCase(Locale.ROOT);
        this.tasit = tasit;
        this.aciklama = aciklama.trim();
        this.gerekenUzmanlik = gerekenUzmanlik;
        setAtananUstaAdi(atananUstaAdi);
        setTahminiSureSaat(tahminiSureSaat);
        setParcaMaliyeti(0.0);
        this.iskontoYuzdesi = 0.0;
        this.durum = ServisDurumu.ONARIMDA;
        this.olusturmaTarihi = LocalDateTime.now();
        this.tamamlanmaTarihi = null;
        this.kullanilanParcalar = new ArrayList<>();

        tasit.gecmiseKayitEkle("İŞ EMRİ AÇILDI [" + this.isEmriNo + "]: " + this.aciklama
                + " (Usta: " + this.atananUstaAdi + ")");
    }

    private static synchronized String yeniIsEmriNoUret() {
        return "IE-" + (++isEmriSayaci);
    }

    /**
     * Dosya veya veritabanından iş emirleri yüklendikten sonra sayaç çakışmasını önler.
     */
    public static synchronized void sayacSenkronizeEt(int sonNumara) {
        if (sonNumara > isEmriSayaci) {
            isEmriSayaci = sonNumara;
        }
    }

    // --- Alt sınıfların uygulaması gereken soyut metotlar ---

    /**
     * Servis işleminin tür adını döndürür (ör. "Mekanik Onarım", "Elektronik Arıza / Diyagnostik").
     */
    public abstract String getIslemTuru();

    /**
     * İşlem türüne özgü ek hizmet, cihaz, sarf malzeme veya kalibrasyon bedelini hesaplar.
     */
    public abstract double ekHizmetUcretiHesapla();

    // --- Parça ekleme ve durum yönetimi ---

    /**
     * İş emrine 1 adet evrensel yedek parça ekleyen overloaded yardımcı metot.
     */
    public void parcaEkle(String parcaAdi, double birimFiyat) throws UyumsuzParcaVeLiftException {
        parcaEkle(parcaAdi, 1, birimFiyat, null);
    }

    /**
     * İş emrine yedek parça ekler; motor uyumluluğunu taşıt üzerinden denetler ve maliyete işler.
     */
    public void parcaEkle(String parcaAdi, int adet, double birimFiyat, YakitVeMotorTipi parcaMotorTipi)
            throws UyumsuzParcaVeLiftException {
        if (parcaAdi == null || parcaAdi.isBlank()) {
            throw new IllegalArgumentException("Parça adı boş olamaz.");
        }
        if (adet <= 0) {
            throw new IllegalArgumentException("Parça adedi 0'dan büyük olmalıdır.");
        }
        if (birimFiyat < 0) {
            throw new IllegalArgumentException("Parça birim fiyatı negatif olamaz.");
        }
        String parcaKaydi = String.format(Locale.forLanguageTag("tr-TR"),
                "%s x%d (%.2f TL)", parcaAdi.trim(), adet, adet * birimFiyat);
        tasit.parcaDegistir(parcaKaydi, parcaMotorTipi);
        setParcaMaliyeti(this.parcaMaliyeti + (adet * birimFiyat));
        this.kullanilanParcalar.add(parcaKaydi);
    }

    /**
     * İş emrinin ve bağlı taşıtın servis durumunu günceller.
     */
    public void durumGuncelle(ServisDurumu yeniDurum) {
        if (yeniDurum == null) {
            throw new IllegalArgumentException("Yeni durum null olamaz.");
        }
        this.durum = yeniDurum;
        this.tasit.setServisDurumu(yeniDurum);
        if ((yeniDurum == ServisDurumu.TESLIME_HAZIR || yeniDurum == ServisDurumu.TESLIM_EDILDI)
                && this.tamamlanmaTarihi == null) {
            this.tamamlanmaTarihi = LocalDateTime.now();
        }
    }

    // --- Maliyet ve Fiyatlandirilabilir hesaplamaları ---

    /**
     * Uzmanlık saatlik ücreti, işlem süresi ve taşıt zorluk katsayısına göre işçilik bedelini hesaplar.
     */
    public double iscilikUcretiHesapla() {
        return tahminiSureSaat * gerekenUzmanlik.getSaatlikIscilikUcreti() * tasit.bakimZorlukKatsayisi();
    }

    /**
     * İskonto ve KDV öncesi toplam tutarı döndürür.
     */
    public double brutAraToplamHesapla() {
        return iscilikUcretiHesapla() + parcaMaliyeti + ekHizmetUcretiHesapla();
    }

    /**
     * Uygulanan iskonto tutarını (TL) döndürür.
     */
    public double iskontoTutariHesapla() {
        return brutAraToplamHesapla() * (iskontoYuzdesi / 100.0);
    }

    /**
     * İskonto düşüldükten sonraki KDV hariç net tutarı döndürür.
     */
    public double netAraToplamHesapla() {
        return brutAraToplamHesapla() - iskontoTutariHesapla();
    }

    /**
     * KDV dahil ödenecek genel toplam tutarı döndürür.
     */
    public double genelToplamHesapla() {
        return netAraToplamHesapla() + kdvHesapla();
    }

    @Override
    public double iskontoUygula(double iskontoYuzdesi) {
        if (iskontoYuzdesi < 0 || iskontoYuzdesi > 100) {
            throw new IllegalArgumentException("İskonto yüzdesi 0 ile 100 arasında olmalıdır: " + iskontoYuzdesi);
        }
        this.iskontoYuzdesi = iskontoYuzdesi;
        return netAraToplamHesapla();
    }

    @Override
    public double kdvHesapla() {
        return netAraToplamHesapla() * VARSAYILAN_KDV_ORANI;
    }

    @Override
    public String faturaDetayiOlustur() {
        Locale tr = Locale.forLanguageTag("tr-TR");
        StringBuilder sb = new StringBuilder();
        sb.append("========================================================\n");
        sb.append("              AUTOTECH SERVİS FATURA DETAYI             \n");
        sb.append("========================================================\n");
        sb.append(String.format(tr, "İş Emri No      : %s%n", isEmriNo));
        sb.append(String.format(tr, "İşlem Türü      : %s%n", getIslemTuru()));
        sb.append(String.format(tr, "Oluşturma Tarihi: %s%n", olusturmaTarihi.format(TARIH_FORMATI)));
        sb.append(String.format(tr, "Durum           : %s%n", durum.getGorunenAd()));
        sb.append("--------------------------------------------------------\n");
        sb.append(String.format(tr, "Müşteri         : %s%n", tasit.getMusteriAdi()));
        sb.append(String.format(tr, "Plaka / Şasi    : %s / %s%n", tasit.getPlaka(), tasit.getSasiNo()));
        sb.append(String.format(tr, "Taşıt           : %s %s (%d) [%s]%n",
                tasit.getMarka(), tasit.getModel(), tasit.getUretimYili(), tasit.getTasitKategorisi()));
        sb.append(String.format(tr, "Sorumlu Usta    : %s (%s)%n", atananUstaAdi, gerekenUzmanlik.getAciklama()));
        sb.append(String.format(tr, "İşlem Açıklaması: %s%n", aciklama));
        if (!kullanilanParcalar.isEmpty()) {
            sb.append("Kullanılan Parçalar:\n");
            for (String parca : kullanilanParcalar) {
                sb.append("  - ").append(parca).append("\n");
            }
        }
        sb.append("--------------------------------------------------------\n");
        sb.append(String.format(tr, "İşçilik Ücreti (%.1f sa)  : %10.2f TL%n", tahminiSureSaat, iscilikUcretiHesapla()));
        sb.append(String.format(tr, "Yedek Parça Maliyeti      : %10.2f TL%n", parcaMaliyeti));
        sb.append(String.format(tr, "Ek Hizmet / Cihaz Ücreti  : %10.2f TL%n", ekHizmetUcretiHesapla()));
        sb.append(String.format(tr, "Brüt Ara Toplam           : %10.2f TL%n", brutAraToplamHesapla()));
        if (iskontoYuzdesi > 0) {
            sb.append(String.format(tr, "İskonto (%%%.1f)            : -%9.2f TL%n", iskontoYuzdesi, iskontoTutariHesapla()));
        }
        sb.append(String.format(tr, "Net Ara Toplam            : %10.2f TL%n", netAraToplamHesapla()));
        sb.append(String.format(tr, "KDV (%%%.0f)                 : %10.2f TL%n", VARSAYILAN_KDV_ORANI * 100, kdvHesapla()));
        sb.append("========================================================\n");
        sb.append(String.format(tr, "GENEL TOPLAM              : %10.2f TL%n", genelToplamHesapla()));
        sb.append("========================================================");
        return sb.toString();
    }

    // --- Getter ve Setter'lar ---

    public String getIsEmriNo() {
        return isEmriNo;
    }

    public Tasit getTasit() {
        return tasit;
    }

    public String getAciklama() {
        return aciklama;
    }

    public UzmanlikAlani getGerekenUzmanlik() {
        return gerekenUzmanlik;
    }

    public String getAtananUstaAdi() {
        return atananUstaAdi;
    }

    public final void setAtananUstaAdi(String atananUstaAdi) throws GecersizAracVerisiException {
        if (atananUstaAdi == null || atananUstaAdi.isBlank()) {
            throw new GecersizAracVerisiException("atananUstaAdi", atananUstaAdi, "Atanan usta adı boş olamaz.");
        }
        this.atananUstaAdi = atananUstaAdi.trim();
    }

    public double getTahminiSureSaat() {
        return tahminiSureSaat;
    }

    public final void setTahminiSureSaat(double tahminiSureSaat) throws GecersizAracVerisiException {
        if (tahminiSureSaat <= 0) {
            throw new GecersizAracVerisiException("tahminiSureSaat", tahminiSureSaat,
                    "Tahmini işlem süresi 0'dan büyük olmalıdır.");
        }
        this.tahminiSureSaat = tahminiSureSaat;
    }

    public double getParcaMaliyeti() {
        return parcaMaliyeti;
    }

    protected final void setParcaMaliyeti(double parcaMaliyeti) {
        if (parcaMaliyeti >= 0) {
            this.parcaMaliyeti = parcaMaliyeti;
        }
    }

    public double getIskontoYuzdesi() {
        return iskontoYuzdesi;
    }

    public ServisDurumu getDurum() {
        return durum;
    }

    public LocalDateTime getOlusturmaTarihi() {
        return olusturmaTarihi;
    }

    public void setOlusturmaTarihi(LocalDateTime olusturmaTarihi) {
        if (olusturmaTarihi != null) {
            this.olusturmaTarihi = olusturmaTarihi;
        }
    }

    public LocalDateTime getTamamlanmaTarihi() {
        return tamamlanmaTarihi;
    }

    public void setTamamlanmaTarihi(LocalDateTime tamamlanmaTarihi) {
        this.tamamlanmaTarihi = tamamlanmaTarihi;
    }

    public List<String> getKullanilanParcalar() {
        return Collections.unmodifiableList(kullanilanParcalar);
    }

    /**
     * Dosya veya veritabanından iş emri yüklenirken durum, parça maliyeti ve parça listesini geri yükler.
     */
    public void kayitliVerileriYukle(ServisDurumu kayitliDurum, double kayitliParcaMaliyeti,
                                     double kayitliIskontoYuzdesi, List<String> kayitliParcalar) {
        if (kayitliDurum != null) {
            this.durum = kayitliDurum;
        }
        if (kayitliParcaMaliyeti >= 0) {
            setParcaMaliyeti(kayitliParcaMaliyeti);
        }
        if (kayitliIskontoYuzdesi >= 0 && kayitliIskontoYuzdesi <= 100) {
            this.iskontoYuzdesi = kayitliIskontoYuzdesi;
        }
        if (kayitliParcalar != null) {
            this.kullanilanParcalar.clear();
            for (String parca : kayitliParcalar) {
                if (parca != null && !parca.isBlank()) {
                    this.kullanilanParcalar.add(parca.trim());
                }
            }
        }
    }

    @Override
    public String toString() {
        return String.format(Locale.forLanguageTag("tr-TR"),
                "[%s] %s | Plaka: %s | Usta: %s | Durum: %s | Toplam: %.2f TL",
                isEmriNo, getIslemTuru(), tasit.getPlaka(), atananUstaAdi,
                durum.getGorunenAd(), genelToplamHesapla());
    }
}

