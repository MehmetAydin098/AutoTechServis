package com.autotech.app;

import com.autotech.exception.GecersizAracVerisiException;
import com.autotech.exception.UyumsuzParcaVeLiftException;
import com.autotech.exception.YetersizStokException;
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
import com.autotech.service.ServisYonetimMerkezi;
import com.autotech.service.YedekParcaDeposu;
import com.autotech.util.TarihVeMetinAraclari;
import com.autotech.util.TasitSiralamalari;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AutoTechServis uygulamasının ana giriş noktasıdır.
 * 10 maddelik konsol yönetim menüsünü ve 9. seçenek üzerinden JavaFX görsel arayüzünü çalıştırır.
 */
public class Main {

    private static final ServisYonetimMerkezi MERKEZ = ServisYonetimMerkezi.getInstance();
    private static final AtomicBoolean JAVAFX_BASLATILDI = new AtomicBoolean(false);
    private static Stage aktifFxPencere;

    public static void main(String[] args) {
        System.out.println(TarihVeMetinAraclari.baslikCizgisi("AUTOTECH SERVİS OTOMASYONU BAŞLATILIYOR"));
        String baslangicBilgisi = MERKEZ.sistemiBaslat();
        System.out.println(baslangicBilgisi);

        // Arka planda gecikme ve kritik stok denetleyen daemon thread'i başlat
        MERKEZ.durumTakipThreadBaslat(30_000L, null);

        // Komut satırından --gui verilirse doğrudan JavaFX ekranını aç
        if (args.length > 0 && "--gui".equalsIgnoreCase(args[0])) {
            javafxArayuzunuAc(true);
            return;
        }

        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            boolean devam = true;
            do {
                anaMenuyuYazdir();
                int secim = tamsayiOku(scanner, "Seçiminiz (1-10): ");
                System.out.println();

                switch (secim) {
                    case 1 -> yeniAracKabulu(scanner);
                    case 2 -> kayitliAraclariListeleVeSirala(scanner);
                    case 3 -> plakaVeyaSasiSorgula(scanner);
                    case 4 -> yeniServisIsEmriAta(scanner);
                    case 5 -> liftDolulukVeTahsis(scanner);
                    case 6 -> yedekParcaVeStokSimulasyonu(scanner);
                    case 7 -> durumGuncelleVeGecikmeTakibi(scanner);
                    case 8 -> isEmriVeFaturaDosyaIslemleri(scanner);
                    case 9 -> javafxArayuzunuAc(false);
                    case 10 -> {
                        guvenliCikisYap();
                        devam = false;
                    }
                    default -> System.out.println("Geçersiz seçim! Lütfen 1 ile 10 arasında bir sayı girin.");
                }
            } while (devam);
        } finally {
            MERKEZ.durumTakipThreadDurdur();
        }
    }

    private static void anaMenuyuYazdir() {
        System.out.println();
        System.out.println(TarihVeMetinAraclari.baslikCizgisi("AUTOTECH SERVİS ANA MENÜ"));
        System.out.println(" 1- Yeni Araç Kabulü ve Ekspertiz Kaydı Oluşturma");
        System.out.println(" 2- Kayıtlı Araçları Listeleme ve Çoklu Ölçüte Göre Sıralama");
        System.out.println(" 3- Plaka veya Şasi Numarasına Göre Detaylı Araç ve Servis Geçmişi Sorgulama");
        System.out.println(" 4- Araca Yeni Servis İş Emri Atama ve Uyumluluk Kontrolü");
        System.out.println(" 5- Atölye Lift Doluluk Planını Görüntüleme ve Boş İstasyon Tahsisi");
        System.out.println(" 6- Yedek Parça Envanter Yönetimi ve Eş Zamanlı Stok Düşüm Simülasyonu");
        System.out.println(" 7- Servis Durumu Güncelleme, Tahmini Teslim Tarihi ve Gecikme");
        System.out.println(" 8- Servis İş Emirlerini ve Faturaları Dosyaya Yazdırma / Dosyadan Okuma");
        System.out.println(" 9- JavaFX Görsel Kullanıcı Arayüzü");
        System.out.println("10- Verileri Kaydederek Sistemden Güvenli Çıkış");
        System.out.println("------------------------------------------------------------");
    }

    // ==================== 1. YENİ ARAÇ KABULÜ VE EKSPERTİZ ====================

    private static void yeniAracKabulu(Scanner scanner) {
        System.out.println("--- 1. Yeni Araç Kabulü ve Ekspertiz Kaydı ---");
        System.out.println("Taşıt Tipi Seçin:");
        System.out.println("  1) Dizel Binek Araç");
        System.out.println("  2) Elektrikli Binek Araç (EV)");
        System.out.println("  3) Çekici Tır (Ağır Vasıta)");
        System.out.println("  4) Benzinli / Hibrit Binek Araç");
        int tip = tamsayiOku(scanner, "Tip (1-4): ");

        try {
            String plaka = metinOku(scanner, "Plaka (ör. 34 ABC 123): ");
            String sasiNo = metinOku(scanner, "Şasi No (min 6 karakter): ");
            String marka = metinOku(scanner, "Marka: ");
            String model = metinOku(scanner, "Model: ");
            int yil = tamsayiOku(scanner, "Üretim Yılı: ");
            int km = tamsayiOku(scanner, "Kilometre: ");
            String musteri = metinOku(scanner, "Müşteri Adı Soyadı: ");

            Tasit yeniTasit;
            switch (tip) {
                case 1 -> {
                    String kasa = metinOku(scanner, "Kasa Tipi (Sedan/Hatchback/SUV): ");
                    int kapi = tamsayiOku(scanner, "Kapı Sayısı (2-6): ");
                    boolean oto = evetHayirOku(scanner, "Otomatik Vites mi? (E/H): ");
                    double dpf = ondalikOku(scanner, "DPF Doluluk Oranı (0-100): ");
                    boolean enj = evetHayirOku(scanner, "Enjektör Arızası Var mı? (E/H): ");
                    boolean adBlue = evetHayirOku(scanner, "AdBlue Sistemi Var mı? (E/H): ");
                    yeniTasit = new DizelBinekArac(plaka, sasiNo, marka, model, yil, km, musteri,
                            kasa, kapi, oto, dpf, enj, adBlue);
                }
                case 2 -> {
                    String kasa = metinOku(scanner, "Kasa Tipi (Sedan/SUV/Hatchback): ");
                    int kapi = tamsayiOku(scanner, "Kapı Sayısı (2-6): ");
                    double kwh = ondalikOku(scanner, "Batarya Kapasitesi (kWh): ");
                    double soh = ondalikOku(scanner, "Batarya Sağlığı SoH (% 0-100): ");
                    boolean hvIzolasyon = evetHayirOku(scanner, "Yüksek Voltaj İzolasyonu Uygun mu? (E/H): ");
                    yeniTasit = new ElektrikliBinekArac(plaka, sasiNo, marka, model, yil, km, musteri,
                            kasa, kapi, kwh, soh, hvIzolasyon);
                }
                case 3 -> {
                    double ton = ondalikOku(scanner, "Azami Yük Kapasitesi (Ton): ");
                    int dingil = tamsayiOku(scanner, "Dingil Sayısı (2-10): ");
                    double bar = ondalikOku(scanner, "Havalı Fren Basıncı (bar, normal 6.5-10.5): ");
                    int hp = tamsayiOku(scanner, "Motor Beygir Gücü (HP): ");
                    boolean dorse = evetHayirOku(scanner, "Dorse Bağlı mı? (E/H): ");
                    boolean retarder = evetHayirOku(scanner, "Retarder Sistemi Var mı? (E/H): ");
                    yeniTasit = new CekiciTir(plaka, sasiNo, marka, model, yil, km, musteri,
                            ton, dingil, bar, hp, dorse, retarder);
                }
                case 4 -> {
                    String kasa = metinOku(scanner, "Kasa Tipi (Sedan/SUV/Hatchback): ");
                    int kapi = tamsayiOku(scanner, "Kapı Sayısı (2-6): ");
                    boolean oto = evetHayirOku(scanner, "Otomatik Vites mi? (E/H): ");
                    boolean hibrit = evetHayirOku(scanner, "Hibrit mi? (E=Hibrit / H=Benzinli): ");
                    YakitVeMotorTipi motor = hibrit ? YakitVeMotorTipi.HIBRIT : YakitVeMotorTipi.BENZINLI;
                    yeniTasit = new BinekArac(plaka, sasiNo, marka, model, yil, km, musteri,
                            motor, kasa, kapi, oto);
                }
                default -> {
                    System.out.println("Geçersiz taşıt tipi seçildi.");
                    return;
                }
            }

            String ariza = metinOku(scanner, "Ekspertiz / Müşteri Şikayeti (boş geçilebilir): ");
            if (!ariza.isBlank()) {
                yeniTasit.arizaKaydiAc(ariza);
            }
            int teslimSaat = tamsayiOku(scanner, "Tahmini Teslim Süresi (kaç saat sonra, ör. 24): ");
            if (teslimSaat > 0) {
                yeniTasit.setTahminiTeslimTarihi(LocalDateTime.now().plusHours(teslimSaat));
            }

            MERKEZ.tasitKabulEt(yeniTasit);
            System.out.println("[BAŞARILI] Taşıt servise kabul edildi:");
            System.out.println("  " + yeniTasit);
            System.out.println("  Ekspertiz Özeti: " + yeniTasit.ekspertizOzetiniGetir());
        } catch (GecersizAracVerisiException e) {
            String alanDetay = e.getAlanAdi() != null
                    ? String.format(" (Alan: %s, Değer: %s)", e.getAlanAdi(), e.getHataliDeger())
                    : "";
            System.out.println("[VERİ DOĞRULAMA HATASI] " + e.getMessage() + alanDetay);
        }
    }

    // ==================== 2. LİSTELEME VE ÇOKLU SIRALAMA ====================

    private static void kayitliAraclariListeleVeSirala(Scanner scanner) {
        System.out.println("--- 2. Kayıtlı Araçları Listeleme ve Çoklu Ölçüte Göre Sıralama ---");
        TasitSiralamalari.SiralamaOlcutu[] olcutler = TasitSiralamalari.SiralamaOlcutu.values();
        for (int i = 0; i < olcutler.length; i++) {
            System.out.printf("  %d) %s%n", i + 1, olcutler[i].getAciklama());
        }
        int secim = tamsayiOku(scanner, "Sıralama Ölçütü (1-" + olcutler.length + "): ");
        TasitSiralamalari.SiralamaOlcutu olcut = (secim >= 1 && secim <= olcutler.length)
                ? olcutler[secim - 1]
                : TasitSiralamalari.SiralamaOlcutu.PLAKA_A_Z;

        List<Tasit> sirali = MERKEZ.tasitlariSiraliGetir(olcut);
        System.out.println("\nSıralama: " + olcut.getAciklama() + " (Toplam: " + sirali.size() + " araç)");
        System.out.println("------------------------------------------------------------------");
        if (sirali.isEmpty()) {
            System.out.println("Sistemde kayıtlı araç bulunmuyor.");
            return;
        }
        for (int i = 0; i < sirali.size(); i++) {
            Tasit t = sirali.get(i);
            System.out.printf("%2d. %s%n", i + 1, t);
        }
    }

    // ==================== 3. PLAKA VEYA ŞASİ SORGULAMA ====================

    private static void plakaVeyaSasiSorgula(Scanner scanner) {
        System.out.println("--- 3. Plaka veya Şasi Numarasına Göre Detaylı Sorgulama ---");
        String sorgu = metinOku(scanner, "Plaka, Şasi No veya Müşteri Adı girin (boş = tümü): ");
        ServisDurumu durumFiltre = null;
        if (evetHayirOku(scanner, "Belirli bir servis durumuna göre filtrelemek ister misiniz? (E/H): ")) {
            ServisDurumu[] durumlar = ServisDurumu.values();
            for (int i = 0; i < durumlar.length; i++) {
                System.out.printf("  %d) %s%n", i + 1, durumlar[i].getGorunenAd());
            }
            int dSecim = tamsayiOku(scanner, "Durum (1-" + durumlar.length + "): ");
            if (dSecim >= 1 && dSecim <= durumlar.length) {
                durumFiltre = durumlar[dSecim - 1];
            }
        }
        List<Tasit> eslesenler = (durumFiltre == null)
                ? MERKEZ.plakaVeyaSasiIleAra(sorgu)
                : MERKEZ.plakaVeyaSasiIleAra(sorgu, durumFiltre);
        if (eslesenler.isEmpty()) {
            System.out.println("Aranan kritere uygun taşıt bulunamadı.");
            return;
        }
        for (Tasit t : eslesenler) {
            System.out.println("============================================================");
            System.out.println(t);
            System.out.println("Şasi No         : " + t.getSasiNo());
            System.out.println("Kayıtlı (HashSet): " + (MERKEZ.getTasitDeposu().icerirMi(t) ? "Doğrulandı" : "Hayır"));
            System.out.println("Kabul Tarihi    : " + TarihVeMetinAraclari.tarihSaatFormatla(t.getKabulTarihi()));
            System.out.println("Tahmini Teslim  : " + TarihVeMetinAraclari.tarihSaatFormatla(t.getTahminiTeslimTarihi())
                    + " (" + TarihVeMetinAraclari.kalanVeyaGecikmeMetni(t.getTahminiTeslimTarihi(),
                    t.getServisDurumu().gecikmeKontroluneTabiMi()) + ")");
            System.out.println("Ekspertiz Özeti : " + t.ekspertizOzetiniGetir());

            List<ServisIslemi> emirler = MERKEZ.aracinIsEmirleriniGetir(t.getPlaka());
            System.out.println("Bağlı İş Emirleri (" + emirler.size() + "):");
            for (ServisIslemi islem : emirler) {
                System.out.println("  * " + islem);
            }

            // Interface referansı (Onarilabilir) üzerinden servis geçmişi okuma
            Onarilabilir onarilabilirArac = t;
            System.out.println("Servis Geçmişi:");
            for (String kayit : onarilabilirArac.servisGecmisiniGetir()) {
                System.out.println("  - " + kayit);
            }
        }

        if (evetHayirOku(scanner, "\nSistemden plaka ile taşıt kaydı silmek ister misiniz? (E/H): ")) {
            String silinecekPlaka = metinOku(scanner, "Silinecek araç plakası: ");
            try {
                MERKEZ.tasitKaydiniSil(silinecekPlaka);
                System.out.println("[BAŞARILI] Taşıt ve bağlı kayıtları sistemden silindi.");
            } catch (GecersizAracVerisiException e) {
                System.out.println("[SİLME HATASI] " + e.getMessage());
            }
        }
    }

    // ==================== 4. İŞ EMRİ ATAMA VE UYUMLULUK ====================

    private static void yeniServisIsEmriAta(Scanner scanner) {
        System.out.println("--- 4. Araca Yeni Servis İş Emri Atama ve Uyumluluk Kontrolü ---");
        String plaka = metinOku(scanner, "İş emri açılacak araç plakası: ");
        Optional<Tasit> tasitOpt = MERKEZ.plakaIleBul(plaka);
        if (tasitOpt.isEmpty()) {
            System.out.println("Bu plakaya ait araç bulunamadı.");
            return;
        }
        Tasit tasit = tasitOpt.get();
        System.out.println("Seçili Araç: " + tasit);
        UzmanlikAlani onerilen = MekanikOnarimIslemi.uygunUzmanlikOner(tasit);
        System.out.println("Önerilen Uzmanlık: " + onerilen.getAciklama());
        System.out.println("İşlem Türü: 1) Mekanik Onarım   2) Elektronik Arıza / Diyagnostik");
        int tur = tamsayiOku(scanner, "Seçim (1-2): ");

        UzmanlikAlani[] uzmanliklar = UzmanlikAlani.values();
        System.out.println("Uzmanlık Alanı Seçin:");
        for (int i = 0; i < uzmanliklar.length; i++) {
            String yetkiNotu = uzmanliklar[i].isAgirVasitaYetkiliMi() ? " [Ağır Vasıta Yetkili]" : "";
            System.out.printf("  %d) %s (%.0f TL/saat)%s%n", i + 1,
                    uzmanliklar[i].getAciklama(), uzmanliklar[i].getSaatlikIscilikUcreti(), yetkiNotu);
        }
        int uzmSecim = tamsayiOku(scanner, "Uzmanlık (1-" + uzmanliklar.length + "): ");
        if (uzmSecim < 1 || uzmSecim > uzmanliklar.length) {
            System.out.println("Geçersiz uzmanlık seçimi.");
            return;
        }
        UzmanlikAlani uzmanlik = uzmanliklar[uzmSecim - 1];

        String usta = metinOku(scanner, "Sorumlu Usta Adı: ");
        String aciklama = metinOku(scanner, "İşlem Açıklaması: ");
        double sure = ondalikOku(scanner, "Tahmini Süre (Saat): ");

        try {
            ServisIslemi islem;
            if (tur == 1) {
                boolean agirLift = evetHayirOku(scanner, "Ağır Vasıta Lifti Kullanılacak mı? (E/H): ");
                boolean sarf = evetHayirOku(scanner, "Sarf Malzeme Kullanılacak mı? (E/H): ");
                double sarfUcreti = sarf ? ondalikOku(scanner, "Sarf Malzeme Ücreti (TL): ") : 0.0;
                islem = new MekanikOnarimIslemi(tasit, aciklama, uzmanlik, usta, sure, agirLift, sarf, sarfUcreti);
            } else if (tur == 2) {
                String obd = metinOku(scanner, "OBD-II Arıza Kodu (ör. P0300, P0A80): ");
                boolean yazilim = evetHayirOku(scanner, "ECU/BMS Yazılım Güncellemesi Yapılacak mı? (E/H): ");
                boolean hvTest = evetHayirOku(scanner, "Yüksek Voltaj (HV) Testi Gerekli mi? (E/H): ");
                islem = new ElektronikArizaIslemi(tasit, aciklama, uzmanlik, usta, sure, obd, yazilim, hvTest);
            } else {
                System.out.println("Geçersiz işlem türü.");
                return;
            }

            MERKEZ.isEmriOlusturVeEkle(islem);
            System.out.println("[BAŞARILI] İş emri oluşturuldu: " + islem);

            if (evetHayirOku(scanner, "Bu iş emrine depodan yedek parça eklemek ister misiniz? (E/H): ")) {
                MERKEZ.getYedekParcaDeposu().tumParcalariGetir().forEach(p -> System.out.println("  " + p));
                String parcaKodu = metinOku(scanner, "Parça Kodu: ");
                int adet = tamsayiOku(scanner, "Adet: ");
                MERKEZ.isEmrineParcaEkleVeStoktanDus(islem.getIsEmriNo(), parcaKodu, adet, usta);
                System.out.println("[BAŞARILI] Parça iş emrine eklendi ve stoktan düşüldü.");
            }
        } catch (UyumsuzParcaVeLiftException e) {
            System.out.printf("[UYUMLULUK ENGELİ | Tür: %s | Plaka: %s] %s%n",
                    e.getUyumsuzlukTuru(), e.getAracPlakasi(), e.getMessage());
        } catch (GecersizAracVerisiException e) {
            System.out.println("[VERİ HATASI] " + e.getMessage());
        } catch (YetersizStokException e) {
            System.out.printf("[YETERSİZ STOK] %s için %d adet istendi, mevcut stok: %d%n",
                    e.getParcaKodu(), e.getTalepEdilenAdet(), e.getMevcutStok());
        } catch (Exception e) {
            System.out.println("[BEKLENMEYEN HATA] " + e.getMessage());
        }
    }

    // ==================== 5. LİFT DOLULUK PLANI VE TAHSİS ====================

    private static void liftDolulukVeTahsis(Scanner scanner) {
        System.out.println("--- 5. Atölye Lift Doluluk Planı ve İstasyon Tahsisi ---");
        MERKEZ.tumLiftleriGetir().forEach(l -> System.out.println("  " + l));
        System.out.println();
        System.out.println(MERKEZ.haftalikLiftPlaniniFormatla());
        System.out.println("1) Araca Lift Tahsis Et   2) Lift İstasyonunu Boşalt   0) Geri");
        int alt = tamsayiOku(scanner, "Seçim: ");
        try {
            if (alt == 1) {
                String plaka = metinOku(scanner, "Araç Plakası: ");
                MERKEZ.plakaIleBul(plaka).ifPresent(t -> {
                    List<ServisYonetimMerkezi.LiftIstasyonu> uygunBoslar = MERKEZ.uygunBosLiftleriGetir(t);
                    System.out.println("Bu araç için uygun boş liftler (" + uygunBoslar.size() + "):");
                    uygunBoslar.forEach(l -> System.out.println("  -> " + l.getLiftKodu() + " (" + l.getLiftAdi() + ")"));
                });
                String liftKodu = metinOku(scanner, "Lift Kodu (ör. LIFT-B1, LIFT-A1): ");
                MERKEZ.liftTahsisEt(plaka, liftKodu);
                System.out.println("[BAŞARILI] " + plaka + " -> " + liftKodu + " istasyonuna alındı.");
            } else if (alt == 2) {
                String liftKodu = metinOku(scanner, "Boşaltılacak Lift Kodu: ");
                MERKEZ.liftiBosalt(liftKodu);
                System.out.println("[BAŞARILI] " + liftKodu + " boşaltıldı.");
            }
        } catch (UyumsuzParcaVeLiftException e) {
            System.out.println("[LİFT UYUMSUZLUK / DOLULUK HATASI] " + e.getMessage());
        } catch (GecersizAracVerisiException e) {
            System.out.println("[HATA] " + e.getMessage());
        }
    }

    // ==================== 6. YEDEK PARÇA VE EŞ ZAMANLI STOK SİMÜLASYONU ====================

    private static void yedekParcaVeStokSimulasyonu(Scanner scanner) {
        System.out.println("--- 6. Yedek Parça Envanteri ve Eş Zamanlı Stok Düşüm Simülasyonu ---");
        MERKEZ.getYedekParcaDeposu().tumParcalariGetir().forEach(p -> System.out.println("  " + p));
        System.out.println("\n1) Eş Zamanlı Stok Düşüm Simülasyonu Çalıştır   2) Stoğa Parça Ekle   3) Stok Logları   4) Atölye Sarf Çıkışı   0) Geri");
        int alt = tamsayiOku(scanner, "Seçim: ");
        if (alt == 1) {
            String kod = metinOku(scanner, "Simüle edilecek Parça Kodu (ör. DZL-ENJ-01): ");
            int ustaSayisi = tamsayiOku(scanner, "Eş zamanlı çalışacak Usta (Thread) Sayısı (2-10): ");
            int adet = tamsayiOku(scanner, "Her ustanın çekeceği adet: ");
            System.out.println();
            System.out.println(MERKEZ.esZamanliStokDusumSimulasyonuCalistir(kod, ustaSayisi, adet));
        } else if (alt == 2) {
            String kod = metinOku(scanner, "Parça Kodu: ");
            int adet = tamsayiOku(scanner, "Eklenecek Adet: ");
            try {
                MERKEZ.getYedekParcaDeposu().stokEkle(kod, adet);
                System.out.println("[BAŞARILI] Stok güncellendi.");
            } catch (IllegalArgumentException e) {
                System.out.println("[HATA] " + e.getMessage());
            }
        } else if (alt == 3) {
            MERKEZ.getYedekParcaDeposu().stokHareketLoglariniGetir().forEach(System.out::println);
        } else if (alt == 4) {
            String kod = metinOku(scanner, "Atölye sarf çıkışı yapılacak Parça Kodu: ");
            int adet = tamsayiOku(scanner, "Adet: ");
            String usta = metinOku(scanner, "Teslim Alan Usta: ");
            try {
                boolean ok = MERKEZ.getYedekParcaDeposu().stoktanDus(kod, adet, usta);
                System.out.println(ok ? "[BAŞARILI] Stoktan düşüldü." : "[UYARI] Yetersiz stok!");
            } catch (UyumsuzParcaVeLiftException | IllegalArgumentException e) {
                System.out.println("[HATA] " + e.getMessage());
            }
        }
    }

    // ==================== 7. SERVİS DURUMU, TESLİM VE GECİKME ====================

    private static void durumGuncelleVeGecikmeTakibi(Scanner scanner) {
        System.out.println("--- 7. Servis Durumu Güncelleme, Tahmini Teslim Tarihi ve Gecikme ---");
        List<String> uyarilar = MERKEZ.anlikSistemUyarilariniGetir();
        if (uyarilar.isEmpty()) {
            System.out.println("Anlık gecikme veya kritik stok uyarısı yok.");
        } else {
            System.out.println("AKTİF UYARILAR:");
            uyarilar.forEach(u -> System.out.println("  ! " + u));
        }

        System.out.println("\n1) Araç Servis Durumu Güncelle   2) Tahmini Teslim Tarihi Güncelle   0) Geri");
        int alt = tamsayiOku(scanner, "Seçim: ");
        try {
            if (alt == 1) {
                String plaka = metinOku(scanner, "Araç Plakası: ");
                MERKEZ.plakaIleBul(plaka).ifPresent(t -> System.out.println(
                        "Mevcut Durum: " + t.getServisDurumu().getGorunenAd()
                                + " | Önerilen Sonraki Aşama: " + t.getServisDurumu().sonrakiAsama().getGorunenAd()));
                ServisDurumu[] durumlar = ServisDurumu.values();
                for (int i = 0; i < durumlar.length; i++) {
                    System.out.printf("  %d) %s%n", i + 1, durumlar[i].getGorunenAd());
                }
                int dSecim = tamsayiOku(scanner, "Yeni Durum (1-" + durumlar.length + "): ");
                if (dSecim >= 1 && dSecim <= durumlar.length) {
                    MERKEZ.servisDurumuGuncelle(plaka, durumlar[dSecim - 1]);
                    System.out.println("[BAŞARILI] Servis durumu güncellendi.");
                }
            } else if (alt == 2) {
                String plaka = metinOku(scanner, "Araç Plakası: ");
                int saat = tamsayiOku(scanner, "Şu andan itibaren kaç saat sonrası? (negatif değer gecikme testi yapar): ");
                MERKEZ.tahminiTeslimTarihiGuncelle(plaka, LocalDateTime.now().plusHours(saat));
                System.out.println("[BAŞARILI] Tahmini teslim tarihi güncellendi.");
            }
        } catch (GecersizAracVerisiException e) {
            System.out.println("[HATA] " + e.getMessage());
        }
    }

    // ==================== 8. İŞ EMRİ VE FATURA DOSYA İŞLEMLERİ ====================

    private static void isEmriVeFaturaDosyaIslemleri(Scanner scanner) {
        System.out.println("--- 8. İş Emirleri ve Faturaları Dosyaya Yazdırma / Okuma ---");
        List<ServisIslemi> emirler = MERKEZ.tumIsEmirleriniGetir();
        emirler.forEach(e -> System.out.println("  " + e));
        System.out.println("\n1) İş Emrine İskonto Uygula   2) Faturayı Dosyaya Yazdır   3) Kayıtlı Fatura Oku   4) Runnable Atölye Raporu Üret   0) Geri");
        int alt = tamsayiOku(scanner, "Seçim: ");
        try {
            if (alt == 1) {
                String no = metinOku(scanner, "İş Emri No (ör. IE-1001): ");
                double yuzde = ondalikOku(scanner, "İskonto Yüzdesi (0-100): ");
                ServisIslemi islem = MERKEZ.isEmriBul(no)
                        .orElseThrow(() -> new GecersizAracVerisiException("isEmriNo", no, "İş emri bulunamadı."));
                // Interface referansı (Fiyatlandirilabilir) üzerinden iskonto ve KDV hesabı
                Fiyatlandirilabilir fiyatlandirilabilir = islem;
                double netTutar = fiyatlandirilabilir.iskontoUygula(yuzde);
                System.out.println("[BAŞARILI] Net ara toplam: " + TarihVeMetinAraclari.paraFormatla(netTutar)
                        + " | KDV: " + TarihVeMetinAraclari.paraFormatla(fiyatlandirilabilir.kdvHesapla())
                        + " | Yeni genel toplam: " + TarihVeMetinAraclari.paraFormatla(islem.genelToplamHesapla()));
            } else if (alt == 2) {
                String no = metinOku(scanner, "Faturası yazdırılacak İş Emri No: ");
                Path dosya = MERKEZ.faturaDosyayaYazdir(no);
                System.out.println("[BAŞARILI] Fatura kaydedildi: " + dosya.toAbsolutePath());
                System.out.println(MERKEZ.faturaDosyadanOku(dosya));
            } else if (alt == 3) {
                List<Path> faturalar = MERKEZ.kayitliFaturalariGetir();
                if (faturalar.isEmpty()) {
                    System.out.println("Kayıtlı fatura dosyası bulunmuyor.");
                    return;
                }
                for (int i = 0; i < faturalar.size(); i++) {
                    System.out.printf("  %d) %s%n", i + 1, faturalar.get(i).getFileName());
                }
                int secim = tamsayiOku(scanner, "Okunacak Fatura No: ");
                if (secim >= 1 && secim <= faturalar.size()) {
                    System.out.println(MERKEZ.faturaDosyadanOku(faturalar.get(secim - 1)));
                }
            } else if (alt == 4) {
                System.out.println("Arka plan Runnable thread'i ile atölye raporu hazırlanıyor...");
                System.out.println(MERKEZ.runnableIleAtolyeRaporuUret("Konsol Yönetici"));
            }
        } catch (GecersizAracVerisiException e) {
            System.out.println("[VERİ HATASI] " + e.getMessage());
        } catch (IOException e) {
            System.out.println("[DOSYA HATASI] " + e.getMessage());
        } catch (Exception e) {
            System.out.println("[GENEL HATA] " + e.getMessage());
        } finally {
            System.out.println("--- Dosya / Fatura modülü işlemi sonlandı ---");
        }
    }

    // ==================== 9. JAVAFX GÖRSEL KULLANICI ARAYÜZÜ ====================

    private static void javafxArayuzunuAc(boolean sadeceGuiModu) {
        System.out.println("JavaFX görsel kullanıcı arayüzü açılıyor...");
        Runnable pencereAcici = () -> {
            try {
                if (aktifFxPencere != null && aktifFxPencere.isShowing()) {
                    aktifFxPencere.toFront();
                    aktifFxPencere.requestFocus();
                    return;
                }
                FXMLLoader loader = new FXMLLoader(Main.class.getResource("/com/autotech/app/giris_ekrani.fxml"));
                Parent root = loader.load();
                GirisEkraniController controller = loader.getController();
                controller.baslat(MERKEZ);

                Stage stage = new Stage();
                stage.setTitle("AutoTechServis - Personel Girişi");
                stage.setScene(new Scene(root));
                stage.setResizable(false);
                if (sadeceGuiModu) {
                    stage.setOnCloseRequest(e -> {
                        MERKEZ.tumVerileriKaydetVeGuvenliKapat();
                        Platform.exit();
                    });
                }
                aktifFxPencere = stage;
                stage.show();
            } catch (Exception e) {
                System.err.println("[JavaFX Başlatma Hatası] " + e.getMessage());
            }
        };

        if (JAVAFX_BASLATILDI.compareAndSet(false, true)) {
            Platform.startup(() -> {
                Platform.setImplicitExit(sadeceGuiModu);
                pencereAcici.run();
            });
        } else {
            Platform.runLater(pencereAcici);
        }
    }

    // ==================== 10. GÜVENLİ ÇIKIŞ ====================

    private static void guvenliCikisYap() {
        System.out.println(TarihVeMetinAraclari.baslikCizgisi("VERİLER KAYDEDİLİYOR VE GÜVENLİ ÇIKIŞ YAPILIYOR"));
        String ozet = MERKEZ.tumVerileriKaydetVeGuvenliKapat();
        System.out.println(ozet);
        if (JAVAFX_BASLATILDI.get()) {
            Platform.exit();
        }
        System.out.println("AutoTechServis güvenli şekilde kapatıldı. İyi çalışmalar!");
    }

    // ==================== GİRDİ YARDIMCILARI ====================

    private static String metinOku(Scanner scanner, String istem) {
        System.out.print(istem);
        return scanner.nextLine().trim();
    }

    private static int tamsayiOku(Scanner scanner, String istem) {
        while (true) {
            System.out.print(istem);
            String satir = scanner.nextLine().trim();
            try {
                return Integer.parseInt(satir);
            } catch (NumberFormatException e) {
                System.out.println("Lütfen geçerli bir tam sayı girin.");
            }
        }
    }

    private static double ondalikOku(Scanner scanner, String istem) {
        while (true) {
            System.out.print(istem);
            String satir = scanner.nextLine().trim().replace(',', '.');
            try {
                return Double.parseDouble(satir);
            } catch (NumberFormatException e) {
                System.out.println("Lütfen geçerli bir sayı girin (ör. 12.5).");
            }
        }
    }

    private static boolean evetHayirOku(Scanner scanner, String istem) {
        System.out.print(istem);
        String cevap = scanner.nextLine().trim();
        return cevap.equalsIgnoreCase("E") || cevap.equalsIgnoreCase("EVET") || cevap.equalsIgnoreCase("Y");
    }
}
