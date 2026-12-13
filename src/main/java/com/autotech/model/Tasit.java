package com.autotech.model;

import com.autotech.exception.GecersizAracVerisiException;
import com.autotech.exception.UyumsuzParcaVeLiftException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Servise kabul edilen tüm araç tiplerinin (binek ve ağır vasıta) ortak özelliklerini,
 * doğrulama kurallarını, onarım geçmişini ve lift/teslimat takibini tanımlayan soyut temel sınıf.
 */
public abstract class Tasit implements Onarilabilir, Comparable<Tasit> {

    private static final DateTimeFormatter TARIH_FORMATI = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    private String plaka;
    private String sasiNo;
    private String marka;
    private String model;
    private int uretimYili;
    private int kilometre;
    private String musteriAdi;
    private final YakitVeMotorTipi yakitVeMotorTipi;
    private ServisDurumu servisDurumu;
    private LocalDateTime kabulTarihi;
    private LocalDateTime tahminiTeslimTarihi;
    private String ekspertizNotu;
    private String atananLiftKodu;
    private final List<String> servisGecmisi;

    protected Tasit(String plaka, String sasiNo, String marka, String model,
                    int uretimYili, int kilometre, String musteriAdi,
                    YakitVeMotorTipi yakitVeMotorTipi) throws GecersizAracVerisiException {
        setPlaka(plaka);
        setSasiNo(sasiNo);
        setMarka(marka);
        setModel(model);
        setUretimYili(uretimYili);
        setKilometre(kilometre);
        setMusteriAdi(musteriAdi);
        if (yakitVeMotorTipi == null) {
            throw new GecersizAracVerisiException("yakitVeMotorTipi", null, "Yakıt/motor tipi boş olamaz.");
        }
        this.yakitVeMotorTipi = yakitVeMotorTipi;
        this.servisDurumu = ServisDurumu.KABUL_EDILDI;
        this.kabulTarihi = LocalDateTime.now();
        this.tahminiTeslimTarihi = this.kabulTarihi.plusHours(24);
        this.ekspertizNotu = "Ekspertiz bekleniyor.";
        this.atananLiftKodu = null;
        this.servisGecmisi = new ArrayList<>();
        gecmiseKayitEkle("Araç servise kabul edildi (" + yakitVeMotorTipi.getAciklama() + ").");
    }

    // --- Alt sınıfların uygulaması gereken soyut metotlar ---

    /**
     * Taşıtın alt kategori adını döndürür (ör. "Dizel Binek Araç", "Çekici Tır").
     */
    public abstract String getTasitKategorisi();

    /**
     * Taşıtın ağır vasıta kapasiteli özel lift gerektirip gerektirmediğini döndürür.
     */
    public abstract boolean agirVasitaLiftiGerekliMi();

    /**
     * Taşıt tipine göre bakım işçilik zorluk katsayısını döndürür (ör. 1.0, 1.25, 1.5).
     */
    public abstract double bakimZorlukKatsayisi();

    /**
     * Taşıt tipine özgü teknik ekspertiz verilerini özet metin olarak döndürür.
     */
    public abstract String ekspertizOzetiniGetir();

    // --- Onarilabilir interface implementasyonu ---

    @Override
    public void arizaKaydiAc(String arizaAciklamasi) {
        if (arizaAciklamasi == null || arizaAciklamasi.isBlank()) {
            throw new IllegalArgumentException("Arıza açıklaması boş olamaz.");
        }
        String temizAciklama = arizaAciklamasi.trim();
        gecmiseKayitEkle("ARIZA KAYDI: " + temizAciklama);
        if ("Ekspertiz bekleniyor.".equals(this.ekspertizNotu)) {
            this.ekspertizNotu = temizAciklama;
        } else {
            this.ekspertizNotu = this.ekspertizNotu + " | " + temizAciklama;
        }
        if (this.servisDurumu == ServisDurumu.KABUL_EDILDI) {
            this.servisDurumu = ServisDurumu.EKSPERTIZDE;
        }
    }

    @Override
    public void parcaDegistir(String parcaAdi, YakitVeMotorTipi uyumluMotorTipi) throws UyumsuzParcaVeLiftException {
        if (parcaAdi == null || parcaAdi.isBlank()) {
            throw new IllegalArgumentException("Parça adı boş olamaz.");
        }
        if (!parcaMotorTipiUyumluMu(uyumluMotorTipi)) {
            throw new UyumsuzParcaVeLiftException(
                    "PARCA_UYUMSUZLUGU",
                    this.plaka,
                    String.format("'%s' parçası (%s) bu aracın motor tipi (%s) ile uyumlu değil!",
                            parcaAdi.trim(), uyumluMotorTipi.getAciklama(), this.yakitVeMotorTipi.getAciklama())
            );
        }
        gecmiseKayitEkle("PARÇA DEĞİŞİMİ: " + parcaAdi.trim());
    }

    /**
     * Verilen parçanın uyumlu motor tipinin bu taşıtla uyuşup uyuşmadığını denetler.
     * null değeri tüm araçlarla uyumlu evrensel parçaları temsil eder.
     */
    protected boolean parcaMotorTipiUyumluMu(YakitVeMotorTipi parcaMotorTipi) {
        return parcaMotorTipi == null || parcaMotorTipi == this.yakitVeMotorTipi;
    }

    @Override
    public List<String> servisGecmisiniGetir() {
        return Collections.unmodifiableList(servisGecmisi);
    }

    /**
     * Servis geçmişine zaman damgalı yeni bir kayıt ekler.
     */
    public final void gecmiseKayitEkle(String kayit) {
        if (kayit != null && !kayit.isBlank()) {
            String zamanDamgasi = LocalDateTime.now().format(TARIH_FORMATI);
            this.servisGecmisi.add("[" + zamanDamgasi + "] " + kayit.trim());
        }
    }

    /**
     * Dosya veya veritabanından geçmiş kayıtları yüklerken zaman damgasını koruyarak ekler.
     */
    public void hamGecmisKaydiYukle(String hamKayit) {
        if (hamKayit != null && !hamKayit.isBlank()) {
            this.servisGecmisi.add(hamKayit.trim());
        }
    }

    /**
     * Dosya veya veritabanından kayıt yüklenirken durum, lift ve geçmiş bilgilerini
     * ek log satırı üretmeden geri yükler.
     */
    public void kayitliDurumVeLiftYukle(ServisDurumu kayitliDurum, String kayitliLiftKodu, List<String> kayitliGecmis) {
        if (kayitliDurum != null) {
            this.servisDurumu = kayitliDurum;
        }
        this.atananLiftKodu = (kayitliLiftKodu != null && !kayitliLiftKodu.isBlank()) ? kayitliLiftKodu.trim() : null;
        if (kayitliGecmis != null && !kayitliGecmis.isEmpty()) {
            this.servisGecmisi.clear();
            for (String kayit : kayitliGecmis) {
                hamGecmisKaydiYukle(kayit);
            }
        }
    }

    // --- Lift tahsisi ve gecikme kontrolü ---

    /**
     * Aracı belirtilen lift istasyonuna tahsis eder; ağır vasıta uyumluluğunu denetler.
     */
    public void liftTahsisEt(String liftKodu, boolean agirVasitaLifti) throws UyumsuzParcaVeLiftException {
        if (liftKodu == null || liftKodu.isBlank()) {
            throw new IllegalArgumentException("Lift kodu boş olamaz.");
        }
        if (agirVasitaLiftiGerekliMi() && !agirVasitaLifti) {
            throw new UyumsuzParcaVeLiftException(
                    "LIFT_UYUMSUZLUGU",
                    this.plaka,
                    String.format("%s (%s) ağır vasıta lifti gerektirir; standart '%s' liftine alınamaz!",
                            this.plaka, getTasitKategorisi(), liftKodu.trim())
            );
        }
        this.atananLiftKodu = liftKodu.trim();
        gecmiseKayitEkle("LİFT TAHSİSİ: " + this.atananLiftKodu + " istasyonuna alındı.");
    }

    /**
     * Araç lift istasyonundan indirildiğinde tahsisi temizler.
     */
    public void liftiBosalt() {
        if (this.atananLiftKodu != null) {
            String eskiLift = this.atananLiftKodu;
            this.atananLiftKodu = null;
            gecmiseKayitEkle("LİFT ÇIKIŞI: " + eskiLift + " istasyonundan indirildi.");
        }
    }

    /**
     * Tahmini teslim tarihinin geçilip geçilmediğini döndürür.
     */
    public boolean geciktiMi() {
        return servisDurumu.gecikmeKontroluneTabiMi()
                && tahminiTeslimTarihi != null
                && LocalDateTime.now().isAfter(tahminiTeslimTarihi);
    }

    /**
     * Araç gecikmişse kaç saat geciktiğini döndürür; gecikme yoksa 0 döner.
     */
    public long gecikmeSaatiniHesapla() {
        if (!geciktiMi()) {
            return 0;
        }
        long dakika = Duration.between(tahminiTeslimTarihi, LocalDateTime.now()).toMinutes();
        return Math.max(1, (long) Math.ceil(dakika / 60.0));
    }

    // --- Doğrulamalı Getter ve Setter'lar ---

    public String getPlaka() {
        return plaka;
    }

    public final void setPlaka(String plaka) throws GecersizAracVerisiException {
        if (plaka == null || plaka.isBlank()) {
            throw new GecersizAracVerisiException("plaka", plaka, "Plaka boş olamaz.");
        }
        String duzenliPlaka = plaka.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (duzenliPlaka.length() < 5 || duzenliPlaka.length() > 15) {
            throw new GecersizAracVerisiException("plaka", plaka, "Plaka 5 ile 15 karakter arasında olmalıdır.");
        }
        this.plaka = duzenliPlaka;
    }

    public String getSasiNo() {
        return sasiNo;
    }

    public final void setSasiNo(String sasiNo) throws GecersizAracVerisiException {
        if (sasiNo == null || sasiNo.isBlank()) {
            throw new GecersizAracVerisiException("sasiNo", sasiNo, "Şasi numarası boş olamaz.");
        }
        String duzenliSasi = sasiNo.trim().toUpperCase(Locale.ROOT);
        if (duzenliSasi.length() < 6 || duzenliSasi.length() > 20 || !duzenliSasi.matches("[A-Z0-9-]+")) {
            throw new GecersizAracVerisiException("sasiNo", sasiNo,
                    "Şasi numarası 6-20 karakter uzunluğunda ve yalnızca harf/rakam içermelidir.");
        }
        this.sasiNo = duzenliSasi;
    }

    public String getMarka() {
        return marka;
    }

    public final void setMarka(String marka) throws GecersizAracVerisiException {
        if (marka == null || marka.isBlank()) {
            throw new GecersizAracVerisiException("marka", marka, "Marka boş olamaz.");
        }
        this.marka = marka.trim();
    }

    public String getModel() {
        return model;
    }

    public final void setModel(String model) throws GecersizAracVerisiException {
        if (model == null || model.isBlank()) {
            throw new GecersizAracVerisiException("model", model, "Model boş olamaz.");
        }
        this.model = model.trim();
    }

    public int getUretimYili() {
        return uretimYili;
    }

    public final void setUretimYili(int uretimYili) throws GecersizAracVerisiException {
        int maksimumYil = LocalDateTime.now().getYear() + 1;
        if (uretimYili < 1950 || uretimYili > maksimumYil) {
            throw new GecersizAracVerisiException("uretimYili", uretimYili,
                    "Üretim yılı 1950 ile " + maksimumYil + " arasında olmalıdır.");
        }
        this.uretimYili = uretimYili;
    }

    public int getKilometre() {
        return kilometre;
    }

    public final void setKilometre(int kilometre) throws GecersizAracVerisiException {
        if (kilometre < 0) {
            throw new GecersizAracVerisiException("kilometre", kilometre, "Kilometre negatif olamaz.");
        }
        this.kilometre = kilometre;
    }

    public String getMusteriAdi() {
        return musteriAdi;
    }

    public final void setMusteriAdi(String musteriAdi) throws GecersizAracVerisiException {
        if (musteriAdi == null || musteriAdi.isBlank()) {
            throw new GecersizAracVerisiException("musteriAdi", musteriAdi, "Müşteri adı boş olamaz.");
        }
        this.musteriAdi = musteriAdi.trim();
    }

    public YakitVeMotorTipi getYakitVeMotorTipi() {
        return yakitVeMotorTipi;
    }

    public ServisDurumu getServisDurumu() {
        return servisDurumu;
    }

    public void setServisDurumu(ServisDurumu yeniDurum) {
        if (yeniDurum == null) {
            throw new IllegalArgumentException("Servis durumu null olamaz.");
        }
        if (this.servisDurumu != yeniDurum) {
            ServisDurumu eskiDurum = this.servisDurumu;
            this.servisDurumu = yeniDurum;
            gecmiseKayitEkle("DURUM DEĞİŞİKLİĞİ: " + eskiDurum.getGorunenAd() + " -> " + yeniDurum.getGorunenAd());
        }
    }

    public LocalDateTime getKabulTarihi() {
        return kabulTarihi;
    }

    public void setKabulTarihi(LocalDateTime kabulTarihi) {
        if (kabulTarihi != null) {
            this.kabulTarihi = kabulTarihi;
        }
    }

    public LocalDateTime getTahminiTeslimTarihi() {
        return tahminiTeslimTarihi;
    }

    public void setTahminiTeslimTarihi(LocalDateTime tahminiTeslimTarihi) throws GecersizAracVerisiException {
        if (tahminiTeslimTarihi == null) {
            throw new GecersizAracVerisiException("tahminiTeslimTarihi", null, "Tahmini teslim tarihi boş olamaz.");
        }
        if (this.kabulTarihi != null && tahminiTeslimTarihi.isBefore(this.kabulTarihi)) {
            throw new GecersizAracVerisiException("tahminiTeslimTarihi", tahminiTeslimTarihi,
                    "Tahmini teslim tarihi kabul tarihinden önce olamaz.");
        }
        this.tahminiTeslimTarihi = tahminiTeslimTarihi;
    }

    public String getEkspertizNotu() {
        return ekspertizNotu;
    }

    public void setEkspertizNotu(String ekspertizNotu) {
        if (ekspertizNotu != null && !ekspertizNotu.isBlank()) {
            this.ekspertizNotu = ekspertizNotu.trim();
        }
    }

    public String getAtananLiftKodu() {
        return atananLiftKodu;
    }

    // --- Comparable, equals, hashCode, toString ---

    @Override
    public int compareTo(Tasit diger) {
        if (diger == null) {
            return 1;
        }
        return this.plaka.compareToIgnoreCase(diger.plaka);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Tasit tasit)) return false;
        return Objects.equals(plaka, tasit.plaka);
    }

    @Override
    public int hashCode() {
        return Objects.hash(plaka);
    }

    @Override
    public String toString() {
        String liftBilgisi = atananLiftKodu != null ? " | Lift: " + atananLiftKodu : "";
        String gecikmeBilgisi = geciktiMi() ? " | GECİKMELİ (" + gecikmeSaatiniHesapla() + " sa)" : "";
        return String.format("[%s] %s - %s %s (%d, %,d km) | Müşteri: %s | Durum: %s%s%s",
                getTasitKategorisi(), plaka, marka, model, uretimYili, kilometre,
                musteriAdi, servisDurumu.getGorunenAd(), liftBilgisi, gecikmeBilgisi);
    }
}

