# Dönüşümü anlatırken bilmem gereken teknik nüanslar

Bu belge, geliştirme sırasında konuştuğumuz “bu satır neden böyle?” sorularını bir araya getiriyor.
Okuma sırası: **eski karşılık → Java kararı → nedeni → maliyeti → kodu**.
Önce [mimari rapor](architecture-report.md), sonra bu belge okunabilir.

## 1. C# int yerine Java'da neden Integer kullandık?

Bütün `int` alanlarını otomatik olarak `Integer` yapmadık. Alanın anlamını koruduk.

| Yer | Kaynak / hedef | Nedeni |
| --- | --- | --- |
| Entity kimliği | C# `BaseEntity.Id`: int; Java `BaseEntity.id`: Integer | Veritabanı kimliği üretmeden önce Java nesnesinde kimlik null olabilir |
| Kayıtlı kitabın yayın yılı | C# int → Java int | DB'de zorunlu bir sayısal değer; kayıtta null beklenmiyor |
| İstek yayın yılı | Java BookCreateRequest/BookUpdateRequest: Integer | Kullanıcının alanı göndermemesiyle 0 göndermesini ayırabiliriz; @NotNull ve @Min farklı hataları yakalar |
| Kitap ekleme isteğinde ilişkiler | C# BookCreateDTO: int?; Java: Integer | Bunlar kaynakta da nullable: mevcut yazar seçmek yerine yeni yazar bilgisi verilebilir |
| Düzenleme isteğinde ilişkiler | Kaynak int; Java Integer + @NotNull/@Positive | Eksik JSON alanını null olarak yakalayıp kontrollü hata verebiliriz |

Örnek:

```java
Integer publishYear = null; // Alan hiç gelmedi.
int storedYear = 1955;      // Kalıcı modelin zorunlu alanı.
```

Java `int` primitive'dir; nesne alanında varsayılanı 0'dır ve null tutamaz. `Integer` wrapper'dır;
varsayılanı null olabilir. Bu seçim “Java'daki int nullable değil, C#'taki int nullable” demek değildir:
C# `int` de null tutmaz; `int?` tutar. C#'ta yeni identity nesnesinin int kimliği çoğunlukla 0,
Java'da bizim Integer kimliğimiz null olur. Hibernate identity değerini kayıt sırasında doldurur.

**Bedel:** Wrapper null kontrolü ve boxing/unboxing getirir. `int x = nullableInteger` ifadesi null ise
NullPointerException üretir. İki Integer nesnesinde değer karşılaştırması için `==` güvenilir tercih değildir;
`Objects.equals(a,b)` veya uygun null kontrolünden sonra değer karşılaştırması kullanılır.

**Gösterilecek kod:** [C# BaseEntity](../Core/Concretes/Entities/BaseEntity.cs),
[Java BaseEntity](../backend-java/src/main/java/com/aydog4nn/library/entity/BaseEntity.java),
[BookCreateRequest](../backend-java/src/main/java/com/aydog4nn/library/dto/book/BookCreateRequest.java).

## 2. C#'ta AuthorId + Author vardı; Java'da AuthorId kayboldu mu?

Kaybolmadı. Veritabanında `author_id` hâlâ bulunuyor. Entity'de ilişkiyi tek yazılabilir kaynaktan yönettik:

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "author_id", nullable = false)
private Author author;
```

İstek DTO'su `authorId` alır. Servis, bu kimlikle yazarı bulur; görünür olduğunu doğrular ve `book.setAuthor(author)`
çağırır. Hibernate foreign key sütununu bu ilişkiden üretir. Hem `authorId=1` hem `author.id=2` gibi çelişen iki
bağımsız yazılabilir alan tutmamış oluruz.

**Alternatif:** İkisi de eşlenebilir ama sütunun bir eşlemesi salt okunur olmalı ve senkronizasyonu düşünülmeli.
**Bedel:** Sadece kimlik gerektiğinde ilişkiyi gereksiz yüklememeye dikkat gerekir.
`@OneToMany(mappedBy="author")` karşı taraftır; foreign key'in sahibi Book'tur.

**Gösterilecek kod:** [Book](../backend-java/src/main/java/com/aydog4nn/library/entity/Book.java),
[Author](../backend-java/src/main/java/com/aydog4nn/library/entity/Author.java), [V1 şeması](../backend-java/src/main/resources/db/migration/postgresql/V1__library_schema.sql).

## 3. Entity, DTO ve mapper neden ayrı?

Entity kalıcı veriyi ve ilişkileri temsil eder. DTO, belirli bir işlemin giriş/çıkış sözleşmesidir.
Liste DTO'su yazarın bütün nesnesini taşımadan adını verebilir; detay DTO'su açıklamayı ve ilişkili kitapları taşır.
Böylece veritabanına eklenen her alan otomatik olarak dış API'ye açılmaz.

Entity'yi doğrudan döndürseydik `Author.books → Book.author → ...` döngüsü, gereksiz lazy yüklemeler ve
şema/API bağımlılığıyla uğraşabilirdik. Mapper'ın bedeli ek dönüşüm kodudur. Küçük model için manuel
`BookMapper` kullandık; büyük modelde MapStruct düşünülebilir. Bu tercih otomatik mapper'ın kötü olduğu anlamına gelmez.

DTO'lar record: alanları constructor ile gelir, standart erişim/equality kodu azalır. Entity'ler mutable class:
JPA kimlik/ilişki yaşam döngüsü ve değişiklik takibi için uygun model. Record olmak derin değişmezlik garantisi
vermez; bu yüzden liste dönen bazı DTO'larda `List.copyOf` de var.

**Kod:** [BookMapper](../backend-java/src/main/java/com/aydog4nn/library/mapper/BookMapper.java), [DTO dizini](../backend-java/src/main/java/com/aydog4nn/library/dto).

## 4. Interface/Impl ayrımı ne kazandırıyor; abstract sınıf neden şart değil?

Controller `BookCreateService` sözleşmesini ister; Spring `BookCreateServiceImpl` verir. Buna constructor
injection denir. Nesneyi controller içinde `new` ile kurmak yerine bağımlılığı container yönetir.

Interface “hangi işlemler var?” der. Abstract class ortak durum/uygulama paylaşmak gerektiğinde anlamlıdır;
her servisin abstract olması mimari kalite ölçütü değildir. Burada sırf dosya sayısı artsın diye ikinci bir soyut
katman kurmadık. Validator/mapper gibi tek uygulamalı yardımcıları da interface'e bölmedik.

**Bedel:** Interface/Impl gezinme ve dosya maliyeti getirir. Tek uygulamada somut servis de geçerli bir seçimdir.
Biz sözleşme sınırını görünür tutmak ve projede istediğimiz düzeni korumak için seçtik.

## 5. UnitOfWork'ü neden aynı adla Java'ya kopyalamadık?

Kaynakta UnitOfWork repository'lerin kaydını birleştiriyor. Hedefte Spring transaction yönetimi ve JPA persistence
context aynı işteki entity değişikliklerini izleyip commit sınırını kuruyor. Spring Data repository üstüne
aynı generic repository'yi yeniden sarmak, mevcut yetenekleri tekrar eden bir katman oluşturabilirdi.

Güncellenen managed entity'de setter çağırmak dirty checking sayesinde commit'te UPDATE oluşturabilir.
Bu yüzden her güncellemenin sonunda ayrıca `save` görünmemesi “DB'ye yazmıyor” anlamına gelmez.
Ama entity transaction dışında/detached ise aynı varsayım yapılamaz.

**Kod:** [BookUpdateServiceImpl](../backend-java/src/main/java/com/aydog4nn/library/service/impl/BookUpdateServiceImpl.java).

## 6. Soft delete ile cascade aynı şey değil

Soft delete bizim uygulama davranışımız: `active=false`, `deleted=true`; SQL DELETE çalıştırmıyoruz.
Cascade ise gerçek üst satır silinirse foreign key'in bağlı satırlarla ne yapacağını belirler.
JPA cascade işlemleriyle SQL `ON DELETE CASCADE` de ayrı mekanizmalardır.

Kitabı kaldırınca yazarı silmiyoruz. Görünür kitabı olan yazar/kategoriyi kaldırmayı da engelliyoruz.
Bunun nedeni yalnızca “yazar var” değil; yaşam döngüsü ve ilişkiyi koruma kuralı. Farklı ürün gereksiniminde
başka silme politikası seçilebilirdi.

**Bedel:** Satır ve resimler birikir; filtreyi unutan sorgu gizli veriyi gösterebilir. Geri alma ve kalıcı temizleme
ayrı işlerdir. Bu sürümde geri alma ekranı yok; soft delete tek başına tam bir arşiv sistemi değildir.

## 7. Transaction tam olarak nereyi koruyor?

Kitapla birlikte yeni yazar/kategori oluşturulursa DB değişiklikleri aynı transaction içinde.
Bir adım veya commit başarısız olursa bu DB değişiklikleri birlikte geri alınır.

Ancak diskteki görsel DB transaction'ına katılmaz. Şimdiki sıra:

```text
Alan + gerçek resim doğrulaması
  → geçersiz kimlik/tekrar için ön kontrol
  → yeni resmi diske yaz (kendi DB transaction'ımız açılmadan)
  → DB transaction'ını aç, iş kurallarını tekrar kontrol et, yolları/kayıtları değiştir
  → commit başarılıysa eski resmi temizle
  → hata varsa yeni resmi temizlemeyi dene
```

Ön kontrol yarışlara karşı garanti değildir. Dosya yazarken başka istek veriyi değiştirebilir;
bu yüzden transaction içindeki tekrar kontrol korunur. Bedeli ek kısa okuma sorgularıdır.
Ani süreç kapanması veya dosya silme hatasında artık dosya kalabilir: bu **compensating cleanup**,
ortak/dağıtık atomik transaction değildir.

**Kod:** create/update servisleri ve `writes...BeforeOpeningDatabaseTransaction` testleri.

## 8. SERIALIZABLE seçmek “hiç yarış olmaz” demek mi?

Hayır. DB işlemleri daha güçlü izolasyonla yürütülür; çakışan işlem iptal edilebilir. Kullanıcı tekrar denemek
zorunda kalabilir. PostgreSQL'in SSI/predicate-lock davranışını “okuduğu her satırı herkes için kilitler” diye
özetlemek doğru değildir; veritabanları farklı uygular.

Bedeli daha fazla çakışma/geri alma ihtimali. Unique constraint, uygun satır kilidi ve kontrollü retry
alternatif veya tamamlayıcı olabilir. Gerçek PostgreSQL paralel kitap ekleme testi beş çakışan çiftle geçti (bkz. `postgresql-concurrency.md`); H2 testlerini
bu garantinin kanıtı saymıyoruz. Kaydet düğmesini kapatmak da sunucuda idempotency sağlamaz.

## 9. 10 bin kayıt her aramada yükleniyor mu?

Kaynak SearchAsync eşleşmeleri alıp bellekte Skip/Take yapıyordu. Hedefte `PageRequest` DB sorgusuna
sınır ve sıralama ekler; sadece sayfanın içeriği entity olarak gelir. Toplam sayım için ayrıca COUNT sorgusu olabilir.

Dış API sayfası 1'den, Spring indeksi 0'dan başlar; `page - 1` bu dönüşümdür. Bu, bütün programlama dillerinde
indeks 1'den başlar demek değildir. Bir `Page` sonucu hesaplamak da sadece görünen satır kadar iş yapacağı
anlamına gelmez: COUNT ve LIKE taraması büyük tabloda maliyetlidir.

**N+1:** Liste sorgusundan sonra her kitap için ayrı yazar/kategori sorgusu oluşması.
EntityGraph ile gerekli ilişkileri planlı yüklüyoruz. Yazar/kategori listesinde ise bütün kitapları çekmek yerine
projection ile özet/kitap sayısı alıyoruz. Liste boyutu büyürse bu filtre seçenekleri de sayfalanmalı.

## 10. SQL Server → PostgreSQL sadece sürücü değiştirmek değil

`nvarchar(max) → TEXT`, `bit → boolean`, `datetime2 → timestamp`, identity ve foreign key davranışları
incelendi. Kaynak uzun metni yanlışlıkla varchar(255)'e daraltmadık. Formdaki uzunluk doğrulamasıyla DB sütun
uzunluğu ayrı kararlardır.

SQL Server collation'ı PostgreSQL'e taşınmaz. I/İ/ı/i eşlemesini açık katladık; arama girdisinde `I` + U+0307
birleşik yazımı için NFC normalizasyonu ekledik. NFC “büyük harfi küçültmek” değil; eşdeğer Unicode dizisini
standart bileşik biçime getirmek. Bütün Unicode normalizasyonu ve eski collation eşdeğerliği garanti edilmiyor.

Flyway V1 şemayı kurar, Hibernate validate eşlemeyi kontrol eder. Bunların geçmesi eski verinin taşındığı
veya bütün eski davranışın korunduğu anlamına gelmez. Gerçek veri aktarımında kimlikler, FK'ler ve identity
sayacı ayrıca planlanır.

## 11. Neden Clock kullandık; LocalDateTime ile farkı ne?

`Year.now()` işletim sisteminin/JVM'nin varsayılan saat dilimine bağlıydı. UTC'de hâlâ 31 Aralık iken
İstanbul'da 1 Ocak olabilir. Yayın yılı sınırını form ve validator'da aynı iş takvimine bağladık:
`Clock`, varsayılan `Europe/Istanbul`; `LIBRARY_TIME_ZONE` ile ayarlanabilir.

Testte sabit Clock kullanarak yılbaşı sınırını beklemeden deniyoruz. Bu **test edilebilir bağımlılık** örneği.
`BaseEntity.createDate` ise kaynak gibi LocalDateTime/timestamp: offset taşımıyor. Yayın yılı Clock'unu
eklemek bütün tarihlerin artık UTC Instant olduğu anlamına gelmez; çok saat dilimli audit tasarımı ayrı ihtiyaç.

## 12. ETag, no-cache ve no-store farkı

Önce resimleri no-store ile sunuyorduk; her ekranda aynı byte'lar tekrar iniyordu. Şimdi içerikten SHA-256
ETag üretiyoruz ve `Cache-Control: no-cache, private` dönüyoruz.

- no-store: saklamama talimatı.
- no-cache: saklanabilir ama tekrar kullanmadan sunucuda doğrulanmalı.
- private: ortak proxy cache'i yerine özel istemci cache'i.
- If-None-Match eşleşirse 304: gövde yeniden gönderilmez.

Servis görünürlüğü ve dosyayı önce kontrol eder; silinmiş resimde eski ETag bile 404 getirir.
Bu uygulama hâlâ DB/disk okuması ve hash hesabı yapıyor: tasarruf ağ gövdesinde, bütün kaynak tüketiminde değil.
İstemciye daha önce ulaşmış dosyayı geri alamayız.

## 13. C# async/await'ini Java'ya neden tek tek kopyalamadık?

Kaynak Task tabanlı API kullanıyor. Bu Java Spring MVC uygulaması bloklayan JPA erişimiyle çalışıyor;
metot dönüşüne CompletableFuture yazmak tek başına non-blocking veri erişimi sağlamaz.
Reactive yığın veya ayrı executor eklemek farklı thread/bağlantı havuzu ve hata yönetimi tasarımı getirir.
Görev davranış dönüşümü olduğu için mimariyi bu yönde büyütmedik. Async sözdizimi ile paralellik,
non-blocking I/O ve mikroservis aynı kavramlar değildir.

## 14. Doğrulama, hata ve güvenlik sınırı

`@NotNull` eksik alanı, `@Positive/@Min` değer aralığını, servis doğrulaması da alanlar arası kuralları ele alır.
Tarayıcı maxlength/required kullanıcı deneyimidir; sunucu kontrolünün yerini tutmaz. Kaynak düzenleme ekranı
başlıkta 200, açıklamada 2000 karakter sınırı koyuyor ama ilgili C# DTO/servis/DB aynı sunucu sınırını uygulamıyor.
Java API'ye kaynaktan gelmeyen evrensel 2000 sınırı eklemedik; uzun metni kesmeden saklama testi var.
Bu, sınırsız JSON gövdesinin üretim için iyi bir politika olduğu anlamına gelmez; kaynak uyumu ile istek
kaynak limiti ayrı kararlar. Java formunda da bu asimetrik edit sınırını tekrarlamadık; bilinçli UI farkıdır.

API hatası ProblemDetail, HTML ekran hatası ayrı sayfa. Kullanıcı metinleri th:text/textContent ile gösterilir;
HTML olarak yorumlanmaz. Map<String,String> alan başına bir mesaj sözleşmesidir; bütün doğrulama kuralları
çalışır ama bütün mesajları listeleyen sözleşme değildir.

Authentication “kimsin”, authorization “neyi yapabilirsin” sorusudur. `active/deleted` filtresi ikisi de değildir.
Kaynakta da gerçek giriş/rol katmanı bulunmadı. Bu teslimde yeni kullanıcı sistemi eklemedik; varsayılan
sunucu adresi loopback'e sınırlandı. Aynı makinede erişebilen bir istemci yine yönetim API'sini çağırabilir.
Bu sınır, “güvenlik açığı kapandı” diye anlatılmıyor.

## 15. Sunumda hangi iddia hangi kanıta dayanır?

- Kaynak akış: dosya incelemesi ve ayrıca SQL Server üzerinde çalışan C# uygulamasının 13 ortak senaryo grubuyla kontrolü.
- Java iş kuralları: entegrasyon testleri.
- Hedef DB uyumu: çalışan JAR + yerel PostgreSQL kontrolü.
- Ekran davranışı: tarayıcı denemesi; bütün cihaz/erişilebilirlik garantisi yok.
- Runtime davranışı: 13 grupta karşılaştırma geçti; `runtime-comparison-evidence.md`. Tüm olası girdiler için biçimsel eşdeğerlik iddia edilmiyor.

Kanıtı ölçtüğümüz kapsamda anlatıyoruz: H2 iş kuralı testi, gerçek PostgreSQL kitap ekleme yarışı ve
iki çalışan uygulamanın sonlu karşılaştırması farklı güvenceler verir. Birini diğerinin yerine saymıyoruz.


## 16. Kaynaktaki her alanı neden birebir taşımadık?

Kaynak DTO'larda `ShortContent` adı var; Book entity'sinde karşılığı ve kalıcı bir kullanım yolu yok.
Bu alanı sırf dosyada gördük diye Java şemasına eklemek yeni, kullanılmayan veri yaratırdı.
Buna karşılık kullanılan `ShortDescription`, açıklamanın ilk 500 karakteri ve devam işaretinden üretilen
liste verisidir; `BookMapper` ve katalog önizlemesinde korunur.

Ayrıca kaynak `IDataResult<T>` sarmalayıcısı ile Java HTTP yanıtı birebir aynı paket biçimi değil.
Java'da başarılı DTO, 201/200/204 ve hatada ProblemDetail var. İş davranışını taşımak ile eski istemciye
wire-format uyumluluğu sağlamak ayrı gereksinimlerdir. Mevcut görevde eski C# frontend'ini Java API'sine
hiç değiştirmeden bağladığımız iddiasında değiliz; yeni Thymeleaf ekranlarını bağladık.

## 17. Aynı kod Mac'te geçerken Linux'ta neden iki test başarısız oldu?

**Locale/collation:** Büyük-küçük harf eşleştirmesi yalnızca görünüşle ilgili değildir; tekrar başlık kuralını
etkiler. `kitap` ile `KİTAP` için örtük IgnoreCase davranışına güvenmek taşınabilir bir sözleşme olmadı.
Kitap kontrolünde de yazar/kategoriyle aynı `translate('Iİı','iii') + lower` kuralı açıkça kullanılıyor.
Bedeli fonksiyonlu karşılaştırmaların normal metin indeksinden doğrudan yararlanamayabilmesi ve bazı
Türkçe başlıkların bilinçli olarak aynı kabul edilmesi. Büyük ölçekte normalize anahtar/uygun indeks düşünülebilir;
bu çalışma mevcut veriye yeni unique constraint eklemiyor ve tüm Unicode kurallarını eşitlemiyor.

**Temporal precision (zaman hassasiyeti):** Java LocalDateTime nanosaniye taşıyabilir; PostgreSQL
şemamızdaki TIMESTAMP(6) mikrosaniye saklar. Bellekteki henüz yuvarlanmamış değerle DB'den okunan
karşılaştırılırsa uygulama tarihi değiştirmese de test yanlış alarm verebilir. Testi toleransı büyüterek
geçirmedik; güncellemeden önce DB'den okuduğumuz tarih ile güncelleme sonrasını karşılaştırdık.
Bu, kalıcı değerin korunmasını test eder. İki ayrı DB'nin oluşturma zamanlarını birebir eşitlemeye çalışmıyoruz.

**Davranışın kaynağı:** Controller'da veri hazırlanması ekranda mutlaka gösterildiği anlamına gelmez.
Kaynak ilişkili kitapları hesaplıyor ama Razor view göstermiyor. Runtime kontrolünde bunu fark ettik;
Java'daki sunumu kaynakta zaten varmış gibi raporlamadık. Dönüşümde UI, servis ve kalıcı veri kanıtları
birlikte incelenmeli. Ayrıntılar: `runtime-comparison-evidence.md`.
