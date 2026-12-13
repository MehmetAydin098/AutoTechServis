package com.autotech.util;

import com.autotech.model.Tasit;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Kayıtlı taşıtları tekli ve çoklu ölçütlere göre sıralamak için Comparator
 * tanımları ve sıralama yardımcı metotlarını içerir.
 */
public final class TasitSiralamalari {

    /**
     * Kullanıcı arayüzünde (konsol ve JavaFX) seçilebilecek sıralama ölçütleri.
     */
    public enum SiralamaOlcutu {
        PLAKA_A_Z("Plakaya Göre (A-Z)"),
        URETIM_YILI_YENIDEN_ESKIYE("Üretim Yılına Göre (Yeniden Eskiye)"),
        URETIM_YILI_ESKIDEN_YENIYE("Üretim Yılına Göre (Eskiden Yeniye)"),
        KILOMETRE_ARTAN("Kilometreye Göre (Düşükten Yükseğe)"),
        KILOMETRE_AZALAN("Kilometreye Göre (Yüksekten Düşüğe)"),
        KABUL_TARIHI_ESKIDEN_YENIYE("Kabul Tarihine Göre (Önce Gelenler)"),
        SERVIS_DURUMU_VE_TESLIM("Servis Aşaması ve Teslim Tarihine Göre"),
        GECIKME_ONCELIKLI("Gecikme Öncelikli (Önce Gecikenler)"),
        KATEGORI_MARKA_MODEL("Kategori, Marka ve Modele Göre (Çoklu Ölçüt)");

        private final String aciklama;

        SiralamaOlcutu(String aciklama) {
            this.aciklama = aciklama;
        }

        public String getAciklama() {
            return aciklama;
        }

        @Override
        public String toString() {
            return aciklama;
        }
    }

    public static final Comparator<Tasit> PLAKAYA_GORE =
            Comparator.comparing(Tasit::getPlaka, String.CASE_INSENSITIVE_ORDER);

    public static final Comparator<Tasit> URETIM_YILI_AZALAN =
            Comparator.comparingInt(Tasit::getUretimYili).reversed()
                    .thenComparing(PLAKAYA_GORE);

    public static final Comparator<Tasit> URETIM_YILI_ARTAN =
            Comparator.comparingInt(Tasit::getUretimYili)
                    .thenComparing(PLAKAYA_GORE);

    public static final Comparator<Tasit> KILOMETRE_ARTAN =
            Comparator.comparingInt(Tasit::getKilometre)
                    .thenComparing(PLAKAYA_GORE);

    public static final Comparator<Tasit> KILOMETRE_AZALAN =
            Comparator.comparingInt(Tasit::getKilometre).reversed()
                    .thenComparing(PLAKAYA_GORE);

    public static final Comparator<Tasit> KABUL_TARIHINE_GORE =
            Comparator.comparing(Tasit::getKabulTarihi, Comparator.nullsLast(LocalDateTime::compareTo))
                    .thenComparing(PLAKAYA_GORE);

    public static final Comparator<Tasit> SERVIS_DURUMU_VE_TESLIM =
            Comparator.comparingInt((Tasit t) -> t.getServisDurumu().getAsamaSirasi())
                    .thenComparing(Tasit::getTahminiTeslimTarihi, Comparator.nullsLast(LocalDateTime::compareTo))
                    .thenComparing(PLAKAYA_GORE);

    public static final Comparator<Tasit> GECIKME_ONCELIKLI =
            Comparator.comparing(Tasit::geciktiMi, Comparator.reverseOrder())
                    .thenComparing(Tasit::gecikmeSaatiniHesapla, Comparator.reverseOrder())
                    .thenComparing(Tasit::getTahminiTeslimTarihi, Comparator.nullsLast(LocalDateTime::compareTo))
                    .thenComparing(PLAKAYA_GORE);

    public static final Comparator<Tasit> KATEGORI_MARKA_MODEL =
            Comparator.comparing(Tasit::getTasitKategorisi, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Tasit::getMarka, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Tasit::getModel, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Tasit::getUretimYili, Comparator.reverseOrder())
                    .thenComparing(PLAKAYA_GORE);

    private TasitSiralamalari() {
        // Utility sınıfı doğrudan örneklenmez.
    }

    /**
     * Seçilen sıralama ölçütüne karşılık gelen Comparator nesnesini döndürür.
     */
    public static Comparator<Tasit> comparatorGetir(SiralamaOlcutu olcut) {
        if (olcut == null) {
            return PLAKAYA_GORE;
        }
        return switch (olcut) {
            case PLAKA_A_Z -> PLAKAYA_GORE;
            case URETIM_YILI_YENIDEN_ESKIYE -> URETIM_YILI_AZALAN;
            case URETIM_YILI_ESKIDEN_YENIYE -> URETIM_YILI_ARTAN;
            case KILOMETRE_ARTAN -> KILOMETRE_ARTAN;
            case KILOMETRE_AZALAN -> KILOMETRE_AZALAN;
            case KABUL_TARIHI_ESKIDEN_YENIYE -> KABUL_TARIHINE_GORE;
            case SERVIS_DURUMU_VE_TESLIM -> SERVIS_DURUMU_VE_TESLIM;
            case GECIKME_ONCELIKLI -> GECIKME_ONCELIKLI;
            case KATEGORI_MARKA_MODEL -> KATEGORI_MARKA_MODEL;
        };
    }

    /**
     * Verilen koleksiyonun orijinal sırasını bozmadan sıralanmış yeni bir liste döndürür.
     */
    public static List<Tasit> siralanmisKopyaGetir(Collection<Tasit> tasitlar, SiralamaOlcutu olcut) {
        List<Tasit> kopya = new ArrayList<>(tasitlar == null ? List.of() : tasitlar);
        kopya.sort(comparatorGetir(olcut));
        return kopya;
    }

    /**
     * Verilen listeyi yerinde sıralar.
     */
    public static void yerindeSirala(List<Tasit> tasitlar, SiralamaOlcutu olcut) {
        if (tasitlar != null) {
            tasitlar.sort(comparatorGetir(olcut));
        }
    }
}

