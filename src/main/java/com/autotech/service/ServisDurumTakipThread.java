package com.autotech.service;

import com.autotech.model.Tasit;
import com.autotech.util.TarihVeMetinAraclari;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Arka planda (daemon thread olarak) belirli aralıklarla aktif araçların teslim
 * gecikmelerini ve kritik seviyedeki yedek parça stoklarını denetleyen takip thread'i.
 */
public class ServisDurumTakipThread extends Thread {

    private final ServisYonetimMerkezi yonetimMerkezi;
    private final long kontrolAraligiMs;
    private final Consumer<String> uyariDinleyici;
    private final List<String> sonUyarilar = Collections.synchronizedList(new ArrayList<>());

    private volatile boolean calisiyor = true;

    public ServisDurumTakipThread(ServisYonetimMerkezi yonetimMerkezi, long kontrolAraligiMs,
                                  Consumer<String> uyariDinleyici) {
        super("ServisDurumTakip-Daemon");
        setDaemon(true);
        this.yonetimMerkezi = yonetimMerkezi;
        this.kontrolAraligiMs = Math.max(1000L, kontrolAraligiMs);
        this.uyariDinleyici = uyariDinleyici;
    }

    @Override
    public void run() {
        while (calisiyor && !Thread.currentThread().isInterrupted()) {
            try {
                anlikKontrolYap();
                Thread.sleep(kontrolAraligiMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                bildir("[Takip Thread Hatası] " + e.getMessage());
            }
        }
    }

    /**
     * Geciken taşıtları ve kritik stoktaki parçaları tarayıp güncel uyarı listesini döndürür.
     */
    public List<String> anlikKontrolYap() {
        List<String> yeniUyarilar = new ArrayList<>();
        String zaman = TarihVeMetinAraclari.tarihSaatFormatla(LocalDateTime.now());

        for (Tasit geciken : yonetimMerkezi.gecikenTasitlariGetir()) {
            String mesaj = String.format("[%s] GECİKME UYARISI: %s (%s %s) - %d saat gecikti! (Durum: %s)",
                    zaman, geciken.getPlaka(), geciken.getMarka(), geciken.getModel(),
                    geciken.gecikmeSaatiniHesapla(), geciken.getServisDurumu().getGorunenAd());
            yeniUyarilar.add(mesaj);
        }

        for (YedekParcaDeposu.YedekParca kritikParca : yonetimMerkezi.getYedekParcaDeposu().kritikStoktakiParcalariGetir()) {
            String mesaj = String.format("[%s] KRİTİK STOK: %s (%s) - Kalan: %d adet (Eşik: %d)",
                    zaman, kritikParca.getParcaKodu(), kritikParca.getParcaAdi(),
                    kritikParca.getStokAdedi(), kritikParca.getKritikEsik());
            yeniUyarilar.add(mesaj);
        }

        synchronized (sonUyarilar) {
            sonUyarilar.clear();
            sonUyarilar.addAll(yeniUyarilar);
        }

        if (uyariDinleyici != null) {
            if (yeniUyarilar.isEmpty()) {
                bildir("[" + zaman + "] Arka plan kontrolü: Geciken araç veya kritik stok bulunmuyor.");
            } else {
                bildir("[" + zaman + "] Arka plan kontrolü: " + yeniUyarilar.size() + " aktif uyarı tespit edildi.");
            }
        }

        return Collections.unmodifiableList(yeniUyarilar);
    }

    private void bildir(String mesaj) {
        if (uyariDinleyici != null) {
            uyariDinleyici.accept(mesaj);
        }
    }

    /**
     * Takip iş parçacığını güvenli biçimde sonlandırır.
     */
    public void durdur() {
        this.calisiyor = false;
        this.interrupt();
    }

    public boolean isCalisiyor() {
        return calisiyor && isAlive();
    }

    public List<String> sonUyarilariGetir() {
        synchronized (sonUyarilar) {
            return new ArrayList<>(sonUyarilar);
        }
    }
}

