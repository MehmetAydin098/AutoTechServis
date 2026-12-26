package com.autotech.exception;

/**
 * Taşıt kabulü veya güncellemesi sırasında geçersiz plaka, şasi numarası,
 * üretim yılı, kilometre veya eksik/hatalı ekspertiz verisi girildiğinde fırlatılır.
 */
public class GecersizAracVerisiException extends Exception {

    private final String alanAdi;
    private final Object hataliDeger;

    public GecersizAracVerisiException(String mesaj) {
        super(mesaj);
        this.alanAdi = null;
        this.hataliDeger = null;
    }

    public GecersizAracVerisiException(String alanAdi, Object hataliDeger, String mesaj) {
        super(String.format("Geçersiz araç verisi [%s = %s]: %s", alanAdi, hataliDeger, mesaj));
        this.alanAdi = alanAdi;
        this.hataliDeger = hataliDeger;
    }

    public String getAlanAdi() {
        return alanAdi;
    }

    public Object getHataliDeger() {
        return hataliDeger;
    }
}

