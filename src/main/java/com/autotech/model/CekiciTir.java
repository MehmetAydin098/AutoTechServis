package com.autotech.model;

import com.autotech.exception.GecersizAracVerisiException;

/**
 * Uzun yol çekici tırlarının dorse bağlantı durumu, retarder sistemi ve
 * motor beygir gücü gibi ağır ticari ekspertiz verilerini yöneten sınıf.
 */
public class CekiciTir extends AgirVasita {

    private int motorBeygirGucu;
    private boolean dorseBagliMi;
    private boolean retarderVarMi;

    public CekiciTir(String plaka, String sasiNo, String marka, String model,
                     int uretimYili, int kilometre, String musteriAdi,
                     double azamiYukTon, int dingilSayisi, double havaliFrenBasinciBar,
                     int motorBeygirGucu, boolean dorseBagliMi, boolean retarderVarMi)
            throws GecersizAracVerisiException {
        super(plaka, sasiNo, marka, model, uretimYili, kilometre, musteriAdi,
                azamiYukTon, dingilSayisi, havaliFrenBasinciBar);
        setMotorBeygirGucu(motorBeygirGucu);
        setDorseBagliMi(dorseBagliMi);
        setRetarderVarMi(retarderVarMi);
    }

    @Override
    public String getTasitKategorisi() {
        return "Çekici Tır";
    }

    @Override
    public double bakimZorlukKatsayisi() {
        return dorseBagliMi ? 1.65 : 1.50;
    }

    @Override
    public String ekspertizOzetiniGetir() {
        return super.ekspertizOzetiniGetir() + String.format(
                " | Motor Gücü: %d HP | Dorse: %s | Retarder: %s",
                motorBeygirGucu,
                dorseBagliMi ? "Bağlı" : "Ayrılmış",
                retarderVarMi ? "Var" : "Yok");
    }

    public int getMotorBeygirGucu() {
        return motorBeygirGucu;
    }

    public final void setMotorBeygirGucu(int motorBeygirGucu) throws GecersizAracVerisiException {
        if (motorBeygirGucu < 200 || motorBeygirGucu > 1200) {
            throw new GecersizAracVerisiException("motorBeygirGucu", motorBeygirGucu,
                    "Çekici tır motor gücü 200 ile 1200 HP arasında olmalıdır.");
        }
        this.motorBeygirGucu = motorBeygirGucu;
    }

    public boolean isDorseBagliMi() {
        return dorseBagliMi;
    }

    public void setDorseBagliMi(boolean dorseBagliMi) {
        this.dorseBagliMi = dorseBagliMi;
    }

    public boolean isRetarderVarMi() {
        return retarderVarMi;
    }

    public void setRetarderVarMi(boolean retarderVarMi) {
        this.retarderVarMi = retarderVarMi;
    }

    @Override
    public String toString() {
        return super.toString() + String.format(" | %d HP (%s)",
                motorBeygirGucu, dorseBagliMi ? "Dorseli" : "Dorsesiz");
    }
}

