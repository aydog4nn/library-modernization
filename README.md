# Library Modernization — C# / ASP.NET Core'dan Java / Spring Boot'a

Java/Spring Boot ile backend geliştirme deneyimimle, mevcut bir C# kütüphane uygulamasını kaynak davranışını koruyarak hedef ekosisteme uyarladım. Yapay zeka desteğiyle dönüştürülen kodu akışlar üzerinden inceledim; odağım mevcut mimarinin çözümlenmesi, framework/veritabanı farkları, transaction ve yan etki sınırları ile gerçek çalışma zamanı karşılaştırmasıydı.

**Kaynak uygulama:** [snurdal/LibraryManagement](https://github.com/snurdal/LibraryManagement). Kaynak C# katmanları ve [MIT lisansı](LICENSE.txt) korunuyor; kaynak uygulamanın ilk geliştiricisi olduğum iddiasında değilim. [Orijinal README](docs/source-project-readme.md) ayrı saklanıyor.

Bu README, dönüşümün ana raporudur: kaynak/hedef mimariyi, önemli kararları, davranış farklarını, doğrulama kapsamını ve kalan sınırları tek başına açıklar. Ayrıntılı raporlar ve kod bağlantıları ilgili bölümlerde yer alır.

**İşlevsel karşılaştırma - 13 Aralık 2026:** Linux x64 üzerinde **110 Java testi**, kaynak C# ile Java arasında **13 karşılaştırma grubu** ve ayrıca gerçek PostgreSQL'de **5 çakışan kitap ekleme turu** geçti. [Başarılı çalışma zamanı karşılaştırması](https://github.com/aydog4nn/library-modernization/actions/runs/49149905087).

**Birleşik teslim belgesi:** [Süreç ve teknik rapor](docs/teslim-raporu.md) | [Mail eki için PDF](docs/teslim-raporu.pdf). Kaynak analizi, yapay zeka desteğinin rolü, gerçek geliştirme sırası, issue/PR takibi, mimari kararlar, diyagramlar, test sonuçları ve dönüşümde derinleştirilen teknik konular birlikte anlatılır. Medium taslağı dahil değildir.

## Docker ile hızlı demo

```sh
cp .env.docker.example .env.docker
# .env.docker içindeki LIBRARY_DB_PASSWORD değerini kendi demo parolanızla değiştirin.
docker compose --env-file .env.docker up --build -d --wait
```

Adres: **http://127.0.0.1:18088**. Java + ayrı PostgreSQL ve kalıcı DB/görsel volume'ları açılır; host üzerinde Java/Maven/PostgreSQL gerekmez. Bu, kaynak C#'ı değiştiren veya üretim deployment'ı ekleyen bir adım değildir. [Docker kararları, test kapsamı ve durdurma](docs/docker-run.md). 15 Aralık Linux x64 koşusunda imaj build'i, 110 test, 10 container smoke grubu ve DB/görsel kalıcılığı doğrulandı: [kanıt](https://github.com/aydog4nn/library-modernization/actions/runs/49595790658).

## 1. Teslim kapsamı ve dönüşüm yöntemi

Çalışan uygulamada kitap/yazar/kategori ekleme, listeleme, detay, güncelleme ve soft delete; mevcut/yeni ilişki seçimi; arama/filtre/sayfalama; kitap kapağı ve yazar fotoğrafı yükleme/değiştirme bulunuyor. Türkçe Thymeleaf ekranları aynı iş servislerine bağlı.

İzlediğim sıra:

1. Kaynak controller, DTO, entity, servis, repository, migration ve ekranları birlikte inceleyerek akışları çıkardım.
2. Zorunlu alanları, ilişki seçimlerini, tekrar kayıt kurallarını, görünürlük/silme davranışını ve yan etkileri belirledim.
3. Hedef entity/DTO yapısını, katman sınırlarını ve veritabanı uyarlamasını hazırladım.
4. Listeleme/arama, ekleme, güncelleme/silme, yazar/kategori ve ekran akışlarını aşamalı taşıdım.
5. Hata/rollback/görsel senaryolarını test ettim; inceleme bulgularını doğrudan uygulamak yerine kaynak davranışı ve maliyetleriyle değerlendirdim.
6. Son olarak kaynak C#'ı SQL Server ile, Java'yı PostgreSQL ile gerçekten çalıştırıp ortak HTTP senaryolarını karşılaştırdım.

Sonuç **tek süreçli, katmanlı bir monolit**. Servis adındaki sınıflar ayrı dağıtılan mikroservisler değil. Projeye RabbitMQ, Kubernetes, Jenkins veya Ansible eklenmedi. GitHub Actions bu depoda karşılaştırma/test ortamıdır; üretim dağıtım hattı değildir.

Bu sürüm yerel geliştirme ve değerlendirme içindir. Kimlik doğrulama/rol denetimi, gerçek SQL Server verilerinin aktarılması ve üretim işletimi tamamlanmış özellikler olarak sunulmuyor.

## 2. Kaynak ve hedef teknoloji karşılıkları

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

## 3. Mimari: ne taşındı, ne yeniden düzenlendi?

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
| Controller | HTTP girdisi, durum kodu ve yanıt sözleşmesi | [BookController](backend-java/src/main/java/com/aydog4nn/library/controller/BookController.java) |
| Servis | İş akışı, ilişki çözümleme ve transaction sınırı | [BookCreateServiceImpl](backend-java/src/main/java/com/aydog4nn/library/service/impl/BookCreateServiceImpl.java) |
| Validator | Zorunlu alanlar, yayın yılı, mevcut/yeni ilişki seçimi | [BookCreateValidator](backend-java/src/main/java/com/aydog4nn/library/validation/BookCreateValidator.java) |
| Repository / Specification | Kalıcı veri erişimi, filtre ve karşılaştırma koşulları | [BookRepository](backend-java/src/main/java/com/aydog4nn/library/repository/BookRepository.java), [BookSpecifications](backend-java/src/main/java/com/aydog4nn/library/repository/specification/BookSpecifications.java) |
| DTO / mapper | API ve ekranın ihtiyaç duyduğu veri; entity'yi dışarı açmama | [BookCreateRequest](backend-java/src/main/java/com/aydog4nn/library/dto/book/BookCreateRequest.java), [BookMapper](backend-java/src/main/java/com/aydog4nn/library/mapper/BookMapper.java) |
| Storage | Görsel doğrulama, güvenli okuma/yazma ve silme | [FileSystemCoverStorage](backend-java/src/main/java/com/aydog4nn/library/storage/FileSystemCoverStorage.java) |

Interface/Impl controller'ın sözleşmeye bağımlı kalmasını sağlar; ek dosya ve gezinme maliyeti vardır. Her servisin abstract olması gerekmez. Ortak durum/uygulama paylaşımı ihtiyacı olmayan sınıflara abstract katman eklenmedi. Validator ve mapper gibi yardımcılar da sırf simetri için interface'e bölünmedi.

Bu düzen tam bir hexagonal mimari olarak sunulmuyor: örneğin servis dosya girdisinde Spring `MultipartFile` türünü kullanıyor. Kaynak `Task/async` metotlarını `CompletableFuture` ile mekanik olarak kopyalamadım; Spring MVC ve bloklayan JPA üzerinde sadece dönüş tipini değiştirmek non-blocking erişim sağlamaz.

## 4. Veri modeli ve C# → Java tür kararları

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

Tip eşlemesinde kalıcılık ve istek sözleşmesini esas aldım: kayıt öncesi kimliği null ile temsil etme, eksik istek alanını 0'dan ayırma ve kaynak SQL INT modelini gereksiz yere Long'a genişletmeme kararları uygulandı. Kaynak create DTO ilişki kimlikleri zaten nullable olduğundan bu kısım yeni bir özellik olarak sunulmuyor.

### İlişki kimliğinin tek yazılabilir kaynaktan yönetilmesi

Kaynak entity hem `AuthorId` hem `Author` taşıyor. Java entity'de `Book.author`, `@ManyToOne` / `@JoinColumn(name="author_id")` ile foreign key'e eşleniyor. Veritabanındaki kimlik kaybolmadı; aynı sütuna iki bağımsız yazılabilir alan tanımlamadım. İstek DTO'su `authorId` alıyor, servis görünür yazarı bulup entity ilişkisini kuruyor. İlişkinin sahibi foreign key'i taşıyan Book; karşı tarafta `mappedBy` kullanılıyor.

Entity'leri doğrudan JSON olarak döndürmedim. DTO ayrımı API'yi şemadan ayırır, çift yönlü ilişkilerde JSON döngüsünü ve kontrolsüz lazy yüklemeyi azaltır. Bedeli mapper/DTO kodudur. Küçük model için manuel mapper seçildi; daha büyük modelde MapStruct gibi araçlar değerlendirilebilir. Record DTO derin değişmezlik garantisi değildir; bazı liste alanlarında ayrıca `List.copyOf` kullanılıyor.

Kaynak DTO'lardaki `ShortContent`, Book entity'sinde kalıcı karşılığı olmadığı için taşınmadı. Kullanılan `ShortDescription` ise açıklamanın ilk 500 karakterinden, gerekirse `...` eklenerek üretiliyor.

## 5. SQL Server → PostgreSQL uyarlaması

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

Kod: [PostgreSQL V1](backend-java/src/main/resources/db/migration/postgresql/V1__library_schema.sql). Gerekçe ve alternatif: [ADR-001](docs/adr/001-postgresql-development-database.md).

## 6. İş kuralları ve bilinçli davranış farkları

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

## 7. Kitap ekleme, transaction ve görselin yaşam döngüsü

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

## 8. Eş zamanlılık: SERIALIZABLE neyi sağlıyor?

İki istek aynı anda “bu başlık yok” sonucunu alabilir. Yalnızca Java `if` kontrolü veya formdaki kaydet düğmesini kapatmak bunu engellemez. SERIALIZABLE, çakışan işlemlerden birini geri alabilir; bütün istekleri başarılı yapan veya her okumayı mutex gibi kilitleyen bir mekanizma değildir.

Gerçek PostgreSQL testi iki transaction'ı aynı başlığı yok okuduktan sonra teste özel bariyerle buluşturdu; üretim koduna bekleme eklenmedi. Beş çiftte de **bir 201 + bir 409** görüldü. Her turdan sonraki tekrar da 409 aldı; sonuçta **5 kitap, 5 yazar, 5 kategori ve 5 kapak** kaldı. Fiziksel SQL satırları ve diskteki dosyalar kontrol edildi.

Bedeli çakışma, rollback ve istemcinin yeniden deneme ihtiyacıdır. Otomatik retry/idempotency anahtarı eklenmedi. Başlık/ad kuralları için DB'de normalize unique constraint bulunmuyor; doğrudan SQL veya kuralları atlayan başka bir yazıcı aynı uygulama kontrolünü kullanmaz. Unique constraint, uygun kilitleme ve kontrollü retry alternatif/tamamlayıcı tasarımlardır.

Bu test bütün yazma yarışlarını veya kapasiteyi kanıtlamaz: farklı kitaplarla aynı ilişkiyi oluşturma, güncelleme/silme yarışları ve yük testi bu kapsamda değil. [Test kodu](backend-java/src/test/java/com/aydog4nn/library/integration/BookCreatePostgresConcurrencyTest.java), [kanıt ve tekrarlama](docs/postgresql-concurrency.md).

## 9. Soft delete, cascade ve görünürlük

Soft delete uygulamada `active=false`, `deleted=true` güncellemesidir; SQL DELETE değildir. Kitap kaldırıldığında yazar/kategori veya kapak fiziksel olarak silinmez. Görünür kitabı olan ilişkiyi kaldırma engeli, kaynak yaşam döngüsünü korur.

SQL `ON DELETE CASCADE`, üst satır **fiziksel olarak** silinirse bağlı satırların davranışını belirler. JPA cascade ise ORM işlemlerinin yayılımıdır; bunlar soft delete ile aynı mekanizma değildir. Doğrudan SQL DELETE uygulamanın soft delete akışını atlayabilir.

Maliyeti satır/dosya birikmesi, sorgularda görünürlük filtresini unutmama zorunluluğu ve ayrı kalıcı temizleme ihtiyacıdır. Geri alma ekranı yok; soft delete tek başına tam bir arşiv/audit sistemi değildir. Liste, detay ve medya servisleri görünürlüğü ayrıca kontrol eder.

## 10. Sorgu maliyeti, Unicode ve zaman

**Sayfalama / N+1:** Kaynak arama eşleşmeleri alıp bellekte Skip/Take uyguluyor; filtresiz liste bütün görünür kitapları döndürüyor. Java her kitap listesinde DB sayfalaması ve `id ASC` sırası kullanıyor: dış sayfa 1'den, Spring indeksi 0'dan; varsayılan 12, en fazla 100. `EntityGraph` kitapların yazar/kategori ilişkilerini planlı yükler; yazar/kategori listeleri bütün kitap ağacını taşımak yerine SQL projection ile kitap sayısı/özet alır.

Sayfalama DB'nin yalnızca 12 satır inceleyeceği anlamına gelmez: COUNT, LIKE ve yüksek OFFSET maliyetleri sürer. Yazar/kategori listelerinin kendisi henüz sayfalı değil. Keyset pagination, arama indeksi veya aramalı ilişki seçimi ancak ihtiyaç ve ölçümle eklenmeli.

**Locale / collation:** `I/İ/ı/i` için açık `translate + lower` eşlemesi kullanılıyor; bazı farklı Türkçe kelimelerin aynı sayılması bilinçli bedelidir. Arama girdisinde ayrıştırılmış `I + U+0307` için NFC normalizasyonu var. `%`, `_`, `[` gibi arama girdileri wildcard olarak genişletilmiyor. Bu kurallar bütün Unicode veya SQL Server collation davranışının birebir taşındığını kanıtlamaz. Fonksiyonlu karşılaştırmalar normal metin indeksinden doğrudan yararlanmayı zorlaştırabilir.

**Clock / saat dilimi:** Yayın yılı form ve validator'ları ortak `Clock` kullanır; varsayılan `Europe/Istanbul`, ayarlanabilir. Böylece yılbaşı sınırı sabit saatle test edilir. Bu, `BaseEntity.createDate` alanının UTC/offset taşıyan audit tarihine dönüştürüldüğü anlamına gelmez; o alan kaynak gibi LocalDateTime'dır.

**Temporal precision:** Linux testinde bellekteki nanosaniyeli tarih ile DB'nin mikrosaniyeli tarihi farklı çıktı. Üretim kodu tarihi değiştirmiyordu. Test toleransını büyütmek yerine güncellemeden önce DB'den okunan kalıcı tarih, güncelleme sonrasıyla karşılaştırıldı. İki ayrı DB'de üretilen kimlik/zamanın eşitliği beklenmiyor.

## 11. Görsel güvenliği, cache, API hataları ve arayüz

Uzantı tek başına yeterli değil: JPG/JPEG/PNG/GIF, gerçek içerik/uzantı eşleşmesi, decode edilebilirlik, **5 MiB dosya**, **20 milyon piksel** ve **6 MiB multipart istek** sınırları kontrol ediliyor. Dosya adı kullanıcıdan doğrudan saklama yolu olarak alınmıyor. Okuma kimlikli medya endpoint'i üzerinden; görünürlük, klasör dışına çıkma ve son dosya bileşenindeki symlink kontrolü yapılıyor. Decode işlemi CPU/bellek tüketir; bu bir zararlı yazılım taraması veya tüm görsel formatları için güvenlik garantisi değildir.

İçerikten SHA-256 ETag üretilir. `Cache-Control: no-cache, private`, istemcinin saklayıp tekrar kullanmadan doğrulamasını ister; `If-None-Match` eşleşirse 304 döner. `no-cache`, `no-store` demek değildir. Görünürlük/dosya kontrolü ve hash maliyeti devam eder; tasarruf ağ gövdesindedir. Silinen kaydın eski ETag'i de 404 alır; daha önce indirilmiş görsel geri alınamaz.

API hataları `ProblemDetail` ve alan başına `errors: Map<String,String>` ile döner; HTML ekran hataları ayrı handler'dadır. Her alanın bütün mesajlarını listeleme sözü yoktur. 400 geçersiz istek, 404 görünür kayıt bulunamaması, 409 tekrar/yazma çakışması veya bağlı ilişki engeli, 413 yükleme limiti içindir; beklenmeyen veri erişim hataları başarı/boş liste gibi gizlenmez.

Thymeleaf ve küçük JS, Razor'a yakın SSR ve tek uygulama/build sağlar. Ayrı SPA; istemci state/router/build ve dağıtım yükü getirecekti. Bedeli filtre değişiminde sayfa yüklenmesi ve yönetim işlemlerinin JavaScript istemesidir. JS kapalıysa okuma çalışır; yönetim düğmeleri devre dışıdır. Kullanıcı metni `th:text` / `textContent` ile gösterilir. Formlarda bekleme, alan/özet hatası, hata odağı ve silme onayı bulunur; ağ hatasında otomatik tekrar gönderim yapılmaz.

## 12. İnceleme bulgularını nasıl ele aldım?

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

Ayrıntı: [inceleme değerlendirmesi](docs/review-findings.md), [teknik nüanslar](docs/technical-walkthrough.md).

## 13. Test kanıtı ve neyi kanıtlamadığı

| Kanıt | Gerçek sonuç | Sınırı |
| --- | --- | --- |
| Linux x64 / Java 21 Maven verify | **110 geçti; 0 hata; 111 toplamdan 1 özel PG testi atlandı; JAR üretildi** | Normal iş kuralı testleri H2; PG testinin atlanması burada geçmesi anlamına gelmez |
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

[Başarılı Actions koşusu](https://github.com/aydog4nn/library-modernization/actions/runs/49149905087), test edilen kod commit'i: `e9296aa669fb3833c420db8a2d40dd036cd262c8`. Artifact'lar 7 gün saklanır; [kalıcı sonuç özeti](docs/runtime-comparison-evidence.md) ve [PostgreSQL kanıtı](docs/postgresql-concurrency.md) depodadır. README'nin sonraki dokümantasyon commit'i yeni uygulama testi gibi gösterilmez.

## 14. Çalıştırma ve testleri tekrarlama

Gerekenler: JDK 21+, Maven ve ayrı PostgreSQL geliştirme DB'si/kullanıcısı. Docker yerel Java çalıştırması için zorunlu değil. [DB hazırlığı](docs/local-postgresql.md).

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

C#/Java karşılaştırmasının bağımlılıkları ve tetikleme kapsamı [verification/README.md](verification/README.md), otomasyonu [runtime-comparison.yml](.github/workflows/runtime-comparison.yml) içindedir. Ubuntu x64 runner, .NET 8/Java 21 ve geçici SQL Server/PostgreSQL kullanılır. Workflow 20 dakika ile sınırlı, repo izni `contents: read`; test dalındaki ilgili push'lar veya workflow kullanılabilir olduğunda elle çalıştırma içindir. Bu karşılaştırma service container'ları üretim dağıtımı değildir. Sonradan eklenen yerel Java Docker/Compose demosu ayrı doğrulandı.

### Ekranlar ve API

| Kaynak | Ekran | API |
| --- | --- | --- |
| Kitap | `/books`, `/books/{id}`, `/books/new`, `/books/{id}/edit` | `GET/POST /api/books`, `GET/PUT/DELETE /api/books/{id}` |
| Yazar | `/authors`, `/authors/{id}`, `/authors/new`, `/authors/{id}/edit` | `GET/POST /api/authors`, `GET/PUT/DELETE /api/authors/{id}` |
| Kategori | `/categories`, `/categories/{id}`, `/categories/new`, `/categories/{id}/edit` | `GET/POST /api/categories`, `GET/PUT/DELETE /api/categories/{id}` |
| Görsel | Ekranların kullandığı medya URL'leri | `GET /api/books/{id}/cover`, `GET /api/authors/{id}/photo` |

Örnek istek ve bütün API ayrıntıları: [Java README](backend-java/README.md).

## 15. Bilinen sınırlar ve sonraki kararlar

- **Güvenlik:** Bu sürümde kullanıcı girişi, rol/yetki politikası yok. Loopback ağ erişimini sınırlar; aynı makineden erişebilen istemci yönetim API'sini çağırabilir. active/deleted filtresi authentication/authorization değildir. Dış erişim için kimlik/yetki, CSRF yaklaşımı, HTTPS ve kaynak limitleri ayrıca tasarlanmalı.
- **Kalıcılık:** Gerçek SQL Server verisi aktarılmadı; mevcut kayıt/identity koruma ve cutover/rollback planı bu teslimde yok. Görsel ve DB ortak atomik transaction değil; kalıcı dosya uzlaştırması yok.
- **Ölçek:** Yük testi, tüm güncelleme/silme yarışları ve büyük katalog ölçümleri yapılmadı. Yazar/kategori listesi ve filtre seçenekleri henüz sayfalı değil. Fonksiyonlu metin araması ve OFFSET maliyetleri izlenmeli.
- **Ürün modeli:** Çok yazarlı kitap, ödünç/iade, geri alma ekranı, kullanıcı yönetimi ve tam audit eklenmedi. Kaynakla ilgisiz özellikleri dönüşüm kapsamına karıştırmadım.
- **İşletim:** Yerel Docker imajı ve Compose demosu eklendi/test edildi. Üretim deployment'ı, yedekleme/geri yükleme, merkezi log/metric ve operasyonel izleme kapsam dışında.

Yeni teknoloji eklemeden önce ihtiyacı, alternatifini, mimarideki yerini, yokluğunda ne olacağını ve getireceği işletim/öğrenme maliyetini değerlendirmek gerekir. Bu uygulamada tek süreçli yapıyı korumak bu nedenle bilinçli seçimdir.

## 16. Dosya düzeni ve ayrıntılı okuma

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

- [Kaynak akış ve iş kuralı analizi](docs/csharp-flow-analysis.md)
- [Mimari rapor](docs/architecture-report.md) ve [17 teknik nüans](docs/technical-walkthrough.md)
- [Kararlar, alternatifler ve maliyetler](docs/migration-notes.md)
- [Geniş davranış matrisi](docs/behavior-comparison.md)
- [Kitap güncelleme/soft delete](docs/book-update-soft-delete.md), [yazar](docs/author-management.md), [kategori](docs/category-management.md)
- [Runtime karşılaştırma kanıtı](docs/runtime-comparison-evidence.md) ve [gerçek PostgreSQL yarışı](docs/postgresql-concurrency.md)
- [İnceleme bulguları](docs/review-findings.md) ve [terim rehberi](docs/terminology.md)
- [Medium yazısı taslağı](docs/medium-draft.md): yayımlanmamış, ayrıca gözden geçirilecek anlatım

Bu README güncel teslim özetidir. Tarihli ara çalışma notları önceki durumu anlatabilir; iddia edilen bir özelliğin kanıtı için ilgili kod, test ve çalışma bağlantısı birlikte okunmalıdır.

Docker inceleme notu: Mevcut verileri koruyarak parola değiştirme komutu ve aynı makinede birden fazla kopyayı ayrı proje/port ile çalıştırma örneği [Docker yönergesinde](docs/docker-run.md) açıklanmıştır.
