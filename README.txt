========================================================================
  AUTOTECH SERVİS OTOMASYONU — BMT-209 NESNE YÖNELİMLİ PROGRAMLAMA
========================================================================

1. PROJE ÖZETİ
--------------
AutoTechServis; binek (benzinli, hibrit, dizel, elektrikli) ve ağır vasıta
(kamyon, çekici tır) araçların servis kabulü, ekspertiz, lift tahsisi,
iş emri / faturalandırma, yedek parça envanter yönetimi, eş zamanlı stok
simülasyonu ve gecikme takibi süreçlerini yöneten Java uygulamasıdır.

2. TEKNİK ORTAM VE GEREKSİNİMLER
--------------------------------
- Java Sürümü  : JDK 24 (pom.xml: maven.compiler.source / target = 24)
- Derleme Aracı: Apache Maven 3.9+
- Arayüz       : Konsol Menülü Arayüz (10 madde) + JavaFX 24.0.1 (Bonus GUI)
- Veritabanı   : PostgreSQL JDBC 42.7.4 (Bonus; kapalıysa otomatik dosya modu)

3. DERLEME VE ÇALIŞTIRMA ADIMLARI
---------------------------------
Yöntem A — IntelliJ IDEA ile (Önerilen):
  1. Projeyi pom.xml üzerinden Maven projesi olarak açın.
  2. Maven bağımlılıklarını yükleyin (Maven -> Reload Project).
  3. com.autotech.app.Main sınıfını çalıştırın:
     - Varsayılan olarak 10 maddelik konsol menüsü açılır.
     - Menüden "9" seçerek JavaFX görsel arayüzünü açabilirsiniz.
     - Doğrudan JavaFX arayüzüyle başlatmak için Program arguments alanına
       "--gui" parametresi ekleyebilirsiniz.
  4. Giriş ekranı demo hesapları:
     - admin / 1234  (Servis Müdürü)
     - usta1 / 1234  (Başteknisyen)
     - evusta / 1234 (EV Yüksek Voltaj Uzmanı)
     - tirusta / 1234 (Ağır Vasıta Şefi)

Yöntem B — Terminal / Maven ile:
  1. Proje kök dizininde derleyin:
       mvn clean compile
  2. Konsol menüsüyle çalıştırın:
       mvn exec:java -Dexec.mainClass="com.autotech.app.Main"
     (veya IntelliJ / Java classpath ile com.autotech.app.Main sınıfını çalıştırın)

4. VERİ DOSYALARI VE KALICILIK
------------------------------
Program tüm verileri göreli yollarla (File.separator kullanarak) proje altındaki
"veri" klasöründe saklar:
  - veri/tasitlar.txt      : Kayıtlı taşıtlar ve ekspertiz geçmişleri
  - veri/is_emirleri.txt   : Kayıtlı servis iş emirleri
  - veri/faturalar/        : Yazdırılan fatura dosyaları
  - veri/atolye_raporu.txt : Runnable arka plan görevinin ürettiği atölye raporu

5. POSTGRESQL YAPILANDIRMASI (İSTEĞE BAĞLI BONUS)
-------------------------------------------------
PostgreSQL aktifse uygulama aşağıdaki varsayılan bilgilerle (veya ortam
değişkenleriyle) bağlanır ve tabloları otomatik oluşturur:
  - AUTOTECH_DB_URL  : jdbc:postgresql://localhost:5432/autotech_servis
  - AUTOTECH_DB_USER : postgres
  - AUTOTECH_DB_PASS : postgres
Veritabanına erişilemediğinde sistem otomatik olarak yerel dosya modunda
sorunsuz şekilde çalışmaya devam eder.

6. YOUTUBE SUNUM VİDEOSU (LİSTE DIŞI / UNLISTED)
------------------------------------------------
YouTube Sunum Bağlantısı: [BURAYA_UNLISTED_YOUTUBE_LINKINIZI_YAPISTIRIN]
