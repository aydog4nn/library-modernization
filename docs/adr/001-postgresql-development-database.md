# Java uygulamasında PostgreSQL kullanımı

Tarih: 2026-12-09  
İlgili iş: [#4 — Veritabanı bağlantısını ve ilk şemayı hazırla](https://github.com/aydog4nn/library-modernization/issues/4)  
Durum: Uygulandı (2026-12-10). Java tarafı PostgreSQL'e uyarlandı ve PostgreSQL 18.1 üzerinde çalıştırıldı; Türkçe büyük/küçük harf araması collation'dan bağımsız harf katlamayla çözüldü; transaction davranışı açık konu.

## Sonraki doğrulama — 13 Aralık 2026

Aşağıdaki karar geçmişi 9–10 Aralık ortamını anlatır. Sonraki çalışmada gerçek PostgreSQL kitap ekleme
yarışı beş çiftle geçti; kaynak C# + SQL Server 2022 ve Java + PostgreSQL, Linux x64 ortamında 13 senaryo
grubuyla karşılaştırıldı. Yerel PostgreSQL seçimi korundu; gerçek veri aktarımı yapılmadı.
Diğer yazma yarışları/yük testi açık. [Birleşik rapor](../../README.md),
[runtime kanıtı](../runtime-comparison-evidence.md), [yarış kanıtı](../postgresql-concurrency.md).

## Neden bu kararı aldık?

Kaynak C# uygulaması SQL Server kullanıyor. Başlangıçta Java uygulamasında da SQL Server ile devam etmeyi seçtik; JDBC bağımlılığı, bağlantı ayarları ve ilk Flyway migration'ı buna göre yazıldı. Gerçek SQL Server üzerinde henüz çalıştırılmadı.

Geliştirmeyi şu an ARM işlemcili Mac üzerinde yapıyoruz ve erişebildiğimiz hazır bir SQL Server yok. Microsoft, SQL Server Linux konteynerlerini Intel/AMD x86-64 ortamında destekliyor; Rosetta/QEMU gibi emülasyon ortamları desteklenmiyor. Uzak bir x86 makine kullanmak mümkün, ancak şu an ayrıca bir sunucu hazırlama ve bağlantısını yönetme ihtiyacı doğuruyor.

Java uygulaması için yerel PostgreSQL kullanmayı seçtik. Amacımız veritabanını geliştirme makinesinde çalıştırmak ve dönüşümü gerçek bir veritabanıyla adım adım doğrulamak. Bu karar SQL Server'ın yetersiz olduğu veya PostgreSQL'in her durumda daha iyi olduğu anlamına gelmiyor; mevcut geliştirme ortamına göre verilmiş bir tercih.

## Ne değişecek?

Kaynak C# kodu ve SQL Server migration geçmişi korunacak. Java tarafının hedef veritabanı PostgreSQL olacak. Dolayısıyla çalışma, dil/framework dönüşümüne ek olarak veritabanı uyarlaması da içerecek.

| Konu | Yapılacak uyarlama / doğrulama |
| --- | --- |
| Bağlantı | Microsoft JDBC sürücüsü yerine PostgreSQL JDBC sürücüsü; adres, kullanıcı ve şifre yine ortam değişkenleriyle |
| Flyway | PostgreSQL desteği ve ayrı başlangıç migration'ı; Hibernate `validate` ile şemayı kontrol etmeye devam edecek |
| Metin | SQL Server'a özgü `NVARCHAR(MAX)` eşlemelerini PostgreSQL'e uyarlamak; UTF-8, Türkçe metin ve 255 karakterden uzun değerleri kayıt/okuma testleriyle kontrol etmek |
| Diğer türler | `IDENTITY`, `DATETIME2`, `BIT` karşılıklarını PostgreSQL kimlik, tarih ve boolean türleriyle eşlemek |
| İlişkiler | Yazar/kategori bağlantılarını, foreign key'leri, indeksleri ve fiziksel silme davranışını karşılaştırmak |
| Arama | Büyük/küçük harf, Türkçe `I/İ/ı/i` ve `%`, `_`, `[` gibi karakterlerin davranışını yeniden test etmek; SQL Server collation davranışının otomatik taşındığını varsaymamak |
| Transaction | Kitap ve yeni ilişkilerin birlikte kaydı/geri alınması; `SERIALIZABLE` kaynaklı çakışmaların ve hata yanıtlarının hedef veritabanında doğrulanması |

Entity, DTO, controller ve servis katmanlarının görevleri korunacak. JPA/Hibernate çoğu sorgunun SQL'ini üretse de veritabanına özgü türleri, sıralama kurallarını ve eş zamanlılık davranışlarını tamamen gizlemez.

## Bize maliyeti ne?

- SQL Server ile aynı veritabanını kullanarak değişken sayısını azaltma avantajını kaybediyoruz. Bir hata çıktığında iş kuralından mı, Java dönüşümünden mi, veritabanı farkından mı kaynaklandığını ayırmamız gerekecek.
- JDBC, Flyway, alan eşlemeleri ve test yapılandırması değişecek. H2 testlerinin geçmesi PostgreSQL uyumluluğunu kanıtlamayacak.
- C# ile uçtan uca davranış karşılaştırması için ayrıca SQL Server ortamı gerekecek. PostgreSQL kurulması bu kontrolün yerine geçmeyecek.
- Mevcut SQL Server kayıtları otomatik taşınmayacak. İlk kurulum ayrı ve boş bir geliştirme veritabanına yapılacak. Veri aktarımı gerekirse kimliklerin, ilişkilerin, metinlerin ve identity sayaçlarının korunması ayrıca planlanacak.

## Sırayla ne yapacağız?

1. Bu kararın gerekçesini kaydetmek — bu belge.
2. Yerel PostgreSQL ortamını hazırlamak — mevcut Postgres.app 18.1 sunucusunda ayrı veritabanı ve kullanıcı oluşturuldu.
3. JDBC/Flyway bağımlılıklarını ve entity türlerini uyarlamak; PostgreSQL migration'ını hazırlamak.
4. Ayrı geliştirme veritabanında uygulamayı başlatıp migration ve Hibernate doğrulamasını çalıştırmak.
5. Türkçe/uzun metin, ilişkiler, kayıt/geri alma ve arama davranışlarını gerçek PostgreSQL üzerinde test etmek.
6. Sonuçları çalıştırma belgesine ve #4'ün kapanış notuna eklemek. Issue, sonuçlar görülmeden tamamlanmış sayılmayacak.

1–4. adımlar yapıldı; 5. adım kısmen yapıldı (sonuçlar: [yerel ortam notları](../local-postgresql.md#gerçek-postgresql-doğrulaması-2026-12-10)). Docker Desktop açılamadı; makinede zaten çalışan ARM64 PostgreSQL 18.1 bulunduğu için ikinci kurulum yerine mevcut Postgres.app sunucusu kullanıldı. Projeye özel boş veritabanı, kullanıcı ve UTF-8 bağlantısı kontrol edildi. [Yerel ortam notları](../local-postgresql.md).

Java uygulaması PostgreSQL'e bağlandı: Flyway `V1` migration'ı uygulandı, Hibernate şema doğrulaması geçti, Türkçe ve uzun metin kayıt/okuma çalıştı. Türkçe `I/İ/ı/i` araması ilk denemede çalışmadı; arama `translate()` ile harf katlamaya geçirilerek düzeltildi ve PostgreSQL'de doğrulandı. Transaction ve eş zamanlılık gerçek veritabanında henüz test edilmedi.

## Değerlendirilen alternatif

SQL Server'ı erişilebilir bir Intel/AMD makinede çalıştırıp Mac'teki Java uygulamasından bağlanabilirdik. Hedef ortam SQL Server olmak zorundaysa veya kaynak davranışına en yakın taşıma öncelikliyse bu seçenek yeniden değerlendirilmeli.

Kaynak: [Microsoft — SQL Server Linux konteynerlerinin desteklenen platformları](https://learn.microsoft.com/en-us/sql/linux/sql-server-linux-docker-container-deployment?view=sql-server-ver17).
