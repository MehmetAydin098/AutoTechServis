package com.autotech.app;

import com.autotech.service.ServisYonetimMerkezi;
import com.autotech.service.VeriTabaniBaglantisi;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Optional;

/**
 * JavaFX personel giriş ekranı (giris_ekrani.fxml) kontrol sınıfı.
 * PostgreSQL veya çevrimdışı personel listesi üzerinden kimlik doğrulayıp ana panele geçiş yapar.
 */
public class GirisEkraniController {

    @FXML
    private TextField txtKullaniciAdi;

    @FXML
    private PasswordField txtSifre;

    @FXML
    private Label lblHata;

    @FXML
    private Label lblDbDurum;

    @FXML
    private Button btnGiris;

    private ServisYonetimMerkezi yonetimMerkezi;

    @FXML
    public void initialize() {
        lblHata.setText("");
        txtKullaniciAdi.setText("admin");
        txtSifre.setText("1234");
    }

    public void baslat(ServisYonetimMerkezi merkez) {
        this.yonetimMerkezi = merkez;
        if (merkez != null && lblDbDurum != null) {
            boolean dbAktif = merkez.getVeriTabani().isBaglantiAktif();
            lblDbDurum.setText(dbAktif
                    ? "Veritabanı: PostgreSQL Aktif"
                    : "Veritabanı: Çevrimdışı Dosya Modu (PostgreSQL kapalıysa yerel modda çalışır)");
        }
    }

    @FXML
    private void girisYap() {
        if (yonetimMerkezi == null) {
            lblHata.setText("Sistem servisi henüz başlatılmadı.");
            return;
        }

        String kullaniciAdi = txtKullaniciAdi.getText();
        String sifre = txtSifre.getText();

        Optional<VeriTabaniBaglantisi.Personel> dogrulanan =
                yonetimMerkezi.getVeriTabani().personelGirisDogrula(kullaniciAdi, sifre);

        if (dogrulanan.isEmpty()) {
            lblHata.setText("Hatalı kullanıcı adı veya şifre! Lütfen tekrar deneyin.");
            txtSifre.clear();
            txtSifre.requestFocus();
            return;
        }

        lblHata.setText("");
        anaEkranaGec(dogrulanan.get());
    }

    private void anaEkranaGec(VeriTabaniBaglantisi.Personel aktifPersonel) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/autotech/app/ana_ekran.fxml"));
            Parent root = loader.load();
            AnaEkranController controller = loader.getController();
            Stage stage = (Stage) btnGiris.getScene().getWindow();
            controller.baslat(yonetimMerkezi, aktifPersonel, stage);

            Scene anaSahne = new Scene(root, 1200, 760);
            stage.setTitle("AutoTechServis - Otomotiv & Ağır Vasıta Yönetim Paneli");
            stage.setScene(anaSahne);
            stage.setResizable(true);
            stage.centerOnScreen();
        } catch (IOException e) {
            lblHata.setText("Ana ekran yüklenirken hata oluştu: " + e.getMessage());
        }
    }
}

