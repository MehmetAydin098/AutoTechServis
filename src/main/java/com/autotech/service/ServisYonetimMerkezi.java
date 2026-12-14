package com.autotech.service;

import com.autotech.exception.GecersizAracVerisiException;
import com.autotech.exception.UyumsuzParcaVeLiftException;
import com.autotech.model.BinekArac;
import com.autotech.model.CekiciTir;
import com.autotech.model.DizelBinekArac;
import com.autotech.model.ElektrikliBinekArac;
import com.autotech.model.ElektronikArizaIslemi;
import com.autotech.model.MekanikOnarimIslemi;
import com.autotech.model.ServisDurumu;
import com.autotech.model.ServisIslemi;
import com.autotech.model.Tasit;
import com.autotech.model.UzmanlikAlani;
import com.autotech.model.YakitVeMotorTipi;
import com.autotech.util.DosyaIslemleri;
import com.autotech.util.TarihVeMetinAraclari;
import com.autotech.util.TasitSiralamalari;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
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
        private String mevcutAracPlakasi;

        public LiftIstasyonu(String liftKodu, String liftAdi, boolean agirVasitaKapasiteli, double maksKapasiteTon) {
            this.liftKodu = liftKodu;
            this.liftAdi = liftAdi;
            this.agirVasitaKapasiteli = agirVasitaKapasiteli;
            this.maksKapasiteTon = maksKapasiteTon;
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
                    "[%s] %s (%s | Maks %.1f Ton) -> %s",
                    liftKodu, liftAdi, getLiftTipiMetni(), maksKapasiteTon, getDurumMetni());
        }
    }

    private final Map<String, Tasit> tasitlar = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, ServisIslemi> isEmirleri = Collections.synchronizedMap(new LinkedHashMap<>());
    private final Map<String, LiftIstasyonu> liftIstasyonlari = new LinkedHashMap<>();
    private final YedekParcaDeposu yedekParcaDeposu;
    private final VeriTabaniBaglantisi veriTabani;
    private ServisDurumTakipThread takipThread;

    public ServisYonetimMerkezi() {
        this.yedekParcaDeposu = new YedekParcaDeposu();
        this.veriTabani = new VeriTabaniBaglantisi();
        liftIstasyonlariniHazirla();
    }

    private void liftIstasyonlariniHazirla() {
        liftIstasyonlari.put("LIFT-B1", new LiftIstasyonu("LIFT-B1", "Binek İstasyon 1", false, 3.5));
        liftIstasyonlari.put("LIFT-B2", new LiftIstasyonu("LIFT-B2", "Binek İstasyon 2 (EV Yalıtımlı)", false, 4.0));
        liftIstasyonlari.put("LIFT-B3", new LiftIstasyonu("LIFT-B3", "Binek Hızlı Bakım 3", false, 3.5));
        liftIstasyonlari.put("LIFT-A1", new LiftIstasyonu("LIFT-A1", "Ağır Vasıta Kanal Lift 1", true, 25.0));
        liftIstasyonlari.put("LIFT-A2", new LiftIstasyonu("LIFT-A2", "Çekici Tır Ağır Lift 2", true, 40.0));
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
                    if (t.getAtananLiftKodu() != null && liftIstasyonlari.containsKey(t.getAtananLiftKodu())) {
                        liftIstasyonlari.get(t.getAtananLiftKodu()).setMevcutAracPlakasi(t.getPlaka());
                    }
                }
                List<ServisIslemi> okunanEmirler = DosyaIslemleri.isEmirleriniOku(tasitlar);
                for (ServisIslemi islem : okunanEmirler) {
                    isEmirleri.put(islem.getIsEmriNo(), islem);
                }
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
            throw new GecersizAracVerisiException("tasit", null, "Kabul edilecek taşıt null olamaz.");
        }
        synchronized (tasitlar) {
            if (tasitlar.containsKey(tasit.getPlaka())) {
                throw new GecersizAracVerisiException("plaka", tasit.getPlaka(),
                        "Bu plakaya sahip bir taşıt sistemde zaten kayıtlı.");
            }
            for (Tasit mevcut : tasitlar.values()) {
                if (mevcut.getSasiNo().equalsIgnoreCase(tasit.getSasiNo())) {
                    throw new GecersizAracVerisiException("sasiNo", tasit.getSasiNo(),
                            "Bu şasi numarasına sahip bir taşıt sistemde zaten kayıtlı.");
                }
            }
            tasitlar.put(tasit.getPlaka(), tasit);
        }
        veriTabani.tasitKaydetVeyaGuncelle(tasit);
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
     * Plaka veya şasi numarasına göre (tam ya da kısmi eşleşme) taşıt arar.
     */
    public List<Tasit> plakaVeyaSasiIleAra(String sorgu) {
        if (TarihVeMetinAraclari.metinBosMu(sorgu)) {
            return tumTasitlariGetir();
        }
        String aranan = sorgu.trim().toUpperCase(Locale.ROOT);
        List<Tasit> sonuclar = new ArrayList<>();
        synchronized (tasitlar) {
            for (Tasit t : tasitlar.values()) {
                if (t.getPlaka().contains(aranan)
                        || t.getSasiNo().contains(aranan)
                        || t.getMusteriAdi().toUpperCase(TarihVeMetinAraclari.TR_LOCALE).contains(aranan)) {
                    sonuclar.add(t);
                }
            }
        }
        return sonuclar;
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
        islem.getTasit().setServisDurumu(islem.getDurum());
        veriTabani.tasitKaydetVeyaGuncelle(islem.getTasit());
        veriTabani.isEmriKaydetVeyaGuncelle(islem);
    }

    public List<ServisIslemi> tumIsEmirleriniGetir() {
        synchronized (isEmirleri) {
            return new ArrayList<>(isEmirleri.values());
        }
    }

    public Optional<ServisIslemi> isEmriBul(String isEmriNo) {
        if (TarihVeMetinAraclari.metinBosMu(isEmriNo)) {
            return Optional.empty();
        }
        return Optional.ofNullable(isEmirleri.get(isEmriNo.trim().toUpperCase(Locale.ROOT)));
    }

    public List<ServisIslemi> aracinIsEmirleriniGetir(String plaka) {
        String aranan = TarihVeMetinAraclari.plakaNormalizeEt(plaka);
        List<ServisIslemi> sonuc = new ArrayList<>();
        synchronized (isEmirleri) {
            for (ServisIslemi islem : isEmirleri.values()) {
                if (islem.getTasit().getPlaka().equalsIgnoreCase(aranan)) {
                    sonuc.add(islem);
                }
            }
        }
        return sonuc;
    }

    /**
     * Depodan thread-safe stok düşerek ve motor uyumluluğunu denetleyerek iş emrine parça ekler.
     */
    public boolean isEmrineParcaEkleVeStoktanDus(String isEmriNo, String parcaKodu, int adet, String ustaAdi)
            throws GecersizAracVerisiException, UyumsuzParcaVeLiftException {
        ServisIslemi islem = isEmriBul(isEmriNo)
                .orElseThrow(() -> new GecersizAracVerisiException("isEmriNo", isEmriNo, "İş emri bulunamadı."));
        YedekParcaDeposu.YedekParca parca = yedekParcaDeposu.parcaBul(parcaKodu);
        if (parca == null) {
            throw new GecersizAracVerisiException("parcaKodu", parcaKodu, "Depoda parça bulunamadı.");
        }

        boolean stoktanDusuldu = yedekParcaDeposu.stoktanDus(parcaKodu, adet, islem.getTasit(), ustaAdi);
        if (!stoktanDusuldu) {
            return false;
        }
        islem.parcaEkle(parca.getParcaAdi(), adet, parca.getBirimFiyat(), parca.getUyumluMotorTipi());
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
        }
        hedefLift.setMevcutAracPlakasi(tasit.getPlaka());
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
        }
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
        for (UstaParcaCekimThread t : threadler) {
            try {
                t.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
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
            rapor.append("  ").append(t.getSonucMesaji()).append("\n");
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
        if (this.takipThread != null) {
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

    public YedekParcaDeposu getYedekParcaDeposu() {
        return yedekParcaDeposu;
    }

    public VeriTabaniBaglantisi getVeriTabani() {
        return veriTabani;
    }
}

