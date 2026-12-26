package com.autotech.service;

import com.autotech.exception.UyumsuzParcaVeLiftException;
import com.autotech.exception.YetersizStokException;
import com.autotech.model.Tasit;
import com.autotech.model.YakitVeMotorTipi;
import com.autotech.util.TarihVeMetinAraclari;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Atölye yedek parça envanterini, motor tipi uyumluluk kontrolünü ve
 * eş zamanlı (thread-safe) stok düşüm işlemlerini yöneten depo sınıfı.
 */
public class YedekParcaDeposu {

    /**
     * Envanterdeki tek bir yedek parça kalemini temsil eder.
     */
    public static class YedekParca {
        private final String parcaKodu;
        private final String parcaAdi;
        private final YakitVeMotorTipi uyumluMotorTipi; // null -> tüm araçlarla uyumlu evrensel parça
        private double birimFiyat;
        private int stokAdedi;
        private int kritikEsik;

        public YedekParca(String parcaKodu, String parcaAdi, YakitVeMotorTipi uyumluMotorTipi,
                          double birimFiyat, int stokAdedi, int kritikEsik) {
            this.parcaKodu = parcaKodu.trim().toUpperCase(Locale.ROOT);
            this.parcaAdi = parcaAdi.trim();
            this.uyumluMotorTipi = uyumluMotorTipi;
            this.birimFiyat = Math.max(0, birimFiyat);
            this.stokAdedi = Math.max(0, stokAdedi);
            setKritikEsik(Math.max(0, kritikEsik));
        }

        public String getParcaKodu() {
            return parcaKodu;
        }

        public String getParcaAdi() {
            return parcaAdi;
        }

        public YakitVeMotorTipi getUyumluMotorTipi() {
            return uyumluMotorTipi;
        }

        public String getUyumluMotorMetni() {
            return uyumluMotorTipi == null ? "Evrensel (Tüm Araçlar)" : uyumluMotorTipi.getAciklama();
        }

        public double getBirimFiyat() {
            return birimFiyat;
        }

        public void setBirimFiyat(double birimFiyat) {
            if (birimFiyat >= 0) {
                this.birimFiyat = birimFiyat;
            }
        }

        public int getStokAdedi() {
            return stokAdedi;
        }

        void setStokAdedi(int stokAdedi) {
            this.stokAdedi = Math.max(0, stokAdedi);
        }

        public int getKritikEsik() {
            return kritikEsik;
        }

        public void setKritikEsik(int kritikEsik) {
            if (kritikEsik >= 0) {
                this.kritikEsik = kritikEsik;
            }
        }

        public boolean kritikStokAltindaMi() {
            return stokAdedi <= kritikEsik;
        }

        @Override
        public String toString() {
            String kritikUyari = kritikStokAltindaMi() ? " [KRİTİK STOK!]" : "";
            return String.format(TarihVeMetinAraclari.TR_LOCALE,
                    "[%s] %s | Uyum: %s | Fiyat: %s | Stok: %d adet%s",
                    parcaKodu, parcaAdi, getUyumluMotorMetni(),
                    TarihVeMetinAraclari.paraFormatla(birimFiyat), stokAdedi, kritikUyari);
        }
    }

    private final Map<String, YedekParca> envanter = new LinkedHashMap<>();
    private final List<String> stokHareketLoglari = new ArrayList<>();

    public YedekParcaDeposu() {
        varsayilanParcalariYukle();
    }

    /**
     * Atölye başlangıcında örnek dizel, elektrikli, ağır vasıta ve evrensel parçaları yükler.
     */
    private void varsayilanParcalariYukle() {
        parcaTanimlaVeyaStokEkle("DZL-DPF-01", "Dizel Partikül Filtresi (DPF)", YakitVeMotorTipi.DIZEL, 14500.0, 5, 2);
        parcaTanimlaVeyaStokEkle("DZL-ENJ-01", "Dizel Common-Rail Enjektör", YakitVeMotorTipi.DIZEL, 6200.0, 8, 3);
        parcaTanimlaVeyaStokEkle("DZL-FLT-01", "Dizel Yakıt ve Yağ Filtre Seti", YakitVeMotorTipi.DIZEL, 1350.0, 15, 4);

        parcaTanimlaVeyaStokEkle("EV-BMS-01", "Yüksek Voltaj BMS Kontrol Modülü", YakitVeMotorTipi.ELEKTRIKLI, 22000.0, 4, 2);
        parcaTanimlaVeyaStokEkle("EV-INV-01", "Elektrikli Araç Güç İnverteri", YakitVeMotorTipi.ELEKTRIKLI, 28500.0, 3, 1);
        parcaTanimlaVeyaStokEkle("EV-SOG-01", "Batarya Termal Soğutma Pompası", YakitVeMotorTipi.ELEKTRIKLI, 5400.0, 6, 2);

        parcaTanimlaVeyaStokEkle("TIR-FRN-01", "Ağır Vasıta Havalı Fren Körüğü", YakitVeMotorTipi.AGIR_DIZEL, 4800.0, 10, 3);
        parcaTanimlaVeyaStokEkle("TIR-RTD-01", "Çekici Tır Retarder Yağ Soğutucu", YakitVeMotorTipi.AGIR_DIZEL, 18900.0, 4, 2);
        parcaTanimlaVeyaStokEkle("TIR-TRB-01", "Ağır Dizel Turboşarj Ünitesi", YakitVeMotorTipi.AGIR_DIZEL, 32000.0, 3, 1);

        parcaTanimlaVeyaStokEkle("GEN-HYD-01", "Üniversal DOT-4 Fren Hidroliği (1L)", null, 450.0, 20, 5);
        parcaTanimlaVeyaStokEkle("GEN-SLC-01", "Üniversal Ön Cam Silecek Takımı", null, 650.0, 12, 3);
    }

    /**
     * Yeni yedek parça tanımlar; parça kodu zaten mevcutsa stoğunu artırır.
     */
    public synchronized void parcaTanimlaVeyaStokEkle(String parcaKodu, String parcaAdi,
                                                      YakitVeMotorTipi uyumluMotorTipi,
                                                      double birimFiyat, int adet, int kritikEsik) {
        if (TarihVeMetinAraclari.metinBosMu(parcaKodu) || TarihVeMetinAraclari.metinBosMu(parcaAdi)) {
            throw new IllegalArgumentException("Parça kodu ve parça adı boş olamaz.");
        }
        if (adet < 0 || birimFiyat < 0) {
            throw new IllegalArgumentException("Adet ve birim fiyat negatif olamaz.");
        }
        String kod = parcaKodu.trim().toUpperCase(Locale.ROOT);
        YedekParca mevcut = envanter.get(kod);
        if (mevcut != null) {
            mevcut.setStokAdedi(mevcut.getStokAdedi() + adet);
            mevcut.setBirimFiyat(birimFiyat);
            logEkle("STOK GİRİŞİ: " + kod + " (+" + adet + " adet -> Yeni stok: " + mevcut.getStokAdedi() + ")");
        } else {
            YedekParca yeni = new YedekParca(kod, parcaAdi, uyumluMotorTipi, birimFiyat, adet, kritikEsik);
            envanter.put(kod, yeni);
            logEkle("YENİ PARÇA: " + kod + " - " + parcaAdi.trim() + " (Stok: " + adet + ")");
        }
    }

    /**
     * Mevcut bir yedek parçanın stoğunu artırır.
     */
    public synchronized void stokEkle(String parcaKodu, int adet) {
        if (adet <= 0) {
            throw new IllegalArgumentException("Eklenecek stok adedi 0'dan büyük olmalıdır.");
        }
        YedekParca parca = parcaBul(parcaKodu);
        if (parca == null) {
            throw new IllegalArgumentException("Depoda böyle bir parça kodu bulunamadı: " + parcaKodu);
        }
        parca.setStokAdedi(parca.getStokAdedi() + adet);
        logEkle("STOK EKLENDİ: " + parca.getParcaKodu() + " (+" + adet + " -> " + parca.getStokAdedi() + " adet)");
    }

    /**
     * Taşıt belirtmeden (evrensel / atölye sarf amaçlı) stok düşümü yapan overloaded metot.
     */
    public synchronized boolean stoktanDus(String parcaKodu, int adet, String ustaAdi)
            throws UyumsuzParcaVeLiftException {
        return stoktanDus(parcaKodu, adet, null, ustaAdi);
    }

    /**
     * Thread-safe (synchronized) stok düşümü gerçekleştirir; stok yetersizse unchecked
     * {@link YetersizStokException} fırlatır.
     */
    public synchronized void stoktanDusZorunlu(String parcaKodu, int adet, Tasit hedefTasit, String ustaAdi)
            throws UyumsuzParcaVeLiftException {
        YedekParca parca = parcaBul(parcaKodu);
        if (parca == null) {
            throw new IllegalArgumentException("Parça bulunamadı: " + parcaKodu);
        }
        boolean basarili = stoktanDus(parcaKodu, adet, hedefTasit, ustaAdi);
        if (!basarili) {
            throw new YetersizStokException(parca.getParcaKodu(), adet, parca.getStokAdedi());
        }
    }

    /**
     * Thread-safe (synchronized) stok düşümü gerçekleştirir.
     * Hedef taşıt verildiyse motor uyumluluğunu da denetler; stok asla negatif değer almaz.
     *
     * @return Stok yeterliyse ve düşüm başarılıysa true, stok yetersizse false
     */
    public synchronized boolean stoktanDus(String parcaKodu, int adet, Tasit hedefTasit, String ustaAdi)
            throws UyumsuzParcaVeLiftException {
        if (adet <= 0) {
            throw new IllegalArgumentException("Çekilecek parça adedi 0'dan büyük olmalıdır.");
        }
        YedekParca parca = parcaBul(parcaKodu);
        if (parca == null) {
            throw new IllegalArgumentException("Parça bulunamadı: " + parcaKodu);
        }

        if (hedefTasit != null && parca.getUyumluMotorTipi() != null
                && parca.getUyumluMotorTipi() != hedefTasit.getYakitVeMotorTipi()) {
            String hata = String.format("'%s' parçası (%s), %s aracının motor tipi (%s) ile uyumlu değil!",
                    parca.getParcaAdi(),
                    parca.getUyumluMotorTipi().getAciklama(),
                    hedefTasit.getPlaka(),
                    hedefTasit.getYakitVeMotorTipi().getAciklama());
            logEkle("UYUMSUZ PARÇA REDDEDİLDİ [" + ustaAdi + "]: " + hata);
            throw new UyumsuzParcaVeLiftException("PARCA_UYUMSUZLUGU", hedefTasit.getPlaka(), hata);
        }

        String threadBilgisi = Thread.currentThread().getName();
        String sorumlu = TarihVeMetinAraclari.metinBosMu(ustaAdi) ? "Bilinmeyen Usta" : ustaAdi.trim();

        if (parca.getStokAdedi() < adet) {
            logEkle(String.format("STOK YETERSİZ [%s | %s]: %s için %d adet istendi, mevcut: %d",
                    threadBilgisi, sorumlu, parca.getParcaKodu(), adet, parca.getStokAdedi()));
            return false;
        }

        parca.setStokAdedi(parca.getStokAdedi() - adet);
        String uyari = parca.kritikStokAltindaMi() ? " [KRİTİK STOK UYARISI!]" : "";
        logEkle(String.format("STOK DÜŞÜLDÜ [%s | %s]: %s (-%d adet -> Kalan: %d)%s",
                threadBilgisi, sorumlu, parca.getParcaKodu(), adet, parca.getStokAdedi(), uyari));
        return true;
    }

    public synchronized YedekParca parcaBul(String parcaKodu) {
        if (TarihVeMetinAraclari.metinBosMu(parcaKodu)) {
            return null;
        }
        return envanter.get(parcaKodu.trim().toUpperCase(Locale.ROOT));
    }

    public synchronized List<YedekParca> tumParcalariGetir() {
        return new ArrayList<>(envanter.values());
    }

    public synchronized List<YedekParca> kritikStoktakiParcalariGetir() {
        List<YedekParca> kritik = new ArrayList<>();
        for (YedekParca parca : envanter.values()) {
            if (parca.kritikStokAltindaMi()) {
                kritik.add(parca);
            }
        }
        return kritik;
    }

    public synchronized List<String> stokHareketLoglariniGetir() {
        return Collections.unmodifiableList(new ArrayList<>(stokHareketLoglari));
    }

    private void logEkle(String mesaj) {
        String zaman = TarihVeMetinAraclari.tarihSaatFormatla(LocalDateTime.now());
        stokHareketLoglari.add("[" + zaman + "] " + mesaj);
    }
}

