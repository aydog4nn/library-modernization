# Java backend

Kitap ekleme `POST /api/books`, listeleme/arama `GET /api/books`, detay `GET /api/books/{id}`, güncelleme `PUT /api/books/{id}` ve soft delete `DELETE /api/books/{id}` üzerinden sunulur. Java uygulaması PostgreSQL kullanır. Arayüz bağlantısı henüz tamamlanmadı.

## Dosya yapısı

Java kodu `src/main/java/com/aydog4nn/library` altında katmanlara ayrılır:

```text
controller/                 HTTP istekleri ve yanıtları
dto/book/                   Kitap istek ve yanıt modelleri
entity/                     JPA modelleri ve ilişkiler
repository/                 Kitap, yazar ve kategori veritabanı erişimi
service/
  BookCreateService         Servis sözleşmesi
  BookQueryService          Listeleme ve detay sözleşmesi
  BookUpdateService         Metin, ilişki ve kapak güncelleme sözleşmesi
  BookDeleteService         Soft delete sözleşmesi
  impl/
    BookCreateServiceImpl   İş akışı ve transaction yönetimi
    BookQueryServiceImpl    Sayfalı sorgular ve detay akışı
    BookUpdateServiceImpl   Transaction ve kapak değişimi
    BookDeleteServiceImpl   Aktiflik/silinme durumu değişimi
mapper/                     Entity → DTO dönüşümleri
validation/                 Form ve alanlar arası kurallar
storage/
  CoverStorage              Kapak doğrulama/saklama sözleşmesi
  FileSystemCoverStorage    Yerel dosya sistemi uygulaması
  ValidatedCover            Doğrulanmış kapak verisi
exception/                  Uygulama hataları ve HTTP hata yanıtları
```

Controller `BookCreateService` interface'ini ister. Spring, `@Service` ile kayıtlı `BookCreateServiceImpl` nesnesini verir. Servis de `CoverStorage` sözleşmesini kullanır; mevcut `@Component` uygulaması `FileSystemCoverStorage` sınıfıdır. İş kuralları ve transaction sınırı servis uygulamasında kalır. Repository'ler Spring Data interface'leridir; uygulamalarını Spring üretir.

Validator ve mapper gibi tek görevi olan yardımcı sınıflara ayrıca interface eklenmedi. Bu düzenleme paket ve bağımlılık sınırlarını belirler; bağımsız Maven modülleri veya tam bir hexagonal mimari değildir. Servis sözleşmesi şimdilik dosya girdisinde Spring'in `MultipartFile` türünü kullanır.

## Çalıştırma

Java 21 veya üzeri ve Maven gerekir. Uygulama PostgreSQL kullanır; H2 yalnızca otomatik testlerin bağımlılığıdır.

İlk deneme için PostgreSQL'de **ayrı, boş bir geliştirme veritabanı** hazırlayın. Flyway başlangıç migration'ı tablo oluşturur; kaynak C# uygulamasının SQL Server/EF migration geçmişini devralmaz ve veri aktarımı yapmaz. [Yerel ortam ve doğrulama notları](../docs/local-postgresql.md).

Şu ortam değişkenlerini çalıştırma ortamında tanımlayın:

| Değişken | İçerik |
| --- | --- |
| `DB_URL` | Yerel örnek: `jdbc:postgresql://127.0.0.1:5432/library_modernization` |
| `DB_USERNAME` | Geliştirme veritabanı kullanıcısı |
| `DB_PASSWORD` | Kullanıcının şifresi |
| `LIBRARY_UPLOAD_DIRECTORY` | İsteğe bağlı kapak klasörü; varsayılan `./uploads` |
| `LIBRARY_AUTHOR_PHOTO_DIRECTORY` | İsteğe bağlı yazar fotoğrafı klasörü; varsayılan kapak klasörünün altındaki `authors/` |

Şifreleri Git'e eklemeyin. Uygulama `backend-java` klasöründen başlatıldığında Git dışındaki `.env` dosyasını `spring.config.import` üzerinden okur. Dosya isteğe bağlıdır; değerler terminalden veya editörün ortam değişkenlerinden de sağlanabilir. Başka klasörden başlatmak göreli dosya yolunu değiştirir.

`backend-java` klasöründe:

```sh
mvn spring-boot:run
```

Uygulama 8085 portunda açılır. Flyway şemayı oluşturur; Hibernate yalnızca doğrular (`ddl-auto=validate`).

## Listeleme, arama ve detay

```text
GET /api/books
GET /api/books?searchTerm=Kemal&categoryId=1&authorId=2&publishYear=1955&page=1&pageSize=12
GET /api/books/42
```

Listeleme ve arama aynı endpoint'i kullanır. Sadece aktif ve silinmemiş kitaplar döner. Metin başlık, açıklama, yazar adı veya soyadında aranır; kategori, yazar ve yıl filtreleri buna AND ile eklenir. Baş/son boşlukları temizlenir; `%`, `_` ve `[` kullanıcı girdisinde wildcard değil, gerçek karakter kabul edilir. Büyük/küçük harf duyarsızdır; Türkçe `I/İ/ı/i` harfleri karşılaştırmadan önce `i`'ye katlanır, bu yüzden `ince` araması `İnce Memed`'i bulur ve sonuç veritabanının collation ayarına bağlı değildir. `ı` ile `i` ayrılmaz: `ılık` araması `ilik`'i de bulur.

Sayfa numarası 1'den başlar; varsayılan sayfa 1, boyut 12'dir. Boyut 1–100 arası olmalıdır. Kitaplar `id ASC` sırasıyla, sayfa sınırı veritabanı sorgusuna uygulanarak getirilir. Uygulama bütün eşleşmeleri belleğe alıp kesmez. Toplam sonuç sayısı için ayrıca count sorgusu gerekebilir; veritabanı eşleşmeleri bulmak için sayfa boyutundan fazla satır inceleyebilir. Aralık dışındaki pozitif sayfa boş liste döndürür, son sayfaya otomatik taşınmaz.

Yanıt `items`, `page`, `pageSize`, `totalElements` ve `totalPages` alanlarını içerir. Hatalı sayfa/kimlik parametreleri `400` döner. Repository'de `Specification` ile koşullar birleştirilir; `EntityGraph` yalnızca to-one yazar/kategori ilişkilerini aynı içerik sorgusunda yükleyerek ek ilişki sorgularını önler.

Detayda kitabın kimliği, aktifliği ve silinme durumu tek sorguda ilişkileriyle birlikte kontrol edilir. Uygun kayıt yoksa `404` döner; C#'taki HTML yönlendirmesinden farklı olarak bu bir JSON API kararıdır. Tam açıklama korunur. Aynı yazarın diğer aktif/silinmemiş kitapları `id ASC` sırasıyla en fazla dört kayıt olarak ayrı bir sorguda getirilir. Bu yardımcı sorguda veri erişim hatası olursa ana detay, boş `relatedBooks` listesiyle döner; hata loglanır. Ana kitap sorgusu hatası ise boş sonuç gibi gizlenmez.

Kaynak C#'a göre bilinçli farklar: filtresiz listede de sayfalama, belirli sıralama, 100 kayıt üst sınırı, boşluk temizliği ve geçersiz parametrelerde kontrollü `400` yanıtı. Arayüz henüz tamamlanmadı.

## Güncelleme ve soft delete

`PUT /api/books/{id}` JSON veya multipart kabul eder. Güncellemede `title`, `publishYear`, `authorId` ve `categoryId` zorunlu; `description` isteğe bağlıdır. Alanlar kısmi güncelleme olarak yorumlanmaz: eksik zorunlu alan `400`, eksik/null açıklama mevcut açıklamanın temizlenmesi demektir.

Multipart isteğinde `book` parçası `application/json`, isteğe bağlı `cover` parçası resim dosyasıdır. Kapak gönderilmezse mevcut dosya korunur. Başarılı güncelleme güncel kitap özetini `200` ile döndürür. Sistem alanları (`id`, `createDate`, `active`, `deleted`) istek DTO'sunda bulunmaz.

`DELETE /api/books/{id}` fiziksel silme yapmaz: `deleted=true`, `active=false` olarak kaydeder ve `204` döndürür. Kitap liste/detaydan gizlenir; yazar, kategori ve kapak korunur. Olmayan, pasif veya zaten silinmiş kitapta `404`; pozitif olmayan kimlikte `400` döner.

Kapak sırası, kaynakla farklar ve doğrulama sınırları: [güncelleme/soft delete notları](../docs/book-update-soft-delete.md).

## Kitap ekleme

Kapak olmadan `Content-Type: application/json` ile `/api/books` adresine:

```json
{
  "title": "İnce Memed",
  "publishYear": 1955,
  "newAuthorFirstName": "Yaşar",
  "newAuthorLastName": "Kemal",
  "newCategoryName": "Roman",
  "description": "İsteğe bağlı açıklama"
}
```

Mevcut kayıt seçilecekse yeni yazar alanları yerine `authorId`, yeni kategori adı yerine `categoryId` gönderilir. Aynı ilişki için iki seçenek birlikte kullanılamaz. Yeni adlar mevcut aktif kayıtlarla eşleşirse bu kayıtlar tekrar kullanılır.

Kapak için `multipart/form-data` kullanılır: `book` parçası yukarıdaki JSON'u `application/json` olarak, isteğe bağlı `cover` parçası resim dosyasını taşır. Dönen `coverImagePath` saklanan dosyanın adıdır; resim `GET /api/books/{id}/cover` üzerinden alınır.

## Yazar ve kategori yönetimi

| İşlem | Yazar | Kategori |
| --- | --- | --- |
| Liste/oluşturma | `GET/POST /api/authors` | `GET/POST /api/categories` |
| Detay/güncelleme/silme | `GET/PUT/DELETE /api/authors/{id}` | `GET/PUT/DELETE /api/categories/{id}` |

Kategori istek gövdesi `{"name":"Roman"}`. Yazar gövdesi `{"firstName":"Yaşar","lastName":"Kemal","biography":"..."}`. Yazar POST/PUT ayrıca multipart kabul eder: `author` parçası JSON, isteğe bağlı `photo` parçası resimdir. Fotoğraf doğrudan dosya yolu gönderilerek değiştirilemez.

Listeler kitap sayısını SQL'de hesaplayan özetlerdir; liste endpoint'leri henüz sayfalı değildir. Detaydaki `books` alanı sayfalıdır: `?page=1&pageSize=12`, en fazla 100. Görünür kitabı olan yazar/kategori silinemez (`409`); izin verilen silme soft delete'tir. Ayrıntılı kurallar ve kaynak farkları: [kategori](../docs/category-management.md), [yazar](../docs/author-management.md).

## Kapak ve fotoğraf okuma

```text
GET /api/books/{id}/cover
GET /api/authors/{id}/photo
```

Bu adresler JSON yerine `image/png`, `image/jpeg` veya `image/gif` yanıtı verir; `<img src="/api/books/42/cover">` gibi kullanılabilir. DTO'daki dosya adı yerine kimlikli URL kullanılır.

Yalnızca aktif/silinmemiş kaydın DB'deki dosyası okunur. Kayıt/resim yoksa `404`; pozitif olmayan kimlikte `400`. Klasör dışına çıkan adlar, mutlak yollar, son dosya bileşenindeki symlink'ler, boş ve 5 MiB'tan büyük dosyalar reddedilir. Okuma sınırlı byte dizisine yapılır; her istek en fazla 5 MiB resim verisi taşıdığı için eş zamanlı istek sayısı arttığında bellek maliyeti de artar. MIME türü yüklemede doğrulanan dosyanın uzantısından belirlenir.

Yanıt `nosniff` ve `Cache-Control: no-store` kullanır. Cache kapalı olduğu için her istekte görünürlük yeniden sorgulanır; bunun DB/disk maliyeti vardır. Daha önce indirilmiş dosyayı geri alma garantisi vermez. Kullanıcı/rol kontrolü henüz yoktur; kayıt görünürlüğü kontrolü yetkilendirme yerine geçmez.

Başarılı kayıt `201`, geçersiz alanlar `400`, tekrar kitap veya eş zamanlı işlem çakışması `409` döndürür. Alan hataları yanıtın `errors` bölümündedir. Dosya boyutu sınırı multipart katmanında aşılırsa `413` dönebilir.

## Uygulanan kurallar

- Başlık boş olamaz; yayın yılı 1800 ile içinde bulunulan yıl arasında olmalı.
- Yazar ve kategori seçilmeli veya yeni kayıt bilgileri eksiksiz verilmeli. Seçilen kayıtlar aktif ve silinmemiş olmalı.
- Başlık ve yeni adların baş/son boşlukları temizlenir. Silinmemiş aynı başlıklı kitap varsa istek reddedilir; karşılaştırma veritabanının metin kurallarına da bağlıdır.
- Açıklama ve kapak isteğe bağlıdır. Kapak JPG/JPEG/PNG/GIF olmalı, 5 MiB ve 20 megapiksel sınırlarını aşmamalı. İçerik okunur ve uzantıyla karşılaştırılır. Piksel sınırı, kaynak projeye göre yeni bir kısıttır.
- Alanlar ve dosya kayıt başlamadan doğrulanır. İlişki ve tekrar kontrolleri transaction içinde yapılır; kitap, yeni yazar ve yeni kategori birlikte kaydedilir veya geri alınır.
- Ekleme ve güncellemede `TransactionTemplate`, commit aşamasındaki hatayı da dosya temizliğinin görebilmesi için kullanılır. Kontrol ve yazma arasındaki yarışları ele almak için `SERIALIZABLE` seçildi. PostgreSQL çakışan işlemlerden birini geri alabilir; istemci yeniden denemek zorunda kalabilir. Gerçek PostgreSQL üzerinde eş zamanlılık testi henüz yapılmadı.
- Kayıt başarısız olduğunda o istekte yazılan kapak silinir. Dosya sistemi ve veritabanı ortak bir transaction değildir: ani süreç kapanması, belirsiz commit sonucu veya dosya silme hatası için mutlak atomiklik garantisi yoktur. Temizlik hatası loglanır; kalıcı dosya uzlaştırma mekanizması henüz yoktur.

## Kontroller

```sh
mvn test
```

Testler test profiliyle geçici H2 veritabanı ve geçici dosya klasörü kullanır. Geçersiz alanlar, ilişki seçimi, tekrar kitap, resim kontrolleri, başarılı HTTP istekleri, dosya yazma hatası, veritabanı hatası ve commit öncesi hata sonrası geri alma/temizleme doğrulanır.

Sorgu testleri filtre birleşimlerini, sayfa sınırlarını, sıralamayı, literal aramayı, pasif/silinmiş kayıt görünürlüğünü, detay/ilişkili kitapları ve HTTP hata yanıtlarını kapsar. Hibernate istatistikleriyle 25 eşleşmeden yalnızca istenen beş Book nesnesinin yüklendiği ve içerik + count için iki SQL ifadesi çalıştığı doğrulanır. Detay ve dört ilişkili kitap için de iki ifade ve toplam beş Book yüklemesi kontrol edilir. Bunlar H2 test sonuçlarıdır; SQL Server performans ölçümü değildir.

Yazar/kategori, fotoğraf ve resim okuma testleriyle H2 + geçici dosya ortamında toplam 96 test geçti (2026-12-12). Mockito agent'ı test JVM'ine başlangıçta yüklenir; `pom.xml` içindeki dependency/surefire ayarları JAR yolunu çözerek bunu sağlar. Kullanıcı özel bir `-DargLine` veya bilgisayara özel JAR yolu vermek zorunda değildir. Bu ayar yalnızca test çalıştırmasına aittir; uygulama paketine test agent'ı eklenmez.

Test ve paketlemeyi birlikte çalıştırmak için `backend-java` içinde `mvn clean verify` kullanılır. İlk çalıştırma Maven bağımlılıkları için ağ erişimi gerektirebilir.

## Kodu okuma sırası

Tek bir istek seçerek ilerleyin; bütün dosyaları aynı anda okumak gerekmez:

1. `POST /api/authors`: [AuthorController](src/main/java/com/aydog4nn/library/controller/AuthorController.java), sonra [AuthorServiceImpl](src/main/java/com/aydog4nn/library/service/impl/AuthorServiceImpl.java). İstek, alan doğrulama ve aynı yazarı yeniden kullanma akışını takip edin.
2. Fotoğraflı `PUT`: Aynı serviste yeni dosya, DB commit ve eski dosya temizliği sırasına bakın. [AuthorPhotoStorage](src/main/java/com/aydog4nn/library/storage/AuthorPhotoStorage.java) ortak resim saklamayı kullanır.
3. `GET /api/authors/{id}/photo`: [MediaController](src/main/java/com/aydog4nn/library/controller/MediaController.java) → [MediaQueryServiceImpl](src/main/java/com/aydog4nn/library/service/impl/MediaQueryServiceImpl.java) → [FileSystemCoverStorage](src/main/java/com/aydog4nn/library/storage/FileSystemCoverStorage.java). Kayıt görünürlüğü ve güvenli dosya okuma farklı katmanlardadır.
4. Son olarak ilgili [entegrasyon testlerine](src/test/java/com/aydog4nn/library/integration) bakın; beklenen davranış ve hata sınırları test isimlerinde yer alır.

Gerçek PostgreSQL'de migration/şema doğrulaması, kitap/yazar/kategori yönetimi ve fotoğraf değiştirme ayrıca elle kontrol edildi. Son temiz `mvn clean verify` çalıştırmasında 96 test ve JAR paketleme birlikte geçti; oluşan JAR PostgreSQL'e bağlanarak kapak/fotoğraf byte içeriğini, başlıkları, değişim sonrası yeni resmi ve soft delete sonrası `404` davranışını doğruladı. Test bilgileri ve fotoğraflar JAR'a gömülmedi. Önceki repo `target` klasöründeki takılmanın kesin nedeni belirlenmedi; temiz geçici kaynak kopyasında paketleme doğrulandı. PostgreSQL'e özgü otomatik test ortamı, eş zamanlı istekler, C# ile tam davranış karşılaştırması ve mevcut verilerin aktarılması bekliyor.
