# Library Modernization

ASP.NET Core MVC ile yazılmış bir kütüphane uygulamasının Java / Spring Boot'a dönüşümü.
Amacım, hazır bir uygulamanın akışlarını anlayıp iş kurallarını koruyarak farklı bir ekosistemde yeniden kurmak;
yaptığım değişikliklerin gerekçelerini ve maliyetlerini de görünür tutmak.

**Kaynak:** [snurdal/LibraryManagement](https://github.com/snurdal/LibraryManagement).
C# kodu ve [MIT lisansı](LICENSE.txt) korunuyor. Bu kaynak uygulamayı sıfırdan yazdığım iddiasında değilim;
Java uygulaması ve dönüşüm notları bu depoda geliştirildi.
[Kaynak README'nin korunan hali](docs/source-project-readme.md).

## Neler çalışıyor?

- Kitap, yazar ve kategori ekleme, listeleme, detay ve güncelleme.
- Kitap içinde mevcut ilişki seçimi veya yeni yazar/kategori oluşturma.
- Metin, yazar, kategori ve yıl filtresi; veritabanında sayfalama.
- Kitap kapağı ve yazar fotoğrafı yükleme/değiştirme; gerçek görsel içerik kontrolü.
- Soft delete; görünür kitabı olan yazar/kategorinin kaldırılmasını engelleme.
- Türkçe, mobil uyumlu Thymeleaf ekranları; form hataları, bekleme durumları ve silme onayı.
- Flyway şema migration'ı, Hibernate şema doğrulaması ve REST API.

Bu teslim **yerel geliştirme ve değerlendirme demosudur**. Kullanıcı girişi/rol kontrolü, üretim dağıtımı,
kaynak SQL Server verilerinin aktarılması ve çalışan C# ile tam eşdeğerlik testi yapılmadı.

## Mimari

```mermaid
flowchart LR
    Browser[Tarayıcı] -->|GET| Page[Page / Form Controller]
    Page --> Service[Servis sözleşmesi ve Impl]
    Service --> Repository[Spring Data JPA]
    Repository --> DB[(PostgreSQL)]
    Page --> Template[Thymeleaf / HTML]
    Template --> Browser
    Browser -->|fetch: POST / PUT / DELETE| API[REST Controller]
    API --> Service
    Service --> Storage[Yerel görsel deposu]
```

Tek Spring Boot uygulaması ve tek veritabanı var. Paketler katmanlara ayrıldı; servisler ayrı süreçlerde çalışan
mikroservisler değil. RabbitMQ, Kubernetes veya ReserveFlow altyapısı bu projeye eklenmedi.

## Hızlı başlangıç

Gerekenler: JDK 21+, Maven ve PostgreSQL. Geliştirmede Postgres.app 18.1 kullanıldı;
Docker zorunlu değil. Projeye ayrı bir veritabanı/kullanıcı hazırlama adımları: [yerel PostgreSQL](docs/local-postgresql.md).

```bash
cd backend-java
cp .env.example .env
# .env içindeki DB_URL, DB_USERNAME ve DB_PASSWORD değerlerini kendi ortamınıza göre düzenleyin.
mvn spring-boot:run
```

[http://localhost:8085](http://localhost:8085) adresini açın. İlk başlangıçta Flyway tabloları oluşturur.
Migration var olan rastgele bir şemaya uygulanmak için hazırlanmadı; kaynak SQL Server'ın migration geçmişini devralmaz.
`.env` Git dışında kalır. Uygulamayı **backend-java dizininden** çalıştırın.

Paketlemek ve test etmek:

```bash
cd backend-java
mvn clean verify
java -jar target/library-modernization-0.0.1-SNAPSHOT.jar
```

Testler H2 ve geçici dosyalar kullanır. Gerçek veritabanına bağlı uygulama açıkken, depo kökünden:

```bash
python3 scripts/smoke_java_flow.py --base-url http://127.0.0.1:8085
```

Bu komut yalnızca yerel HTTP adreslerini kabul eder. Kendi geçici yazar/kategori/kitaplarını oluşturur ve
sonunda soft delete eder. Geliştirme veritabanındaki diğer kayıtları değiştirmez. Fiziksel temizlik/veri aktarımı aracı değildir.

## Projeyi nereden okumalı?

1. [Mimari ve dönüşüm raporu](docs/architecture-report.md): eski-yeni yapı, kararlar ve sınırlar.
2. [Teknik nüans raporu](docs/technical-walkthrough.md): konuştuğumuz ayrıntılar, kısa örnekler ve kod bağlantıları.
3. [Dönüşüm notları](docs/migration-notes.md): sürüm, Integer, ilişkiler, DTO, transaction ve alternatifler.
4. [Davranış karşılaştırması](docs/behavior-comparison.md): hangi kurallar korundu, hangileri değişti, kanıtı ne?
5. [Java API ve çalıştırma notları](backend-java/README.md): endpoint'ler ve teknik ayrıntılar.
6. [Terim rehberi](docs/terminology.md): projedeki terimler ve kod karşılıkları.
7. [Medium yazısı taslağı](docs/medium-draft.md): yayımlanmamış, gözden geçirilecek anlatı.

Kod okuma sırası: `LibraryPageController` → `BookQueryServiceImpl` → `BookRepository` → `BookMapper` →
`templates/library/catalog.html`; yazmada `library.js` → `BookController` → `BookCreateServiceImpl`.
Kaynak akışın analizi: [C# iş kuralları](docs/csharp-flow-analysis.md).

## Doğrulama — 13 Aralık 2026

- GitHub Linux x64 üzerinde sıfır checkout ile `mvn verify`: **110 test geçti**, başarısızlık yok; özel PostgreSQL testi ayrıca çalıştırılıyor (111 toplam / 1 skipped). JAR üretildi.
- JAR yerel PostgreSQL'e bağlandı; tekrar çalıştırılabilir API kontrolündeki **10 akış grubu** geçti.
- Tarayıcıda yeni ilişkilerle kitap oluşturma, kitap/yazar/kategori düzenleme, fotoğraf yükleme,
  sahte görselin reddedilmesi, bağlı yazarın silinememesi ve kitabın kaldırılması denendi.
- 390 px mobil katalog/form ve 1440 px masaüstü katalog kontrol edildi; ölçülen ekranlarda yatay taşma yok.
- Kaynak C# + SQL Server ve Java + PostgreSQL, GitHub Linux x64 ortamında aynı HTTP senaryolarıyla karşılaştırıldı: **13/13 grup geçti**. [Koşu kanıtı](docs/runtime-comparison-evidence.md).

Tam kayıt ve kalanlar: [davranış matrisi](docs/behavior-comparison.md#dogrulama).

## Dosya düzeni

```text
backend-java/       Java uygulaması, Thymeleaf, CSS/JS ve testler
UI.Web/             Korunan ASP.NET Core MVC uygulaması
Business/, Core/,
Data/, Utilities/   Korunan C# katmanları
scripts/            Yerel API, PostgreSQL yarış ve C#/Java karşılaştırma testleri
verification/       Kaynak EF migration/SQL okuma yardımcısı; karşılaştırma açıklaması
docs/               Analiz, karar kayıtları ve teslim belgeleri
```

Graphify yorumlarına verilen teknik karşılıklar: [inceleme notu](docs/review-findings.md).
Varsayılan erişim adresi `127.0.0.1`; bu ağ sınırı giriş/yetki kontrolü değildir.

Gerçek PostgreSQL eş zamanlı kitap ekleme doğrulaması ve tekrarlama komutu: [test raporu](docs/postgresql-concurrency.md).
