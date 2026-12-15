# Library Modernization: dönüşüm süreci ve teknik teslim raporu

**Tarih:** 15 Aralık 2026

**Depo:** [aydog4nn/library-modernization](https://github.com/aydog4nn/library-modernization)

**Kaynak:** [snurdal/LibraryManagement](https://github.com/snurdal/LibraryManagement)

**Kapsam:** ASP.NET Core MVC / C# uygulamasının Java / Spring Boot ve PostgreSQL'e uyarlanması

## 1. Bu çalışmada ne yaptım?

Bu çalışmaya Java/Spring Boot ile backend geliştirme deneyimimle başladım. Buradaki odağım, başka bir dil ve framework ile yazılmış mevcut uygulamanın davranışını çözümlemek ve Java karşılığına taşınırken hangi kuralların korunması, hangi farkların ayrıca kararlaştırılması gerektiğini incelemekti.

Kaynakta bir isteğin izlediği yolu; EF Core üzerinden kalıcılığa nasıl ulaştığını, ilişki ve doğrulama kurallarını, transaction sınırlarını ve başarısız işlemlerin yan etkilerini takip ettim. Dönüşümü, sınıfların adlarını ve sözdizimini değiştirmekle sınırlamadım; kaynak uygulamanın gözlemlenebilir davranışını hedef uygulama ile karşılaştırdım.

Kaynak projeyi referans alıp C# katmanlarını ve MIT lisansını korudum; Java uygulamasını ve dönüşüm kararlarını aynı depoda ayrı tuttum. Sonuç, tek süreçli katmanlı bir monolit oldu. Kaynakta olmayan mikroservis, mesajlaşma veya üretim dağıtım altyapısını bu göreve eklemedim.

Bu rapor; kaynak analizini, geliştirme sırasını, mimari tercihleri, iş kurallarını, yaptığım iyileştirmeleri, kabul ettiğim maliyetleri ve gerçek test sonuçlarını bir araya getiriyor. Medium yazısı taslağını rapora dahil etmedim. Tekrarlayan açıklamaları birleştirdim; tarihli ara notlardaki eski test sayılarını güncel sonuç gibi taşımadım.

İşlevsel C#/Java karşılaştırması 13 Aralık 2026'da yapıldı: Linux x64 üzerinde 110 Java testi, kaynak C# + SQL Server ile Java + PostgreSQL arasında 13 senaryo grubu ve ayrı PostgreSQL'de beş çakışan kitap ekleme çifti geçti. 15 Aralık'ta eklediğim Docker/Compose demosu da ayrıca doğrulandı: imaj içindeki 110 test, 10 API/medya akışı ve container yeniden oluşturma sonrası DB/görsel kalıcılığı geçti. C# karşılaştırması bu paketleme eklemesiyle yeniden çalıştırılmış gibi sunulmuyor.

## 2. Yapay zekayı nerede ve nasıl kullandım?

Kod dönüşümünde yapay zeka desteğinden yararlandım. Kaynak mimarinin ve akışların çıkarılması, Java karşılıklarının üretilmesi, test senaryoları ve dokümantasyon için kullandım. Üretilen kodu, yapay zekayla birlikte akış akış okuyarak; kaynak davranışına, kullandığı framework mekanizmalarına ve hata sınırlarına göre inceledim.

İncelemede özellikle EF Core/UnitOfWork ile Spring/JPA transaction modelinin karşılığını, nullable alanların sözleşmesini, dosya ile DB'nin farklı yaşam döngülerini ve sorguların yüklediği veriyi ele aldım. Servisleri küçük private metotlara ayırmak ve sözleşmeleri belirginleştirmek, dönüşümün izlenebilirliğini ve okunabilirliğini artırmak için yaptığım düzenlemelerdi. Bu bölümde kaynak-hedef eşlemesini ve dönüşümde yaptığım düzenlemeleri esas aldım.

Yapay zekanın ürettiği açıklamayı tek başına kanıt kabul etmedim. Buna somut örnek, kaynak controller'da hesaplanan ilişkili kitapların ekranda da gösterildiği beklentisiydi. Gerçek C# çalıştırması ve Razor incelemesi ekranın bunları göstermediğini ortaya çıkardı. Kaynak uygulamayı bu beklentiye uydurmak yerine karşılaştırma testini ve raporu düzelttim. Graphify yorumlarını da kaynak davranışı, kod ve testlerle değerlendirdim; bütün önerileri otomatik uygulamadım.

## 3. Süreci hangi sırayla yürüttüm?

Aşağıdaki sıra Git geçmişi ve geliştirme notlarıyla birlikte okunmalı. Her şeyi en başta eksiksiz tasarlayıp sonra kodladığım bir süreç değildi. İlk iskelet, modeller ve liste DTO'su oluşturulduktan sonra issue takibini düzenledim; kaynak analizi de geliştirmeyle birlikte derinleşti.

### 3.1 Kaynak uygulamayı aldım ve akışlarını okumaya başladım

Kaynak depoyu referans aldım, kendi GitHub depomu hazırladım ve kaynak C# kodunu korudum. UI.Web, Business, Core, Data ve Utilities katmanlarını; controller, DTO, entity, mapper, repository, migration ve Razor ekranlarını birlikte inceledim. Özellikle bir kitabın eklenmesi, aranması, düzenlenmesi ve silinmesini uçtan uca takip ettim.

### 3.2 İlk mimariyi yapay zeka desteğiyle görünür hale getirdim

İstek akışını ve Book-Author-Category ilişkisini diyagramlaştırdım. C# ve EF Core'a özgü noktaları kaynak kod üzerinde açıklatarak inceledim. İlk analiz statik kod incelemesiydi; o anda Mac'te C# uygulaması çalıştırılmış değildi. Kaynak okumasından beklediğim davranışla daha sonra çalıştırarak kanıtladığım davranışı ayırdım.

### 3.3 Java iskeleti, modeller ve liste DTO'sunu oluşturdum

8 Aralık'taki ilk üç geliştirme commit'i Spring Boot temeli, kitap/yazar/kategori modelleri ve liste DTO/mapper karşılığını oluşturdu. Bunlar sırasıyla `597f75c`, `d7b34a2` ve `46a8d62` commit'lerinde görülebilir. Bu aşamada kaynak kimlik üretimi ve nullable istek alanlarının Java sözleşmesine nasıl yansıyacağı belirlendi.

### 3.4 İşleri issue'lara ayırdım ve takibi düzenledim

İlk geliştirmelerden sonra yapılacak işleri modeller/JPA, kaynak analizi, veritabanı, arama, ekleme, güncelleme/silme, yazar/kategori, arayüz, karşılaştırma ve belgeler olarak issue'lara böldüm. Böylece yapılan değişiklik, kabul ölçütü ve geriye kalan iş birbirinden ayrıldı. Issue planını ilk kod adımlarından sonra düzenleyip geliştirmeyle birlikte güncelledim.

### 3.5 İlk ekleme akışını yazdım, sonra okunabilirliğini ve katmanlarını düzelttim

JPA eşlemeleri ve ilk SQL Server şema hazırlığından sonra doğrulamalı kitap ekleme/rollback akışı geldi. Tek büyük public metot yerine sorumlulukları private metotlara ayırdım; controller, service/interface-Impl, repository, DTO, validation ve storage düzenini kurdum. Bu düzenleme #12/#14 işleri ve PR #13/#15 ile izlenebilir. İlk uygulamayı işlevsel ve okunabilirlik açısından yeniden düzenledim.

### 3.6 Kaynak iş kurallarını yazılı hale getirip sorgu akışlarını taşıdım

#3 altında kaynak akışları ve kararları belgeledim; #5 kapsamında arama, filtre, sayfalama ve detay karşılıklarını yazdım. Analiz PR #16, sorgu akışı PR #17 içinde yer aldı. Kaynaktaki bellekte sayfalama yerine DB'de sayfalama ve sabit sıralama kullandım.

### 3.7 Veritabanı kararını ortam nedeniyle değiştirdim

Başlangıçta Java tarafını da SQL Server'a bağlamayı düşünmüştüm. ARM Mac üzerinde erişilebilir SQL Server olmadığı için mevcut Postgres.app sunucusunda projeye özel DB/kullanıcı açtım. Kararı ADR ile kaydettim; JDBC/Flyway bağımlılıklarını, SQL türlerini ve migration'ı PostgreSQL'e uyarladım. PR #18/#19 bu değişimi ve durum notlarını içeriyor. Şema değişikliği yaptım; gerçek kaynak veriyi aktarmadım.

### 3.8 Türkçe metin eşleştirmesini gerçek DB'de düzelttim

PostgreSQL'de Türkçe karakterlerin kaydedilip okunması yetmedi; büyük/küçük harf araması beklenen sonuçları vermedi. I/İ/ı/i için açık katlama kuralı uyguladım ve gerçek DB'de kontrol ettim. Arama değişikliği PR #20 ile izlendi; daha sonraki Linux testi kitap başlığı tekrar kontrolünün de aynı kuralla düzenlenmesini gerektirdi.

### 3.9 Güncelleme, soft delete ve ilişkili yönetim akışlarını tamamladım

#7 / PR #21 ile kitap güncelleme, kapak değişimi ve soft delete; #8 / PR #22 ile yazar/kategori, biyografi, fotoğraf ve görünür kitap sayıları eklendi. Soft delete yaklaşımını bu akışta ayrıntılı öğrendim; görünürlük sorgularına etkisini, FK cascade ile farkını ve geri alma/temizleme sınırlarını inceledim. Görsel değişiminde commit öncesi/sonrası dosya silme sırasını ve liste sorgularının maliyetini de ele aldım.

### 3.10 Arayüzü mevcut servis ve API'ye bağladım

Razor yaklaşımına yakın kalmak için Thymeleaf kullandım. Okuma sayfaları doğrudan sorgu servislerinden DTO alıyor; yönetim formları REST API'ye gidiyor. Aynı kuralı iki controller'da kopyalamadım. Form hataları, silme onayı, bekleme durumu, görsel sunumu ve mobil görünüm ekledim. PR #23 arayüzü ve teslim iyileştirmelerini bir araya getirdi.

### 3.11 İnceleme bulgularını seçerek uyguladım

Disk yazımını açık transaction dışına aldım; yayın yılına ortak Clock, aramaya NFC, medyaya ETag/304 ve fotoğraf hatalarına ayrı bağlam ekledim. Buna karşılık kaynakta sunucu kuralı olmayan evrensel 2000 açıklama sınırını uygulamadım. Giriş/yetki eksikliğini de gizlemedim; bu dönüşüm sürümünün açık sınırı olarak bıraktım.

### 3.12 Gerçek PostgreSQL yarışını ölçtüm

#6 için iki transaction'ı gerçekten çakıştıran test ekledim. Her çiftte bir kayıt başarılı olurken diğerinin 409 almasını, başarısız işlemin ilişki ve kapak bırakmamasını kontrol ettim. Test kendine ait DB, kullanıcı ve geçici dosyalarla çalıştı; kullanıcı verisine bağlanmadı.

### 3.13 Kaynak C# ile hedef Java'yı birlikte çalıştırdım

#10 / PR #24 için GitHub Actions Linux x64 ortamında orijinal .NET uygulamasını SQL Server ile; Java'yı PostgreSQL ile çalıştırdım. İki tarafa aynı senaryoları HTTP üzerinden uyguladım. Container sağlık kontrolünün tırnak biçimini, Linux'taki Türkçe başlık kontrolünü ve tarih testi hassasiyetini düzelttim. Son koşuda 13 grup geçti.

### 3.14 Belgeleri ve teslim anlatımını birleştirdim

Ayrı teknik raporları önce README'de birleştirdim; ardından bu dosyada süreci kendi anlatımımla ve teknik kanıtlarıyla topladım. Eski 48/63/86/96/109 test sayıları geliştirme sırasındaki ara sonuçlardı; son normal Java koşusu 110 başarılıdır. Belge düzenlemesini yeni test çalışması gibi göstermedim. Medium taslağı bu teknik teslim belgesinin parçası değil.

### 3.15 Teslimin çalıştırılmasını Docker ile kolaylaştırdım

İnceleyicinin ayrıca Java, Maven ve PostgreSQL kurmadan hedef uygulamayı çalıştırabilmesi için multi-stage Dockerfile ve Compose ekledim. Kaynak C#'ı değiştirmedim; bu adımı üretim dağıtımı olarak sunmadım. Docker bu Mac'te açılamadığı için Linux x64 üzerinde imaj build'i, gerçek API/medya akışları, root olmayan app kullanıcısı ve volume kalıcılığını test ettim. Bu ekleme maliyet olarak imaj indirme/build süresi ve Docker disk/RAM kullanımı getiriyor.

## 4. Süreç ve iş takibinin özeti

```mermaid
flowchart TD
    A[Kaynak kodu ve ekran akışını inceleme] --> B[İlk Java iskeleti, modeller ve DTO]
    B --> C[Issue planı ve kabul ölçütlerini düzenleme]
    C --> D[Analizi derinleştirme ve katmanları düzenleme]
    D --> E[Veritabanı ve iş akışlarını taşıma]
    E --> F[Arayüz ve inceleme düzeltmeleri]
    F --> G[Gerçek PostgreSQL ve C#/Java karşılaştırması]
    G --> H[Kanıt, kararlar ve teslim raporu]
```

| İş | Konu | İzlenebilir çıktı |
| --- | --- | --- |
| #2 / #1 | Spring Boot temeli, modeller/DTO, JPA | İlk Java commit'leri ve entity/şema dosyaları |
| #12 / #14 | Ekleme okunabilirliği ve katmanlı paketler | PR #13 / #15 |
| #3 / #5 | Kaynak analizi ve sorgu akışları | PR #16 / #17 |
| #4 | PostgreSQL kararı ve şema uyarlaması | PR #18 / #19; ADR-001 |
| #5 devamı | Türkçe arama | PR #20 |
| #7 | Kitap güncelleme ve soft delete | PR #21 |
| #8 | Yazar/kategori ve fotoğraf yönetimi | PR #22 |
| #9 / #11 | Arayüz, teknik notlar ve teslim | PR #23 |
| #6 / #10 | Gerçek yarış ve çalışma zamanı karşılaştırması | PR #24; 13 Aralık test kanıtları |
| Belge birleştirme | README ve bu teslim raporu | docs/consolidated-migration-report dalı / PR #25 |

Branch/PR kullanımını süreç içinde düzenli hale getirdim. PR'larda ilgili issue referanslarını tuttum. Kapanışta yalnızca “bitti” yazmak yerine yapılan iş, diyagram, test, kaynak farkı ve kalan sınırı açıklayan yorumlar hazırladım. Issue numarası ile PR numarası farklı kayıt türleridir; örneğin #14 işi PR #15'te ele alındı.

## 5. Kaynak ve hedef teknoloji karşılıkları

| Konu | Kaynak | Java tarafındaki karşılık ve gerekçesi |
| --- | --- | --- |
| Uygulama | ASP.NET Core MVC / .NET 8 | Spring Boot **4.1.3**, Java **21** hedefi |
| Ekran | Razor | Thymeleaf + CSS + küçük JavaScript katmanı; sunucuda HTML üretme yaklaşımı korunuyor |
| İş katmanı | Business servisleri / interface | Constructor injection ile servis interface + Impl; kurallar controller'dan ayrılıyor |
| Veri erişimi | EF Core **8.0.18**, repository / UnitOfWork | Spring Data JPA + Hibernate; transaction yönetimi Spring'de |
| Nesne dönüşümü | AutoMapper **15.0.1** | Küçük, açık dönüşümler için manuel mapper ve record DTO'lar |
| Veritabanı | SQL Server; karşılaştırmada **2022** | PostgreSQL; yerelde **18.1**, CI karşılaştırmasında **18** |
| Şema | EF Core migrations | Flyway SQL migration + Hibernate `validate` |
| Otomatik doğrulama | Kaynak çalışma zamanı davranışı referans alındı | JUnit, Spring Boot test, MockMvc, H2, geçici dosyalar; ayrıca gerçek PostgreSQL ve C#/Java HTTP karşılaştırması |
| Karşılaştırma ortamı | .NET + SQL Server | GitHub Actions Ubuntu 24.04 x64 üzerinde iki uygulama ve iki ayrı DB |

Java 21, projede kullanılan dil özellikleri için yeterli bir hedef olarak sabitlendi; Linux CI'da Java 21 ile çalıştırıldı. Yerel geliştirmede daha yeni JDK kullanılması hedefin otomatik olarak yükseltildiği anlamına gelmiyor. Spring Boot parent/BOM bağımlılık sürümlerini birlikte yönetiyor. Sürüm sabitleme tekrarlanabilirlik sağlar; güncelleme ve güvenlik takibi ihtiyacını kaldırmaz. Bu sürümler her ortam için tek doğru veya her zaman en yeni seçenek olarak önerilmiyor.

## 6. Mimari: ne taşındı, ne yeniden düzenlendi?

### Kaynak akış

```mermaid
flowchart LR
    Browser[Tarayıcı] --> MVC[ASP.NET Core MVC Controller]
    MVC --> Business[Business Service / DTO]
    Business --> UOW[UnitOfWork / Repository]
    UOW --> EF[EF Core / DbContext]
    EF --> SQL[(SQL Server)]
    MVC --> Razor[Razor View]
    Razor --> Browser
    MVC --> Files[Yerel dosya yükleme]
```

Kaynakta `UI.Web` sunumu, `Business` iş akışlarını, `Core` model/sözleşmeleri, `Data` kalıcılığı taşıyor. Özellikle kitap eklemede yeni yazar/kategori hazırlığı ve görsel işlemlerinin bir kısmı controller'da yapılıyor; bu işlemlerin ayrı commit sınırları var.

### Hedef akış

```mermaid
flowchart LR
    Browser[Tarayıcı] -->|GET| Page[Page / Form Controller]
    Page --> Service[Servis sözleşmesi / Impl]
    Service --> Repo[Spring Data JPA / Specification]
    Repo --> PG[(PostgreSQL)]
    Page --> View[Thymeleaf / HTML]
    View --> Browser
    Browser -->|fetch: POST / PUT / DELETE| API[REST Controller]
    API --> Service
    Service --> Validator[Alan ve iş kuralı doğrulama]
    Service --> Storage[CoverStorage / AuthorPhotoStorage]
    Storage --> Disk[(Yerel dosya sistemi)]
```

Okuma ekranı kendi uygulamasının API'sine HTTP çağrısı yapmıyor; page controller sorgu servisini çağırıp DTO ile HTML üretiyor. Yazma formları mevcut REST API'ye gidiyor. Böylece aynı iş kuralını hem sayfa controller'ında hem API'de ayrı uygulamadım.

| Sınır | Görevi | Kod |
| --- | --- | --- |
| Controller | HTTP girdisi, durum kodu ve yanıt sözleşmesi | [BookController](../backend-java/src/main/java/com/aydog4nn/library/controller/BookController.java) |
| Servis | İş akışı, ilişki çözümleme ve transaction sınırı | [BookCreateServiceImpl](../backend-java/src/main/java/com/aydog4nn/library/service/impl/BookCreateServiceImpl.java) |
| Validator | Zorunlu alanlar, yayın yılı, mevcut/yeni ilişki seçimi | [BookCreateValidator](../backend-java/src/main/java/com/aydog4nn/library/validation/BookCreateValidator.java) |
| Repository / Specification | Kalıcı veri erişimi, filtre ve karşılaştırma koşulları | [BookRepository](../backend-java/src/main/java/com/aydog4nn/library/repository/BookRepository.java), [BookSpecifications](../backend-java/src/main/java/com/aydog4nn/library/repository/specification/BookSpecifications.java) |
| DTO / mapper | API ve ekranın ihtiyaç duyduğu veri; entity'yi dışarı açmama | [BookCreateRequest](../backend-java/src/main/java/com/aydog4nn/library/dto/book/BookCreateRequest.java), [BookMapper](../backend-java/src/main/java/com/aydog4nn/library/mapper/BookMapper.java) |
| Storage | Görsel doğrulama, güvenli okuma/yazma ve silme | [FileSystemCoverStorage](../backend-java/src/main/java/com/aydog4nn/library/storage/FileSystemCoverStorage.java) |

Kaynak servis sözleşmelerinin karşılığını Java'da interface/Impl düzeniyle kurdum. Ortak uygulama paylaşımı gerektirmeyen servisler için ilave abstract katman oluşturmadım; validator ve mapper gibi yardımcıları da ikinci bir sözleşmeyle sarmalamadım. Bu ayrım controller bağımlılıklarını görünür kılıyor; ek dosya ve gezinme maliyeti getiriyor.

Bu düzen tam bir hexagonal mimari olarak sunulmuyor: örneğin servis dosya girdisinde Spring `MultipartFile` türünü kullanıyor. Kaynak `Task/async` metotlarını `CompletableFuture` ile mekanik olarak kopyalamadım; Spring MVC ve bloklayan JPA üzerinde sadece dönüş tipini değiştirmek non-blocking erişim sağlamaz.

## 7. Veri modeli ve C# → Java tür kararları

```mermaid
erDiagram
    AUTHORS ||--o{ BOOKS : writes
    CATEGORIES ||--o{ BOOKS : classifies
    AUTHORS {
        int id PK
        string first_name
        string last_name
        string biography
        string photo_path
        boolean active
        boolean deleted
    }
    CATEGORIES {
        int id PK
        string name
        boolean active
        boolean deleted
    }
    BOOKS {
        int id PK
        int author_id FK
        int category_id FK
        string title
        int publish_year
        string description
        string cover_image_path
        boolean active
        boolean deleted
    }
```

Üç entity ortak kimlik, oluşturma tarihi ve active/deleted alanlarını `BaseEntity` üzerinden alıyor. Bir kitabın bir yazarı ve bir kategorisi var; çok yazarlı kitap veya ödünç verme modeli eklenmedi.

### Kimlik ve nullable alanların eşlenmesi

| Alan | Kaynak / hedef | Anlamı |
| --- | --- | --- |
| Entity kimliği | C# `int` → Java `Integer` | Identity üretilmeden önce Java nesnesinin kimliği `null` olabilir; DB türü yine INTEGER |
| Kayıtlı kitabın yayın yılı | `int` → `int` | Zorunlu kalıcı değer |
| İstek yayın yılı | Java `Integer` + doğrulama | Alanın hiç gönderilmemesi ile 0 gönderilmesini ayırma |
| Kitap ekleme ilişki kimlikleri | C# zaten `int?` → Java `Integer` | Mevcut ilişki seçmek yerine yeni ilişki bilgisi gönderilebilir |
| Güncelleme ilişki kimlikleri | Java `Integer` + `@NotNull/@Positive` | Eksik/geçersiz girdiye kontrollü hata verme |

Tipleri birebir isim benzerliğine göre çevirmek yerine kalıcılık ve istek sözleşmesini esas aldım. Kaynaktaki SQL INT kimliğini Long'a genişletmedim; Java entity'sinde kayıt öncesi durumu Integer/null ile temsil ettim. İsteklerde eksik alanın 0'a dönüşerek anlam kaybetmesini önledim. Kaynak create DTO ilişki kimlikleri zaten nullable olduğundan bu kısmı yeni bir özellik olarak sunmadım.

### İlişki kimliğinin tek yazılabilir kaynaktan yönetilmesi

Kaynak entity hem `AuthorId` hem `Author` taşıyor. Java entity'de `Book.author`, `@ManyToOne` / `@JoinColumn(name="author_id")` ile foreign key'e eşleniyor. Veritabanındaki kimlik kaybolmadı; aynı sütuna iki bağımsız yazılabilir alan tanımlamadım. İstek DTO'su `authorId` alıyor, servis görünür yazarı bulup entity ilişkisini kuruyor. İlişkinin sahibi foreign key'i taşıyan Book; karşı tarafta `mappedBy` kullanılıyor.

Kaynak AutoMapper dönüşümlerini, hedefte işlem bazlı record DTO'lar ve manuel mapper ile karşıladım. Eşlemede sistem alanlarının yazma DTO'larına açılmaması, liste/detay yükleme farkları ve çift yönlü ilişkilerin HTTP sözleşmesine taşınmaması üzerinde durdum. Model küçük olduğundan manuel dönüşümleri tercih ettim; bunun bakım maliyeti büyürse MapStruct değerlendirilebilir. Liste taşıyan bazı DTO'larda `List.copyOf` kullanılıyor.

Kaynak DTO'lardaki `ShortContent`, Book entity'sinde kalıcı karşılığı olmadığı için taşınmadı. Kullanılan `ShortDescription` ise açıklamanın ilk 500 karakterinden, gerekirse `...` eklenerek üretiliyor.

## 8. SQL Server → PostgreSQL uyarlaması

Başlangıçta Java tarafını da SQL Server'a bağlama yönünde hazırlık yaptım. Geliştirme ortamı yalnızca ARM Mac olduğu ve erişilebilir SQL Server bulunmadığı için çalışan yerel PostgreSQL'i seçtim. Bu, PostgreSQL'in her durumda daha iyi olduğu iddiası değil; ortam ve erişim kararıdır. Kaynak C# karşılaştırması daha sonra ayrı Linux x64 CI ortamında SQL Server ile yapıldı.

| Kaynak | Hedef / dikkat edilen nokta |
| --- | --- |
| `INT IDENTITY` | `INTEGER GENERATED BY DEFAULT AS IDENTITY`; JPA `GenerationType.IDENTITY` |
| `NVARCHAR(MAX)` | UTF-8 PostgreSQL `TEXT`; uzun açıklamayı yanlışlıkla varchar(255)'e daraltmama |
| `BIT` | `BOOLEAN` |
| `DATETIME2` | `TIMESTAMP(6)` / `LocalDateTime`; saat dilimi/offset saklanmıyor |
| Foreign key / fiziksel cascade | İlişkiler ve `ON DELETE CASCADE` korunuyor; uygulama soft delete yapıyor |
| FK indeksleri | PostgreSQL foreign key sütunlarına otomatik indeks eklemediği için kitap ilişki indeksleri açık SQL ile tanımlanıyor |
| SQL Server collation | Otomatik taşınmıyor; Türkçe harf karşılaştırması ayrıca tanımlanıp test ediliyor |
| EF migration geçmişi | Devralınmıyor; hedefin kendi Flyway V1 şeması var |

Flyway şemayı sürümlü SQL ile kurar; Hibernate `ddl-auto=validate` eşlemeyi kontrol eder. `ddl-auto=update` ile şemanın sessizce değişmesini tercih etmedim. Başlangıç migration'ı **ayrı, boş bir geliştirme DB'si** içindir; rastgele mevcut bir şemayı veya SQL Server yedeğini dönüştürmez.

**Şema uyarlaması ile veri aktarımı farklı işlerdir.** Gerçek kaynak kayıtları taşınmadı. Böyle bir aktarımda kimlikler, foreign key'ler, identity sayaçları, Unicode, zamanlar, veri tutarlılığı ve geri dönüş planı ayrıca ele alınmalıdır.

Kod: [PostgreSQL V1](../backend-java/src/main/resources/db/migration/postgresql/V1__library_schema.sql). Gerekçe ve alternatif: [ADR-001](adr/001-postgresql-development-database.md).

## 9. İş kuralları ve bilinçli davranış farkları

| Akış | Korunan kural / Java kararı | Kaynakla fark veya sınır |
| --- | --- | --- |
| Görünürlük | Okumada active=true ve deleted=false | Görünürlük kontrolü yetkilendirme değildir |
| Kitap ekleme | Başlık/yıl zorunlu; her ilişki için mevcut kimlik veya yeni bilgilerden biri | Çelişen/eksik seçimler sunucuda 400 |
| Yayın yılı | 1800 ile iş takviminin mevcut yılı arasında | Kaynak doğrudan HTTP'de yıl=0 kabul edebiliyor; Java reddediyor |
| Tekrar başlık | Silinmemiş kitaplarda başlık çakışması 409; güncellemede kendi kimliği hariç | Pasif ama silinmemiş başlık da engel; soft-deleted başlık yeniden kullanılabilir |
| Yazar ekleme | Aktif/silinmemiş aynı ad-soyad varsa mevcut kayıt kullanılır | Yeni 201 / mevcut 200; create ile mevcut biyografi/fotoğraf sessizce değiştirilmez |
| Yazar güncelleme | Aynı ad-soyadı taşıyan iki kayıt mümkün | Kaynak kuralı korundu; kişi adı benzersiz kimlik değildir |
| Kategori | Ayrı ekleme/güncellemede tekrar ad engellenir | Kitap içinden mevcut isim eşleşirse kategori kullanılır |
| Alan uzunlukları | Ayrı yazar formunda 50/50/1000, kategoride 100 karakter | Inline ilişki yolu aynı limitleri uygulamaz; kaynak giriş yolları arasındaki fark evrensel kurala dönüştürülmedi |
| Uzun açıklama | DB/API uzun metni kesmeden korur | Kaynak edit HTML'indeki 2000 maxlength, DTO/servis/DB kuralı değil; Java API'ye evrensel sınır olarak eklenmedi |
| Kitap güncelleme | Aktif ve silinmemiş kayıt gerekir; id/tarih/bayraklar istekten alınmaz | Kaynak update/delete servisleri yalnızca silinmemiş olma şartını kontrol ediyor |
| PUT sözleşmesi | Zorunlu alanlar birlikte gönderilir; eksik/null açıklama temizlenir | PATCH değil; görsel gönderilmezse mevcut görsel korunur |
| İlişki kaldırma | Görünür kitabı olan yazar/kategori kaldırılamaz | Java 409; kullanıcıya neden açıklanır |
| Yeni ilişkilerle kitap | Kitap ve ilişkiler tek DB transaction'ında | Kaynak controller ayrı ilişki commitleri bırakabilir; bu fark runtime'da doğrulandı |
| Bulunamayan detay | Java API 404 | Kaynak MVC listeye yönlendirir; eski HTML/JSON sözleşmesine birebir uyumluluk iddiası yok |
| İlişkili kitap | Aynı yazarın en fazla dört görünür diğer kitabı | Kaynak controller hesaplar fakat Razor view göstermez; Java API/ekran sunar |

Kaynak `IDataResult<T>` / MVC yanıtını birebir JSON biçimine çevirmedim. Java'da DTO, HTTP 200/201/204 ve hatada `ProblemDetail` var. İş kuralının korunması ile eski istemcinin hiç değişmeden yeni API'yi kullanması ayrı gereksinimlerdir.

## 10. Kitap ekleme, transaction ve görselin yaşam döngüsü

```mermaid
sequenceDiagram
    participant U as Tarayıcı / API istemcisi
    participant S as BookCreateServiceImpl
    participant F as Dosya sistemi
    participant D as PostgreSQL
    U->>S: Alanlar + isteğe bağlı kapak
    S->>S: Alan / yıl / ilişki seçimi / gerçek resim doğrulama
    S->>D: Tekrar başlık ve seçilen ilişkiler için ön kontrol
    opt Kapak seçildi
        S->>F: Yeni dosyayı hazırla
    end
    S->>D: SERIALIZABLE transaction başlat
    S->>D: Kuralları yeniden kontrol et; ilişkileri ve kitabı kaydet
    alt Commit başarılı
        D-->>S: Commit
        S-->>U: 201 + DTO
    else Transaction veya commit hatası
        D-->>S: Rollback / hata
        S->>F: Bu isteğin yeni dosyasını temizlemeyi dene
        S-->>U: Uygun hata yanıtı
    end
```

Ön kontrol, gereksiz dosya yazımını azaltır; yarış koşuluna karşı garanti değildir. Başka istek dosya hazırlanırken veriyi değiştirebileceği için DB transaction'ında kurallar tekrar kontrol edilir. Yeni dosya **kendi DB transaction'ımız açılmadan** hazırlanır; disk I/O'su boyunca bağlantı/transaction tutmamak için ek ön okuma maliyeti kabul edildi.

`TransactionTemplate`, işlem gövdesi kadar **commit aşamasındaki hatayı** da dosya temizliğinin görebilmesi için kullanılıyor. Kaynaktaki UnitOfWork katmanını adını korumak için tekrar yazmadım; Spring transaction yönetimi ve JPA persistence context bu sınırı kuruyor. Güncellemede managed entity setter'ları **dirty checking** ile commit sırasında SQL UPDATE üretebilir; transaction dışındaki detached nesne için aynı varsayım yapılamaz.

Görsel değişiminde sıra: yeni dosyayı hazırla → DB'de yolu değiştir ve commit et → eski dosyayı temizle. DB başarısızsa yeni dosya temizlenir, eski dosya korunur. Temizlik hatası asıl hatayı gizlemez; loglanır.

**Dosya sistemi DB transaction'ına katılmaz.** Bu yaklaşım compensating cleanup'tır; ortak atomik transaction değildir. Ani süreç kapanması, belirsiz commit sonucu veya silme hatası artık dosya bırakabilir. Kalıcı uzlaştırma/temizlik işi henüz yok.

## 11. Eş zamanlılık: SERIALIZABLE neyi sağlıyor?

İki istek aynı anda “bu başlık yok” sonucunu alabilir. Yalnızca Java `if` kontrolü veya formdaki kaydet düğmesini kapatmak bunu engellemez. SERIALIZABLE, çakışan işlemlerden birini geri alabilir; bütün istekleri başarılı yapan veya her okumayı mutex gibi kilitleyen bir mekanizma değildir.

Gerçek PostgreSQL testi iki transaction'ı aynı başlığı yok okuduktan sonra teste özel bariyerle buluşturdu; üretim koduna bekleme eklenmedi. Beş çiftte de **bir 201 + bir 409** görüldü. Her turdan sonraki tekrar da 409 aldı; sonuçta **5 kitap, 5 yazar, 5 kategori ve 5 kapak** kaldı. Fiziksel SQL satırları ve diskteki dosyalar kontrol edildi.

Bedeli çakışma, rollback ve istemcinin yeniden deneme ihtiyacıdır. Otomatik retry/idempotency anahtarı eklenmedi. Başlık/ad kuralları için DB'de normalize unique constraint bulunmuyor; doğrudan SQL veya kuralları atlayan başka bir yazıcı aynı uygulama kontrolünü kullanmaz. Unique constraint, uygun kilitleme ve kontrollü retry alternatif/tamamlayıcı tasarımlardır.

Bu test bütün yazma yarışlarını veya kapasiteyi kanıtlamaz: farklı kitaplarla aynı ilişkiyi oluşturma, güncelleme/silme yarışları ve yük testi bu kapsamda değil. [Test kodu](../backend-java/src/test/java/com/aydog4nn/library/integration/BookCreatePostgresConcurrencyTest.java), [kanıt ve tekrarlama](postgresql-concurrency.md).

## 12. Soft delete, cascade ve görünürlük

Soft delete uygulamada `active=false`, `deleted=true` güncellemesidir; SQL DELETE değildir. Kitap kaldırıldığında yazar/kategori veya kapak fiziksel olarak silinmez. Görünür kitabı olan ilişkiyi kaldırma engeli, kaynak yaşam döngüsünü korur.

SQL `ON DELETE CASCADE`, üst satır **fiziksel olarak** silinirse bağlı satırların davranışını belirler. JPA cascade ise ORM işlemlerinin yayılımıdır; bunlar soft delete ile aynı mekanizma değildir. Doğrudan SQL DELETE uygulamanın soft delete akışını atlayabilir.

Maliyeti satır/dosya birikmesi, sorgularda görünürlük filtresini unutmama zorunluluğu ve ayrı kalıcı temizleme ihtiyacıdır. Geri alma ekranı yok; soft delete tek başına tam bir arşiv/audit sistemi değildir. Liste, detay ve medya servisleri görünürlüğü ayrıca kontrol eder.

## 13. Sorgu maliyeti, Unicode ve zaman

**Sayfalama / N+1:** Kaynak arama eşleşmeleri alıp bellekte Skip/Take uyguluyor; filtresiz liste bütün görünür kitapları döndürüyor. Java her kitap listesinde DB sayfalaması ve `id ASC` sırası kullanıyor: dış sayfa 1'den, Spring indeksi 0'dan; varsayılan 12, en fazla 100. `EntityGraph` kitapların yazar/kategori ilişkilerini planlı yükler; yazar/kategori listeleri bütün kitap ağacını taşımak yerine SQL projection ile kitap sayısı/özet alır.

Sayfalama DB'nin yalnızca 12 satır inceleyeceği anlamına gelmez: COUNT, LIKE ve yüksek OFFSET maliyetleri sürer. Yazar/kategori listelerinin kendisi henüz sayfalı değil. Keyset pagination, arama indeksi veya aramalı ilişki seçimi ancak ihtiyaç ve ölçümle eklenmeli.

**Sorgu kontrolünün somut kanıtı:** H2/Hibernate istatistik testinde 25 eşleşmeden istenen beş Book nesnesinin yüklendiği ve içerik + count için iki SQL ifadesi çalıştığı kontrol edildi. Ana detay ile dört ilişkili kitap için toplam beş Book ve iki SQL; yazar/kategori özet listelerinde bir SQL ve sıfır Book yüklemesi doğrulandı. İki görsel isteğinde de yalnızca iki scalar SQL ve sıfır entity yüklemesi kontrol edildi. Bunlar sorgu şekli ve yüklenen nesne sayısı testleridir; PostgreSQL/SQL Server hız benchmark'ı değildir.

**Locale / collation:** `I/İ/ı/i` için açık `translate + lower` eşlemesi kullanılıyor; bazı farklı Türkçe kelimelerin aynı sayılması bilinçli bedelidir. Arama girdisinde ayrıştırılmış `I + U+0307` için NFC normalizasyonu var. `%`, `_`, `[` gibi arama girdileri wildcard olarak genişletilmiyor. Bu kurallar bütün Unicode veya SQL Server collation davranışının birebir taşındığını kanıtlamaz. Fonksiyonlu karşılaştırmalar normal metin indeksinden doğrudan yararlanmayı zorlaştırabilir.

**Clock / saat dilimi:** Yayın yılı form ve validator'ları ortak `Clock` kullanır; varsayılan `Europe/Istanbul`, ayarlanabilir. Böylece yılbaşı sınırı sabit saatle test edilir. Bu, `BaseEntity.createDate` alanının UTC/offset taşıyan audit tarihine dönüştürüldüğü anlamına gelmez; o alan kaynak gibi LocalDateTime'dır.

**Temporal precision:** Linux testinde bellekteki nanosaniyeli tarih ile DB'nin mikrosaniyeli tarihi farklı çıktı. Üretim kodu tarihi değiştirmiyordu. Test toleransını büyütmek yerine güncellemeden önce DB'den okunan kalıcı tarih, güncelleme sonrasıyla karşılaştırıldı. İki ayrı DB'de üretilen kimlik/zamanın eşitliği beklenmiyor.

## 14. Görsel güvenliği, cache, API hataları ve arayüz

Uzantı tek başına yeterli değil: JPG/JPEG/PNG/GIF, gerçek içerik/uzantı eşleşmesi, decode edilebilirlik, **5 MiB dosya**, **20 milyon piksel** ve **6 MiB multipart istek** sınırları kontrol ediliyor. Dosya adı kullanıcıdan doğrudan saklama yolu olarak alınmıyor. Okuma kimlikli medya endpoint'i üzerinden; görünürlük, klasör dışına çıkma ve son dosya bileşenindeki symlink kontrolü yapılıyor. Decode işlemi CPU/bellek tüketir; bu bir zararlı yazılım taraması veya tüm görsel formatları için güvenlik garantisi değildir.

İçerikten SHA-256 ETag üretilir. `Cache-Control: no-cache, private`, istemcinin saklayıp tekrar kullanmadan doğrulamasını ister; `If-None-Match` eşleşirse 304 döner. `no-cache`, `no-store` demek değildir. Görünürlük/dosya kontrolü ve hash maliyeti devam eder; tasarruf ağ gövdesindedir. Silinen kaydın eski ETag'i de 404 alır; daha önce indirilmiş görsel geri alınamaz.

API hataları `ProblemDetail` ve alan başına `errors: Map<String,String>` ile döner; HTML ekran hataları ayrı handler'dadır. Her alanın bütün mesajlarını listeleme sözü yoktur. 400 geçersiz istek, 404 görünür kayıt bulunamaması, 409 tekrar/yazma çakışması veya bağlı ilişki engeli, 413 yükleme limiti içindir; beklenmeyen veri erişim hataları başarı/boş liste gibi gizlenmez.

Thymeleaf ve küçük JS, Razor'a yakın SSR ve tek uygulama/build sağlar. Ayrı SPA; istemci state/router/build ve dağıtım yükü getirecekti. Bedeli filtre değişiminde sayfa yüklenmesi ve yönetim işlemlerinin JavaScript istemesidir. JS kapalıysa okuma çalışır; yönetim düğmeleri devre dışıdır. Kullanıcı metni `th:text` / `textContent` ile gösterilir. Formlarda bekleme, alan/özet hatası, hata odağı ve silme onayı bulunur; ağ hatasında otomatik tekrar gönderim yapılmaz.

## 15. İnceleme bulgularını nasıl ele aldım?

Graphify yorumlarında gerçek sorun, kaynakla uyumluluk tercihi ve kapsam dışı ihtiyaç ayrıldı. Botun bütün önerilerini otomatik kabul etmedim veya son sürümü onayladığını varsaymadım.

| Konu | Uygulanan karar / bedel |
| --- | --- |
| Transaction içinde disk yazımı | Dosya hazırlığı dışarı alındı; ek ön okuma ve hata temizliği maliyeti kabul edildi |
| Saat dilimine bağlı yıl | Ortak Clock ve yılbaşı sınır testi |
| Ayrıştırılmış Türkçe İ | Arama girdisinde NFC |
| Aynı görseli tekrar indirme | ETag/304; DB/disk/hash maliyeti sürüyor |
| Fotoğraf hata metninin kapak metnine bağımlılığı | `ImagePurpose` ile alan/etiket bağlamı |
| Aynı yazar create isteğinin fotoğrafı değiştirmemesi | Kaynak yeniden kullanım kuralı korundu; mevcut kayıt düzenleme ile değiştirilir |
| Açıklamaya evrensel 2000 sınırı önerisi | Kaynak HTML ile gerçek sunucu sözleşmesi ayrıldı; uzun veriyi reddeden yeni kural eklenmedi |
| Giriş/yetki eksikliği | Gerçek açık konu olarak belgelendi; loopback ile sınırlamak yetkilendirme çözümü sayılmadı |

Linux CI iki ek farkı görünür yaptı: Türkçe başlık kontrolü açık eşlemeye geçirildi; tarih testi DB hassasiyetine göre düzeltildi. Karşılaştırmada kaynak detay ekranının ilişkili kitap gösterdiği beklentim de yanlıştı: controller hesaplıyor, Razor göstermiyordu. Kaynağı değiştirmek yerine bu farkı rapora ve teste işledim.

Ayrıntı: [inceleme değerlendirmesi](review-findings.md), [teknik nüanslar](technical-walkthrough.md).

## 16. Test kanıtı ve neyi kanıtlamadığı

| Kanıt | Gerçek sonuç | Sınırı |
| --- | --- | --- |
| Linux x64 / Java 21 Maven verify | **110 geçti; 0 hata; 111 toplamdan 1 özel PG testi atlandı; JAR üretildi** | Normal DB testleri H2; PG testinin atlanması burada geçmesi anlamına gelmez |
| Docker Compose - 15 Aralık | **110 Java testi, 10 API/medya grubu, UID 10001 ve container yeniden oluşturmada veri/dosya kalıcılığı geçti** | Linux AMD64; ARM yerel testi veya üretim dağıtımı değil |
| Ayrı PostgreSQL 18.1 testi | **1 test içinde 5 çakışan çift + 5 tekrar, fiziksel satır ve dosya kontrolü geçti** | Kitap ekleme yarışı; yük/diğer yazma yarışları değil |
| C# + SQL Server / Java + PostgreSQL | **13/13 grup geçti**, gerçek HTTP istekleri ve fiziksel DB karşılaştırması | Sonlu senaryo kümesi; tüm girdiler için biçimsel eşdeğerlik değil |
| Yerel Java JAR + PostgreSQL smoke | **10 akış grubu geçti** | Test kendi kayıtlarını soft delete eder; fiziksel veri aktarımı/temizlik değil |
| Tarayıcı | CRUD, görsel/hata/silme engeli; 390 px mobil ve 1440 px masaüstü kontrolü | Bütün cihazlar veya WCAG sertifikasyonu değil |

C# iş yazmaları gerçek MVC HTTP formlarından, Java yazmaları REST API'den yapıldı. `verification/SourceDatabase` yalnızca orijinal EF migration'ını uygulayıp son fiziksel veriyi okur; iş kurallarını taklit eden yeni C# servisleri yazılmadı. Ayrı ve boş DB'lerde aynı örnekler kullanıldı; kimlikler/zamanlar normalize edilirken iş alanları, ilişkiler ve active/deleted bayrakları karşılaştırıldı. Gerçek kullanıcı verisi veya yerel .env CI'ya gönderilmedi.

Karşılaştırmanın tamamı:

| # | Grup | Sonuç |
| --- | --- | --- |
| 1 | Yeni kitap/inline ilişki oluşturma ve mevcut ilişkileri kullanma | Geçti |
| 2 | Görünür kitap listesi | Geçti |
| 3 | Detay ve 255/2000 karakteri aşan Türkçe açıklama | Geçti |
| 4 | İlişkili kitap sunumundaki bilinçli fark | Geçti |
| 5 | Başlık/açıklama/yazar araması, yıl/ilişki filtresi ve filtreli sayfalama | Geçti |
| 6 | Tekrar başlık ve geçersiz ilişki reddi; bu senaryolarda yan etki olmaması | Geçti |
| 7 | Bulunamayan kayıtta yönlendirme / 404 sözleşmesi farkı | Geçti |
| 8 | Kitap güncelleme ve uzun açıklamayı koruma | Geçti |
| 9 | Yazar biyografisi ve kategori güncelleme | Geçti |
| 10 | Görünür kitabı olan yazar/kategori silme engeli | Geçti |
| 11 | Soft delete, fiziksel satırları koruma, artık boş ilişkileri kaldırma | Geçti |
| 12 | Başarısız inline kitap isteğinde kaynakta kalan ilişkiler / Java'da yan etkisiz reddetme | Geçti |
| 13 | Kaynakta yıl=0 kabulü / Java'da sunucu doğrulaması | Geçti |

[Başarılı Actions koşusu](https://github.com/aydog4nn/library-modernization/actions/runs/49149905087), test edilen kod commit'i: `e9296aa669fb3833c420db8a2d40dd036cd262c8`. Artifact'lar 7 gün saklanır; [kalıcı sonuç özeti](runtime-comparison-evidence.md) ve [PostgreSQL kanıtı](postgresql-concurrency.md) depodadır. Sonraki dokümantasyon commitleri yeni uygulama testi gibi gösterilmez.

## 17. Çalıştırma ve testleri tekrarlama

Gerekenler: JDK 21+, Maven ve ayrı PostgreSQL geliştirme DB'si/kullanıcısı. Docker yerel Java çalıştırması için zorunlu değil. [DB hazırlığı](local-postgresql.md).

```sh
cd backend-java
cp .env.example .env
# DB_URL, DB_USERNAME ve DB_PASSWORD değerlerini kendi geliştirme DB'nize göre düzenleyin.
mvn spring-boot:run
```

[http://127.0.0.1:8085](http://127.0.0.1:8085) adresini açın. Göreli `.env` ve upload yolları için uygulamayı **backend-java dizininden** başlatın. `.env` Git dışında kalır; aynı ayarlar ortam değişkenleriyle verilebilir. İlk başlangıçta Flyway tabloları oluşturur ve Hibernate doğrular.

| Ayar | Anlam / varsayılan |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Kendi geliştirme bağlantınız; gerçek parola repoya yazılmaz |
| `SERVER_ADDRESS` | `127.0.0.1`; dış ağa açma kararı güvenlik hazırlığı gerektirir |
| `LIBRARY_UPLOAD_DIRECTORY` | `./uploads` |
| `LIBRARY_AUTHOR_PHOTO_DIRECTORY` | Kapak dizininin altındaki `authors/` |
| `LIBRARY_TIME_ZONE` | Yayın yılı iş takvimi: `Europe/Istanbul` |

Test/paketleme ve aynı dizinden JAR çalıştırma:

```sh
mvn clean verify
java -jar target/library-modernization-0.0.1-SNAPSHOT.jar
```

Çalışan yerel uygulamaya smoke testi, **depo kökünden**:

```sh
python3 scripts/smoke_java_flow.py --base-url http://127.0.0.1:8085
```

Gerçek PostgreSQL yarış testi, yine depo kökünden; Postgres.app örneği:

```sh
python3 scripts/test_postgres_concurrency.py --pg-bin /Applications/Postgres.app/Contents/Versions/18/bin
```

`psql` PATH'teyse `--pg-bin` gerekmez. Script yerel DB/rol oluşturabilen kullanıcı ister, kendi rastgele test DB'sini/kısıtlı kullanıcısını oluşturup kaldırır; uygulamanın .env dosyasını kullanmaz. Özel test normal H2 koşusunda isteğe bağlıdır.

C#/Java karşılaştırmasının bağımlılıkları ve tetikleme kapsamı [verification/README.md](../verification/README.md), otomasyonu [runtime-comparison.yml](../.github/workflows/runtime-comparison.yml) içindedir. Ubuntu x64 runner, .NET 8/Java 21 ve geçici SQL Server/PostgreSQL kullanılır. Workflow 20 dakika ile sınırlı, repo izni `contents: read`; test dalındaki ilgili push'lar veya workflow kullanılabilir olduğunda elle çalıştırma içindir. Bu karşılaştırma service container'ları üretim dağıtımı değildir. Sonradan eklenen yerel Java Docker/Compose demosu ayrı doğrulandı.

### Docker Compose ile yerel çalıştırma

Java hedefi ve PostgreSQL'i Docker ile açmak için depo kökünden:

```sh
cp .env.docker.example .env.docker
# Demo parolasını .env.docker içinde belirleyin.
docker compose --env-file .env.docker up --build -d --wait
```

Adres `http://127.0.0.1:18088`. Maven/JDK yalnız build aşamasında, JRE ve JAR son imajda bulunur. App UID 10001 ile çalışır; DB hazır olmadan başlamaz ve gerçek kitap API'siyle sağlık kontrolü yapılır. Host'a yalnız uygulama portu loopback üzerinden açılır. DB ve yüklenen dosyalar named volume'larda kalır; normal `down` bu verileri silmez.

```mermaid
flowchart LR
    Host[Tarayıcı: 127.0.0.1:18088] --> App[Java 21 JRE / app]
    App -->|db:5432| DB[PostgreSQL 18]
    App --> Upload[(uploads volume)]
    DB --> Data[(db-data volume)]
```

15 Aralık [Docker CI koşusunda](https://github.com/aydog4nn/library-modernization/actions/runs/49595790658) 110 Java testi ve 10 smoke grubu geçti. Container'lar volume'lar korunarak kaldırılıp yeniden oluşturuldu; fiziksel satır toplamı ve dosya SHA-256 listeleri değişmedi. Bu, Linux AMD64 kanıtıdır; ARM yerel testi veya üretim kurulumu değildir. C# için önceki karşılaştırma düzeni ayrı kalır.

İmajlar ve bağımlılıklar ilk çalıştırmada indirilir; yerel `.env.docker` Git/build context dışında tutulur. Bu yerel demoda app resmi Postgres imajının bootstrap DB rolünü kullanır; üretim için migration/runtime rol ayrımı gerekir. Base image digest sabitlemesi, secret manager, kullanıcı/rol sistemi ve üretim dağıtımı eklenmedi. [Docker kararları ve sınırlar](docker-run.md).

### Ekranlar ve API

| Kaynak | Ekran | API |
| --- | --- | --- |
| Kitap | `/books`, `/books/{id}`, `/books/new`, `/books/{id}/edit` | `GET/POST /api/books`, `GET/PUT/DELETE /api/books/{id}` |
| Yazar | `/authors`, `/authors/{id}`, `/authors/new`, `/authors/{id}/edit` | `GET/POST /api/authors`, `GET/PUT/DELETE /api/authors/{id}` |
| Kategori | `/categories`, `/categories/{id}`, `/categories/new`, `/categories/{id}/edit` | `GET/POST /api/categories`, `GET/PUT/DELETE /api/categories/{id}` |
| Görsel | Ekranların kullandığı medya URL'leri | `GET /api/books/{id}/cover`, `GET /api/authors/{id}/photo` |

Örnek istek ve bütün API ayrıntıları: [Java README](../backend-java/README.md).

## 18. Bilinen sınırlar ve sonraki kararlar

- **Güvenlik:** Bu sürümde kullanıcı girişi, rol/yetki politikası yok. Loopback ağ erişimini sınırlar; aynı makineden erişebilen istemci yönetim API'sini çağırabilir. active/deleted filtresi authentication/authorization değildir. Dış erişim için kimlik/yetki, CSRF yaklaşımı, HTTPS ve kaynak limitleri ayrıca tasarlanmalı.
- **Kalıcılık:** Gerçek SQL Server verisi aktarılmadı; mevcut kayıt/identity koruma ve cutover/rollback planı bu teslimde yok. Görsel ve DB ortak atomik transaction değil; kalıcı dosya uzlaştırması yok.
- **Ölçek:** Yük testi, tüm güncelleme/silme yarışları ve büyük katalog ölçümleri yapılmadı. Yazar/kategori listesi ve filtre seçenekleri henüz sayfalı değil. Fonksiyonlu metin araması ve OFFSET maliyetleri izlenmeli.
- **Ürün modeli:** Çok yazarlı kitap, ödünç/iade, geri alma ekranı, kullanıcı yönetimi ve tam audit eklenmedi. Kaynakla ilgisiz özellikleri dönüşüm kapsamına karıştırmadım.
- **İşletim:** Yerel Docker imajı ve Compose demosu eklendi/test edildi. Üretim deployment'ı, yedekleme/geri yükleme, merkezi log/metric ve operasyonel izleme kapsam dışında.

Yeni teknoloji eklemeden önce ihtiyacı, alternatifini, mimarideki yerini, yokluğunda ne olacağını ve getireceği işletim/öğrenme maliyetini değerlendirmek gerekir. Bu uygulamada tek süreçli yapıyı korumak bu nedenle bilinçli seçimdir.

## 19. Dosya düzeni ve ayrıntılı okuma

```text
UI.Web/                  Korunan ASP.NET Core MVC / Razor uygulaması
Business/, Core/,        Korunan kaynak C# iş, model ve kalıcılık katmanları
Data/, Utilities/
backend-java/            Spring Boot, Thymeleaf, statik dosyalar ve Java testleri
scripts/                 Smoke, gerçek PostgreSQL yarışı ve runtime karşılaştırması
verification/            Kaynak DB migration/okuma yardımcısı; karşılaştırma düzeni
.github/workflows/       Tekrarlanabilir Linux x64 runtime karşılaştırması
docs/                    Analiz, teknik kararlar, kanıtlar ve anlatım taslağı
```

Kod okuma sırası: `LibraryPageController → BookQueryServiceImpl → BookRepository → BookMapper`; yazma için `library.js → BookController → BookCreateServiceImpl → storage/transaction`. Karşısına kaynak `BooksController → BookService → UnitOfWork/DbContext` akışı konabilir.

- [Kaynak akış ve iş kuralı analizi](csharp-flow-analysis.md)
- [Mimari rapor](architecture-report.md) ve [17 teknik nüans](technical-walkthrough.md)
- [Kararlar, alternatifler ve maliyetler](migration-notes.md)
- [Geniş davranış matrisi](behavior-comparison.md)
- [Kitap güncelleme/soft delete](book-update-soft-delete.md), [yazar](author-management.md), [kategori](category-management.md)
- [Runtime karşılaştırma kanıtı](runtime-comparison-evidence.md) ve [gerçek PostgreSQL yarışı](postgresql-concurrency.md)
- [İnceleme bulguları](review-findings.md) ve [terim rehberi](terminology.md)

Bu rapor güncel teslim özetidir. Tarihli ara çalışma notları önceki durumu anlatabilir; iddia edilen bir özelliğin kanıtı için ilgili kod, test ve çalışma bağlantısı birlikte okunmalıdır.

## 20. Birleştirdiğim raporların kapsamı

Aşağıdaki belgelerden aynı konuyu anlatan kısımları tek yerde topladım; ham dosyaları art arda yapıştırmadım. Tarihli ara notların o gün için doğru olan ama artık güncel olmayan durumlarını sonuç bölümüne taşımadım. Kaynak README ve lisans atfı korundu; kapanış taslaklarının süreç bilgisi iş takibi bölümüne alındı. Medium taslağı rapora dahil edilmedi.

| Önceki belge | Bu rapordaki karşılığı |
| --- | --- |
| README.md | Teknoloji, mimari, çalıştırma, maliyetler, kanıt ve teslim sınırı |
| architecture-report.md | Kaynak/hedef mimari, katmanlar ve tek süreç seçimi |
| csharp-flow-analysis.md | Kaynak okuma yöntemi, akışlar ve iş kuralı karşılaştırması |
| migration-notes.md | Sürüm, veri türü, ORM, transaction ve alternatiflerin gerekçeleri |
| technical-walkthrough.md | Integer/int, ilişki sahipliği, mapper, UnitOfWork, zaman/Unicode/cache nüansları |
| behavior-comparison.md | Korunan ve bilinçli değiştirilen davranış matrisi |
| book-update-soft-delete.md | PUT, sistem alanları, görsel değişimi, soft delete/cascade ve geri alma sınırı |
| author-management.md | İsimle yeniden kullanım, biyografi/fotoğraf, görünür kitap ve dosya yaşam döngüsü |
| category-management.md | Ad eşleştirme, 100 karakter sınırı, özet/sayfalı detay ve silme engeli |
| local-postgresql.md / ADR-001 | ARM Mac kararı, ayrı DB/kullanıcı, şema farkları ve veri aktarımı ayrımı |
| review-findings.md | Graphify düzeltmeleri, uygulanmayan öneriler ve açık güvenlik konusu |
| postgresql-concurrency.md | Gerçek çakışma düzeni, fiziksel satır/dosya kontrolleri ve yarış kapsamı |
| runtime-comparison-evidence.md | SQL Server/C# ile PostgreSQL/Java arasında 13 grubun gerçek sonuçları |
| backend-java/README.md / verification/README.md | API, yerel kurulum, smoke/race testi ve Linux karşılaştırma düzeni |
| docker-run.md | Sonradan eklenen yerel Docker/Compose düzeni, gerçek container testi ve volume kalıcılığı |
| terminology.md | Dönüşümde öğrendiğim ve üzerinde durduğum konuların uygulama karşılıkları; temel kavram sözlüğü kısaltıldı |
| issue-close-drafts.md | İş takibi, issue/PR ayrımı ve kapanışta kanıt/sınır belirtme yöntemi |

## 21. Dönüşüm sırasında öğrendiğim ve derinleştirdiğim konular

Bu çalışmada soft delete yaklaşımını ayrıntılı öğrendim; filtreleme, ilişkili kayıtlar ve kalıcı temizleme politikasıyla birlikte ele aldım. Aşağıdaki diğer başlıkları ise mevcut backend pratiğimden hareketle, dönüşümde ortaya çıkan veri tutarlılığı ve uyumluluk sorunlarına etkileri üzerinden derinleştirdim.

| Konu | Projede üzerinde durduğum nokta | Karara etkisi |
| --- | --- | --- |
| Soft delete ve cascade | Kaydı görünmez yapmak, fiziksel silme ve ilişkili kayıt davranışı ayrı mekanizmalar | active/deleted filtreleri, bağlı kayıt silme engeli ve kalıcı temizlik ihtiyacı birlikte değerlendirildi |
| Davranış eşdeğerliği | Aynı iş isteğinde kabul/ret sonucu ve kalıcı yan etkilerin karşılaştırılması | Benzer sınıflar veya başarılı derleme yerine çalışan iki uygulamaya ortak senaryolar uygulandı |
| Transaction ve dosya yaşam döngüsü | Görsel dosyasının DB rollback'ine katılmaması ve commit aşamasındaki hatalar | Dosyayı transaction dışında hazırlama, commit sonrası eski dosyayı temizleme ve hata telafisi sırası seçildi |
| SERIALIZABLE / serialization failure | İki isteğin aynı kontrolü geçip yazmaya ilerlemesi; DB'nin birini iptal edebilmesi | Gerçek PostgreSQL yarışında 201/409, fiziksel kayıt ve artık dosya kontrol edildi |
| Collation / Unicode normalizasyonu | Türkçe I varyantları ve birleşik/ayrıştırılmış karakterlerin farklı sağlayıcılarda eşleşmesi | Açık harf katlama ve arama girdisinde NFC; tam collation eşdeğerliği varsayılmadı |
| Zaman hassasiyeti ve iş takvimi | Kalıcı tarih hassasiyeti ile yayın yılına uygulanan saat diliminin ayrı olması | Tarih koruma testi DB'den okunan değere bağlandı; yıl sınırı ortak Clock ile test edildi |
| Fetch planı ve sorgu maliyeti | Sayfalama, ilişkilerin yüklenmesi ve özet sorgularının hangi veriyi taşıdığı | EntityGraph / projection ve sorgu-nesne sayısı kontrolleriyle yükleme davranışı izlendi |
| Şema uyarlaması ve veri aktarımı | PostgreSQL şemasını kurmanın kaynak SQL Server kayıtlarını taşımaması | Flyway geçmişi ayrı tutuldu; kimlik/FK/sayaç aktarımı tamamlanmış iş olarak gösterilmedi |
| Koşullu medya GET'i | Görünürlük denetimi sürerken aynı dosyanın yeniden aktarımını azaltma | ETag/304 kullanıldı; DB/disk/hash maliyetinin devam ettiği belirtildi |

Bu incelemeleri kodda yaptığım seçimlerle, değerlendirdiğim alternatiflerle ve test sonuçlarıyla ilişkilendirdim. Her başlıkta dönüşümün hangi sorununu ele aldığını ve karşılığında kabul ettiğim maliyeti belirttim.

## 22. Teslim ettiğim şey ve kapsam sınırı

Teslimim; kaynağı korunmuş C# uygulaması, çalışan Java karşılığı, yerel kurulum bilgileri, otomatik testler, gerçek DB doğrulamaları ve karar/kanıt raporlarıdır. Kaynak ve hedefi birlikte inceleyen kişi yalnızca benzer dosya adlarını değil, aynı isteğin kabul/ret davranışını ve kalıcı yan etkilerini karşılaştırabilir.

110 normal test, gerçek PostgreSQL yarış testi ve 13 grup karşılaştırması güçlü bir kontrol kümesidir; tüm girişler için hatasızlık veya üretime hazırlık garantisi değildir. Yerel Java Docker imajı/Compose demosu sonradan eklenip test edildi. Gerçek veri aktarımı, kullanıcı/rol sistemi, üretim dağıtımı, yedekleme ve gözlemleme kapsam dışında kaldı.
