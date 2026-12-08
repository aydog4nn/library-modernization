# Java backend

Kitap ekleme akışı `POST /api/books` üzerinden çalışır. Listeleme, detay ve arayüz bağlantısı henüz tamamlanmadı.

## Dosya yapısı

Java kodu `src/main/java/com/aydog4nn/library` altında katmanlara ayrılır:

```text
controller/                 HTTP istekleri ve yanıtları
dto/book/                   Kitap istek ve yanıt modelleri
entity/                     JPA modelleri ve ilişkiler
repository/                 Kitap, yazar ve kategori veritabanı erişimi
service/
  BookCreateService         Servis sözleşmesi
  impl/
    BookCreateServiceImpl   İş akışı ve transaction yönetimi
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

Java 21 veya üzeri ve Maven gerekir. Uygulama SQL Server kullanır; H2 yalnızca otomatik testlerin bağımlılığıdır.

İlk deneme için SQL Server'da **ayrı, boş bir geliştirme veritabanı** hazırlayın. Kaynak C# veritabanını doğrudan kullanmayın: Flyway başlangıç migration'ı tablo oluşturur; mevcut EF migration geçmişini devralmaz ve veri aktarımı yapmaz.

Şu ortam değişkenlerini çalıştırma ortamında tanımlayın:

| Değişken | İçerik |
| --- | --- |
| `DB_URL` | `jdbc:sqlserver://SUNUCU:1433;databaseName=LibraryModernization;encrypt=true` biçiminde bağlantı; sunucunun sertifikası güvenilir olmalı |
| `DB_USERNAME` | Geliştirme veritabanı kullanıcısı |
| `DB_PASSWORD` | Kullanıcının şifresi |
| `LIBRARY_UPLOAD_DIRECTORY` | İsteğe bağlı kapak klasörü; varsayılan `./uploads` |

Şifreleri Git'e eklemeyin. `.env` dosyası ignore edilir; uygulama bu dosyayı kendiliğinden yüklemez. Değişkenleri terminalden veya editörün çalıştırma ayarından sağlayın.

`backend-java` klasöründe:

```sh
mvn spring-boot:run
```

Uygulama 8085 portunda açılır. Flyway şemayı oluşturur; Hibernate yalnızca doğrular (`ddl-auto=validate`).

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

Kapak için `multipart/form-data` kullanılır: `book` parçası yukarıdaki JSON'u `application/json` olarak, isteğe bağlı `cover` parçası resim dosyasını taşır. Dönen `coverImagePath` saklanan dosyanın adıdır; dosya sunma endpoint'i henüz yoktur.

Başarılı kayıt `201`, geçersiz alanlar `400`, tekrar kitap veya eş zamanlı işlem çakışması `409` döndürür. Alan hataları yanıtın `errors` bölümündedir. Dosya boyutu sınırı multipart katmanında aşılırsa `413` dönebilir.

## Uygulanan kurallar

- Başlık boş olamaz; yayın yılı 1800 ile içinde bulunulan yıl arasında olmalı.
- Yazar ve kategori seçilmeli veya yeni kayıt bilgileri eksiksiz verilmeli. Seçilen kayıtlar aktif ve silinmemiş olmalı.
- Başlık ve yeni adların baş/son boşlukları temizlenir. Silinmemiş aynı başlıklı kitap varsa istek reddedilir; karşılaştırma veritabanının metin kurallarına da bağlıdır.
- Açıklama ve kapak isteğe bağlıdır. Kapak JPG/JPEG/PNG/GIF olmalı, 5 MiB ve 20 megapiksel sınırlarını aşmamalı. İçerik okunur ve uzantıyla karşılaştırılır. Piksel sınırı, kaynak projeye göre yeni bir kısıttır.
- Alanlar ve dosya kayıt başlamadan doğrulanır. İlişki ve tekrar kontrolleri transaction içinde yapılır; kitap, yeni yazar ve yeni kategori birlikte kaydedilir veya geri alınır.
- `TransactionTemplate`, commit aşamasındaki hatayı da dosya temizliğinin görebilmesi için kullanılır. Kayıt kontrolü ile ekleme arasındaki yarışları sınırlamak için `SERIALIZABLE` seçildi. SQL Server'da kilit beklemesi/deadlock maliyeti vardır; çakışmada istemcinin yeniden denemesi gerekebilir. Bu davranış gerçek SQL Server üzerinde henüz test edilmedi.
- Kayıt başarısız olduğunda o istekte yazılan kapak silinir. Dosya sistemi ve veritabanı ortak bir transaction değildir: ani süreç kapanması, belirsiz commit sonucu veya dosya silme hatası için mutlak atomiklik garantisi yoktur. Temizlik hatası loglanır; kalıcı dosya uzlaştırma mekanizması henüz yoktur.

## Kontroller

```sh
mvn test
```

Testler test profiliyle geçici H2 veritabanı ve geçici dosya klasörü kullanır. Geçersiz alanlar, ilişki seçimi, tekrar kitap, resim kontrolleri, başarılı HTTP istekleri, dosya yazma hatası, veritabanı hatası ve commit öncesi hata sonrası geri alma/temizleme doğrulanır.

SQL Server bağlantısı, Flyway migration'ı, gerçek şema uyumluluğu ve eş zamanlı istekler henüz gerçek SQL Server'da doğrulanmadı. C# ile tam davranış karşılaştırması ve mevcut verilerin aktarılması ayrı işlerdir.
