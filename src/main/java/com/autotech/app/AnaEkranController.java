package com.autotech.app;

import com.autotech.exception.GecersizAracVerisiException;
import com.autotech.exception.UyumsuzParcaVeLiftException;
import com.autotech.exception.YetersizStokException;
import com.autotech.model.BinekArac;
import com.autotech.model.CekiciTir;
import com.autotech.model.DizelBinekArac;
import com.autotech.model.ElektrikliBinekArac;
import com.autotech.model.ElektronikArizaIslemi;
import com.autotech.model.MekanikOnarimIslemi;
import com.autotech.model.ServisDurumu;
import com.autotech.model.ServisIslemi;
import com.autotech.model.Tasit;
import com.autotech.model.UzmanlikAlani;
import com.autotech.model.YakitVeMotorTipi;
import com.autotech.service.ServisYonetimMerkezi;
import com.autotech.service.VeriTabaniBaglantisi;
import com.autotech.service.YedekParcaDeposu;
import com.autotech.util.TarihVeMetinAraclari;
import com.autotech.util.TasitSiralamalari;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.ListCell;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * JavaFX ana yönetim paneli (ana_ekran.fxml) kontrol sınıfı.
 * Taşıt kabulü, çoklu sıralama, iş emri ve faturalandırma, lift tahsisi,
 * eş zamanlı yedek parça stok simülasyonu ve arka plan gecikme takibini yönetir.
 */
public class AnaEkranController {

    // Üst ve alt bilgi alanları
    @FXML private TabPane tabPane;
    @FXML private Label lblPersonelBilgi;
    @FXML private Label lblDbRozet;
    @FXML private Label lblDurumMesaji;

    // Sekme 1: Taşıtlar
    @FXML private TextField txtArama;
    @FXML private ComboBox<TasitSiralamalari.SiralamaOlcutu> cmbSiralama;
    @FXML private ComboBox<ServisDurumu> cmbYeniDurum;
    @FXML private Spinner<Integer> spnTeslimSaat;
    @FXML private TableView<Tasit> tblTasitlar;
    @FXML private TableColumn<Tasit, String> colPlaka;
    @FXML private TableColumn<Tasit, String> colSasi;
    @FXML private TableColumn<Tasit, String> colKategori;
    @FXML private TableColumn<Tasit, String> colMarkaModel;
    @FXML private TableColumn<Tasit, String> colYil;
    @FXML private TableColumn<Tasit, String> colKm;
    @FXML private TableColumn<Tasit, String> colMusteri;
    @FXML private TableColumn<Tasit, String> colLift;
    @FXML private TableColumn<Tasit, String> colDurum;
    @FXML private TableColumn<Tasit, String> colTeslim;
    @FXML private TextArea txtAracDetay;

    // Sekme 2: İş Emirleri & Faturalar
    @FXML private TableView<ServisIslemi> tblIsEmirleri;
    @FXML private TableColumn<ServisIslemi, String> colEmirNo;
    @FXML private TableColumn<ServisIslemi, String> colEmirPlaka;
    @FXML private TableColumn<ServisIslemi, String> colEmirTur;
    @FXML private TableColumn<ServisIslemi, String> colEmirUsta;
    @FXML private TableColumn<ServisIslemi, String> colEmirUzmanlik;
    @FXML private TableColumn<ServisIslemi, String> colEmirSure;
    @FXML private TableColumn<ServisIslemi, String> colEmirDurum;
    @FXML private TableColumn<ServisIslemi, String> colEmirToplam;
    @FXML private TextArea txtFaturaOnizleme;

    // Sekme 3: Liftler
    @FXML private ComboBox<Tasit> cmbLiftArac;
    @FXML private ComboBox<ServisYonetimMerkezi.LiftIstasyonu> cmbLiftSecim;
    @FXML private TableView<ServisYonetimMerkezi.LiftIstasyonu> tblLiftler;
    @FXML private TableColumn<ServisYonetimMerkezi.LiftIstasyonu, String> colLiftKodu;
    @FXML private TableColumn<ServisYonetimMerkezi.LiftIstasyonu, String> colLiftAdi;
    @FXML private TableColumn<ServisYonetimMerkezi.LiftIstasyonu, String> colLiftTipi;
    @FXML private TableColumn<ServisYonetimMerkezi.LiftIstasyonu, String> colLiftKapasite;
    @FXML private TableColumn<ServisYonetimMerkezi.LiftIstasyonu, String> colLiftDurum;

    // Sekme 4: Yedek Parça ve Simülasyon
    @FXML private Spinner<Integer> spnSimUstaSayisi;
    @FXML private Spinner<Integer> spnSimAdet;
    @FXML private TableView<YedekParcaDeposu.YedekParca> tblParcalar;
    @FXML private TableColumn<YedekParcaDeposu.YedekParca, String> colParcaKodu;
    @FXML private TableColumn<YedekParcaDeposu.YedekParca, String> colParcaAdi;
    @FXML private TableColumn<YedekParcaDeposu.YedekParca, String> colParcaMotor;
    @FXML private TableColumn<YedekParcaDeposu.YedekParca, String> colParcaFiyat;
    @FXML private TableColumn<YedekParcaDeposu.YedekParca, String> colParcaStok;
    @FXML private TableColumn<YedekParcaDeposu.YedekParca, String> colParcaEsik;
    @FXML private TextArea txtStokLog;

    // Sekme 5: Uyarılar
    @FXML private TextArea txtUyarilar;

    private ServisYonetimMerkezi merkez;
    private VeriTabaniBaglantisi.Personel aktifPersonel;
    private Stage anaStage;

    @FXML
    public void initialize() {
        tabloSutunlariniAyarla();
        kontrolleriHazirla();
    }

    public void baslat(ServisYonetimMerkezi merkez, VeriTabaniBaglantisi.Personel personel, Stage stage) {
        this.merkez = merkez;
        this.aktifPersonel = personel;
        this.anaStage = stage;

        lblPersonelBilgi.setText("Aktif Kullanıcı: " + personel.toString());
        lblDbRozet.setText(merkez.getVeriTabani().isBaglantiAktif()
                ? "Veritabanı: PostgreSQL Aktif"
                : "Veritabanı: Dosya Modu");

        merkez.durumTakipThreadBaslat(15_000L, mesaj -> Platform.runLater(() -> {
            lblDurumMesaji.setText(mesaj);
            uyarilariGoster();
            tblTasitlar.refresh();
            tblParcalar.refresh();
        }));

        if (anaStage != null) {
            anaStage.setOnCloseRequest(e -> {
                String ozet = merkez.tumVerileriKaydetVeGuvenliKapat();
                lblDurumMesaji.setText(ozet);
            });
        }

        tumGorunumleriYenile();
        anlikUyariTaramaYap();
    }

    private void tabloSutunlariniAyarla() {
        // Taşıtlar tablosu
        colPlaka.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getPlaka()));
        colSasi.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getSasiNo()));
        colKategori.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTasitKategorisi()));
        colMarkaModel.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getMarka() + " " + d.getValue().getModel()));
        colYil.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().getUretimYili())));
        colKm.setCellValueFactory(d -> new SimpleStringProperty(String.format(TarihVeMetinAraclari.TR_LOCALE, "%,d", d.getValue().getKilometre())));
        colMusteri.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getMusteriAdi()));
        colLift.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getAtananLiftKodu() != null ? d.getValue().getAtananLiftKodu() : "-"));
        colDurum.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getServisDurumu().getGorunenAd()));
        colTeslim.setCellValueFactory(d -> new SimpleStringProperty(
                TarihVeMetinAraclari.kalanVeyaGecikmeMetni(
                        d.getValue().getTahminiTeslimTarihi(),
                        d.getValue().getServisDurumu().gecikmeKontroluneTabiMi())));

        // İş emirleri tablosu
        colEmirNo.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getIsEmriNo()));
        colEmirPlaka.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getTasit().getPlaka()));
        colEmirTur.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getIslemTuru()));
        colEmirUsta.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getAtananUstaAdi()));
        colEmirUzmanlik.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getGerekenUzmanlik().getAciklama()));
        colEmirSure.setCellValueFactory(d -> new SimpleStringProperty(String.format(TarihVeMetinAraclari.TR_LOCALE, "%.1f", d.getValue().getTahminiSureSaat())));
        colEmirDurum.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDurum().getGorunenAd()));
        colEmirToplam.setCellValueFactory(d -> new SimpleStringProperty(
                TarihVeMetinAraclari.paraFormatla(d.getValue().genelToplamHesapla())));

        // Liftler tablosu
        colLiftKodu.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getLiftKodu()));
        colLiftAdi.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getLiftAdi()));
        colLiftTipi.setCellValueFactory(d -> new SimpleStringProperty(
                String.format("%s (Bölge %d / Sınıf %c)",
                        d.getValue().getLiftTipiMetni(), d.getValue().getBolgeNo(), d.getValue().getSinifKodu())));
        colLiftKapasite.setCellValueFactory(d -> new SimpleStringProperty(
                String.format(TarihVeMetinAraclari.TR_LOCALE, "%.1f Ton", d.getValue().getMaksKapasiteTon())));
        colLiftDurum.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getDurumMetni()));

        // Yedek parçalar tablosu
        colParcaKodu.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getParcaKodu()));
        colParcaAdi.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getParcaAdi()));
        colParcaMotor.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUyumluMotorMetni()));
        colParcaFiyat.setCellValueFactory(d -> new SimpleStringProperty(
                TarihVeMetinAraclari.paraFormatla(d.getValue().getBirimFiyat())));
        colParcaStok.setCellValueFactory(d -> new SimpleStringProperty(
                d.getValue().getStokAdedi() + (d.getValue().kritikStokAltindaMi() ? " (!)" : "")));
        colParcaEsik.setCellValueFactory(d -> new SimpleStringProperty(String.valueOf(d.getValue().getKritikEsik())));
    }

    private void kontrolleriHazirla() {
        cmbSiralama.setItems(FXCollections.observableArrayList(TasitSiralamalari.SiralamaOlcutu.values()));
        cmbSiralama.getSelectionModel().select(TasitSiralamalari.SiralamaOlcutu.GECIKME_ONCELIKLI);
        cmbSiralama.setOnAction(e -> tasitTablosunuYenile());

        cmbYeniDurum.setItems(FXCollections.observableArrayList(ServisDurumu.values()));
        cmbYeniDurum.getSelectionModel().select(ServisDurumu.ONARIMDA);

        spnTeslimSaat.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 240, 24));
        spnSimUstaSayisi.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(2, 10, 5));
        spnSimAdet.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 10, 2));

        txtArama.textProperty().addListener((obs, eski, yeni) -> tasitTablosunuYenile());

        tblTasitlar.getSelectionModel().selectedItemProperty().addListener((obs, eski, secilen) -> {
            if (secilen != null) {
                aracDetayiniGoster(secilen);
                cmbYeniDurum.getSelectionModel().select(secilen.getServisDurumu());
            } else {
                txtAracDetay.clear();
            }
        });

        tblIsEmirleri.getSelectionModel().selectedItemProperty().addListener((obs, eski, secilen) -> {
            if (secilen != null) {
                txtFaturaOnizleme.setText(secilen.faturaDetayiOlustur());
            }
        });

        tblLiftler.getSelectionModel().selectedItemProperty().addListener((obs, eski, secilen) -> {
            if (secilen != null) {
                cmbLiftSecim.getSelectionModel().select(secilen);
            }
        });

        if (tabPane != null) {
            tabPane.getSelectionModel().selectedItemProperty().addListener((obs, eski, yeni) -> tumGorunumleriYenile());
        }

        cmbLiftArac.setCellFactory(lv -> tasitComboHucresiOlustur());
        cmbLiftArac.setButtonCell(tasitComboHucresiOlustur());

        cmbLiftSecim.setCellFactory(lv -> liftComboHucresiOlustur());
        cmbLiftSecim.setButtonCell(liftComboHucresiOlustur());
    }

    private ListCell<Tasit> tasitComboHucresiOlustur() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Tasit item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    String lift = item.getAtananLiftKodu() != null ? " [" + item.getAtananLiftKodu() + "]" : " [Liftsiz]";
                    setText(item.getPlaka() + " - " + item.getMarka() + " " + item.getModel()
                            + " (" + item.getTasitKategorisi() + ")" + lift);
                }
            }
        };
    }

    private ListCell<ServisYonetimMerkezi.LiftIstasyonu> liftComboHucresiOlustur() {
        return new ListCell<>() {
            @Override
            protected void updateItem(ServisYonetimMerkezi.LiftIstasyonu item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.toString());
                }
            }
        };
    }

    private void tumGorunumleriYenile() {
        tasitTablosunuYenile();
        isEmirleriniYenile();
        liftleriYenile();
        parcalariYenile();
        uyarilariGoster();
    }

    // ==================== TAŞIT İŞLEMLERİ ====================

    @FXML
    private void tasitTablosunuYenile() {
        if (merkez == null) return;

        Tasit oncekiSeciliTasit = tblTasitlar.getSelectionModel().getSelectedItem();
        String oncekiPlaka = oncekiSeciliTasit != null ? oncekiSeciliTasit.getPlaka() : null;

        Tasit oncekiComboTasit = cmbLiftArac.getValue();
        String oncekiComboPlaka = oncekiComboTasit != null ? oncekiComboTasit.getPlaka() : null;

        List<Tasit> filtrelenmis = merkez.plakaVeyaSasiIleAra(txtArama.getText());
        TasitSiralamalari.SiralamaOlcutu olcut = cmbSiralama.getValue();
        List<Tasit> sirali = TasitSiralamalari.siralanmisKopyaGetir(filtrelenmis, olcut);

        tblTasitlar.getItems().setAll(sirali);
        tblTasitlar.refresh();

        if (oncekiPlaka != null) {
            for (Tasit t : tblTasitlar.getItems()) {
                if (t.getPlaka().equalsIgnoreCase(oncekiPlaka)) {
                    tblTasitlar.getSelectionModel().select(t);
                    aracDetayiniGoster(t);
                    break;
                }
            }
        }

        List<Tasit> tumTasitlar = merkez.tumTasitlariGetir();
        cmbLiftArac.getSelectionModel().clearSelection();
        cmbLiftArac.setValue(null);
        cmbLiftArac.setItems(FXCollections.observableArrayList(tumTasitlar));
        cmbLiftArac.setButtonCell(tasitComboHucresiOlustur());
        if (oncekiComboPlaka != null) {
            for (Tasit t : tumTasitlar) {
                if (t.getPlaka().equalsIgnoreCase(oncekiComboPlaka)) {
                    cmbLiftArac.getSelectionModel().select(t);
                    break;
                }
            }
        }
    }

    private void aracDetayiniGoster(Tasit tasit) {
        StringBuilder sb = new StringBuilder();
        sb.append("Taşıt        : ").append(tasit.getPlaka()).append(" / ").append(tasit.getSasiNo()).append("\n");
        sb.append("Kabul Tarihi : ").append(TarihVeMetinAraclari.tarihSaatFormatla(tasit.getKabulTarihi()))
          .append(" | Tahmini Teslim: ").append(TarihVeMetinAraclari.tarihSaatFormatla(tasit.getTahminiTeslimTarihi())).append("\n");
        sb.append("Ekspertiz    : ").append(tasit.ekspertizOzetiniGetir()).append("\n");
        sb.append("----------------------------------------------------------------------\n");
        sb.append("Servis Geçmişi:\n");
        for (String kayit : tasit.servisGecmisiniGetir()) {
            sb.append("  • ").append(kayit).append("\n");
        }
        txtAracDetay.setText(sb.toString());
    }

    @FXML
    private void yeniAracKabulDialogAc() {
        Dialog<Tasit> dialog = new Dialog<>();
        dialog.setTitle("Yeni Araç Kabulü ve Ekspertiz");
        dialog.setHeaderText("Servise kabul edilecek taşıtın bilgilerini girin");

        ButtonType btnKaydet = new ButtonType("Kabul Et", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(btnKaydet, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(14));

        ComboBox<String> cmbTip = new ComboBox<>(FXCollections.observableArrayList(
                "Dizel Binek Araç", "Elektrikli Binek Araç (EV)", "Çekici Tır", "Benzinli/Hibrit Binek Araç"));
        cmbTip.getSelectionModel().selectFirst();

        TextField txtPlaka = new TextField();
        txtPlaka.setPromptText("34 ABC 123");
        TextField txtSasi = new TextField();
        txtSasi.setPromptText("WVWZZZ1JZXW000001");
        TextField txtMarka = new TextField();
        TextField txtModel = new TextField();
        TextField txtYil = new TextField("2023");
        TextField txtKm = new TextField("50000");
        TextField txtMusteri = new TextField();
        TextField txtOzel1 = new TextField("60");
        TextField txtOzel2 = new TextField("false");
        TextField txtAriza = new TextField();
        txtAriza.setPromptText("İlk ekspertiz / müşteri şikayeti...");

        Label lblOzel1 = new Label("DPF Doluluk (%):");
        Label lblOzel2 = new Label("Enjektör Arızalı mı (true/false):");

        cmbTip.setOnAction(e -> {
            String secim = cmbTip.getValue();
            if ("Dizel Binek Araç".equals(secim)) {
                lblOzel1.setText("DPF Doluluk (%):");
                txtOzel1.setText("65");
                lblOzel2.setText("Enjektör Arızalı (true/false):");
                txtOzel2.setText("false");
            } else if ("Elektrikli Binek Araç (EV)".equals(secim)) {
                lblOzel1.setText("Batarya Kapasitesi (kWh):");
                txtOzel1.setText("75");
                lblOzel2.setText("Batarya Sağlığı SoH (%):");
                txtOzel2.setText("94");
            } else if ("Çekici Tır".equals(secim)) {
                lblOzel1.setText("Azami Yük (Ton) / Fren Bar (40,8.5):");
                txtOzel1.setText("40,8.5");
                lblOzel2.setText("Motor Gücü (HP):");
                txtOzel2.setText("500");
            } else {
                lblOzel1.setText("Kasa Tipi (Sedan/SUV):");
                txtOzel1.setText("Sedan");
                lblOzel2.setText("Motor Tipi (BENZINLI/HIBRIT):");
                txtOzel2.setText("BENZINLI");
            }
        });

        grid.addRow(0, new Label("Taşıt Tipi:"), cmbTip);
        grid.addRow(1, new Label("Plaka:"), txtPlaka);
        grid.addRow(2, new Label("Şasi No:"), txtSasi);
        grid.addRow(3, new Label("Marka:"), txtMarka);
        grid.addRow(4, new Label("Model:"), txtModel);
        grid.addRow(5, new Label("Üretim Yılı:"), txtYil);
        grid.addRow(6, new Label("Kilometre:"), txtKm);
        grid.addRow(7, new Label("Müşteri Adı:"), txtMusteri);
        grid.addRow(8, lblOzel1, txtOzel1);
        grid.addRow(9, lblOzel2, txtOzel2);
        grid.addRow(10, new Label("Ekspertiz / Arıza:"), txtAriza);

        dialog.getDialogPane().setContent(grid);

        dialog.setResultConverter(btn -> {
            if (btn != btnKaydet) return null;
            try {
                String tip = cmbTip.getValue();
                int yil = Integer.parseInt(txtYil.getText().trim());
                int km = Integer.parseInt(txtKm.getText().trim());
                Tasit yeni;
                if ("Dizel Binek Araç".equals(tip)) {
                    double dpf = Double.parseDouble(txtOzel1.getText().trim().replace(',', '.'));
                    boolean enj = Boolean.parseBoolean(txtOzel2.getText().trim());
                    yeni = new DizelBinekArac(txtPlaka.getText(), txtSasi.getText(), txtMarka.getText(),
                            txtModel.getText(), yil, km, txtMusteri.getText(),
                            "Sedan", 4, true, dpf, enj, true);
                } else if ("Elektrikli Binek Araç (EV)".equals(tip)) {
                    double kwh = Double.parseDouble(txtOzel1.getText().trim().replace(',', '.'));
                    double soh = Double.parseDouble(txtOzel2.getText().trim().replace(',', '.'));
                    yeni = new ElektrikliBinekArac(txtPlaka.getText(), txtSasi.getText(), txtMarka.getText(),
                            txtModel.getText(), yil, km, txtMusteri.getText(),
                            "SUV", 5, kwh, soh, true);
                } else if ("Çekici Tır".equals(tip)) {
                    String[] parcalar = txtOzel1.getText().trim().split(",");
                    double ton = Double.parseDouble(parcalar[0].trim());
                    double bar = parcalar.length > 1 ? Double.parseDouble(parcalar[1].trim()) : 8.5;
                    int hp = Integer.parseInt(txtOzel2.getText().trim());
                    yeni = new CekiciTir(txtPlaka.getText(), txtSasi.getText(), txtMarka.getText(),
                            txtModel.getText(), yil, km, txtMusteri.getText(),
                            ton, 4, bar, hp, true, true);
                } else {
                    YakitVeMotorTipi mTip = YakitVeMotorTipi.metindenBul(txtOzel2.getText().trim());
                    yeni = new BinekArac(txtPlaka.getText(), txtSasi.getText(), txtMarka.getText(),
                            txtModel.getText(), yil, km, txtMusteri.getText(),
                            mTip, txtOzel1.getText().trim(), 4, true);
                }
                if (!TarihVeMetinAraclari.metinBosMu(txtAriza.getText())) {
                    yeni.arizaKaydiAc(txtAriza.getText());
                }
                merkez.tasitKabulEt(yeni);
                return yeni;
            } catch (Exception ex) {
                uyariGoster(Alert.AlertType.ERROR, "Araç Kabul Hatası", ex.getMessage());
                return null;
            }
        });

        Optional<Tasit> sonuc = dialog.showAndWait();
        if (sonuc.isPresent()) {
            tumGorunumleriYenile();
            lblDurumMesaji.setText("Yeni araç kabul edildi: " + sonuc.get().getPlaka());
        }
    }

    @FXML
    private void seciliAracaArizaEkle() {
        Tasit secili = tblTasitlar.getSelectionModel().getSelectedItem();
        if (secili == null) {
            uyariGoster(Alert.AlertType.WARNING, "Seçim Gerekli", "Lütfen tablodan bir taşıt seçin.");
            return;
        }
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Arıza / Ekspertiz Kaydı");
        dialog.setHeaderText(secili.getPlaka() + " için yeni arıza kaydı ekleyin:");
        dialog.setContentText("Açıklama:");
        dialog.showAndWait().ifPresent(not -> {
            try {
                merkez.arizaKaydiEkle(secili.getPlaka(), not);
                tumGorunumleriYenile();
                aracDetayiniGoster(secili);
                lblDurumMesaji.setText("Arıza kaydı eklendi: " + secili.getPlaka());
            } catch (Exception e) {
                uyariGoster(Alert.AlertType.ERROR, "Hata", e.getMessage());
            }
        });
    }

    @FXML
    private void seciliAracDurumGuncelle() {
        Tasit secili = tblTasitlar.getSelectionModel().getSelectedItem();
        ServisDurumu yeniDurum = cmbYeniDurum.getValue();
        if (secili == null || yeniDurum == null) {
            uyariGoster(Alert.AlertType.WARNING, "Seçim Gerekli", "Lütfen bir taşıt ve yeni durum seçin.");
            return;
        }
        try {
            merkez.servisDurumuGuncelle(secili.getPlaka(), yeniDurum);
            tumGorunumleriYenile();
            aracDetayiniGoster(secili);
            lblDurumMesaji.setText(secili.getPlaka() + " durumu güncellendi -> " + yeniDurum.getGorunenAd());
        } catch (Exception e) {
            uyariGoster(Alert.AlertType.ERROR, "Durum Güncelleme Hatası", e.getMessage());
        }
    }

    @FXML
    private void seciliAracTeslimGuncelle() {
        Tasit secili = tblTasitlar.getSelectionModel().getSelectedItem();
        if (secili == null) {
            uyariGoster(Alert.AlertType.WARNING, "Seçim Gerekli", "Lütfen tablodan bir taşıt seçin.");
            return;
        }
        int saat = spnTeslimSaat.getValue();
            try {
                merkez.tahminiTeslimTarihiGuncelle(secili.getPlaka(), LocalDateTime.now().plusHours(saat));
                tumGorunumleriYenile();
                aracDetayiniGoster(secili);
                lblDurumMesaji.setText(secili.getPlaka() + " tahmini teslimi +" + saat + " saat olarak güncellendi.");
            } catch (Exception e) {
            uyariGoster(Alert.AlertType.ERROR, "Teslim Tarihi Hatası", e.getMessage());
        }
    }

    // ==================== İŞ EMİRLERİ VE FATURALAR ====================

    private void isEmirleriniYenile() {
        if (merkez == null) return;
        ServisIslemi onceki = tblIsEmirleri.getSelectionModel().getSelectedItem();
        String oncekiNo = onceki != null ? onceki.getIsEmriNo() : null;

        tblIsEmirleri.getItems().setAll(merkez.tumIsEmirleriniGetir());
        tblIsEmirleri.refresh();

        if (oncekiNo != null) {
            for (ServisIslemi islem : tblIsEmirleri.getItems()) {
                if (islem.getIsEmriNo().equalsIgnoreCase(oncekiNo)) {
                    tblIsEmirleri.getSelectionModel().select(islem);
                    txtFaturaOnizleme.setText(islem.faturaDetayiOlustur());
                    break;
                }
            }
        }
    }

    @FXML
    private void yeniIsEmriDialogAc() {
        List<Tasit> tasitlar = merkez.tumTasitlariGetir();
        if (tasitlar.isEmpty()) {
            uyariGoster(Alert.AlertType.WARNING, "Araç Yok", "Önce sisteme bir taşıt kabul etmelisiniz.");
            return;
        }

        Dialog<ServisIslemi> dialog = new Dialog<>();
        dialog.setTitle("Yeni Servis İş Emri");
        dialog.setHeaderText("Araç, işlem türü ve sorumlu uzmanlık alanını seçin (uyumluluk denetlenir)");

        ButtonType btnOlustur = new ButtonType("İş Emri Aç", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(btnOlustur, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(14));

        ComboBox<Tasit> cmbTasit = new ComboBox<>(FXCollections.observableArrayList(tasitlar));
        cmbTasit.getSelectionModel().selectFirst();
        ComboBox<String> cmbTur = new ComboBox<>(FXCollections.observableArrayList(
                "Mekanik Onarım İşlemi", "Elektronik Arıza ve Diyagnostik İşlemi"));
        cmbTur.getSelectionModel().selectFirst();
        ComboBox<UzmanlikAlani> cmbUzmanlik = new ComboBox<>(FXCollections.observableArrayList(UzmanlikAlani.values()));
        cmbUzmanlik.getSelectionModel().select(UzmanlikAlani.MEKANIK_MOTOR);
        TextField txtUsta = new TextField(aktifPersonel != null ? aktifPersonel.getAdSoyad() : "Ahmet Yılmaz");
        TextField txtAciklama = new TextField();
        txtAciklama.setPromptText("Yapılacak işlem açıklaması...");
        TextField txtSure = new TextField("3.0");
        CheckBox chkAgirLiftVeyaHv = new CheckBox("Ağır Vasıta Lifti (Mekanik) / HV Testi (Elektronik)");
        CheckBox chkSarfVeyaYazilim = new CheckBox("Sarf Malzeme / ECU Yazılım Güncelleme");
        TextField txtObdVeyaSarf = new TextField("400");
        txtObdVeyaSarf.setPromptText("Sarf ücreti (TL) veya OBD kodu (P0300)");

        grid.addRow(0, new Label("Taşıt:"), cmbTasit);
        grid.addRow(1, new Label("İşlem Türü:"), cmbTur);
        grid.addRow(2, new Label("Uzmanlık Alanı:"), cmbUzmanlik);
        grid.addRow(3, new Label("Sorumlu Usta:"), txtUsta);
        grid.addRow(4, new Label("Açıklama:"), txtAciklama);
        grid.addRow(5, new Label("Tahmini Süre (Saat):"), txtSure);
        grid.addRow(6, new Label("Özel Koşul:"), chkAgirLiftVeyaHv);
        grid.addRow(7, new Label("Ek Hizmet:"), chkSarfVeyaYazilim);
        grid.addRow(8, new Label("Sarf (TL) / OBD Kodu:"), txtObdVeyaSarf);

        dialog.getDialogPane().setContent(grid);

        dialog.setResultConverter(btn -> {
            if (btn != btnOlustur) return null;
            try {
                Tasit t = cmbTasit.getValue();
                double sure = Double.parseDouble(txtSure.getText().trim().replace(',', '.'));
                ServisIslemi islem;
                if ("Mekanik Onarım İşlemi".equals(cmbTur.getValue())) {
                    double sarfUcret = chkSarfVeyaYazilim.isSelected()
                            ? Double.parseDouble(txtObdVeyaSarf.getText().trim().replace(',', '.'))
                            : 0.0;
                    islem = new MekanikOnarimIslemi(t, txtAciklama.getText(), cmbUzmanlik.getValue(),
                            txtUsta.getText(), sure, chkAgirLiftVeyaHv.isSelected(),
                            chkSarfVeyaYazilim.isSelected(), sarfUcret);
                } else {
                    String obd = txtObdVeyaSarf.getText().trim();
                    if (obd.matches("\\d+(\\.\\d+)?")) {
                        obd = "P0300";
                    }
                    islem = new ElektronikArizaIslemi(t, txtAciklama.getText(), cmbUzmanlik.getValue(),
                            txtUsta.getText(), sure, obd,
                            chkSarfVeyaYazilim.isSelected(), chkAgirLiftVeyaHv.isSelected());
                }
                merkez.isEmriOlusturVeEkle(islem);
                return islem;
            } catch (UyumsuzParcaVeLiftException | GecersizAracVerisiException | NumberFormatException ex) {
                uyariGoster(Alert.AlertType.ERROR, "İş Emri Uyumluluk / Veri Hatası", ex.getMessage());
                return null;
            }
        });

        Optional<ServisIslemi> sonuc = dialog.showAndWait();
        if (sonuc.isPresent()) {
            tumGorunumleriYenile();
            txtFaturaOnizleme.setText(sonuc.get().faturaDetayiOlustur());
            lblDurumMesaji.setText("İş emri açıldı: " + sonuc.get().getIsEmriNo());
        }
    }

    @FXML
    private void isEmrineParcaEkleDialogAc() {
        ServisIslemi seciliEmir = tblIsEmirleri.getSelectionModel().getSelectedItem();
        if (seciliEmir == null) {
            uyariGoster(Alert.AlertType.WARNING, "Seçim Gerekli", "Lütfen parça eklemek için bir iş emri seçin.");
            return;
        }
        ChoiceDialog<YedekParcaDeposu.YedekParca> parcaDialog =
                new ChoiceDialog<>(merkez.getYedekParcaDeposu().tumParcalariGetir().get(0),
                        merkez.getYedekParcaDeposu().tumParcalariGetir());
        parcaDialog.setTitle("İş Emrine Parça Ekle");
        parcaDialog.setHeaderText(seciliEmir.getIsEmriNo() + " (" + seciliEmir.getTasit().getPlaka() + ") için parça seçin:");
        parcaDialog.setContentText("Yedek Parça:");

        parcaDialog.showAndWait().ifPresent(parca -> {
            TextInputDialog adetDialog = new TextInputDialog("1");
            adetDialog.setTitle("Parça Adedi");
            adetDialog.setHeaderText(parca.getParcaAdi() + " (Stok: " + parca.getStokAdedi() + ")");
            adetDialog.setContentText("Adet:");
            adetDialog.showAndWait().ifPresent(adetStr -> {
                try {
                    int adet = Integer.parseInt(adetStr.trim());
                    merkez.isEmrineParcaEkleVeStoktanDus(
                            seciliEmir.getIsEmriNo(), parca.getParcaKodu(), adet, seciliEmir.getAtananUstaAdi());
                    tumGorunumleriYenile();
                    txtFaturaOnizleme.setText(seciliEmir.faturaDetayiOlustur());
                    lblDurumMesaji.setText("Parça eklendi ve stoktan düşüldü: " + parca.getParcaKodu());
                } catch (YetersizStokException ex) {
                    uyariGoster(Alert.AlertType.WARNING, "Stok Yetersiz",
                            String.format("%s için %d adet istendi, ancak mevcut stok %d adet.",
                                    ex.getParcaKodu(), ex.getTalepEdilenAdet(), ex.getMevcutStok()));
                } catch (UyumsuzParcaVeLiftException ex) {
                    uyariGoster(Alert.AlertType.ERROR, "Parça Uyumluluk Hatası", ex.getMessage());
                } catch (Exception ex) {
                    uyariGoster(Alert.AlertType.ERROR, "İşlem Hatası", ex.getMessage());
                }
            });
        });
    }

    @FXML
    private void isEmrineIskontoUygula() {
        ServisIslemi secili = tblIsEmirleri.getSelectionModel().getSelectedItem();
        if (secili == null) {
            uyariGoster(Alert.AlertType.WARNING, "Seçim Gerekli", "Lütfen bir iş emri seçin.");
            return;
        }
        TextInputDialog dialog = new TextInputDialog("10");
        dialog.setTitle("İskonto Uygula");
        dialog.setHeaderText(secili.getIsEmriNo() + " için iskonto yüzdesi girin (0 - 100):");
        dialog.setContentText("İskonto (%):");
        dialog.showAndWait().ifPresent(deger -> {
            try {
                double yuzde = Double.parseDouble(deger.trim().replace(',', '.'));
                secili.iskontoUygula(yuzde);
                merkez.getVeriTabani().isEmriKaydetVeyaGuncelle(secili);
                tumGorunumleriYenile();
                txtFaturaOnizleme.setText(secili.faturaDetayiOlustur());
                lblDurumMesaji.setText(secili.getIsEmriNo() + " iş emrine %" + yuzde + " iskonto uygulandı.");
            } catch (Exception e) {
                uyariGoster(Alert.AlertType.ERROR, "İskonto Hatası", e.getMessage());
            }
        });
    }

    @FXML
    private void seciliFaturaYazdir() {
        ServisIslemi secili = tblIsEmirleri.getSelectionModel().getSelectedItem();
        if (secili == null) {
            uyariGoster(Alert.AlertType.WARNING, "Seçim Gerekli", "Lütfen faturası yazdırılacak iş emrini seçin.");
            return;
        }
        try {
            Path dosya = merkez.faturaDosyayaYazdir(secili.getIsEmriNo());
            txtFaturaOnizleme.setText(secili.faturaDetayiOlustur());
            lblDurumMesaji.setText("Fatura dosyaya yazdırıldı: " + dosya.toAbsolutePath());
            uyariGoster(Alert.AlertType.INFORMATION, "Fatura Kaydedildi",
                    "Fatura başarıyla dosyaya yazdırıldı:\n" + dosya.toAbsolutePath());
        } catch (Exception e) {
            uyariGoster(Alert.AlertType.ERROR, "Fatura Yazdırma Hatası", e.getMessage());
        }
    }

    @FXML
    private void kayitliFaturaOku() {
        try {
            List<Path> faturalar = merkez.kayitliFaturalariGetir();
            if (faturalar.isEmpty()) {
                uyariGoster(Alert.AlertType.INFORMATION, "Kayıtlı Fatura Yok",
                        "Henüz dosyaya yazdırılmış fatura bulunmuyor.");
                return;
            }
            ChoiceDialog<Path> dialog = new ChoiceDialog<>(faturalar.get(0), faturalar);
            dialog.setTitle("Kayıtlı Fatura Oku");
            dialog.setHeaderText("Okumak istediğiniz fatura dosyasını seçin:");
            dialog.setContentText("Fatura Dosyası:");
            dialog.showAndWait().ifPresent(dosya -> {
                try {
                    String icerik = merkez.faturaDosyadanOku(dosya);
                    txtFaturaOnizleme.setText(icerik);
                    lblDurumMesaji.setText("Fatura dosyadan okundu: " + dosya.getFileName());
                } catch (IOException ex) {
                    uyariGoster(Alert.AlertType.ERROR, "Okuma Hatası", ex.getMessage());
                }
            });
        } catch (IOException e) {
            uyariGoster(Alert.AlertType.ERROR, "Listeleme Hatası", e.getMessage());
        }
    }

    // ==================== LİFT İŞLEMLERİ ====================

    private void liftleriYenile() {
        if (merkez == null) return;
        ServisYonetimMerkezi.LiftIstasyonu oncekiTabloSecim = tblLiftler.getSelectionModel().getSelectedItem();
        String oncekiTabloKodu = oncekiTabloSecim != null ? oncekiTabloSecim.getLiftKodu() : null;

        ServisYonetimMerkezi.LiftIstasyonu oncekiComboSecim = cmbLiftSecim.getValue();
        String oncekiComboKodu = oncekiComboSecim != null ? oncekiComboSecim.getLiftKodu() : null;

        List<ServisYonetimMerkezi.LiftIstasyonu> liftler = merkez.tumLiftleriGetir();
        tblLiftler.getItems().setAll(liftler);
        tblLiftler.refresh();

        if (oncekiTabloKodu != null) {
            for (ServisYonetimMerkezi.LiftIstasyonu l : tblLiftler.getItems()) {
                if (l.getLiftKodu().equalsIgnoreCase(oncekiTabloKodu)) {
                    tblLiftler.getSelectionModel().select(l);
                    break;
                }
            }
        }

        cmbLiftSecim.getSelectionModel().clearSelection();
        cmbLiftSecim.setValue(null);
        cmbLiftSecim.setItems(FXCollections.observableArrayList(liftler));
        cmbLiftSecim.setButtonCell(liftComboHucresiOlustur());
        if (oncekiComboKodu != null) {
            for (ServisYonetimMerkezi.LiftIstasyonu l : liftler) {
                if (l.getLiftKodu().equalsIgnoreCase(oncekiComboKodu)) {
                    cmbLiftSecim.getSelectionModel().select(l);
                    break;
                }
            }
        }
    }

    @FXML
    private void liftTahsisEt() {
        Tasit arac = cmbLiftArac.getValue();
        ServisYonetimMerkezi.LiftIstasyonu lift = cmbLiftSecim.getValue();
        if (arac == null || lift == null) {
            uyariGoster(Alert.AlertType.WARNING, "Seçim Gerekli", "Lütfen hem araç hem lift istasyonu seçin.");
            return;
        }
        try {
            merkez.liftTahsisEt(arac.getPlaka(), lift.getLiftKodu());
            tumGorunumleriYenile();
            lblDurumMesaji.setText(arac.getPlaka() + " -> " + lift.getLiftKodu() + " istasyonuna tahsis edildi.");
        } catch (UyumsuzParcaVeLiftException | GecersizAracVerisiException e) {
            uyariGoster(Alert.AlertType.ERROR, "Lift Uyumluluk / Tahsis Hatası", e.getMessage());
        }
    }

    @FXML
    private void seciliLiftiBosalt() {
        ServisYonetimMerkezi.LiftIstasyonu secili = tblLiftler.getSelectionModel().getSelectedItem();
        if (secili == null) {
            secili = cmbLiftSecim.getValue();
        }
        if (secili == null) {
            uyariGoster(Alert.AlertType.WARNING, "Seçim Gerekli", "Lütfen boşaltılacak lifti tablodan veya listeden seçin.");
            return;
        }
        if (!secili.doluMu()) {
            uyariGoster(Alert.AlertType.INFORMATION, "Lift Zaten Boş",
                    secili.getLiftKodu() + " istasyonu zaten boş durumda.");
            return;
        }
        try {
            merkez.liftiBosalt(secili.getLiftKodu());
            tumGorunumleriYenile();
            lblDurumMesaji.setText(secili.getLiftKodu() + " istasyonu boşaltıldı.");
        } catch (Exception e) {
            uyariGoster(Alert.AlertType.ERROR, "Hata", e.getMessage());
        }
    }

    // ==================== YEDEK PARÇA VE EŞ ZAMANLI SİMÜLASYON ====================

    private void parcalariYenile() {
        if (merkez == null) return;
        YedekParcaDeposu.YedekParca onceki = tblParcalar.getSelectionModel().getSelectedItem();
        String oncekiKod = onceki != null ? onceki.getParcaKodu() : null;

        tblParcalar.getItems().setAll(merkez.getYedekParcaDeposu().tumParcalariGetir());
        tblParcalar.refresh();

        if (oncekiKod != null) {
            for (YedekParcaDeposu.YedekParca p : tblParcalar.getItems()) {
                if (p.getParcaKodu().equalsIgnoreCase(oncekiKod)) {
                    tblParcalar.getSelectionModel().select(p);
                    break;
                }
            }
        }

        List<String> loglar = merkez.getYedekParcaDeposu().stokHareketLoglariniGetir();
        txtStokLog.setText(String.join("\n", loglar));
    }

    @FXML
    private void seciliParcayaStokEkle() {
        YedekParcaDeposu.YedekParca secili = tblParcalar.getSelectionModel().getSelectedItem();
        if (secili == null) {
            uyariGoster(Alert.AlertType.WARNING, "Seçim Gerekli", "Lütfen stok eklenecek parçayı seçin.");
            return;
        }
        TextInputDialog dialog = new TextInputDialog("5");
        dialog.setTitle("Stok Girişi");
        dialog.setHeaderText(secili.getParcaKodu() + " - " + secili.getParcaAdi());
        dialog.setContentText("Eklenecek Adet:");
        dialog.showAndWait().ifPresent(adetStr -> {
            try {
                int adet = Integer.parseInt(adetStr.trim());
                merkez.getYedekParcaDeposu().stokEkle(secili.getParcaKodu(), adet);
                tumGorunumleriYenile();
                lblDurumMesaji.setText(secili.getParcaKodu() + " stoğuna +" + adet + " adet eklendi.");
            } catch (Exception e) {
                uyariGoster(Alert.AlertType.ERROR, "Stok Ekleme Hatası", e.getMessage());
            }
        });
    }

    @FXML
    private void esZamanliStokSimulasyonuBaslat() {
        YedekParcaDeposu.YedekParca secili = tblParcalar.getSelectionModel().getSelectedItem();
        if (secili == null) {
            secili = merkez.getYedekParcaDeposu().tumParcalariGetir().get(0);
        }
        int ustaSayisi = spnSimUstaSayisi.getValue();
        int adet = spnSimAdet.getValue();

        String rapor = merkez.esZamanliStokDusumSimulasyonuCalistir(secili.getParcaKodu(), ustaSayisi, adet);
        tumGorunumleriYenile();
        txtStokLog.setText(rapor + "\n--- Depo Hareket Geçmişi ---\n"
                + String.join("\n", merkez.getYedekParcaDeposu().stokHareketLoglariniGetir()));
        lblDurumMesaji.setText("Eş zamanlı stok düşüm simülasyonu tamamlandı (" + secili.getParcaKodu() + ").");
    }

    // ==================== UYARILAR & KAYIT & ÇIKIŞ ====================

    @FXML
    private void runnableAtolyeRaporuUret() {
        String talepEden = aktifPersonel != null ? aktifPersonel.getAdSoyad() : "JavaFX Kullanıcısı";
        String rapor = merkez.runnableIleAtolyeRaporuUret(talepEden);
        txtUyarilar.setText(rapor);
        lblDurumMesaji.setText("Runnable arka plan thread'i ile atölye raporu üretildi ve dosyaya kaydedildi.");
    }

    @FXML
    private void anlikUyariTaramaYap() {
        uyarilariGoster();
        lblDurumMesaji.setText("Anlık gecikme ve kritik stok taraması tamamlandı.");
    }

    private void uyarilariGoster() {
        if (merkez == null) return;
        List<String> uyarilar = merkez.anlikSistemUyarilariniGetir();
        if (uyarilar.isEmpty()) {
            txtUyarilar.setText("Aktif gecikme veya kritik stok uyarısı bulunmamaktadır.");
        } else {
            txtUyarilar.setText(String.join("\n", uyarilar));
        }
    }

    @FXML
    private void verileriKaydet() {
        String ozet = merkez.tumVerileriKaydetVeGuvenliKapat();
        merkez.durumTakipThreadBaslat(15_000L, mesaj -> Platform.runLater(() -> {
            lblDurumMesaji.setText(mesaj);
            uyarilariGoster();
            tblTasitlar.refresh();
            tblParcalar.refresh();
        }));
        tumGorunumleriYenile();
        lblDurumMesaji.setText(ozet);
        uyariGoster(Alert.AlertType.INFORMATION, "Kayıt Tamamlandı", ozet);
    }

    @FXML
    private void guvenliCikis() {
        String ozet = merkez.tumVerileriKaydetVeGuvenliKapat();
        uyariGoster(Alert.AlertType.INFORMATION, "Güvenli Çıkış",
                ozet + "\nJavaFX penceresi güvenli şekilde kapatılıyor.");
        if (anaStage != null) {
            anaStage.close();
        }
    }

    private void uyariGoster(Alert.AlertType tip, String baslik, String mesaj) {
        Alert alert = new Alert(tip);
        alert.setTitle(baslik);
        alert.setHeaderText(null);
        alert.setContentText(mesaj);
        alert.showAndWait();
    }
}

