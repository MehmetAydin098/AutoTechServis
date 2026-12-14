package com.autotech.service;

import com.autotech.exception.UyumsuzParcaVeLiftException;
import com.autotech.model.Tasit;

/**
 * Birden fazla ustanın aynı anda yedek parça deposundan stok çekmesini simüle eden iş parçacığı.
 * YedekParcaDeposu üzerindeki synchronized blokların stok çakışmasını nasıl önlediğini gösterir.
 */
public class UstaParcaCekimThread extends Thread {

    private final YedekParcaDeposu depo;
    private final String ustaAdi;
    private final String parcaKodu;
    private final int talepAdedi;
    private final Tasit hedefTasit;
    private final int beklemeMs;

    private volatile boolean basarili;
    private volatile String sonucMesaji;

    public UstaParcaCekimThread(YedekParcaDeposu depo, String ustaAdi, String parcaKodu,
                                int talepAdedi, Tasit hedefTasit, int beklemeMs) {
        super("UstaThread-" + ustaAdi);
        this.depo = depo;
        this.ustaAdi = ustaAdi;
        this.parcaKodu = parcaKodu;
        this.talepAdedi = talepAdedi;
        this.hedefTasit = hedefTasit;
        this.beklemeMs = Math.max(0, beklemeMs);
        this.basarili = false;
        this.sonucMesaji = "Henüz çalışmadı.";
    }

    @Override
    public void run() {
        try {
            if (beklemeMs > 0) {
                Thread.sleep(beklemeMs);
            }
            boolean cekildi = depo.stoktanDus(parcaKodu, talepAdedi, hedefTasit, ustaAdi);
            this.basarili = cekildi;
            if (cekildi) {
                YedekParcaDeposu.YedekParca parca = depo.parcaBul(parcaKodu);
                int kalan = parca != null ? parca.getStokAdedi() : 0;
                this.sonucMesaji = String.format("[BAŞARILI] %s -> %s parçasından %d adet çekti. (Kalan stok: %d)",
                        ustaAdi, parcaKodu, talepAdedi, kalan);
            } else {
                this.sonucMesaji = String.format("[YETERSİZ STOK] %s -> %s parçasından %d adet çekemedi.",
                        ustaAdi, parcaKodu, talepAdedi);
            }
        } catch (UyumsuzParcaVeLiftException e) {
            this.basarili = false;
            this.sonucMesaji = String.format("[UYUMSUZ PARÇA] %s -> %s", ustaAdi, e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            this.basarili = false;
            this.sonucMesaji = "[KESİLDİ] " + ustaAdi + " parça çekimi durduruldu.";
        } catch (Exception e) {
            this.basarili = false;
            this.sonucMesaji = String.format("[HATA] %s -> %s", ustaAdi, e.getMessage());
        }
    }

    public boolean isBasarili() {
        return basarili;
    }

    public String getSonucMesaji() {
        return sonucMesaji;
    }

    public String getUstaAdi() {
        return ustaAdi;
    }

    public String getParcaKodu() {
        return parcaKodu;
    }

    public int getTalepAdedi() {
        return talepAdedi;
    }
}

