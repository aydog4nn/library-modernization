# Dönüşüm kararları ve maliyetleri

Bu notlar kodu okurken “neyi neden değiştirdim?” sorusuna cevap vermek için hazırlandı.
Kapsam: 13 Aralık 2026 yerel değerlendirme sürümü. Kaynak incelemesine ek olarak çalışan C# + SQL Server
ve Java + PostgreSQL ile 13 senaryo grubu karşılaştırıldı. [Birleşik rapor](../README.md),
[runtime kanıtı](runtime-comparison-evidence.md) ve [geniş matris](behavior-comparison.md) farklı kanıt düzeylerini açıklar.

| Karar | Gerekçe | Alternatif ve maliyet | Kod / doğrulama |
| --- | --- | --- | --- |
| Java 21 hedefi | Kullanılan dil özellikleri için yeterli, yaygın bir çalışma hedefi | Daha yeni JDK seçilebilir; teslim alanın çalışma ortamı ve bağımlılıklar yeniden doğrulanmalı | `pom.xml` java.version; testler ve JAR |
| Spring Boot 4.1.3 sürümünü sabitleme | Mevcut uygulamanın bağımlılıklarını BOM üzerinden birlikte yönetmek, tekrarlanabilir derleme | “Her zaman en yeni” yaklaşımı beklenmeyen değişiklik getirir; sabitlemek de güncelleme takibi gerektirir | Parent POM; yerelde JDK 25 / release 21, Linux CI runtime Java 21 |
| JPA entity kimliğinde Integer | Kaynaktaki SQL INT ile uyum ve kayıt öncesi null kimliğini temsil etme | int kullanılırsa 0 yeni kimlik için dolaylı işaret olur; Long seçilirse şema ve sözleşme değişir | `BaseEntity`; IDENTITY |
| Sayıların hepsini Integer yapmama | Zorunlu kayıtlı yayın yılı için int, eksik istek yılı için Integer anlamlı | Nullable ve primitive farkını kaybetmek doğrulamada belirsizlik yaratır | `Book` ile `BookCreateRequest` |
| `Book.author` nesne ilişkisi | Hibernate ilişkiyi `author_id` sütununa eşler; iki yazılabilir alanla çelişki oluşturulmaz | Hem ID hem ilişki tutulacaksa biri salt okunur eşlenmeli; senkronizasyon karmaşası artar | `@ManyToOne`, `@JoinColumn` |
| Entity yerine DTO | API alanlarını ve ilişkilerin yüklenmesini kontrollü tutmak; döngüsel JSON riskini azaltmak | Doğrudan entity daha az koddur; API ve veritabanı modeli bağlanır | record DTO'lar, `BookMapper` |
| Manuel mapper | Küçük dönüşümlerin açık ve takip edilir olması | MapStruct/benzeri kod üretimi büyük modelde yardımcı olabilir; burada ek araç/konfigürasyon olurdu | `BookMapper` |
| Servis interface + Impl | Controller'ın iş sözleşmesine bağımlı olması ve kullanıcının istediği katman düzeni | Tek uygulamada interface şart değildir; ek dosya ve gezinme maliyeti var | `service/`, `service/impl/` |
| Spring Data repository | Kaynak generic repository/UnitOfWork yapısını mekanik kopyalamamak | Ek generic repository JPA API'sini tekrar sarabilir; özel ihtiyaç olursa değerlendirilebilir | `repository/` |
| Transaction ile iş sınırı | İlişkiler ve kitap birlikte kaydedilmeli | Her repository işlemini ayrı kaydetmek yarım kayıt bırakabilir | Create/update hata ve geri alma testleri |
| PostgreSQL | ARM Mac'te çalışan mevcut yerel geliştirme sunucusu | SQL Server'da kalmak dönüşüm değişkenini azaltırdı; uzak x64 ortamı gerektiriyordu | ADR-001 ve yerel PostgreSQL kontrolleri |
| Flyway + Hibernate validate | Şema değişikliği sürümlü ve okunur; uygulama farkı fark eder | `ddl-auto=update` hızlı ama kontrollü migration geçmişi sağlamaz | V1 SQL ve başlangıç doğrulaması |
| TEXT alanları | Kaynak nvarchar(max) verisinin sessizce 255 karaktere düşmemesi | varchar sınırı iş kararı olarak ayrıca konabilir; mevcut uzun veriler reddedilir | 255 üstü Türkçe metin smoke kontrolü |
| Türkçe harf katlama | I/İ/ı/i için tanımlı bir arama davranışı | Kaynak collation eşdeğerliği varsayılamaz; katlama bazı ayrımları da birleştirir | `TextComparison`, `BookSpecifications` |
| Veritabanında sayfalama | Büyük sonucu bütünüyle belleğe almamak | Bellekte sayfalama basit ama veriyle maliyeti artar; offset sayfalama da yüksek offset'te pahalı olabilir | `PageRequest`, query testleri |
| Soft delete | Kaynak yaşam döngüsünü korumak, ilişkileri fiziksel silmemek | Hard delete daha az veri tutar; geri alma ve geçmiş kaybolur | Delete ve media testleri |
| Güvenli görsel kontrolü | Uzantı tek başına dosyanın resim olduğunu kanıtlamaz | Sadece uzantı hızlı ama sahte/bozuk içerik kaçabilir; decode CPU/bellek harcar | 5 MiB, 20 MP, ImageIO içerik eşlemesi |
| Commit sonrası eski dosyayı silme | DB değişikliği geri alındığında eski resmi korumak | Önce eski dosyayı silmek geri dönüşü zorlaştırır; dosya/DB atomik değil | Cover/photo rollback testleri |
| SERIALIZABLE | Kontrol-yazma yarışlarına karşı daha güçlü izolasyon | Çakışma ve iptal maliyeti var; unique constraint/lock/retry tasarımı alternatif | Gerçek PostgreSQL'de beş kitap ekleme yarışı geçti; diğer yazma yarışları ve yük testi kapsam dışında |
| Thymeleaf + küçük JS | Razor'a yakın SSR; tek uygulama/build | SPA daha zengin istemci deneyimi sağlar, ek katman ve durum yönetimi getirir | Page/form controller, templates, library.js |
| ProblemDetail + HTML hata ayrımı | API istemcisi makinece işlenebilir hata, kullanıcı anlaşılır ekran görmeli | Her yerde JSON ya da her yerde HTML farklı istemcileri zorlar | API/Page exception handler testleri |

## Özellikle korunmayan veya eklenen davranışlar

- Filtresiz Java kitap listesi de sayfalı; kaynak filtresiz GET bütün görünür kitapları alıyordu.
- Java ekleme/güncellemede boşlukları temizler; sayfa ve kimlik hatalarını kontrollü 400 ile döndürür.
- Java kitap güncellemesi aktif ve silinmemiş kayıt ister; kaynak güncelleme servisinde yalnızca silinmeme şartı vardı.
- Ayrı yazar formunda 50/50/1000, kategori formunda 100 karakter sınırı var. Kitap içindeki yeni ilişki
  oluşturma yolu aynı alan sınırlarına sahip değil; bu farklılık kaynakla ilişkilendirilerek korunuyor.
- Aynı ad-soyadla yazar **ekleme** mevcut kaydı kullanır; güncellemede iki farklı yazar aynı adı taşıyabilir.
  Bu kişi eşleştirmesi için mükemmel bir kural değil, kaynaktaki davranış. Kişi adı tekil kimlik değildir.
- Kimlik doğrulama, çok yazarlı kitap, ödünç verme, yeni veri aktarım sistemi ve mikroservis eklenmedi.

## Uygulamayı anlatırken kullanacağım sınır

“İş kurallarını inceledim, Java karşılığını test ettim ve değiştirdiğim davranışları kaydettim” diyebilirim.
“Kaynak uygulamayla yüzde yüz aynı sonucu garanti ettim”, “dosya ile DB tamamen atomik” veya
“üretime hazır güvenli sistem” diyemem. Çalışan C# karşılaştırması 13 grupla, gerçek PostgreSQL
kitap ekleme yarışı beş çiftle tamamlandı; bunlar bütün girdilerin/yazma akışlarının testi veya üretim güvenliği değildir.


Ayrıntılı sorular/örnekler: [teknik nüans raporu](technical-walkthrough.md).
13 Aralık review düzeltmeleri: dosya hazırlığı kendi DB transaction'ından önceye alındı;
yıl kontrolü Clock'a bağlandı; NFC arama ve ETag eklendi. Bunların regresyon testleri vardır.
