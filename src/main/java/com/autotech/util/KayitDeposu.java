package com.autotech.util;

import com.autotech.model.Tasit;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * Sınırlı tür parametresi ({@code <T extends Tasit>}) kullanan generic taşıt kayıt deposudur.
 * Benzersizlik kontrolü için {@link HashSet} (Tasit.equals ve Tasit.hashCode ile),
 * doğal sıralama için {@link TreeSet} ve {@link Collections#sort(List)} (Comparable&lt;Tasit&gt; ile) kullanır.
 * Ayrıca genel amaçlı generic metotlar ve wildcard yardımcı metotları sunar.
 *
 * @param <T> Tasit sınıfı veya alt sınıflarından biri
 */
public class KayitDeposu<T extends Tasit> {

    private final Set<T> benzersizKayitlar;

    public KayitDeposu() {
        this.benzersizKayitlar = new HashSet<>();
    }

    /**
     * Depoya yeni bir taşıt ekler; aynı plakalı taşıt HashSet (equals/hashCode) sayesinde tekrar eklenmez.
     */
    public synchronized boolean ekle(T kayit) {
        if (kayit == null) {
            return false;
        }
        return benzersizKayitlar.add(kayit);
    }

    /**
     * Belirtilen taşıtı depodan kaldırır.
     */
    public synchronized boolean cikar(T kayit) {
        if (kayit == null) {
            return false;
        }
        return benzersizKayitlar.remove(kayit);
    }

    /**
     * Taşıtın depoda kayıtlı olup olmadığını HashSet.contains ile denetler.
     */
    public synchronized boolean icerirMi(T kayit) {
        return kayit != null && benzersizKayitlar.contains(kayit);
    }

    /**
     * Depodaki toplam benzersiz taşıt sayısını döndürür.
     */
    public synchronized int boyut() {
        return benzersizKayitlar.size();
    }

    /**
     * Tüm kayıtları {@link Comparable} (plaka doğal sıralaması) kullanarak {@link TreeSet} içinde döndürür.
     */
    public synchronized TreeSet<T> dogalSiraliKumeGetir() {
        return new TreeSet<>(benzersizKayitlar);
    }

    /**
     * Tüm kayıtları {@link Collections#sort(List)} kullanarak doğal sıraya (plaka A-Z) göre liste olarak döndürür.
     */
    public synchronized List<T> plakayaGoreSiraliListeGetir() {
        List<T> liste = new ArrayList<>(benzersizKayitlar);
        Collections.sort(liste);
        return liste;
    }

    // ==================== GENERIC METOTLAR ====================

    /**
     * Herhangi bir türdeki koleksiyonu verilen koşula göre filtreleyen generic metot.
     */
    public static <E> List<E> filtrele(Collection<E> kaynak, Predicate<E> kosul) {
        List<E> sonuc = new ArrayList<>();
        if (kaynak == null || kosul == null) {
            return sonuc;
        }
        for (E eleman : kaynak) {
            if (kosul.test(eleman)) {
                sonuc.add(eleman);
            }
        }
        return sonuc;
    }

    /**
     * Herhangi bir türdeki koleksiyonda koşulu sağlayan ilk elemanı döndüren generic metot.
     */
    public static <E> Optional<E> ilkEsleseniBul(Collection<E> kaynak, Predicate<E> kosul) {
        if (kaynak == null || kosul == null) {
            return Optional.empty();
        }
        for (E eleman : kaynak) {
            if (kosul.test(eleman)) {
                return Optional.of(eleman);
            }
        }
        return Optional.empty();
    }

    // ==================== WILDCARD METOTLARI ====================

    /**
     * Sınırsız wildcard ({@code List<?>}) kullanarak herhangi bir listenin özet bilgisini metin olarak üretir.
     */
    public static String listeOzetiOlustur(String baslik, List<?> liste) {
        int adet = (liste == null) ? 0 : liste.size();
        String ilkOge = (adet > 0) ? String.valueOf(liste.get(0)) : "Kayıt yok";
        return String.format("%s: %d kayıt (İlk öğe: %s)", baslik, adet, ilkOge);
    }

    /**
     * Üst sınırlı wildcard ({@code List<? extends Number>}) kullanarak farklı sayısal türlerdeki
     * listelerin (Integer, Double, Float, Short vb.) toplamını hesaplar.
     */
    public static double sayisalToplamHesapla(List<? extends Number> sayilar) {
        if (sayilar == null || sayilar.isEmpty()) {
            return 0.0;
        }
        double toplam = 0.0;
        for (Number sayi : sayilar) {
            if (sayi != null) {
                toplam += sayi.doubleValue();
            }
        }
        return toplam;
    }

    /**
     * Alt sınırlı wildcard ({@code List<? super Integer>}) kullanarak hedef listeye tamsayı değer ekler.
     */
    public static void tamSayiEkle(List<? super Integer> hedef, int deger) {
        if (hedef != null) {
            hedef.add(deger);
        }
    }
}
