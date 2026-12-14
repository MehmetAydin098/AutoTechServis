package com.autotech.service;

import com.autotech.model.ServisIslemi;
import com.autotech.model.Tasit;
import com.autotech.model.UzmanlikAlani;
import com.autotech.util.TarihVeMetinAraclari;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * PostgreSQL JDBC bağlantısını yönetir; personel giriş doğrulama, taşıt ve iş emri
 * kayıtlarının veritabanına senkronizasyonunu sağlar.
 * Veritabanı erişilemediğinde uygulamanın kesintisiz çalışması için çevrimdışı personel
 * doğrulama yedeği (fallback) içerir.
 */
public class VeriTabaniBaglantisi {

    /**
     * Atölye personel ve sistem kullanıcı kaydını temsil eder.
     */
    public static class Personel {
        private final String kullaniciAdi;
        private final String sifre;
        private final String adSoyad;
        private final String rol;
        private final UzmanlikAlani uzmanlikAlani;

        public Personel(String kullaniciAdi, String sifre, String adSoyad, String rol, UzmanlikAlani uzmanlikAlani) {
            this.kullaniciAdi = kullaniciAdi;
            this.sifre = sifre;
            this.adSoyad = adSoyad;
            this.rol = rol;
            this.uzmanlikAlani = uzmanlikAlani;
        }

        public String getKullaniciAdi() {
            return kullaniciAdi;
        }

        public String getSifre() {
            return sifre;
        }

        public String getAdSoyad() {
            return adSoyad;
        }

        public String getRol() {
            return rol;
        }

        public UzmanlikAlani getUzmanlikAlani() {
            return uzmanlikAlani;
        }

        @Override
        public String toString() {
            String uzmanlik = uzmanlikAlani != null ? " - " + uzmanlikAlani.getAciklama() : "";
            return adSoyad + " (" + rol + uzmanlik + ")";
        }
    }

    private String jdbcUrl;
    private String kullaniciAdi;
    private String sifre;
    private boolean baglantiAktif;
    private String sonDurumMesaji;
    private final List<Personel> varsayilanPersoneller;

    public VeriTabaniBaglantisi() {
        this(
                ortamDegiskeniVeyaVarsayilan("AUTOTECH_DB_URL", "jdbc:postgresql://localhost:5432/autotech_servis"),
                ortamDegiskeniVeyaVarsayilan("AUTOTECH_DB_USER", "postgres"),
                ortamDegiskeniVeyaVarsayilan("AUTOTECH_DB_PASS", "postgres")
        );
    }

    public VeriTabaniBaglantisi(String jdbcUrl, String kullaniciAdi, String sifre) {
        this.jdbcUrl = jdbcUrl;
        this.kullaniciAdi = kullaniciAdi;
        this.sifre = sifre;
        this.baglantiAktif = false;
        this.sonDurumMesaji = "Henüz veritabanına bağlanılmadı.";
        this.varsayilanPersoneller = List.of(
                new Personel("admin", "1234", "Mehmet Aydın", "Servis Müdürü", null),
                new Personel("usta1", "1234", "Ahmet Yılmaz", "Başteknisyen", UzmanlikAlani.MEKANIK_MOTOR),
                new Personel("evusta", "1234", "Selin Demir", "EV Yüksek Voltaj Uzmanı", UzmanlikAlani.YUKSEK_VOLTAJ_EV),
                new Personel("tirusta", "1234", "Hasan Kaya", "Ağır Vasıta Şefi", UzmanlikAlani.AGIR_VASITA_MEKANIK),
                new Personel("elekusta", "1234", "Caner Öz", "Diyagnostik Uzmanı", UzmanlikAlani.ELEKTRONIK_DIAGNOSTIK)
        );
    }

    private static String ortamDegiskeniVeyaVarsayilan(String anahtar, String varsayilan) {
        String deger = System.getenv(anahtar);
        return (deger != null && !deger.isBlank()) ? deger : varsayilan;
    }

    public Connection baglantiAc() throws SQLException {
        DriverManager.setLoginTimeout(3);
        return DriverManager.getConnection(jdbcUrl, kullaniciAdi, sifre);
    }

    /**
     * PostgreSQL bağlantısını test eder ve başarılıysa gerekli tabloları hazırlar.
     */
    public boolean baglanVeTablolariHazirla() {
        try (Connection conn = baglantiAc()) {
            this.baglantiAktif = true;
            this.sonDurumMesaji = "PostgreSQL bağlantısı aktif (" + jdbcUrl + ")";
            tablolariOlustur(conn);
            varsayilanPersonelleriEkle(conn);
            return true;
        } catch (SQLException e) {
            this.baglantiAktif = false;
            this.sonDurumMesaji = "PostgreSQL bağlantısı kurulamadı (Çevrimdışı dosya modu aktif): " + e.getMessage();
            return false;
        }
    }

    private void tablolariOlustur(Connection conn) throws SQLException {
        String personelSql = """
                CREATE TABLE IF NOT EXISTS personel (
                    id SERIAL PRIMARY KEY,
                    kullanici_adi VARCHAR(50) UNIQUE NOT NULL,
                    sifre VARCHAR(100) NOT NULL,
                    ad_soyad VARCHAR(100) NOT NULL,
                    rol VARCHAR(50) NOT NULL,
                    uzmanlik_alani VARCHAR(50)
                )
                """;
        String tasitSql = """
                CREATE TABLE IF NOT EXISTS tasitlar (
                    plaka VARCHAR(20) PRIMARY KEY,
                    sasi_no VARCHAR(30) UNIQUE NOT NULL,
                    kategori VARCHAR(60) NOT NULL,
                    marka VARCHAR(60) NOT NULL,
                    model VARCHAR(60) NOT NULL,
                    uretim_yili INT NOT NULL,
                    kilometre INT NOT NULL,
                    musteri_adi VARCHAR(100) NOT NULL,
                    yakit_motor_tipi VARCHAR(40) NOT NULL,
                    servis_durumu VARCHAR(40) NOT NULL,
                    kabul_tarihi TIMESTAMP,
                    tahmini_teslim_tarihi TIMESTAMP,
                    atanan_lift_kodu VARCHAR(30),
                    ekspertiz_ozeti TEXT
                )
                """;
        String isEmriSql = """
                CREATE TABLE IF NOT EXISTS is_emirleri (
                    is_emri_no VARCHAR(20) PRIMARY KEY,
                    plaka VARCHAR(20) NOT NULL REFERENCES tasitlar(plaka) ON DELETE CASCADE,
                    islem_turu VARCHAR(60) NOT NULL,
                    aciklama TEXT NOT NULL,
                    uzmanlik_alani VARCHAR(50) NOT NULL,
                    atanan_usta VARCHAR(100) NOT NULL,
                    tahmini_sure_saat DOUBLE PRECISION NOT NULL,
                    parca_maliyeti DOUBLE PRECISION NOT NULL,
                    iskonto_yuzdesi DOUBLE PRECISION NOT NULL,
                    genel_toplam DOUBLE PRECISION NOT NULL,
                    durum VARCHAR(40) NOT NULL,
                    olusturma_tarihi TIMESTAMP,
                    tamamlanma_tarihi TIMESTAMP
                )
                """;

        try (Statement stmt = conn.createStatement()) {
            stmt.execute(personelSql);
            stmt.execute(tasitSql);
            stmt.execute(isEmriSql);
        }
    }

    private void varsayilanPersonelleriEkle(Connection conn) throws SQLException {
        String sql = """
                INSERT INTO personel (kullanici_adi, sifre, ad_soyad, rol, uzmanlik_alani)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (kullanici_adi) DO NOTHING
                """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (Personel p : varsayilanPersoneller) {
                ps.setString(1, p.getKullaniciAdi());
                ps.setString(2, p.getSifre());
                ps.setString(3, p.getAdSoyad());
                ps.setString(4, p.getRol());
                ps.setString(5, p.getUzmanlikAlani() != null ? p.getUzmanlikAlani().name() : null);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /**
     * Personel giriş bilgilerini PostgreSQL'den doğrular; DB erişilemezse yerel yetkili listesine düşer.
     */
    public Optional<Personel> personelGirisDogrula(String kAdi, String parola) {
        if (TarihVeMetinAraclari.metinBosMu(kAdi) || TarihVeMetinAraclari.metinBosMu(parola)) {
            return Optional.empty();
        }
        if (baglantiAktif) {
            String sql = "SELECT kullanici_adi, sifre, ad_soyad, rol, uzmanlik_alani FROM personel WHERE kullanici_adi = ? AND sifre = ?";
            try (Connection conn = baglantiAc(); PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, kAdi.trim());
                ps.setString(2, parola.trim());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        String uzm = rs.getString("uzmanlik_alani");
                        UzmanlikAlani alan = (uzm != null && !uzm.isBlank()) ? UzmanlikAlani.metindenBul(uzm) : null;
                        return Optional.of(new Personel(
                                rs.getString("kullanici_adi"),
                                rs.getString("sifre"),
                                rs.getString("ad_soyad"),
                                rs.getString("rol"),
                                alan
                        ));
                    }
                    return Optional.empty();
                }
            } catch (SQLException e) {
                this.baglantiAktif = false;
                this.sonDurumMesaji = "DB giriş kontrolünde hata (çevrimdışı moda geçildi): " + e.getMessage();
            }
        }

        return varsayilanPersoneller.stream()
                .filter(p -> p.getKullaniciAdi().equalsIgnoreCase(kAdi.trim()) && p.getSifre().equals(parola.trim()))
                .findFirst();
    }

    /**
     * Atölyedeki kayıtlı personel listesini döndürür.
     */
    public List<Personel> tumPersonelleriGetir() {
        if (baglantiAktif) {
            List<Personel> liste = new ArrayList<>();
            String sql = "SELECT kullanici_adi, sifre, ad_soyad, rol, uzmanlik_alani FROM personel ORDER BY id";
            try (Connection conn = baglantiAc();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String uzm = rs.getString("uzmanlik_alani");
                    UzmanlikAlani alan = (uzm != null && !uzm.isBlank()) ? UzmanlikAlani.metindenBul(uzm) : null;
                    liste.add(new Personel(
                            rs.getString("kullanici_adi"),
                            rs.getString("sifre"),
                            rs.getString("ad_soyad"),
                            rs.getString("rol"),
                            alan
                    ));
                }
                if (!liste.isEmpty()) {
                    return liste;
                }
            } catch (SQLException e) {
                this.sonDurumMesaji = "Personel okuma hatası: " + e.getMessage();
            }
        }
        return new ArrayList<>(varsayilanPersoneller);
    }

    /**
     * Tek bir taşıt kaydını PostgreSQL'e ekler veya mevcut plakayı günceller.
     */
    public boolean tasitKaydetVeyaGuncelle(Tasit tasit) {
        if (!baglantiAktif || tasit == null) {
            return false;
        }
        String sql = """
                INSERT INTO tasitlar (
                    plaka, sasi_no, kategori, marka, model, uretim_yili, kilometre,
                    musteri_adi, yakit_motor_tipi, servis_durumu, kabul_tarihi,
                    tahmini_teslim_tarihi, atanan_lift_kodu, ekspertiz_ozeti
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (plaka) DO UPDATE SET
                    kilometre = EXCLUDED.kilometre,
                    musteri_adi = EXCLUDED.musteri_adi,
                    servis_durumu = EXCLUDED.servis_durumu,
                    tahmini_teslim_tarihi = EXCLUDED.tahmini_teslim_tarihi,
                    atanan_lift_kodu = EXCLUDED.atanan_lift_kodu,
                    ekspertiz_ozeti = EXCLUDED.ekspertiz_ozeti
                """;
        try (Connection conn = baglantiAc(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tasit.getPlaka());
            ps.setString(2, tasit.getSasiNo());
            ps.setString(3, tasit.getTasitKategorisi());
            ps.setString(4, tasit.getMarka());
            ps.setString(5, tasit.getModel());
            ps.setInt(6, tasit.getUretimYili());
            ps.setInt(7, tasit.getKilometre());
            ps.setString(8, tasit.getMusteriAdi());
            ps.setString(9, tasit.getYakitVeMotorTipi().name());
            ps.setString(10, tasit.getServisDurumu().name());
            ps.setTimestamp(11, tasit.getKabulTarihi() != null ? Timestamp.valueOf(tasit.getKabulTarihi()) : null);
            ps.setTimestamp(12, tasit.getTahminiTeslimTarihi() != null ? Timestamp.valueOf(tasit.getTahminiTeslimTarihi()) : null);
            ps.setString(13, tasit.getAtananLiftKodu());
            ps.setString(14, tasit.ekspertizOzetiniGetir());
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            this.sonDurumMesaji = "Taşıt DB kayıt hatası (" + tasit.getPlaka() + "): " + e.getMessage();
            return false;
        }
    }

    /**
     * Tek bir servis iş emrini PostgreSQL'e ekler veya günceller.
     */
    public boolean isEmriKaydetVeyaGuncelle(ServisIslemi islem) {
        if (!baglantiAktif || islem == null) {
            return false;
        }
        String sql = """
                INSERT INTO is_emirleri (
                    is_emri_no, plaka, islem_turu, aciklama, uzmanlik_alani, atanan_usta,
                    tahmini_sure_saat, parca_maliyeti, iskonto_yuzdesi, genel_toplam,
                    durum, olusturma_tarihi, tamamlanma_tarihi
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (is_emri_no) DO UPDATE SET
                    atanan_usta = EXCLUDED.atanan_usta,
                    tahmini_sure_saat = EXCLUDED.tahmini_sure_saat,
                    parca_maliyeti = EXCLUDED.parca_maliyeti,
                    iskonto_yuzdesi = EXCLUDED.iskonto_yuzdesi,
                    genel_toplam = EXCLUDED.genel_toplam,
                    durum = EXCLUDED.durum,
                    tamamlanma_tarihi = EXCLUDED.tamamlanma_tarihi
                """;
        try (Connection conn = baglantiAc(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, islem.getIsEmriNo());
            ps.setString(2, islem.getTasit().getPlaka());
            ps.setString(3, islem.getIslemTuru());
            ps.setString(4, islem.getAciklama());
            ps.setString(5, islem.getGerekenUzmanlik().name());
            ps.setString(6, islem.getAtananUstaAdi());
            ps.setDouble(7, islem.getTahminiSureSaat());
            ps.setDouble(8, islem.getParcaMaliyeti());
            ps.setDouble(9, islem.getIskontoYuzdesi());
            ps.setDouble(10, islem.genelToplamHesapla());
            ps.setString(11, islem.getDurum().name());
            ps.setTimestamp(12, islem.getOlusturmaTarihi() != null ? Timestamp.valueOf(islem.getOlusturmaTarihi()) : null);
            ps.setTimestamp(13, islem.getTamamlanmaTarihi() != null ? Timestamp.valueOf(islem.getTamamlanmaTarihi()) : null);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            this.sonDurumMesaji = "İş emri DB kayıt hatası (" + islem.getIsEmriNo() + "): " + e.getMessage();
            return false;
        }
    }

    /**
     * Tüm taşıtları ve iş emirlerini PostgreSQL veritabanına toplu olarak senkronize eder.
     *
     * @return Başarıyla senkronize edilen toplam kayıt sayısı
     */
    public int tumVerileriSenkronizeEt(Collection<Tasit> tasitlar, Collection<ServisIslemi> isEmirleri) {
        if (!baglantiAktif) {
            return 0;
        }
        int basarili = 0;
        if (tasitlar != null) {
            for (Tasit t : tasitlar) {
                if (tasitKaydetVeyaGuncelle(t)) {
                    basarili++;
                }
            }
        }
        if (isEmirleri != null) {
            for (ServisIslemi i : isEmirleri) {
                if (isEmriKaydetVeyaGuncelle(i)) {
                    basarili++;
                }
            }
        }
        return basarili;
    }

    public boolean isBaglantiAktif() {
        return baglantiAktif;
    }

    public String getSonDurumMesaji() {
        return sonDurumMesaji;
    }

    public void baglantiBilgileriniGuncelle(String jdbcUrl, String kullaniciAdi, String sifre) {
        this.jdbcUrl = jdbcUrl;
        this.kullaniciAdi = kullaniciAdi;
        this.sifre = sifre;
    }
}

