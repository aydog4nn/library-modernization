# ASP.NET Core'dan Spring Boot'a dönüşüm raporu

13 Aralık 2026 · Library Modernization · Yerel değerlendirme sürümü

Güncel birleşik teslim raporu: [ana README](../README.md). Bu dosya mimari açıklamanın ayrıntılı karşılığıdır.

## Amaç ve kapsam

Bu çalışmada, [snurdal/LibraryManagement](https://github.com/snurdal/LibraryManagement) projesinin
kitap, yazar ve kategori akışlarını inceleyip Java ekosisteminde yeniden uyguladım. Kaynak C# kodunu ve
lisansını korudum. Hedefim yalnızca sözdizimi çevirmek değil; gözlemlenebilir iş davranışını, veri modelini
ve hata sınırlarını anlayarak taşımaktı.

Sonuç tek süreçte çalışan **katmanlı bir monolit**. Bu ölçek için ayrı servisler, mesaj aracısı ve dağıtık
transaction eklemek temel kütüphane akışına değer katmayacaktı. Katmanlar bağımlılıkları düzenler;
kendi başlarına bağımsız dağıtım veya yatay ölçekleme sağlamazlar.

## Kaynak mimari

```mermaid
flowchart LR
    B[Tarayıcı] --> C[ASP.NET Core MVC Controller]
    C --> S[Business Service]
    S --> U[UnitOfWork / Repository]
    U --> EF[EF Core / DbContext]
    EF --> DB[(SQL Server)]
    S --> M[DTO / AutoMapper]
    M --> C
    C --> V[Razor View]
    V --> B
```

Kaynak `UI.Web` sunum katmanını, `Business` servisleri, `Core` model/sözleşmeleri ve `Data`
kalıcılık katmanını içeriyor. `IUnitOfWork` birden çok repository işleminin kaydını bir araya getiriyor.
Controller'lar formu alıyor, servisleri çağırıyor ve Razor ekranına model veriyor.
Dosya yüklemesinin bir kısmı controller içinde yürütülüyor.

Bu yapı önce koddan incelendi, ardından kaynak C# uygulaması değiştirilmeden Linux x64 CI ortamında
.NET 8 + SQL Server 2022 ile çalıştırıldı. Ortak 13 senaryo grubunun sonucu
[runtime kanıtında](runtime-comparison-evidence.md); bu, bütün kaynak davranışlarının test edildiği anlamına gelmez.

## Hedef mimari

```mermaid
flowchart TD
    B[Tarayıcı] -->|GET| P[LibraryPageController / LibraryFormController]
    P --> Q[Sorgu servisleri]
    Q --> R[Spring Data JPA Repository / Specification]
    R --> DB[(PostgreSQL)]
    Q --> D[Yanıt DTO]
    D --> T[Thymeleaf şablonu]
    T -->|HTML| B
    B -->|Form submit: fetch| A[REST Controller]
    A --> W[Create / Update / Delete Service Impl]
    W --> V[Validator]
    W --> R
    W --> F[CoverStorage / AuthorPhotoStorage]
    F --> FS[(Yerel dosya sistemi)]
    W -->|JSON / ProblemDetail| B
```

Okuma ekranı kendi uygulamasına HTTP isteği göndermez: page controller mevcut sorgu servisini çağırır.
Yazma formu küçük bir JavaScript katmanından mevcut API'ye gider. Böylece HTML formuna özel ikinci
bir iş kuralı uygulaması oluşmaz. API, Postman veya başka istemciler tarafından da kullanılabilir.

Thymeleaf ile Razor'ın sunucuda HTML üretme yaklaşımını korudum. React gibi ayrı bir SPA eklemek;
ikinci build süreci, istemci yönlendirme, durum yönetimi ve dağıtım kararı gerektirecekti.
Buna karşılık mevcut ekranlar filtre değişiminde yeniden yükleniyor ve yönetim işlemleri JavaScript istiyor.

## Bir kitap eklenirken ne olur?

1. Kullanıcı başlık, yıl ve ilişkileri girer. Mevcut yazar/kategori ile yeni ilişki girişi birbirini dışlar.
2. Tarayıcı JSON'u `book` adlı multipart bölümüne, varsa dosyayı `cover` bölümüne koyar.
3. `BookController` HTTP girdisini `BookCreateService` sözleşmesine iletir.
4. Validator zorunlu alanları, yılı ve seçim kurallarını kontrol eder. Dosya uzantısı, gerçek içeriği,
   boyutu ve piksel sayısı doğrulanır.
5. Servis mevcut ilişkilerin görünürlüğünü ve tekrar başlığı denetler. Yeni ilişkiler gerekiyorsa aynı
   veritabanı transaction'ında oluşturulur; kitap kaydı yapılır.
6. Başarıda DTO döner ve tarayıcı detay ekranını açar. Hata varsa HTTP durum kodu ve alan hataları gösterilir.
   Bekleme sırasında kaydetme düğmesi kapanır; bağlantı hatasında otomatik tekrar gönderilmez.

İstemci doğrulaması kullanıcı deneyimi içindir. Asıl doğrulama servis tarafında yapılır;
tarayıcı kontrolünün aşılması iş kuralını aşmamalıdır.

## Veri modeli ve yaşam döngüsü

```mermaid
erDiagram
    AUTHORS ||--o{ BOOKS : writes
    CATEGORIES ||--o{ BOOKS : classifies
    AUTHORS {
        int id PK
        string first_name
        string last_name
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
        boolean active
        boolean deleted
    }
```

Kitabın bir yazarı ve bir kategorisi var. Çok yazarlı kitap modeli eklenmedi. Java'da `Book.author`
nesne ilişkisi `author_id` foreign key'ine karşılık geliyor; ikinci bir yazılabilir `authorId` alanı tutulmuyor.
İstek DTO'sunda kimlik taşınması ise normal: istek ilişkisini servis bulup entity'ye bağlar.

Uygulama silmede satırı kaldırmıyor: `active=false`, `deleted=true` yapıyor. Liste, detay ve medya
uçlarında görünürlük kontrol ediliyor. Görünür kitabı bulunan yazar/kategori kaldırılamıyor.
Veritabanındaki `ON DELETE CASCADE`, kaynak fiziksel silme davranışını koruyor; uygulamanın soft delete
akışı bunu tetiklemez. Doğrudan SQL ile fiziksel silme farklı bir operasyondur.

Soft delete'in maliyeti var: veri ve dosyalar büyür, bütün sorgularda görünürlük disiplini gerekir,
geri alma/kalıcı temizleme araçları ayrıca tasarlanır. Bu sürümde geri alma ekranı yok.

## Kalıcılık ve transaction kararları

PostgreSQL, mevcut ARM Mac geliştirme ortamında çalışan yerel sunucuyu kullanmak için seçildi.
Kaynak SQL Server'ın birebir yerine geçtiği varsayılmadı. Identity, metin türleri, foreign key'ler,
indeksler ve Türkçe harf araması hedefte yeniden ele alındı. Gerekçe [ADR-001](adr/001-postgresql-development-database.md).

Flyway şemayı sürümlü SQL ile kuruyor; Hibernate `validate` ile entity/şema uyumunu kontrol ediyor.
JPA bir specification'dan sorgu üretse de veritabanı farklarını tamamen ortadan kaldırmaz.

Ekleme/güncellemede `TransactionTemplate` commit hatasını da yakalayıp yeni dosya temizliğini yapabilmek
için kullanılıyor. Eski görsel ancak DB commit'inden sonra siliniyor. Dosya sistemi DB transaction'ının
bir parçası değil: ani süreç kapanmasında yetim dosya veya belirsiz sonuç mümkün. Kalıcı uzlaştırma işi yok.

`SERIALIZABLE`, kontrol ve yazma arasındaki yarışları ele almak için seçildi. Bedeli eş zamanlı isteklerde
çakışma/geri alma ve yeniden deneme ihtiyacı. Gerçek PostgreSQL üzerinde beş çakışan kitap ekleme
çifti ve ardından beş tekrar isteği geçti; fiziksel kayıtlar ve dosyalar kontrol edildi.
Bu sonuç diğer yazma yarışları veya yük kapasitesi için üretim garantisi değildir.

## Sorgu ve performans

Kaynak aramada eşleşmeler alındıktan sonra bellekte `Skip/Take` uygulanıyordu. Hedefte `PageRequest`
veritabanı sayfalaması ve sabit kimlik sıralaması kullanıyor; dış API sayfası 1'den, Spring indeksi 0'dan başlıyor.
En fazla 100 kayıt sınırı yeni bir Java kararı. Sayfalama, büyük `LIKE` aramalarını tek başına ucuzlatmaz;
ileri aşamada indeks, arama motoru veya keyset pagination ihtiyacı ölçülmeli.

DTO ve EntityGraph ile ihtiyaç duyulan ilişkiler kontrollü yükleniyor. Yazar/kategori listeleri SQL'de kitap
sayısını hesaplayan özetler; her yazarın bütün kitapları belleğe çekilmiyor. Bu listelerin kendisi henüz
sayfalı değil, büyük kataloglarda aramalı seçenek ve sayfalama gerekli.

Medya içerik ETag'i ve `no-cache, private` ile sunuluyor. Görünürlük ve dosya her istekte kontrol ediliyor;
ETag eşleşirse 304 dönerek gövde aktarımı azaltılıyor. DB/disk okuması ve hash hesabı sürüyor.
Önceden indirilmiş bir resmi geri alma garantisi sağlamaz.

## Kanıt, sınırlar ve teslim

Güncel Linux x64 JAR paketlemesinde 110 test geçti (111 toplam / 1 özel PostgreSQL testi ayrı çalıştırılıyor). Testlerin veritabanı H2; PostgreSQL'in tüm davranışlarını taklit
etmez. Çalışan JAR üzerinde yerel PostgreSQL ile 10 akış grubunu kontrol eden komut da geçti.
Tarayıcıda CRUD, yükleme, hata, silme engeli ve mobil/masaüstü düzeni ayrıca incelendi.
Ayrıntı: [davranış matrisi](behavior-comparison.md).

Kullanıcı girişi/rol denetimi eklenmedi. API'ye erişebilen kişi yazma işlemi yapabilir; görünürlük denetimi
yetkilendirme değildir. Bu nedenle teslim yerel değerlendirme kapsamındadır. Dış kullanıma açmadan önce
kimlik/yetki, CSRF yaklaşımı, HTTPS, yedekleme, izleme ve dağıtım yapılandırması ayrıca ele alınmalı.

Kaynak veriler aktarılmadı. İki çalışan uygulama, SQL Server ve PostgreSQL üzerinde 13 ortak senaryo
grubuyla karşılaştırıldı ve geçti: [kanıt](runtime-comparison-evidence.md). Gerçek PostgreSQL kitap ekleme
yarışı da beş çiftle ayrıca kontrol edildi. Bunlar tüm olası girdiler için eşdeğerlik veya üretime hazırlık garantisi değildir.


## Kod seviyesinde anlatım ve inceleme

Bu raporun tamamlayıcısı [teknik nüanslar](technical-walkthrough.md): `int`/`Integer`, ilişki sahipliği,
DTO, dirty checking, transaction sınırı, Unicode, saat dilimi ve koşullu HTTP cache'i örneklerle açıklanır.
[Graphify yorumlarının değerlendirmesi](review-findings.md) gerçek düzeltmeleri, korunan tercihleri ve açık güvenlik sınırını ayırır.
Yeni dosya DB transaction'ı açılmadan hazırlanır; iş kuralları transaction içinde tekrar kontrol edilir.
Bu ek ön okuma maliyetini dosya I/O'su boyunca bağlantı tutmamak için kabul ettik.
