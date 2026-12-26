package com.autotech.service;

import com.autotech.util.DosyaIslemleri;
import com.autotech.util.TarihVeMetinAraclari;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * {@link Runnable} arayüzünü implemente ederek arka plan thread'inde kapsamlı
 * atölye özet raporu üreten ve dosyaya kaydeden görev sınıfıdır.
 */
public class AtolyeRaporGorevi implements Runnable {

    private static final DateTimeFormatter GUN_FORMATI = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final ServisYonetimMerkezi merkez;
    private final String talepEden;
    private final long hazirlikGecikmesiMs;

    private volatile String uretilenRapor;
    private volatile Path kaydedilenDosya;
    private volatile boolean tamamlandi;

    public AtolyeRaporGorevi(ServisYonetimMerkezi merkez, String talepEden) {
        this(merkez, talepEden, 150L);
    }

    public AtolyeRaporGorevi(ServisYonetimMerkezi merkez, String talepEden, long hazirlikGecikmesiMs) {
        this.merkez = merkez;
        this.talepEden = TarihVeMetinAraclari.metinBosMu(talepEden) ? "Sistem" : talepEden.trim();
        this.hazirlikGecikmesiMs = Math.max(0L, hazirlikGecikmesiMs);
        this.tamamlandi = false;
    }

    @Override
    public void run() {
        try {
            if (hazirlikGecikmesiMs > 0) {
                Thread.sleep(hazirlikGecikmesiMs);
            }

            LocalDate bugun = LocalDate.now();
            LocalDate sonrakiKontrolGunu = bugun.plusDays(1);
            String raporKodu = "RPR-" + LocalDateTime.now().format(TarihVeMetinAraclari.DOSYA_AD_TARIH_FORMATI);

            StringBuilder sb = new StringBuilder();
            sb.append(TarihVeMetinAraclari.baslikCizgisi("AUTOTECH GÜNLÜK ATÖLYE RAPORU (Runnable Thread)")).append("\n");
            sb.append("Rapor Kodu           : ").append(raporKodu).append("\n");
            sb.append("Rapor Tarihi         : ").append(bugun.format(GUN_FORMATI)).append("\n");
            sb.append("Sonraki Kontrol Günü : ").append(sonrakiKontrolGunu.format(GUN_FORMATI)).append("\n");
            sb.append("Raporu Üreten Thread : ").append(Thread.currentThread().getName()).append("\n");
            sb.append("Talep Eden           : ").append(talepEden).append("\n\n");
            sb.append(merkez.atolyeGenelIstatistikRaporuOlustur());

            this.uretilenRapor = sb.toString();
            this.kaydedilenDosya = DosyaIslemleri.raporuDosyayaYazdir(this.uretilenRapor);
            this.tamamlandi = true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            this.uretilenRapor = "[AtolyeRaporGorevi] Rapor üretimi kesildi: " + e.getMessage();
        } catch (IOException e) {
            this.uretilenRapor = "[AtolyeRaporGorevi] Rapor dosyaya yazılamadı: " + e.getMessage();
        }
    }

    public String getUretilenRapor() {
        return uretilenRapor;
    }

    public Path getKaydedilenDosya() {
        return kaydedilenDosya;
    }

    public boolean isTamamlandi() {
        return tamamlandi;
    }
}
