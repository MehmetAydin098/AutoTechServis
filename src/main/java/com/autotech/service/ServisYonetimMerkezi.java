package com.autotech.service;

import com.autotech.exception.GecersizAracVerisiException;
import com.autotech.exception.UyumsuzParcaVeLiftException;
import com.autotech.model.BinekArac;
import com.autotech.model.CekiciTir;
import com.autotech.model.DizelBinekArac;
import com.autotech.model.ElektrikliBinekArac;
import com.autotech.model.ElektronikArizaIslemi;
import com.autotech.model.Fiyatlandirilabilir;
import com.autotech.model.MekanikOnarimIslemi;
import com.autotech.model.Onarilabilir;
import com.autotech.model.ServisDurumu;
import com.autotech.model.ServisIslemi;
import com.autotech.model.Tasit;
import com.autotech.model.UzmanlikAlani;
import com.autotech.model.YakitVeMotorTipi;
import com.autotech.util.DosyaIslemleri;
import com.autotech.util.KayitDeposu;
import com.autotech.util.TarihVeMetinAraclari;
import com.autotech.util.TasitSiralamalari;

import java.io.IOException;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * AutoTechServis otomasyonunun merkezi iş mantığı koordinatörüdür.
 * Araç kabulü, sorgulama, sıralama, lift tahsisi, iş emri ve parça yönetimi,
 * eş zamanlı stok düşüm simülasyonu, dosya ve PostgreSQL kalıcılığını tek noktadan yönetir.
 */
public class ServisYonetimMerkezi {

    /**
     * Atölyedeki tek bir lift istasyonunu (binek veya ağır vasıta) temsil eder.
     */
    public static class LiftIstasyonu {
        private final String liftKodu;
        private final String liftAdi;
        private final boolean agirVasitaKapasiteli;
        private final double maksKapasiteTon;
        private final byte bolgeNo;
        private final char sinifKodu;
        private String mevcutAracPlakasi;

        public LiftIstasyonu(String liftKodu, String liftAdi, boolean agirVasitaKapasiteli, double maksKapasiteTon) {
            this(liftKodu, liftAdi, agirVasitaKapasiteli, maksKapasiteTon,
                    agirVasitaKapasiteli ? (byte) 2 : (byte) 1,
                    agirVasitaKapasiteli ? 'A' : 'B');
        }

        public LiftIstasyonu(String liftKodu, String liftAdi, boolean agirVasitaKapasiteli,
                             double maksKapasiteTon, byte bolgeNo, char sinifKodu) {
            this.liftKodu = liftKodu;
            this.liftAdi = liftAdi;
            this.agirVasitaKapasiteli = agirVasitaKapasiteli;
            this.maksKapasiteTon = maksKapasiteTon;
            this.bolgeNo = bolgeNo;
            this.sinifKodu = sinifKodu;
            this.mevcutAracPlakasi = null;
        }

        public String getLiftKodu() {
            return liftKodu;
        }

        public String getLiftAdi() {
            return liftAdi;
        }

        public boolean isAgirVasitaKapasiteli() {
            return agirVasitaKapasiteli;
        }

        public String getLiftTipiMetni() {
            return agirVasitaKapasiteli ? "Ağır Vasıta Lifti" : "Standart Binek Lifti";
        }

        public double getMaksKapasiteTon() {
            return maksKapasiteTon;
        }

        public byte getBolgeNo() {
            return bolgeNo;
        }

        public char getSinifKodu() {
            return sinifKodu;
        }

        public String getMevcutAracPlakasi() {
            return mevcutAracPlakasi;
        }

        void setMevcutAracPlakasi(String mevcutAracPlakasi) {
            this.mevcutAracPlakasi = mevcutAracPlakasi;
        }

        public boolean doluMu() {
            return mevcutAracPlakasi != null && !mevcutAracPlakasi.isBlank();
        }

        public String getDurumMetni() {
            return doluMu() ? "DOLU (" + mevcutAracPlakasi + ")" : "BOŞ";
        }

        @Override
        public String toString() {
            return String.format(TarihVeMetinAraclari.TR_LOCALE,
                    "[%s | Bölge %d | Sınıf %c] %s (%s | Maks %.1f Ton) -> %s",
                    liftKodu, bolgeNo, sinifKodu, liftAdi, getLiftTipiMetni(), maksKapasiteTon, getDurumMetni());
        }
    }

    // ==================== SINGLETON VE STATIC YAPILAR ====================

    private static ServisYonetimMerkezi instance;
    private static final String[] CALISMA_GUNLERI = {"Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma"};
    private static final String[] LIFT_KODLARI;
    private static final byte ATOLYE_BOLGE_SAYISI;
    private static final short MAKS_GUNLUK_ARAC_KAPASITESI;
    private static final float KDV_YUZDE_ORANI;
    private static final char SERVIS_KALITE_SINIFI;
    private static int toplamSistemIslemi;

    static {
        LIFT_KODLARI = new String[]{"LIFT-B1", "LIFT-B2", "LIFT-B3", "LIFT-A1", "LIFT-A2"};
        ATOLYE_BOLGE_SAYISI = 2;
        MAKS_GUNLUK_ARAC_KAPASITESI = 45;
        KDV_YUZDE_ORANI = 20.0f;
        SERVIS_KALITE_SINIFI = 'A';
        toplamSistemIslemi = 0;
    }

    private final Map<String, Tasit> tasitlar = Collections.synchronizedMap(new LinkedHashMap<>());
    private final KayitDeposu<Tasit> tasitDeposu = new KayitDeposu<>();
    private final Map<String, ServisIslemi> isEmirleri = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, List<ServisIslemi>> aracIsEmriHaritasi = new HashMap<>();
    private final Map<String, LiftIstasyonu> liftIstasyonlari = new LinkedHashMap<>();
    private final String[][] haftalikLiftPlani = new String[CALISMA_GUNLERI.length][LIFT_KODLARI.length];
    private final LinkedList<String> sonIslemGunlugu = new LinkedList<>();
    private final YedekParcaDeposu yedekParcaDeposu;
    private final VeriTabaniBaglantisi veriTabani;
    private ServisDurumTakipThread takipThread;

    private ServisYonetimMerkezi() {
        this.yedekParcaDeposu = new YedekParcaDeposu();
        this.veriTabani = new VeriTabaniBaglantisi();
        liftIstasyonlariniHazirla();
        haftalikLiftPlaniniHazirla();
    }

    /**
     * Singleton tasarım deseni ile merkezi servis yöneticisinin tek örneğini döndürür.
     */
    public static synchronized ServisYonetimMerkezi getInstance() {
        if (instance == null) {
            instance = new ServisYonetimMerkezi();
        }
        return instance;
    }

    public static synchronized int getToplamSistemIslemi() {
        return toplamSistemIslemi;
    }

    private static synchronized void sistemIslemSayaciArtir() {
        toplamSistemIslemi++;
    }

    private void liftIstasyonlariniHazirla() {
        liftIstasyonlari.put("LIFT-B1", new LiftIstasyonu("LIFT-B1", "Binek İstasyon 1", false, 3.5));
        liftIstasyonlari.put("LIFT-B2", new LiftIstasyonu("LIFT-B2", "Binek İstasyon 2 (EV Yalıtımlı)", false, 4.0));
        liftIstasyonlari.put("LIFT-B3", new LiftIstasyonu("LIFT-B3", "Binek Hızlı Bakım 3", false, 3.5));
        liftIstasyonlari.put("LIFT-A1", new LiftIstasyonu("LIFT-A1", "Ağır Vasıta Kanal Lift 1", true, 25.0));
        liftIstasyonlari.put("LIFT-A2", new LiftIstasyonu("LIFT-A2", "Çekici Tır Ağır Lift 2", true, 40.0));
    }

    private void haftalikLiftPlaniniHazirla() {
        for (int gun = 0; gun < haftalikLiftPlani.length; gun++) {
            for (int lift = 0; lift < haftalikLiftPlani[gun].length; lift++) {
                haftalikLiftPlani[gun][lift] = "BOŞ";
            }
        }
    }

    private int bugunGunIndeksi() {
        DayOfWeek gun = LocalDate.now().getDayOfWeek();
        int idx = gun.getValue() - 1;
        return (idx >= 0 && idx < CALISMA_GUNLERI.length) ? idx : 0;
    }

    private int liftKodIndeksi(String liftKodu) {
        for (int i = 0; i < LIFT_KODLARI.length; i++) {
            if (LIFT_KODLARI[i].equalsIgnoreCase(liftKodu)) {
                return i;
            }
        }
        return -1;
    }

    private void haftalikLiftPlaniniGuncelle(String liftKodu, String plaka) {
        int liftIdx = liftKodIndeksi(liftKodu);
        if (liftIdx >= 0) {
            haftalikLiftPlani[bugunGunIndeksi()][liftIdx] =
                    (plaka == null || plaka.isBlank()) ? "BOŞ" : plaka;
        }
    }

    private synchronized void gunlugeKaydet(String mesaj) {
        String zamanli = "[" + TarihVeMetinAraclari.tarihSaatFormatla(LocalDateTime.now()) + "] " + mesaj;
        sonIslemGunlugu.addLast(zamanli);
        if (sonIslemGunlugu.size() > 20) {
            sonIslemGunlugu.removeFirst();
        }
        sistemIslemSayaciArtir();
    }

    // ==================== BAŞLATMA VE ÖRNEK VERİ YÜKLEME ====================

    /**
     * Veritabanı bağlantısını dener; kayıtlı dosyalar varsa yükler, yoksa zengin örnek veriler oluşturur.
     */
    public String sistemiBaslat() {
        StringBuilder bilgi = new StringBuilder();
        veriTabani.baglanVeTablolariHazirla();
        bilgi.append(veriTabani.getSonDurumMesaji()).append("\n");

        try {
            List<Tasit> okunanTasitlar = DosyaIslemleri.tasitlariOku();
            if (!okunanTasitlar.isEmpty()) {
                for (Tasit t : okunanTasitlar) {
                    tasitlar.put(t.getPlaka(), t);
                    tasitDeposu.ekle(t);
                    aracIsEmriHaritasi.putIfAbsent(t.getPlaka(), new ArrayList<>());
                    if (t.getAtananLiftKodu() != null && liftIstasyonlari.containsKey(t.getAtananLiftKodu())) {
                        liftIstasyonlari.get(t.getAtananLiftKodu()).setMevcutAracPlakasi(t.getPlaka());
                        haftalikLiftPlaniniGuncelle(t.getAtananLiftKodu(), t.getPlaka());
                    }
                }
                List<ServisIslemi> okunanEmirler = DosyaIslemleri.isEmirleriniOku(tasitlar);
                for (ServisIslemi islem : okunanEmirler) {
                    isEmirleri.put(islem.getIsEmriNo(), islem);
                    synchronized (aracIsEmriHaritasi) {
                        aracIsEmriHaritasi
                                .computeIfAbsent(islem.getTasit().getPlaka(), k -> new ArrayList<>())
                                .add(islem);
                    }
                }
                gunlugeKaydet("Dosyadan " + okunanTasitlar.size() + " taşıt ve " + okunanEmirler.size() + " iş emri yüklendi.");
                bilgi.append(String.format("Dosyadan %d taşıt ve %d iş emri yüklendi.",
                        okunanTasitlar.size(), okunanEmirler.size()));
                return bilgi.toString();
            }
        } catch (IOException e) {
            bilgi.append("Kayıtlı dosyalar okunamadı: ").append(e.getMessage()).append("\n");
        }

        ornekVerileriOlustur();
        bilgi.append(String.format("Başlangıç örnek verileri yüklendi (%d taşıt, %d iş emri).",
                tasitlar.size(), isEmirleri.size()));
        return bilgi.toString();
    }

    private void ornekVerileriOlustur() {
        try {
            DizelBinekArac dizel = new DizelBinekArac(
                    "34 DZL 401", "WVWZZZ3CZNE001245", "Volkswagen", "Passat",
                    2021, 98500, "Ali Rıza Koç",
                    "Sedan", 4, true, 82.5, true, true);
            dizel.arizaKaydiAc("DPF doluluk uyarısı ve soğuk çalıştırmada enjektör vuruntusu.");
            dizel.setKabulTarihi(LocalDateTime.now().minusDays(2));
            dizel.setTahminiTeslimTarihi(LocalDateTime.now().minusHours(5)); // Gecikme testi için gecikmeli

            ElektrikliBinekArac ev = new ElektrikliBinekArac(
                    "06 EV 2025", "5YJ3E1EA8PF552109", "Tesla", "Model Y",
                    2024, 24300, "Zeynep Arslan",
                    "SUV", 5, 75.0, 96.2, true);
            ev.arizaKaydiAc("DC hızlı şarjda batarya termal yönetim uyarısı.");
            ev.setTahminiTeslimTarihi(LocalDateTime.now().plusHours(18));

            CekiciTir tir = new CekiciTir(
                    "41 TIR 908", "WDB9634031L774321", "Mercedes-Benz", "Actros 1851",
                    2022, 312000, "Marmara Lojistik A.Ş.",
                    40.0, 4, 5.8, 510, true, true);
            tir.arizaKaydiAc("Havalı fren basıncı düşük (5.8 bar), arka aks körük kaçağı şüphesi.");
            tir.setTahminiTeslimTarihi(LocalDateTime.now().plusHours(36));

            BinekArac benzinli = new BinekArac(
                    "35 KSK 712", "JTDBR32E400112233", "Toyota", "Corolla Hybrid",
                    2023, 41200, "Burak Yıldız",
                    YakitVeMotorTipi.HIBRIT, "Sedan", 4, true);
            benzinli.arizaKaydiAc("Periyodik 40.000 km bakımı ve fren hidroliği değişimi.");
            benzinli.setTahminiTeslimTarihi(LocalDateTime.now().plusHours(10));

            tasitKabulEt(dizel);
            tasitKabulEt(ev);
            tasitKabulEt(tir);
            tasitKabulEt(benzinli);

            liftTahsisEt(dizel.getPlaka(), "LIFT-B1");
            liftTahsisEt(ev.getPlaka(), "LIFT-B2");
            liftTahsisEt(tir.getPlaka(), "LIFT-A1");

            MekanikOnarimIslemi emir1 = new MekanikOnarimIslemi(
                    dizel, "DPF temizliği ve enjektör revizyonu",
                    UzmanlikAlani.MEKANIK_MOTOR, "Ahmet Yılmaz", 4.5,
                    false, true, 450.0);
            emir1.parcaEkle("Dizel Common-Rail Enjektör", 1, 6200.0, YakitVeMotorTipi.DIZEL);
            isEmriOlusturVeEkle(emir1);

            ElektronikArizaIslemi emir2 = new ElektronikArizaIslemi(
                    ev, "BMS termal sensör diyagnostik ve yazılım güncellemesi",
                    UzmanlikAlani.YUKSEK_VOLTAJ_EV, "Selin Demir", 3.0,
                    "P0A80", true, true);
            isEmriOlusturVeEkle(emir2);

            MekanikOnarimIslemi emir3 = new MekanikOnarimIslemi(
                    tir, "Havalı fren körüğü değişimi ve basınç kalibrasyonu",
                    UzmanlikAlani.AGIR_VASITA_MEKANIK, "Hasan Kaya", 5.0,
                    true, true, 850.0);
            emir3.parcaEkle("Ağır Vasıta Havalı Fren Körüğü", 2, 4800.0, YakitVeMotorTipi.AGIR_DIZEL);
            isEmriOlusturVeEkle(emir3);
        } catch (Exception e) {
            System.err.println("[ServisYonetimMerkezi] Örnek veri oluşturulurken hata: " + e.getMessage());
        }
    }

    // ==================== 1. ARAÇ KABULÜ VE EKSPERTİZ ====================

    public void tasitKabulEt(Tasit tasit) throws GecersizAracVerisiException {
        if (tasit == null) {
            throw new GecersizAracVerisiException("Kabul edilecek taşıt null olamaz.");
        }
        synchronized (tasitlar) {
            if (tasitlar.containsKey(tasit.getPlaka())) {
                throw new GecersizAracVerisiException("plaka", tasit.getPlaka(),
                        "Bu plakaya sahip bir taşıt sistemde zaten kayıtlı.");
            }
            if (sasiNoIleBul(tasit.getSasiNo()).isPresent()) {
                throw new GecersizAracVerisiException("sasiNo", tasit.getSasiNo(),
                        "Bu şasi numarasına sahip bir taşıt sistemde zaten kayıtlı.");
            }
            tasitlar.put(tasit.getPlaka(), tasit);
            tasitDeposu.ekle(tasit);
            synchronized (aracIsEmriHaritasi) {
                aracIsEmriHaritasi.putIfAbsent(tasit.getPlaka(), new ArrayList<>());
            }
        }
        gunlugeKaydet("Yeni taşıt kabul edildi: " + tasit.getPlaka());
        veriTabani.tasitKaydetVeyaGuncelle(tasit);
    }

    /**
     * Belirtilen plakalı taşıtı sistemden, generic HashSet deposundan ve iç içe iş emri haritasından kaldırır.
     */
    public boolean tasitKaydiniSil(String plaka) throws GecersizAracVerisiException {
        Tasit tasit = plakaIleZorunluBul(plaka);
        if (tasit.getAtananLiftKodu() != null) {
            liftiBosalt(tasit.getAtananLiftKodu());
        }
        synchronized (tasitlar) {
            tasitlar.remove(tasit.getPlaka());
            tasitDeposu.cikar(tasit);
        }
        List<ServisIslemi> bagliEmirler;
        synchronized (aracIsEmriHaritasi) {
            bagliEmirler = aracIsEmriHaritasi.remove(tasit.getPlaka());
        }
        if (bagliEmirler != null) {
            synchronized (isEmirleri) {
                for (ServisIslemi emir : bagliEmirler) {
                    isEmirleri.remove(emir.getIsEmriNo());
                }
            }
        }
        gunlugeKaydet("Taşıt kaydı silindi: " + tasit.getPlaka());
        return true;
    }

    public void arizaKaydiEkle(String plaka, String arizaNotu) throws GecersizAracVerisiException {
        Tasit tasit = plakaIleZorunluBul(plaka);
        tasit.arizaKaydiAc(arizaNotu);
        veriTabani.tasitKaydetVeyaGuncelle(tasit);
    }

    // ==================== 2. LİSTELEME VE ÇOKLU SIRALAMA ====================

    public List<Tasit> tumTasitlariGetir() {
        synchronized (tasitlar) {
            return new ArrayList<>(tasitlar.values());
        }
    }

    public List<Tasit> tasitlariSiraliGetir(TasitSiralamalari.SiralamaOlcutu olcut) {
        return TasitSiralamalari.siralanmisKopyaGetir(tumTasitlariGetir(), olcut);
    }

    // ==================== 3. PLAKA VEYA ŞASİ İLE SORGULAMA ====================

    public Optional<Tasit> plakaIleBul(String plaka) {
        String aranan = TarihVeMetinAraclari.plakaNormalizeEt(plaka);
        if (aranan.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(tasitlar.get(aranan));
    }

    public Optional<Tasit> sasiNoIleBul(String sasiNo) {
        String aranan = TarihVeMetinAraclari.sasiNormalizeEt(sasiNo);
        if (aranan.isEmpty()) {
            return Optional.empty();
        }
        synchronized (tasitlar) {
            for (Tasit t : tasitlar.values()) {
                if (t.getSasiNo().equalsIgnoreCase(aranan)) {
                    return Optional.of(t);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Plaka, şasi numarası veya müşteri adına göre (tam ya da kısmi eşleşme) taşıt arar.
     */
    public List<Tasit> plakaVeyaSasiIleAra(String sorgu) {
        return plakaVeyaSasiIleAra(sorgu, null);
    }

    /**
     * Plaka/şasi sorgusunu isteğe bağlı servis durumu filtresiyle daraltan overloaded arama metodu.
     */
    public List<Tasit> plakaVeyaSasiIleAra(String sorgu, ServisDurumu durumFiltresi) {
        List<Tasit> adaylar;
        if (TarihVeMetinAraclari.metinBosMu(sorgu)) {
            adaylar = tumTasitlariGetir();
        } else {
            String aranan = sorgu.trim().toUpperCase(Locale.ROOT);
            adaylar = KayitDeposu.filtrele(tumTasitlariGetir(), t ->
                    t.getPlaka().contains(aranan)
                            || t.getSasiNo().contains(aranan)
                            || t.getMusteriAdi().toUpperCase(TarihVeMetinAraclari.TR_LOCALE).contains(aranan));
        }
        if (durumFiltresi == null) {
            return adaylar;
        }
        return KayitDeposu.filtrele(adaylar, t -> t.getServisDurumu() == durumFiltresi);
    }

    private Tasit plakaIleZorunluBul(String plaka) throws GecersizAracVerisiException {
        return plakaIleBul(plaka)
                .orElseThrow(() -> new GecersizAracVerisiException("plaka", plaka,
                        "Sistemde bu plakaya ait araç bulunamadı."));
    }

    // ==================== 4. İŞ EMRİ ATAMA VE UYUMLULUK ====================

    public void isEmriOlusturVeEkle(ServisIslemi islem) throws GecersizAracVerisiException {
        if (islem == null) {
            throw new GecersizAracVerisiException("servisIslemi", null, "İş emri null olamaz.");
        }
        isEmirleri.put(islem.getIsEmriNo(), islem);
        synchronized (aracIsEmriHaritasi) {
            List<ServisIslemi> mevcutListe = aracIsEmriHaritasi.computeIfAbsent(
                    islem.getTasit().getPlaka(), k -> new ArrayList<>());
            mevcutListe.add(islem);
            aracIsEmriHaritasi.replace(islem.getTasit().getPlaka(), mevcutListe);
        }
        islem.getTasit().setServisDurumu(islem.getDurum());
        gunlugeKaydet("İş emri açıldı: " + islem.getIsEmriNo() + " (" + islem.getTasit().getPlaka() + ")");
        veriTabani.tasitKaydetVeyaGuncelle(islem.getTasit());
        veriTabani.isEmriKaydetVeyaGuncelle(islem);
    }

    public List<ServisIslemi> tumIsEmirleriniGetir() {
        synchronized (isEmirleri) {
            return new ArrayList<>(isEmirleri.values());
        }
    }

    /**
     * Anonim Comparator sınıfı kullanarak tüm iş emirlerini genel toplam tutarına göre büyükten küçüğe sıralar.
     */
    public List<ServisIslemi> isEmirleriniTutaraGoreSirala() {
        List<ServisIslemi> sirali = tumIsEmirleriniGetir();
        sirali.sort(new Comparator<ServisIslemi>() {
            @Override
            public int compare(ServisIslemi a, ServisIslemi b) {
                return Double.compare(b.genelToplamHesapla(), a.genelToplamHesapla());
            }
        });
        return sirali;
    }

    public Optional<ServisIslemi> isEmriBul(String isEmriNo) {
        if (TarihVeMetinAraclari.metinBosMu(isEmriNo)) {
            return Optional.empty();
        }
        String aranan = isEmriNo.trim().toUpperCase(Locale.ROOT);
        ServisIslemi dogrudan = isEmirleri.get(aranan);
        if (dogrudan != null) {
            return Optional.of(dogrudan);
        }
        return KayitDeposu.ilkEsleseniBul(tumIsEmirleriniGetir(),
                i -> i.getIsEmriNo().equalsIgnoreCase(aranan));
    }

    public List<ServisIslemi> aracinIsEmirleriniGetir(String plaka) {
        String aranan = TarihVeMetinAraclari.plakaNormalizeEt(plaka);
        synchronized (aracIsEmriHaritasi) {
            List<ServisIslemi> liste = aracIsEmriHaritasi.get(aranan);
            return liste == null ? new ArrayList<>() : new ArrayList<>(liste);
        }
    }

    /**
     * Depodan thread-safe stok düşerek ve motor uyumluluğunu denetleyerek iş emrine parça ekler.
     * Stok yetersizse unchecked {@link com.autotech.exception.YetersizStokException} fırlatır.
     */
    public boolean isEmrineParcaEkleVeStoktanDus(String isEmriNo, String parcaKodu, int adet, String ustaAdi)
            throws GecersizAracVerisiException, UyumsuzParcaVeLiftException {
        ServisIslemi islem = isEmriBul(isEmriNo)
                .orElseThrow(() -> new GecersizAracVerisiException("isEmriNo", isEmriNo, "İş emri bulunamadı."));
        YedekParcaDeposu.YedekParca parca = yedekParcaDeposu.parcaBul(parcaKodu);
        if (parca == null) {
            throw new GecersizAracVerisiException("parcaKodu", parcaKodu, "Depoda parça bulunamadı.");
        }

        yedekParcaDeposu.stoktanDusZorunlu(parcaKodu, adet, islem.getTasit(), ustaAdi);
        if (adet == 1 && parca.getUyumluMotorTipi() == null) {
            islem.parcaEkle(parca.getParcaAdi(), parca.getBirimFiyat());
        } else {
            islem.parcaEkle(parca.getParcaAdi(), adet, parca.getBirimFiyat(), parca.getUyumluMotorTipi());
        }
        gunlugeKaydet("Parça eklendi: " + parca.getParcaKodu() + " x" + adet + " -> " + islem.getIsEmriNo());
        veriTabani.isEmriKaydetVeyaGuncelle(islem);
        return true;
    }

    // ==================== 5. LİFT DOLULUK PLANI VE TAHSİS ====================

    public synchronized List<LiftIstasyonu> tumLiftleriGetir() {
        return new ArrayList<>(liftIstasyonlari.values());
    }

    public synchronized List<LiftIstasyonu> uygunBosLiftleriGetir(Tasit tasit) {
        List<LiftIstasyonu> uygunlar = new ArrayList<>();
        if (tasit == null) {
            return uygunlar;
        }
        for (LiftIstasyonu lift : liftIstasyonlari.values()) {
            if (!lift.doluMu() && (!tasit.agirVasitaLiftiGerekliMi() || lift.isAgirVasitaKapasiteli())) {
                uygunlar.add(lift);
            }
        }
        return uygunlar;
    }

    /**
     * Belirtilen plakalı taşıtı uygun ve boş lift istasyonuna tahsis eder.
     * Ağır vasıta aracın standart binek liftine alınmasını UyumsuzParcaVeLiftException ile engeller.
     */
    public synchronized void liftTahsisEt(String plaka, String liftKodu)
            throws GecersizAracVerisiException, UyumsuzParcaVeLiftException {
        Tasit tasit = plakaIleZorunluBul(plaka);
        if (TarihVeMetinAraclari.metinBosMu(liftKodu)) {
            throw new GecersizAracVerisiException("liftKodu", liftKodu, "Lift kodu boş olamaz.");
        }
        String kod = liftKodu.trim().toUpperCase(Locale.ROOT);
        LiftIstasyonu hedefLift = liftIstasyonlari.get(kod);
        if (hedefLift == null) {
            throw new GecersizAracVerisiException("liftKodu", liftKodu, "Böyle bir lift istasyonu bulunamadı.");
        }
        if (hedefLift.doluMu() && !tasit.getPlaka().equalsIgnoreCase(hedefLift.getMevcutAracPlakasi())) {
            throw new UyumsuzParcaVeLiftException("LIFT_DOLU", tasit.getPlaka(),
                    String.format("%s istasyonu şu an %s plakalı araç tarafından kullanılıyor!",
                            kod, hedefLift.getMevcutAracPlakasi()));
        }

        // Önce taşıtın kendi lift uyumluluk kuralını çalıştır (ağır vasıta -> standart lift engeli)
        String eskiLiftKodu = tasit.getAtananLiftKodu();
        tasit.liftTahsisEt(kod, hedefLift.isAgirVasitaKapasiteli());

        // Eski liftteyse boşalt
        if (eskiLiftKodu != null && !eskiLiftKodu.equalsIgnoreCase(kod) && liftIstasyonlari.containsKey(eskiLiftKodu)) {
            liftIstasyonlari.get(eskiLiftKodu).setMevcutAracPlakasi(null);
            haftalikLiftPlaniniGuncelle(eskiLiftKodu, null);
        }
        hedefLift.setMevcutAracPlakasi(tasit.getPlaka());
        haftalikLiftPlaniniGuncelle(kod, tasit.getPlaka());
        gunlugeKaydet("Lift tahsisi: " + tasit.getPlaka() + " -> " + kod);
        veriTabani.tasitKaydetVeyaGuncelle(tasit);
    }

    public synchronized void liftiBosalt(String liftKodu) throws GecersizAracVerisiException {
        if (TarihVeMetinAraclari.metinBosMu(liftKodu)) {
            throw new GecersizAracVerisiException("liftKodu", liftKodu, "Lift kodu boş olamaz.");
        }
        LiftIstasyonu lift = liftIstasyonlari.get(liftKodu.trim().toUpperCase(Locale.ROOT));
        if (lift == null) {
            throw new GecersizAracVerisiException("liftKodu", liftKodu, "Lift istasyonu bulunamadı.");
        }
        if (lift.doluMu()) {
            plakaIleBul(lift.getMevcutAracPlakasi()).ifPresent(t -> {
                t.liftiBosalt();
                veriTabani.tasitKaydetVeyaGuncelle(t);
            });
            lift.setMevcutAracPlakasi(null);
            haftalikLiftPlaniniGuncelle(lift.getLiftKodu(), null);
            gunlugeKaydet("Lift boşaltıldı: " + lift.getLiftKodu());
        }
    }

    /**
     * İki boyutlu dizi (String[5][5]) üzerinde tutulan haftalık atölye lift planını tablo biçiminde döndürür.
     */
    public synchronized String haftalikLiftPlaniniFormatla() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== HAFTALIK ATÖLYE LİFT PLANI (2D Dizi: Gün x İstasyon) ===\n");
        sb.append(String.format("%-12s", "GÜN / LİFT"));
        for (String liftKodu : LIFT_KODLARI) {
            sb.append(String.format(" | %-12s", liftKodu));
        }
        sb.append("\n").append("-".repeat(87)).append("\n");
        for (int gun = 0; gun < haftalikLiftPlani.length; gun++) {
            sb.append(String.format("%-12s", CALISMA_GUNLERI[gun]));
            for (int lift = 0; lift < haftalikLiftPlani[gun].length; lift++) {
                sb.append(String.format(" | %-12s", haftalikLiftPlani[gun][lift]));
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    // ==================== 6. EŞ ZAMANLI STOK DÜŞÜM SİMÜLASYONU ====================

    /**
     * Birden fazla ustanın aynı yedek parçayı aynı anda çekmeye çalıştığı eş zamanlı
     * thread simülasyonunu çalıştırır ve detaylı sonuç raporunu döndürür.
     */
    public String esZamanliStokDusumSimulasyonuCalistir(String parcaKodu, int ustaSayisi, int kisiBasiAdet) {
        YedekParcaDeposu.YedekParca parca = yedekParcaDeposu.parcaBul(parcaKodu);
        if (parca == null) {
            return "Hata: Depoda '" + parcaKodu + "' kodlu yedek parça bulunamadı.";
        }
        int guvenliUstaSayisi = Math.max(2, Math.min(ustaSayisi, 10));
        int guvenliAdet = Math.max(1, kisiBasiAdet);
        int baslangicStok = parca.getStokAdedi();

        List<UstaParcaCekimThread> threadler = new ArrayList<>();
        String[] ustaIsimleri = {"Ahmet", "Mehmet", "Selin", "Hasan", "Caner", "Burak", "Emre", "Deniz", "Kerem", "Mert"};

        for (int i = 0; i < guvenliUstaSayisi; i++) {
            String usta = ustaIsimleri[i % ustaIsimleri.length] + "_Usta";
            int gecikmeMs = 40 + (i * 15);
            threadler.add(new UstaParcaCekimThread(yedekParcaDeposu, usta, parca.getParcaKodu(), guvenliAdet, null, gecikmeMs));
        }

        for (UstaParcaCekimThread t : threadler) {
            t.start();
        }
        try {
            for (UstaParcaCekimThread t : threadler) {
                t.join();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            gunlugeKaydet("Eş zamanlı stok simülasyonu tamamlandı: " + parca.getParcaKodu());
        }

        int basariliSayisi = 0;
        StringBuilder rapor = new StringBuilder();
        rapor.append("=== EŞ ZAMANLI STOK DÜŞÜM SİMÜLASYONU RAPORU ===\n");
        rapor.append(String.format("Parça: %s (%s) | Başlangıç Stoğu: %d | Talep: %d usta x %d adet%n",
                parca.getParcaKodu(), parca.getParcaAdi(), baslangicStok, guvenliUstaSayisi, guvenliAdet));
        rapor.append("------------------------------------------------\n");
        for (UstaParcaCekimThread t : threadler) {
            if (t.isBasarili()) {
                basariliSayisi++;
            }
            rapor.append(String.format("  (%s | %s x%d) %s%n",
                    t.getUstaAdi(), t.getParcaKodu(), t.getTalepAdedi(), t.getSonucMesaji()));
        }
        rapor.append("------------------------------------------------\n");
        rapor.append(String.format("Sonuç: %d/%d çekim başarılı | Bitiş Stoğu: %d (Negatif stok engellendi!)%n",
                basariliSayisi, guvenliUstaSayisi, parca.getStokAdedi()));
        return rapor.toString();
    }

    // ==================== 7. SERVİS DURUMU, TESLİM VE GECİKME ====================

    public void servisDurumuGuncelle(String plaka, ServisDurumu yeniDurum) throws GecersizAracVerisiException {
        Tasit tasit = plakaIleZorunluBul(plaka);
        tasit.setServisDurumu(yeniDurum);
        // Araç teslim edildiyse veya iptal edildiyse üzerindeki lift istasyonunu otomatik boşalt
        if (!yeniDurum.aktifMi() && tasit.getAtananLiftKodu() != null) {
            liftiBosalt(tasit.getAtananLiftKodu());
        }
        for (ServisIslemi islem : aracinIsEmirleriniGetir(plaka)) {
            if (islem.getDurum().aktifMi()) {
                islem.durumGuncelle(yeniDurum);
                veriTabani.isEmriKaydetVeyaGuncelle(islem);
            }
        }
        veriTabani.tasitKaydetVeyaGuncelle(tasit);
    }

    public void tahminiTeslimTarihiGuncelle(String plaka, LocalDateTime yeniTarih) throws GecersizAracVerisiException {
        Tasit tasit = plakaIleZorunluBul(plaka);
        tasit.setTahminiTeslimTarihi(yeniTarih);
        tasit.gecmiseKayitEkle("TAHMİNİ TESLİM GÜNCELLENDİ: " + TarihVeMetinAraclari.tarihSaatFormatla(yeniTarih));
        veriTabani.tasitKaydetVeyaGuncelle(tasit);
    }

    public List<Tasit> gecikenTasitlariGetir() {
        List<Tasit> gecikenler = new ArrayList<>();
        synchronized (tasitlar) {
            for (Tasit t : tasitlar.values()) {
                if (t.geciktiMi()) {
                    gecikenler.add(t);
                }
            }
        }
        return gecikenler;
    }

    public void durumTakipThreadBaslat(long kontrolAraligiMs, Consumer<String> uyariDinleyici) {
        durumTakipThreadDurdur();
        this.takipThread = new ServisDurumTakipThread(this, kontrolAraligiMs, uyariDinleyici);
        this.takipThread.start();
    }

    public void durumTakipThreadDurdur() {
        if (this.takipThread != null) {
            this.takipThread.durdur();
            this.takipThread = null;
        }
    }

    public List<String> anlikSistemUyarilariniGetir() {
        if (this.takipThread != null && this.takipThread.isCalisiyor()) {
            return this.takipThread.anlikKontrolYap();
        }
        ServisDurumTakipThread gecici = new ServisDurumTakipThread(this, 60_000L, null);
        return gecici.anlikKontrolYap();
    }

    // ==================== 8. FATURA VE DOSYA İŞLEMLERİ ====================

    public Path faturaDosyayaYazdir(String isEmriNo) throws GecersizAracVerisiException, IOException {
        ServisIslemi islem = isEmriBul(isEmriNo)
                .orElseThrow(() -> new GecersizAracVerisiException("isEmriNo", isEmriNo, "Fatura kesilecek iş emri bulunamadı."));
        return DosyaIslemleri.faturaYazdir(islem);
    }

    public String faturaDosyadanOku(Path faturaDosyasi) throws IOException {
        return DosyaIslemleri.faturayiDosyadanOku(faturaDosyasi);
    }

    public List<Path> kayitliFaturalariGetir() throws IOException {
        return DosyaIslemleri.kayitliFaturalariListele(DosyaIslemleri.VARSAYILAN_FATURA_KLASORU);
    }

    // ==================== 10. GÜVENLİ KAYIT VE ÇIKIŞ ====================

    /**
     * Arka plan takip thread'ini durdurur, tüm taşıt ve iş emirlerini dosyalara kaydeder
     * ve aktifse PostgreSQL veritabanına senkronize eder.
     */
    public String tumVerileriKaydetVeGuvenliKapat() {
        durumTakipThreadDurdur();
        StringBuilder ozet = new StringBuilder();
        try {
            DosyaIslemleri.tasitlariKaydet(tumTasitlariGetir());
            DosyaIslemleri.isEmirleriniKaydet(tumIsEmirleriniGetir());
            ozet.append(String.format("Dosyaya kaydedildi: %d taşıt, %d iş emri.",
                    tasitlar.size(), isEmirleri.size()));
        } catch (IOException e) {
            ozet.append("Dosya kayıt hatası: ").append(e.getMessage());
        }

        if (veriTabani.isBaglantiAktif()) {
            int dbSayisi = veriTabani.tumVerileriSenkronizeEt(tumTasitlariGetir(), tumIsEmirleriniGetir());
            ozet.append(" | PostgreSQL senkronizasyonu: ").append(dbSayisi).append(" kayıt güncellendi.");
        }
        return ozet.toString();
    }

    /**
     * Markalara göre toplam servis cirosunu alfabetik sırada {@link TreeMap} olarak döndürür.
     */
    public TreeMap<String, Double> markaBazliCiroHaritasiGetir() {
        TreeMap<String, Double> markaCiro = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (ServisIslemi islem : tumIsEmirleriniGetir()) {
            String marka = islem.getTasit().getMarka();
            markaCiro.merge(marka, islem.genelToplamHesapla(), Double::sum);
        }
        return markaCiro;
    }

    /**
     * Atölyenin kapsamlı istatistik raporunu üretir.
     * Generic depo, wildcard'lar, TreeSet/TreeMap/HashMap/LinkedList, interface referansları,
     * primitive tip değerleri, implicit/explicit tip dönüşümleri ve 2D lift planını tek raporda toplar.
     */
    public String atolyeGenelIstatistikRaporuOlustur() {
        List<Tasit> dogalSiraliTasitlar = tasitDeposu.plakayaGoreSiraliListeGetir();
        TreeSet<Tasit> siraliKume = tasitDeposu.dogalSiraliKumeGetir();
        List<ServisIslemi> tutaraGoreEmirler = isEmirleriniTutaraGoreSirala();

        // Generic wildcard (List<? super Integer> ve List<? extends Number>) kullanımı
        List<Integer> kilometreler = new ArrayList<>();
        List<Double> faturaTutarlari = new ArrayList<>();
        int toplamGecmisKaydi = 0;

        for (Tasit t : siraliKume) {
            KayitDeposu.tamSayiEkle(kilometreler, t.getKilometre());
            // Interface referansı (Onarilabilir) kullanımı
            Onarilabilir onarilabilir = t;
            toplamGecmisKaydi += onarilabilir.servisGecmisiniGetir().size();
        }

        double toplamKdv = 0.0;
        List<MekanikOnarimIslemi> mekanikEmirler = new ArrayList<>();
        for (ServisIslemi islem : tutaraGoreEmirler) {
            // Interface referansı (Fiyatlandirilabilir) kullanımı
            Fiyatlandirilabilir fiyatlandirilabilir = islem;
            toplamKdv += fiyatlandirilabilir.kdvHesapla();
            faturaTutarlari.add(islem.genelToplamHesapla());
            if (islem instanceof MekanikOnarimIslemi mekanik) {
                mekanikEmirler.add(mekanik);
            }
        }
        Collections.sort(mekanikEmirler);

        double toplamKm = KayitDeposu.sayisalToplamHesapla(kilometreler);
        double toplamCiro = KayitDeposu.sayisalToplamHesapla(faturaTutarlari);

        int doluLiftSayisi = 0;
        for (LiftIstasyonu lift : tumLiftleriGetir()) {
            if (lift.doluMu()) {
                doluLiftSayisi++;
            }
        }
        // Implicit (int -> double) ve Explicit (double -> int) tip dönüşümü örnekleri
        double doluLiftOndalik = doluLiftSayisi;
        int dolulukYuzdesi = (int) Math.round((doluLiftOndalik / LIFT_KODLARI.length) * 100.0);

        int personelSayisi = veriTabani.tumPersonelleriGetir().size();
        boolean takipAktif = takipThread != null && takipThread.isCalisiyor();
        int sonUyariSayisi = takipThread != null ? takipThread.sonUyarilariGetir().size() : 0;

        StringBuilder sb = new StringBuilder();
        sb.append(String.format(TarihVeMetinAraclari.TR_LOCALE,
                "Atölye Profili : Sınıf '%c' | Bölge Sayısı: %d | Günlük Kapasite: %d araç | KDV: %%%.1f%n",
                SERVIS_KALITE_SINIFI, ATOLYE_BOLGE_SAYISI, MAKS_GUNLUK_ARAC_KAPASITESI, KDV_YUZDE_ORANI));
        sb.append(String.format(TarihVeMetinAraclari.TR_LOCALE,
                "Kayıtlı Personel: %d | Arka Plan Takip Thread: %s (Son Uyarı: %d)%n",
                personelSayisi, takipAktif ? "Aktif" : "Pasif", sonUyariSayisi));
        sb.append(KayitDeposu.listeOzetiOlustur("Taşıt Özeti (List<?>)", dogalSiraliTasitlar)).append("\n");
        sb.append(KayitDeposu.listeOzetiOlustur("İş Emri Özeti (List<?>)", tutaraGoreEmirler)).append("\n");
        sb.append(String.format(TarihVeMetinAraclari.TR_LOCALE,
                "Benzersiz Taşıt (HashSet/TreeSet): %d | Toplam Servis Geçmişi Kaydı: %d | İşlem Sayacı: %d%n",
                tasitDeposu.boyut(), toplamGecmisKaydi, getToplamSistemIslemi()));
        sb.append(String.format(TarihVeMetinAraclari.TR_LOCALE,
                "Toplam Araç Kilometresi: %,.0f km | Lift Doluluk: %%%d (%d/%d)%n",
                toplamKm, dolulukYuzdesi, doluLiftSayisi, LIFT_KODLARI.length));
        sb.append(String.format(TarihVeMetinAraclari.TR_LOCALE,
                "Toplam Ciro: %s | Toplam KDV: %s%n",
                TarihVeMetinAraclari.paraFormatla(toplamCiro, "TL"),
                TarihVeMetinAraclari.paraFormatla(toplamKdv)));
        if (!mekanikEmirler.isEmpty()) {
            MekanikOnarimIslemi enYuksekMekanik = mekanikEmirler.get(mekanikEmirler.size() - 1);
            sb.append(String.format(TarihVeMetinAraclari.TR_LOCALE,
                    "En Yüksek Mekanik İş Emri (Comparable): %s (%s)%n%n",
                    enYuksekMekanik.getIsEmriNo(),
                    TarihVeMetinAraclari.paraFormatla(enYuksekMekanik.genelToplamHesapla())));
        } else {
            sb.append("\n");
        }

        sb.append("--- Marka Bazlı Ciro Dağılımı (TreeMap.entrySet) ---\n");
        TreeMap<String, Double> markaCiro = markaBazliCiroHaritasiGetir();
        if (markaCiro.isEmpty()) {
            sb.append("  Kayıtlı iş emri bulunmuyor.\n");
        } else {
            for (Map.Entry<String, Double> entry : markaCiro.entrySet()) {
                sb.append(String.format(TarihVeMetinAraclari.TR_LOCALE,
                        "  - %-15s : %s%n", entry.getKey(), TarihVeMetinAraclari.paraFormatla(entry.getValue())));
            }
        }

        sb.append("\n").append(haftalikLiftPlaniniFormatla()).append("\n");
        sb.append("--- Son Sistem İşlem Günlüğü (LinkedList) ---\n");
        synchronized (this) {
            if (!sonIslemGunlugu.isEmpty()) {
                // LinkedList.set ile son durum etiketi güncelleme örneği
                int sonIndeks = sonIslemGunlugu.size() - 1;
                String sonSatir = sonIslemGunlugu.get(sonIndeks);
                if (!sonSatir.endsWith(" [RAPORLANDI]")) {
                    sonIslemGunlugu.set(sonIndeks, sonSatir + " [RAPORLANDI]");
                }
            }
            for (String kayit : sonIslemGunlugu) {
                sb.append("  ").append(kayit).append("\n");
            }
        }
        return sb.toString();
    }

    /**
     * {@link AtolyeRaporGorevi} (Runnable) görevini yeni bir {@link Thread} üzerinde çalıştırır,
     * tamamlanmasını {@code join()} ile bekler ve oluşturulan raporu döndürür.
     */
    public String runnableIleAtolyeRaporuUret(String talepEden) {
        AtolyeRaporGorevi gorev = new AtolyeRaporGorevi(this, talepEden);
        Thread raporThread = new Thread(gorev, "AtolyeRapor-Runnable");
        raporThread.start();
        try {
            raporThread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Rapor üretimi sırasında thread kesintiye uğradı: " + e.getMessage();
        } finally {
            gunlugeKaydet("Runnable atölye raporu üretildi (Talep: " + talepEden + ")");
        }
        String ekBilgi = gorev.isTamamlandi() && gorev.getKaydedilenDosya() != null
                ? "\n[Rapor Dosyası]: " + gorev.getKaydedilenDosya().toAbsolutePath()
                : "";
        return gorev.getUretilenRapor() + ekBilgi;
    }

    public KayitDeposu<Tasit> getTasitDeposu() {
        return tasitDeposu;
    }

    public YedekParcaDeposu getYedekParcaDeposu() {
        return yedekParcaDeposu;
    }

    public VeriTabaniBaglantisi getVeriTabani() {
        return veriTabani;
    }
}

