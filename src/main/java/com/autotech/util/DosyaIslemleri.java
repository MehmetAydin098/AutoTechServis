package com.autotech.util;

import com.autotech.exception.GecersizAracVerisiException;
import com.autotech.exception.UyumsuzParcaVeLiftException;
import com.autotech.model.AgirVasita;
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

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;
import java.util.stream.Stream;

/**
 * Taşıt kayıtlarının, servis iş emirlerinin ve fatura çıktılarının UTF-8 metin
 * dosyalarına yazılması ve dosyalardan okunması işlemlerini yönetir.
 */
public final class DosyaIslemleri {

    private static final String VERI_KLASORU_ADI = "veri";
    public static final Path VARSAYILAN_VERI_KLASORU = Path.of(VERI_KLASORU_ADI);
    public static final Path VARSAYILAN_TASIT_DOSYASI =
            Path.of(VERI_KLASORU_ADI + File.separator + "tasitlar.txt");
    public static final Path VARSAYILAN_IS_EMRI_DOSYASI =
            Path.of(VERI_KLASORU_ADI + File.separator + "is_emirleri.txt");
    public static final Path VARSAYILAN_FATURA_KLASORU =
            Path.of(VERI_KLASORU_ADI + File.separator + "faturalar");
    public static final Path VARSAYILAN_RAPOR_DOSYASI =
            Path.of(VERI_KLASORU_ADI + File.separator + "atolye_raporu.txt");

    private static final String ALAN_AYRACI = ";";
    private static final String LISTE_AYRACI = "||";

    private DosyaIslemleri() {
        // Utility sınıfı doğrudan örneklenmez.
    }

    // ==================== TAŞIT DOSYA İŞLEMLERİ ====================

    public static void tasitlariKaydet(Collection<Tasit> tasitlar) throws IOException {
        tasitlariDosyayaKaydet(tasitlar, VARSAYILAN_TASIT_DOSYASI);
    }

    public static List<Tasit> tasitlariOku() throws IOException {
        return tasitlariDosyadanOku(VARSAYILAN_TASIT_DOSYASI);
    }

    /**
     * Tüm taşıtları alt sınıf tipine özel ekspertiz alanlarıyla birlikte dosyaya kaydeder.
     */
    public static void tasitlariDosyayaKaydet(Collection<Tasit> tasitlar, Path dosyaYolu) throws IOException {
        ustKlasoruOlustur(dosyaYolu);
        try (BufferedWriter yazici = new BufferedWriter(new FileWriter(dosyaYolu.toFile(), StandardCharsets.UTF_8))) {
            yazici.write("# AutoTechServis Tasit Kayitlari (UTF-8)");
            yazici.newLine();
            yazici.write("# TIP;PLAKA;SASI;MARKA;MODEL;YIL;KM;MUSTERI;MOTOR;DURUM;KABUL;TESLIM;LIFT;EKSPERTIZ;OZEL1;OZEL2;OZEL3;OZEL4;OZEL5;OZEL6;GECMIS");
            yazici.newLine();
            if (tasitlar == null) {
                return;
            }
            for (Tasit tasit : tasitlar) {
                yazici.write(tasitSatiraCevir(tasit));
                yazici.newLine();
            }
        }
    }

    /**
     * Kayıtlı taşıt dosyasını okuyup ilgili alt sınıf örneklerini (DizelBinekArac, ElektrikliBinekArac, CekiciTir vb.) yeniden oluşturur.
     */
    public static List<Tasit> tasitlariDosyadanOku(Path dosyaYolu) throws IOException {
        List<Tasit> tasitlar = new ArrayList<>();
        if (dosyaYolu == null || !Files.exists(dosyaYolu)) {
            return tasitlar;
        }
        try (BufferedReader okuyucu = new BufferedReader(new FileReader(dosyaYolu.toFile(), StandardCharsets.UTF_8))) {
            String satir;
            int satirNo = 0;
            while ((satir = okuyucu.readLine()) != null) {
                satirNo++;
                String temiz = satir.trim();
                if (temiz.isEmpty() || temiz.startsWith("#")) {
                    continue;
                }
                try {
                    Tasit tasit = satirdanTasitOlustur(temiz);
                    if (tasit != null) {
                        tasitlar.add(tasit);
                    }
                } catch (Exception e) {
                    System.err.println("[DosyaIslemleri] Taşıt satırı okunamadı (Satır " + satirNo + "): " + e.getMessage());
                }
            }
        }
        return tasitlar;
    }

    private static String tasitSatiraCevir(Tasit t) {
        String tip;
        String ozel1 = "", ozel2 = "", ozel3 = "", ozel4 = "", ozel5 = "", ozel6 = "";

        if (t instanceof DizelBinekArac d) {
            tip = "DIZEL_BINEK";
            ozel1 = TarihVeMetinAraclari.dosyaAlaniTemizle(d.getKasaTipi());
            ozel2 = String.valueOf(d.getKapiSayisi());
            ozel3 = String.valueOf(d.isOtomatikVites());
            ozel4 = String.format(Locale.ROOT, "%.2f", d.getDpfDolulukOrani());
            ozel5 = String.valueOf(d.isEnjektorArizasiVarMi());
            ozel6 = String.valueOf(d.isAdBlueSistemiVarMi());
        } else if (t instanceof ElektrikliBinekArac e) {
            tip = "ELEKTRIKLI_BINEK";
            ozel1 = TarihVeMetinAraclari.dosyaAlaniTemizle(e.getKasaTipi());
            ozel2 = String.valueOf(e.getKapiSayisi());
            ozel3 = String.format(Locale.ROOT, "%.2f", e.getBataryaKapasitesiKwh());
            ozel4 = String.format(Locale.ROOT, "%.2f", e.getBataryaSaglikYuzdesi());
            ozel5 = String.valueOf(e.isYuksekVoltajIzolasyonUygunMu());
        } else if (t instanceof BinekArac b) {
            tip = "BINEK";
            ozel1 = TarihVeMetinAraclari.dosyaAlaniTemizle(b.getKasaTipi());
            ozel2 = String.valueOf(b.getKapiSayisi());
            ozel3 = String.valueOf(b.isOtomatikVites());
        } else if (t instanceof CekiciTir c) {
            tip = "CEKICI_TIR";
            ozel1 = String.format(Locale.ROOT, "%.2f", c.getAzamiYukTon());
            ozel2 = String.valueOf(c.getDingilSayisi());
            ozel3 = String.format(Locale.ROOT, "%.2f", c.getHavaliFrenBasinciBar());
            ozel4 = String.valueOf(c.getMotorBeygirGucu());
            ozel5 = String.valueOf(c.isDorseBagliMi());
            ozel6 = String.valueOf(c.isRetarderVarMi());
        } else if (t instanceof AgirVasita a) {
            tip = "AGIR_VASITA";
            ozel1 = String.format(Locale.ROOT, "%.2f", a.getAzamiYukTon());
            ozel2 = String.valueOf(a.getDingilSayisi());
            ozel3 = String.format(Locale.ROOT, "%.2f", a.getHavaliFrenBasinciBar());
        } else {
            tip = "DIGER";
        }

        List<String> temizGecmis = new ArrayList<>();
        for (String kayit : t.servisGecmisiniGetir()) {
            temizGecmis.add(TarihVeMetinAraclari.dosyaAlaniTemizle(kayit));
        }
        String gecmisMetni = String.join(LISTE_AYRACI, temizGecmis);

        return String.join(ALAN_AYRACI,
                tip,
                TarihVeMetinAraclari.dosyaAlaniTemizle(t.getPlaka()),
                TarihVeMetinAraclari.dosyaAlaniTemizle(t.getSasiNo()),
                TarihVeMetinAraclari.dosyaAlaniTemizle(t.getMarka()),
                TarihVeMetinAraclari.dosyaAlaniTemizle(t.getModel()),
                String.valueOf(t.getUretimYili()),
                String.valueOf(t.getKilometre()),
                TarihVeMetinAraclari.dosyaAlaniTemizle(t.getMusteriAdi()),
                t.getYakitVeMotorTipi().name(),
                t.getServisDurumu().name(),
                TarihVeMetinAraclari.isoTarihSaatFormatla(t.getKabulTarihi()),
                TarihVeMetinAraclari.isoTarihSaatFormatla(t.getTahminiTeslimTarihi()),
                TarihVeMetinAraclari.dosyaAlaniTemizle(t.getAtananLiftKodu()),
                TarihVeMetinAraclari.dosyaAlaniTemizle(t.getEkspertizNotu()),
                ozel1, ozel2, ozel3, ozel4, ozel5, ozel6,
                gecmisMetni
        );
    }

    private static Tasit satirdanTasitOlustur(String satir) throws GecersizAracVerisiException {
        String[] p = satir.split(ALAN_AYRACI, -1);
        if (p.length < 21) {
            throw new IllegalArgumentException("Eksik sütun sayısı (" + p.length + ").");
        }
        String tip = p[0];
        String plaka = p[1];
        String sasi = p[2];
        String marka = p[3];
        String model = p[4];
        int yil = Integer.parseInt(p[5]);
        int km = Integer.parseInt(p[6]);
        String musteri = p[7];
        YakitVeMotorTipi motorTipi = YakitVeMotorTipi.metindenBul(p[8]);
        ServisDurumu durum = ServisDurumu.metindenBul(p[9]);
        LocalDateTime kabulTarihi = TarihVeMetinAraclari.tarihSaatCozumle(p[10]);
        LocalDateTime teslimTarihi = TarihVeMetinAraclari.tarihSaatCozumle(p[11]);
        String liftKodu = p[12];
        String ekspertizNotu = p[13];

        Tasit tasit = switch (tip) {
            case "DIZEL_BINEK" -> new DizelBinekArac(
                    plaka, sasi, marka, model, yil, km, musteri,
                    p[14], Integer.parseInt(p[15]), Boolean.parseBoolean(p[16]),
                    Double.parseDouble(p[17]), Boolean.parseBoolean(p[18]), Boolean.parseBoolean(p[19]));
            case "ELEKTRIKLI_BINEK" -> new ElektrikliBinekArac(
                    plaka, sasi, marka, model, yil, km, musteri,
                    p[14], Integer.parseInt(p[15]),
                    Double.parseDouble(p[16]), Double.parseDouble(p[17]), Boolean.parseBoolean(p[18]));
            case "BINEK" -> new BinekArac(
                    plaka, sasi, marka, model, yil, km, musteri, motorTipi,
                    p[14], Integer.parseInt(p[15]), Boolean.parseBoolean(p[16]));
            case "CEKICI_TIR" -> new CekiciTir(
                    plaka, sasi, marka, model, yil, km, musteri,
                    Double.parseDouble(p[14]), Integer.parseInt(p[15]), Double.parseDouble(p[16]),
                    Integer.parseInt(p[17]), Boolean.parseBoolean(p[18]), Boolean.parseBoolean(p[19]));
            case "AGIR_VASITA" -> new AgirVasita(
                    plaka, sasi, marka, model, yil, km, musteri,
                    Double.parseDouble(p[14]), Integer.parseInt(p[15]), Double.parseDouble(p[16]));
            default -> throw new IllegalArgumentException("Bilinmeyen taşıt tipi: " + tip);
        };

        if (kabulTarihi != null) {
            tasit.setKabulTarihi(kabulTarihi);
        }
        if (teslimTarihi != null) {
            tasit.setTahminiTeslimTarihi(teslimTarihi);
        }
        tasit.setEkspertizNotu(ekspertizNotu);

        List<String> gecmis = p[20].isBlank()
                ? List.of()
                : Arrays.asList(p[20].split("\\|\\|"));
        tasit.kayitliDurumVeLiftYukle(durum, liftKodu, gecmis);
        return tasit;
    }

    // ==================== İŞ EMRİ DOSYA İŞLEMLERİ ====================

    public static void isEmirleriniKaydet(Collection<ServisIslemi> isEmirleri) throws IOException {
        isEmirleriniDosyayaKaydet(isEmirleri, VARSAYILAN_IS_EMRI_DOSYASI);
    }

    public static List<ServisIslemi> isEmirleriniOku(Map<String, Tasit> plakaTasitHaritasi) throws IOException {
        return isEmirleriniDosyadanOku(VARSAYILAN_IS_EMRI_DOSYASI, plakaTasitHaritasi);
    }

    /**
     * Tüm servis iş emirlerini alt sınıf detaylarıyla birlikte dosyaya kaydeder.
     */
    public static void isEmirleriniDosyayaKaydet(Collection<ServisIslemi> isEmirleri, Path dosyaYolu) throws IOException {
        ustKlasoruOlustur(dosyaYolu);
        try (BufferedWriter yazici = new BufferedWriter(new FileWriter(dosyaYolu.toFile(), StandardCharsets.UTF_8))) {
            yazici.write("# AutoTechServis Is Emirleri (UTF-8)");
            yazici.newLine();
            yazici.write("# TUR;IS_EMRI_NO;PLAKA;ACIKLAMA;UZMANLIK;USTA;SURE;PARCA_MALIYET;ISKONTO;DURUM;OLUSTURMA;TAMAMLANMA;OZEL1;OZEL2;OZEL3;PARCALAR");
            yazici.newLine();
            if (isEmirleri == null) {
                return;
            }
            for (ServisIslemi islem : isEmirleri) {
                yazici.write(isEmriSatiraCevir(islem));
                yazici.newLine();
            }
        }
    }

    /**
     * Servis iş emirlerini dosyadan okuyup ilgili taşıtlarla ilişkilendirerek yeniden oluşturur.
     */
    public static List<ServisIslemi> isEmirleriniDosyadanOku(Path dosyaYolu, Map<String, Tasit> plakaTasitHaritasi)
            throws IOException {
        List<ServisIslemi> liste = new ArrayList<>();
        if (dosyaYolu == null || !Files.exists(dosyaYolu) || plakaTasitHaritasi == null) {
            return liste;
        }
        int enBuyukNo = 1000;
        try (BufferedReader okuyucu = new BufferedReader(new FileReader(dosyaYolu.toFile(), StandardCharsets.UTF_8))) {
            String satir;
            int satirNo = 0;
            while ((satir = okuyucu.readLine()) != null) {
                satirNo++;
                String temiz = satir.trim();
                if (temiz.isEmpty() || temiz.startsWith("#")) {
                    continue;
                }
                try {
                    ServisIslemi islem = satirdanIsEmriOlustur(temiz, plakaTasitHaritasi);
                    if (islem != null) {
                        liste.add(islem);
                        enBuyukNo = Math.max(enBuyukNo, isEmriNumarasiCikar(islem.getIsEmriNo()));
                    }
                } catch (Exception e) {
                    System.err.println("[DosyaIslemleri] İş emri satırı okunamadı (Satır " + satirNo + "): " + e.getMessage());
                }
            }
        }
        ServisIslemi.sayacSenkronizeEt(enBuyukNo);
        return liste;
    }

    private static String isEmriSatiraCevir(ServisIslemi islem) {
        String tur;
        String ozel1 = "", ozel2 = "", ozel3 = "";

        if (islem instanceof MekanikOnarimIslemi m) {
            tur = "MEKANIK";
            ozel1 = String.valueOf(m.isAgirLiftKullanimi());
            ozel2 = String.valueOf(m.isSarfMalzemeKullanildiMi());
            ozel3 = String.format(Locale.ROOT, "%.2f", m.getSarfMalzemeUcreti());
        } else if (islem instanceof ElektronikArizaIslemi e) {
            tur = "ELEKTRONIK";
            ozel1 = TarihVeMetinAraclari.dosyaAlaniTemizle(e.getObdArizaKodu());
            ozel2 = String.valueOf(e.isYazilimGuncellemesiYapildiMi());
            ozel3 = String.valueOf(e.isYuksekVoltajTestiGerekliMi());
        } else {
            tur = "DIGER";
        }

        List<String> temizParcalar = new ArrayList<>();
        for (String parca : islem.getKullanilanParcalar()) {
            temizParcalar.add(TarihVeMetinAraclari.dosyaAlaniTemizle(parca));
        }

        return String.join(ALAN_AYRACI,
                tur,
                TarihVeMetinAraclari.dosyaAlaniTemizle(islem.getIsEmriNo()),
                TarihVeMetinAraclari.dosyaAlaniTemizle(islem.getTasit().getPlaka()),
                TarihVeMetinAraclari.dosyaAlaniTemizle(islem.getAciklama()),
                islem.getGerekenUzmanlik().name(),
                TarihVeMetinAraclari.dosyaAlaniTemizle(islem.getAtananUstaAdi()),
                String.format(Locale.ROOT, "%.2f", islem.getTahminiSureSaat()),
                String.format(Locale.ROOT, "%.2f", islem.getParcaMaliyeti()),
                String.format(Locale.ROOT, "%.2f", islem.getIskontoYuzdesi()),
                islem.getDurum().name(),
                TarihVeMetinAraclari.isoTarihSaatFormatla(islem.getOlusturmaTarihi()),
                TarihVeMetinAraclari.isoTarihSaatFormatla(islem.getTamamlanmaTarihi()),
                ozel1, ozel2, ozel3,
                String.join(LISTE_AYRACI, temizParcalar)
        );
    }

    private static ServisIslemi satirdanIsEmriOlustur(String satir, Map<String, Tasit> plakaTasitHaritasi)
            throws GecersizAracVerisiException, UyumsuzParcaVeLiftException {
        String[] p = satir.split(ALAN_AYRACI, -1);
        if (p.length < 16) {
            throw new IllegalArgumentException("Eksik iş emri sütunu (" + p.length + ").");
        }
        String tur = p[0];
        String isEmriNo = p[1];
        String plaka = TarihVeMetinAraclari.plakaNormalizeEt(p[2]);
        Tasit tasit = plakaTasitHaritasi.get(plaka);
        if (tasit == null) {
            throw new IllegalArgumentException("İş emrine bağlı taşıt bulunamadı: " + plaka);
        }
        String aciklama = p[3];
        UzmanlikAlani uzmanlik = UzmanlikAlani.metindenBul(p[4]);
        String usta = p[5];
        double sure = Double.parseDouble(p[6]);
        double parcaMaliyeti = Double.parseDouble(p[7]);
        double iskonto = Double.parseDouble(p[8]);
        ServisDurumu durum = ServisDurumu.metindenBul(p[9]);
        LocalDateTime olusturma = TarihVeMetinAraclari.tarihSaatCozumle(p[10]);
        LocalDateTime tamamlanma = TarihVeMetinAraclari.tarihSaatCozumle(p[11]);

        ServisIslemi islem = switch (tur) {
            case "MEKANIK" -> new MekanikOnarimIslemi(
                    isEmriNo, tasit, aciklama, uzmanlik, usta, sure,
                    Boolean.parseBoolean(p[12]), Boolean.parseBoolean(p[13]), Double.parseDouble(p[14]));
            case "ELEKTRONIK" -> new ElektronikArizaIslemi(
                    isEmriNo, tasit, aciklama, uzmanlik, usta, sure,
                    p[12], Boolean.parseBoolean(p[13]), Boolean.parseBoolean(p[14]));
            default -> throw new IllegalArgumentException("Bilinmeyen işlem türü: " + tur);
        };

        if (olusturma != null) {
            islem.setOlusturmaTarihi(olusturma);
        }
        islem.setTamamlanmaTarihi(tamamlanma);
        List<String> parcalar = p[15].isBlank()
                ? List.of()
                : Arrays.asList(p[15].split("\\|\\|"));
        islem.kayitliVerileriYukle(durum, parcaMaliyeti, iskonto, parcalar);
        return islem;
    }

    private static int isEmriNumarasiCikar(String isEmriNo) {
        try {
            String rakamlar = isEmriNo.replaceAll("[^0-9]", "");
            return rakamlar.isEmpty() ? 1000 : Integer.parseInt(rakamlar);
        } catch (NumberFormatException e) {
            return 1000;
        }
    }

    // ==================== FATURA DOSYA İŞLEMLERİ ====================

    public static Path faturaYazdir(ServisIslemi islem) throws IOException {
        return faturaYazdir(islem, VARSAYILAN_FATURA_KLASORU);
    }

    /**
     * Belirtilen klasöre fatura yazdıran overloaded yardımcı metot.
     */
    public static Path faturaYazdir(ServisIslemi islem, Path faturaKlasoru) throws IOException {
        return faturayiDosyayaYazdir(islem, faturaKlasoru);
    }

    /**
     * Servis işleminin biçimlendirilmiş fatura detayını FileWriter + BufferedWriter ile UTF-8 olarak kaydeder.
     */
    public static Path faturayiDosyayaYazdir(ServisIslemi islem, Path faturaKlasoru) throws IOException {
        if (islem == null) {
            throw new IllegalArgumentException("Fatura yazdırılacak servis işlemi null olamaz.");
        }
        Files.createDirectories(faturaKlasoru);
        String dosyaAdi = String.format("fatura_%s_%s.txt",
                TarihVeMetinAraclari.dosyaAdiTemizle(islem.getIsEmriNo()),
                TarihVeMetinAraclari.dosyaAdiTemizle(islem.getTasit().getPlaka()));
        Path hedefDosya = Path.of(faturaKlasoru.toString() + File.separator + dosyaAdi);
        try (BufferedWriter yazici = new BufferedWriter(new FileWriter(hedefDosya.toFile(), StandardCharsets.UTF_8))) {
            yazici.write(islem.faturaDetayiOlustur());
            yazici.newLine();
        }
        return hedefDosya;
    }

    /**
     * Daha önce dosyaya yazdırılmış bir faturanın tam içeriğini Scanner(File) ve hasNextLine() ile okur.
     */
    public static String faturayiDosyadanOku(Path faturaDosyasi) throws IOException {
        if (faturaDosyasi == null || !Files.exists(faturaDosyasi)) {
            throw new IOException("Fatura dosyası bulunamadı: " + faturaDosyasi);
        }
        StringBuilder icerik = new StringBuilder();
        File dosya = faturaDosyasi.toFile();
        try (Scanner dosyaOkuyucu = new Scanner(dosya, StandardCharsets.UTF_8)) {
            while (dosyaOkuyucu.hasNextLine()) {
                icerik.append(dosyaOkuyucu.nextLine()).append(System.lineSeparator());
            }
        }
        return icerik.toString();
    }

    /**
     * Arka plan Runnable görevinin ürettiği atölye raporunu FileWriter + BufferedWriter ile kaydeder.
     */
    public static Path raporuDosyayaYazdir(String raporMetni) throws IOException {
        ustKlasoruOlustur(VARSAYILAN_RAPOR_DOSYASI);
        try (BufferedWriter yazici = new BufferedWriter(
                new FileWriter(VARSAYILAN_RAPOR_DOSYASI.toFile(), StandardCharsets.UTF_8))) {
            yazici.write(raporMetni == null ? "" : raporMetni);
            yazici.newLine();
        }
        return VARSAYILAN_RAPOR_DOSYASI;
    }

    /**
     * Fatura klasöründeki kayıtlı tüm .txt fatura dosyalarını yeniden eskiye sıralı döndürür.
     */
    public static List<Path> kayitliFaturalariListele(Path faturaKlasoru) throws IOException {
        if (faturaKlasoru == null || !Files.exists(faturaKlasoru)) {
            return List.of();
        }
        try (Stream<Path> akis = Files.list(faturaKlasoru)) {
            return akis
                    .filter(Files::isRegularFile)
                    .filter(yol -> yol.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".txt"))
                    .sorted(Comparator.comparing(Path::getFileName).reversed())
                    .toList();
        }
    }

    private static void ustKlasoruOlustur(Path dosyaYolu) throws IOException {
        Path ustKlasor = dosyaYolu.getParent();
        if (ustKlasor != null) {
            Files.createDirectories(ustKlasor);
        }
    }
}

