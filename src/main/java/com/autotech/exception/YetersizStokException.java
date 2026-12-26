package com.autotech.exception;

/**
 * Yedek parça deposunda talep edilen miktarda stok bulunmadığında fırlatılan
 * özel unchecked (RuntimeException tabanlı) istisna sınıfıdır.
 */
public class YetersizStokException extends RuntimeException {

    private final String parcaKodu;
    private final int talepEdilenAdet;
    private final int mevcutStok;

    public YetersizStokException(String parcaKodu, int talepEdilenAdet, int mevcutStok) {
        this(parcaKodu, talepEdilenAdet, mevcutStok,
                String.format("Yetersiz stok! '%s' için %d adet talep edildi, ancak depoda yalnızca %d adet bulunuyor.",
                        parcaKodu, talepEdilenAdet, mevcutStok));
    }

    public YetersizStokException(String parcaKodu, int talepEdilenAdet, int mevcutStok, String mesaj) {
        super(mesaj);
        this.parcaKodu = parcaKodu;
        this.talepEdilenAdet = talepEdilenAdet;
        this.mevcutStok = mevcutStok;
    }

    public String getParcaKodu() {
        return parcaKodu;
    }

    public int getTalepEdilenAdet() {
        return talepEdilenAdet;
    }

    public int getMevcutStok() {
        return mevcutStok;
    }
}
