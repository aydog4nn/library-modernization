# Projede geçen terimler

Bu dosya geliştirme sırasında tutulmuş genel bir başvuru listesidir; bütün maddelerin bu projede ilk kez öğrenildiği anlamına gelmez. Teslim raporunda temel CRUD/entity/DTO tanımları yerine [dönüşüme özgü inceleme ve öğrenme başlıkları](teslim-raporu.md#21-dönüşüm-sırasında-öğrendiğim-ve-derinleştirdiğim-konular) kullanılır.


Güncel birleşik teslim: [süreç ve teknik rapor](teslim-raporu.md) / [PDF](teslim-raporu.pdf). Aşağıdaki tarihli test sayıları ve geliştirme notları ara aşamalara aittir; son kanıt 110 Java testi, 13 runtime grubu ve ayrı PostgreSQL kitap ekleme yarışıdır.

Terimi ezberlemek yerine şu sırayla anlat: neyi çözüyor → bizde nerede → bedeli ne?

| Terim | Bizde ne demek? | Kod / dikkat noktası |
| --- | --- | --- |
| Modernizasyon | Davranışı anlayarak uygulamayı yeni ekosistemde yeniden kurmak | Dil, framework, veritabanı ve ekran birlikte değişiyor |
| Davranış eşdeğerliği / behavioral parity | Aynı girdide iş açısından aynı sonuç | Kod benzemesi veya derlenmesi bunu kanıtlamaz |
| Characterization test | Eski sistemin mevcut davranışını testle kayıt altına almak | Kaynak davranışı runtime karşılaştırmasında kayıt altına alındı; bütün Java testlerini topluca bu adla adlandırmıyoruz |
| Katmanlı mimari / layered architecture | Sunum, iş kuralı ve kalıcılık sorumluluklarını ayırmak | controller → service → repository |
| Monolit | Tek uygulama olarak derlenen/dağıtılan sistem | Paket adı service olan sınıflar mikroservis değildir |
| MVC | İstek kontrolü, veri/model ve görünümün ayrılması | PageController + DTO + Thymeleaf |
| SSR / server-side rendering | HTML'i sunucunun hazırlaması | Razor'ın Java tarafındaki tercihi Thymeleaf |
| DI / dependency injection | Nesnenin bağımlılıklarını framework'ün vermesi | Constructor ile BookQueryService alınır |
| IoC / inversion of control | Nesne kurma/yaşam döngüsü kontrolünün container'a geçmesi | Spring application context |
| Sözleşme / interface | Çağıranın hangi işlemi isteyebileceğini tanımlar | BookCreateService; ek dosya maliyeti var |
| DTO | Dışarı taşınan veri modeli | Record istek/yanıtlar; entity'den ayrı |
| Entity | Veritabanına eşlenen, kimliği olan model | Book/Author/Category |
| ORM | Nesne ilişkilerini ilişkisel tablolara eşlemek | Hibernate; SQL ve DB maliyeti ortadan kalkmaz |
| JPA | Java kalıcılık sözleşmesi | Hibernate uygulayıcı, Spring Data repository kolaylaştırıcı |
| Unit of Work | Aynı işteki değişiklikleri bir kayıt sınırında toplamak | Kaynak UnitOfWork; hedefte persistence context + transaction |
| Foreign key | Kitabın geçerli yazar/kategori satırına bağlanması | author_id / category_id |
| Lazy loading | İlişkiyi ihtiyaç oluştuğunda yüklemek | Transaction dışı erişim ve N+1 riski |
| EntityGraph / fetch plan | Sorguda hangi ilişkilerin yükleneceğini belirtmek | BookRepository'de author/category |
| N+1 | Bir liste sorgusundan sonra her satır için ek sorgu oluşması | Her kitabın yazarını tek tek yüklememeye dikkat |
| Projection | Tam entity yerine gerekli alanları sorgulamak | Yazar/kategori özetleri ve medya yolu |
| Specification | Koşulları birleştirilebilir sorgu parçalarına ayırmak | BookSpecifications, AND filtreleri |
| Pagination | Sonuçları sınırlı sayfalarda sunmak | PageRequest; önce bütün veriyi almak çözümü bozar |
| Migration | Şemayı sürümlü adımlarla değiştirmek | Flyway V1; uygulanmış dosya sessizce değiştirilmez |
| Transaction / ACID | Veritabanı işinin commit veya rollback sınırı | Yerel dosya sistemi bu transaction'a dahil değil |
| Isolation / SERIALIZABLE | Eş zamanlı transaction'ların hangi etkileşimlere izin vereceği | Güçlü izolasyon çakışma/geri alma maliyeti getirir |
| Race condition | Kontrol ile değişiklik arasına başka işlemin girmesi | Aynı başlığın eş zamanlı oluşturulması |
| Compensating cleanup | Ortak transaction'a girmeyen kaynağı hata sonrası temizlemek | Yeni dosyayı silmek; çökmede mutlak garanti yok |
| Soft delete | Satırı silmek yerine görünürlüğünü kapatmak | active/deleted; DB büyümesi ve filtre disiplini |
| Cascade delete | Fiziksel üst kayıt silinince bağlı satırların silinmesi | SQL FK davranışı; soft delete ile aynı şey değil |
| Collation | DB'nin metin eşleştirme/sıralama kuralları | SQL Server'dan PostgreSQL'e otomatik aynı gelmez |
| Authentication / authorization | Kullanıcının kim olduğu / neye izinli olduğu | Bu sürümde yok; görünürlük filtresi bunun yerini tutmaz |
| ProblemDetail | API hatası için ortak yapı | status/detail/errors; kullanıcıya stack trace gönderilmez |
| Multipart | Aynı HTTP isteğinde JSON ve dosya bölümleri | book+cover, author+photo; boundary tarayıcıdan |
| Idempotency | Tekrar uygulamanın etkisinin değişmemesi | Düğmeyi kapatmak gerçek sunucu idempotency mekanizması değildir |
| Smoke test | Temel çalışan akışları hızlı kontrol etmek | scripts/smoke_java_flow.py; tam regresyon yerine geçmez |
| Trade-off | Bir avantaj için kabul edilen maliyet | SSR'nin sadeliği ↔ sayfa yenileme; soft delete ↔ veri birikimi |
