# C# uygulamasının akışları ve iş kuralları

Güncel birleşik teslim: [süreç ve teknik rapor](teslim-raporu.md) / [PDF](teslim-raporu.pdf). Aşağıdaki tarihli test sayıları ve geliştirme notları ara aşamalara aittir; son kanıt 110 Java testi, 13 runtime grubu ve ayrı PostgreSQL kitap ekleme yarışıdır.

İlgili iş: [#3](https://github.com/aydog4nn/library-modernization/issues/3).

Bu belge, Java dönüşümünde hangi davranışların korunacağını ve hangilerinin ayrıca kararlaştırılacağını takip etmek için hazırlandı. Kaynak inceleme noktası: `be1684a`. C# uygulaması bu incelemede çalıştırılmadı; aşağıdaki bulgular kod okumasına dayanıyor. Mevcut Mac ortamında `dotnet` komutu bulunamadı.

**Güncel durum:** İlk analiz statik kod incelemesiydi. Daha sonra kaynak C# + SQL Server ve Java + PostgreSQL çalıştırılarak 13 ortak senaryo grubu karşılaştırıldı ve geçti. Analiz ile runtime kanıtı ayrı adımlardır: [sonuçlar](runtime-comparison-evidence.md).

## 1. Yapı ve veri ilişkileri

```mermaid
flowchart TD
    B[Tarayıcı] --> C[UI.Web / Controllers]
    C --> S[Business / Services]
    S --> U[UnitOfWork ve Repository]
    U --> E[LibraryDbContext / EF Core]
    E --> DB[(SQL Server)]
    S --> M[AutoMapper / DTO]
    M --> C
    C --> V[Razor View / HTML]
    V --> B
```

Kitap bir yazara ve bir kategoriye bağlı. Bir yazarın veya kategorinin birden fazla kitabı olabilir. Bu model çok yazarlı kitabı temsil etmiyor.

Ortak alanlar `Id`, `CreateDate`, `Active` ve `Deleted`. Yeni nesnelerde aktiflik `true`, silinme durumu `false`. Migration'larda kimlikler SQL Server identity; metin sütunları `nvarchar(max)`. Alanların form doğrulama sınırları ayrıca aşağıda belirtiliyor.

Kaynaklar: [entity'ler](../Core/Concretes/Entities), [DbContext](../Data/Contexts/LibraryDbContext.cs), [ilk migration](../Data/Migrations/20250716204427_init.cs), [yazar ek alanları](../Data/Migrations/20250720103452_AddAuthorBioAndPhoto.cs).

## 2. Listeleme ve arama

| İşlem | Koddan görülen davranış | Sınırlama / karar |
| --- | --- | --- |
| Ana sayfa `GET Index` | Metin, kategori, yazar ve yıl yoksa `GetAllAsync`; varsa `SearchAsync` | Yalnızca Page/PageSize göndermek arama yolunu seçtirmiyor |
| Filtresiz liste | Yalnızca `Active && !Deleted`; yazar ve kategori de yüklenir | Sayfalama ve açık sıralama yok |
| `POST Search` | Filtreler boş olsa da doğrudan `SearchAsync` çağrılır | Filtresiz GET ve filtresiz POST aynı sayıda kitap döndürmeyebilir |
| Metin araması | Başlık, açıklama, yazar adı veya soyadında eşleşme | Metin küçültülür; baş/son boşlukları temizlenmez. Gerçek harf eşleşmesi SQL Server collation ayarına da bağlı |
| Diğer filtreler | Kategori, yazar ve yayın yılı tam eşleşir; filtreler AND ile birleşir | Yıl aralığı değil, tek yıl |
| Sayfalama | Varsayılan Page=1, PageSize=12; önce tüm eşleşmeler alınır, sonra bellekte Skip/Take uygulanır | Sayfa sınırları doğrulanmıyor; sıralama yok. Java'da veritabanında sayfalama ve sabit sıralama uygulandı |
| Liste DTO'su | Yazarın tam adı ve kategori adı eklenir; açıklama 500 karakteri aşarsa kısaltılır | Asıl açıklama değişmez. Yazar/kategori liste ekranlarında ayrı dönüşüm kodları bulunduğundan bütün ekranlar için aynı kısaltma kuralı varsayılmamalı |
| Hata | Service başarısız sonuç verir; Controller boş liste ve hata mesajıyla aynı View'ı döndürür | Başarılı boş sonuç ile sorgu hatası farklı durumlardır |

Ana sayfa formunda kategori/yazar değişince otomatik POST yapılır; düğme de formu gönderir. Her tuşta arama gönderen bir kod bulunmadı. `SearchTerm` backend'de destekleniyor fakat bu View'da metin giriş alanı yok. `clearSearch()` bulunmayan `searchTerm` elemanına erişiyor; fonksiyon çağrılırsa tarayıcıda hata oluşma ihtimali çalışma sırasında doğrulanmalı.

Kaynaklar: [HomeController](../UI.Web/Controllers/HomeController.cs), [Home View](../UI.Web/Views/Home/Index.cshtml), [BookService](../Business/Services/BookService.cs), [arama DTO'su](../Core/Concretes/DTOs/Search/BookSearchDTO.cs), [genel repository](../Utilities/Generics/Repository.cs), [mapper](../Core/Concretes/Maps/MappingProfile.cs).

## 3. Kitap detayı

1. `BooksController.Details(id)`, `GetByIdAsync(id)` çağırır.
2. İlk sorgu `Id == id && Active && !Deleted` koşulunu kontrol eder.
3. Kayıt yoksa Controller hata mesajıyla ana sayfaya yönlendirir; doğrudan API 404 yanıtı üretmez.
4. Kitap varsa yazar ve kategori için ikinci sorgu yapılır. İkinci sorgu yalnızca kimlikle filtreler.
5. Aynı yazarın aktif, silinmemiş kitapları ayrıca sorgulanır. Açık kitap bellekte dışlanır, en fazla dört kitap seçilir. Açık sıralama yoktur.
6. İlişkili kitap sorgusu başarısızsa boş öneri listesiyle ana detay sayfası gösterilmeye devam edilir.

Java için plan: durum filtresiyle ilişkileri tek sorguda yüklemek; ilişkili kitapları belirli sırayla, mevcut kitabı dışlayıp veritabanında dört kayıtla sınırlamak. İki sorgu arasındaki check-then-use boşluğunu kaldırmak, sorgudan sonraki tüm değişiklikleri engellemek anlamına gelmez.

Kaynaklar: [BooksController](../UI.Web/Controllers/BooksController.cs), [BookService](../Business/Services/BookService.cs).

## 4. Kitap ekleme

```mermaid
flowchart TD
    A[Form açılır] --> B[Aktif yazar ve kategori seçenekleri yüklenir]
    B --> C[Form POST edilir]
    C --> D[Gerekirse kategori ve yazar ayrı ayrı kaydedilir]
    D --> E[Kimlik kontrolleri ve kapak yükleme]
    E --> F[Service: yazar, kategori ve tekrar kitap kontrolü]
    F --> G[Kitap kaydı]
    G --> H[Detay sayfasına yönlendirme]
```

- Formun açılması kayıt oluşturmaz. Seçenek yükleme hataları Controller'da ayrıca kullanıcıya bildirilmez; listeler boş kalabilir.
- Kullanıcı mevcut yazar/kategori seçebilir veya yeni bilgileri girebilir. Controller, yeni kayıt bilgisi varsa kimliği yeni sonuca göre değiştirir.
- `CategoryId` ve `AuthorId` DTO'da nullable. Controller'daki `<= 0` karşılaştırması null değerini açıkça yakalamaz; Service sorgusunda eşleşmeyen kimlik hata sonucu verir.
- Service seçilen yazar ve kategorinin varlığını kontrol eder; bu sorgularda aktiflik/silinme filtresi yoktur.
- Silinmemiş aynı başlıklı kitap varsa ekleme reddedilir. Kontrol küçük harfe çevirerek yapılır; trim yoktur ve pasif fakat silinmemiş kitap da tekrarı engeller.
- Kitap oluşturma DTO'sunda açık Required/Range anotasyonları yoktur; Create POST içinde `ModelState.IsValid` kontrolü de yoktur. Nullable reference type/model binding davranışı ile açık sunucu doğrulaması birbirine karıştırılmamalı.
- Form yayın yılı için 1800–mevcut yıl aralığı gösterir. Service bu aralığı ayrıca doğrulamaz.
- Kapak isteğe bağlıdır. Yükleme yardımcısı JPG/JPEG/PNG/GIF uzantısı ve 5 MiB sınırı uygular; resim içeriğini decode ederek doğrulamaz.
- Yeni yazar/kategori ve dosya, kitap kaydından önce oluşabilir. Kitap başarısız olduğunda hepsini kapsayan rollback/temizleme akışı yoktur.

Kaynaklar: [BooksController](../UI.Web/Controllers/BooksController.cs), [BookService](../Business/Services/BookService.cs), [BookCreateDTO](../Core/Concretes/DTOs/Book/BookCreateDTO.cs), [form](../UI.Web/Views/Books/Create.cshtml), [FileUploadService](../UI.Web/Helpers/FileUploadService.cs).

## 5. Kitap düzenleme ve silme

| İşlem | Mevcut davranış | Dönüşümde dikkat edilecek nokta |
| --- | --- | --- |
| Düzenleme formu | Yalnızca aktif ve silinmemiş kitap açılır | POST Service sorgusu yalnızca silinmemiş olmayı arar; tutarsızlık var |
| Alanlar | Başlık, yıl, açıklama, yazar/kategori ve kapak yolu DTO'da bulunur | `ShortContent` alanı DTO'da var, Book entity'sinde karşılığı yok; yeni özellik kabul edilmemeli |
| Doğrulama | Edit POST `ModelState.IsValid` kontrol eder | Service'te yıl aralığı ve seçilen yazar/kategorinin uygunluğu için açık kontrol yok |
| Tekrar başlık | Aynı başlıklı başka silinmemiş kitap varsa reddedilir | Kitabın kendi kimliği dışlanır; trim yapılmaz |
| Kapak değiştirme | Yeni dosya yüklenir, eski yol istemciden alınarak silinir, ardından kitap güncellenir | DB kaydı başarısızsa eski kapak kaybolabilir/yeni dosya kalabilir. Eski dosya yolu DB'den okunmalı ve silme commit sonrasına bırakılmalı |
| Kitap silme | `Deleted=true`, `Active=false` | Soft delete; fiziksel satır ve ilişkiler korunur. Kapak silinmez |
| Tekrar silme | Silinmiş kayıt bulunmaz | Başarısız sonuç mesajı döner; işlem idempotent başarı olarak tasarlanmamış |

Dosya silme yardımcısında istemciden gelen yolun webroot içinde kaldığını doğrulayan açık kontrol bulunmuyor. Bu bir kod incelemesi bulgusudur; gerçek istismar/çalışma davranışı test edilmedi.

Kaynaklar: [BookEditDTO](../Core/Concretes/DTOs/Book/BookEditDTO.cs), [BooksController](../UI.Web/Controllers/BooksController.cs), [BookService](../Business/Services/BookService.cs), [FileUploadService](../UI.Web/Helpers/FileUploadService.cs).

## 6. Yazar ve kategori

- Liste ve detaylarda aktif/silinmemiş kayıtlar kullanılır. Bağlı kitap listeleri de ilgili metotlarda filtrelenir.
- Aynı ad-soyadda aktif ve silinmemiş yazar oluşturulmak istenirse mevcut kayıt başarılı sonuçla kullanılır.
- Kategori oluşturmanın iki yolu farklıdır: `CreateAsync(CategoryCreateDTO)` tekrarı reddeder; kitap formunun kullandığı `CreateAsync(string)` mevcut aktif kategoriyi başarılı sonuçla kullanır.
- Ayrı kategori oluşturma/düzenleme DTO'sunda ad zorunlu ve en fazla 100 karakterdir. Kitap formunun string yolu bu DTO doğrulamasını kullanmaz.
- Yazar düzenleme DTO'sunda ad/soyad zorunlu ve en fazla 50'şer karakter; biyografi en fazla 1000 karakterdir. Kitap formundan oluşturma yolu aynı DTO'yu kullanmaz.
- Yazar güncellemede tekrar ad-soyad kontrolü yoktur. Kategori güncellemede kendi kimliği dışlanarak tekrar ad kontrolü vardır.
- Yazar/kategori silinebilmek için aktif ve silinmemiş olmalı. Bağlı en az bir aktif, silinmemiş kitap varsa silme reddedilir. Yalnızca pasif/silinmiş kitap bağlantısı bu kontrolü engellemez.
- İzin verilen silme işlemi soft delete'tir. Migration'daki fiziksel foreign key `ON DELETE CASCADE` davranışı ile bu iş kuralı farklı katmanlardır.
- Yazar fotoğrafı güncellemesinde de eski dosya, veritabanı güncellemesinden önce silinir.

Kaynaklar: [AuthorService](../Business/Services/AuthorService.cs), [CategoryService](../Business/Services/CategoryService.cs), [AuthorsController](../UI.Web/Controllers/AuthorsController.cs), [CategoriesController](../UI.Web/Controllers/CategoriesController.cs), [yazar DTO](../Core/Concretes/DTOs/Author/AuthorEditDTO.cs), [kategori DTO'ları](../Core/Concretes/DTOs/Category).

## 7. Erişim ve ortak hata yönetimi

- İncelenen C# kodunda giriş akışı, authentication yapılandırması, rol kontrolü veya `[Authorize]` bulunmadı. `UseAuthorization()` bulunması tek başına kullanıcı/rol kısıtlaması tanımlamaz. Uygulama dışındaki reverse proxy/ağ kuralları bu analizde doğrulanmadı.
- Bazı formlar antiforgery token içeriyor. Controller'larda veya global yapılandırmada `ValidateAntiForgeryToken` / `AutoValidateAntiforgeryToken` bulunmadı. Token üretimi ile doğrulanması ayrı konular; gerçek POST davranışı çalıştırılarak test edilmeli.
- `UnitOfWork.CommitAsync()` SaveChanges hatasını yakalayıp context'i dispose ediyor; hatayı yeniden fırlatmıyor. Çağıran servis bazı işlemlerde başarısız kaydı başarı olarak değerlendirebilir. Kitap eklemede sonraki sorgu ayrıca hata üretebilir; bütün işlemler için aynı sonuç varsayılmamalı.
- Birçok Service hata mesajına exception metni ekliyor. Java'da kullanıcıya kontrollü mesaj, ayrıntıyı sunucu loguna yazma yaklaşımı uygulandı.

Kaynaklar: [Program.cs](../UI.Web/Program.cs), [Controller'lar](../UI.Web/Controllers), [UnitOfWork](../Data/UnitOfWork.cs).

## 8. Java tarafındaki kararların durumu

| Karar | Durum |
| --- | --- |
| Entity ilişkileri ve soft delete alanlarını korumak | Üç kayıt türünde soft delete API ve arayüzü uygulandı |
| Eklemede tüm alanları/dosyayı önce doğrulamak; kitap ve yeni ilişkileri tek transaction'da kaydetmek | Kodlandı; H2 testleri geçti |
| Kayıt veya commit öncesi hata sonrasında yeni kapağı temizlemek | H2/dosya testleri geçti; ani kapanma ve belirsiz commit için mutlak atomiklik yok |
| Başlık ve yeni adların baş/son boşluklarını temizlemek; seçilen ilişkilerin aktifliğini kontrol etmek | Ekleme akışında bilinçli davranış değişikliği olarak kodlandı |
| Kapakta gerçek içerik kontrolü ve 20 megapiksel sınırı | Ekleme akışında kodlandı; piksel sınırı kaynakta olmayan yeni kısıt |
| Hedef Java veritabanı ve migration | PostgreSQL + Flyway kullanılıyor; gerekçe ADR-001. SQL Server eski kaynak olarak korunuyor |
| Veritabanında sayfalama, belirli sıralama ve PageSize üst sınırı | Uygulandı ve test edildi. 100 üst sınırı bilinçli Java farkı |
| Detayı ilişkileriyle tek sorguda, ilişkili kitapları sorguda sınırlayarak getirmek | EntityGraph ve en fazla 4 ilişkili kitap sorgusu uygulandı |
| Düzenleme ve kapak değişiminde tutarlı doğrulama/temizlik | Uygulandı; commit sonrası eski dosya, hata durumunda yeni dosya temizliği test edildi |
| Yazar/kategori sınırları | Ayrı yazar formunda 50/50/1000, kategori formunda 100; kitap içinden yeni ilişki oluşturmada kaynak farkı korunuyor. Ayrıntı davranış matrisinde |
| Kullanıcı/rol eklemek | Mevcut C# özelliği değil; ayrı kapsam kararı gerekir |

Java uygulaması için [çalıştırma ve test notları](../backend-java/README.md). İlgili takip işleri: #1, #4, #5, #6, #7, #8, #9, #10.

## 9. Çalıştırarak doğrulanacaklar

Aşağıdaki liste **kaynak C# uygulamasını çalıştırarak karşılaştırma** içindir. Java otomatik testleri bu listenin tamamlandığı anlamına gelmez. Güncel Java kanıtları davranış matrisinde ayrı verilir.

- [ ] C# için .NET 8 ortamını ve ayrı SQL Server geliştirme veritabanını hazırlamak; uygulamayı derleyip başlatmak.
- [ ] Aktif/pasif/silinmiş kitaplarla filtresiz GET ve boş filtreli POST sonuçlarını karşılaştırmak.
- [ ] Metin, kategori, yazar, yıl ve Page/PageSize sınırlarını doğrudan isteklerle denemek; Türkçe harfleri mevcut collation ile kontrol etmek.
- [ ] Kitap detayını mevcut, pasif, silinmiş ve olmayan kimliklerle denemek; ilişkili kitap hatası/sınırını doğrulamak.
- [ ] Eklemede eksik alan, eksik/geçersiz kimlik, tekrar başlık, tekrar yazar/kategori ve yeni kayıt yollarını denemek.
- [ ] Kategori 100, yazar ad/soyad 50 ve biyografi 1000 karakter sınırlarını ilgili giriş noktalarında karşılaştırmak.
- [ ] Dosya boyutu/uzantısı, yükleme hatası ve DB kayıt hatasında kalan kayıt/dosyaları incelemek.
- [ ] Düzenleme, kapak değişimi, soft delete ve tekrar silme davranışlarını doğrulamak.
- [ ] Yazar/kategoriyi aktif, pasif ve silinmiş kitap bağlantılarıyla silmeyi denemek.
- [ ] Kimlik doğrulaması olmadan erişimi ve antiforgery doğrulamasını yerel test ortamında kontrol etmek.
- [ ] Gerçek sonuçları bu belgeye eklemek; bilinçli Java farklarını ayrı tutmak ve #3 kapanışını buna göre değerlendirmek.
