# Issue takibi ve kapanış taslakları

Güncel birleşik teslim: [süreç ve teknik rapor](teslim-raporu.md) / [PDF](teslim-raporu.pdf). Aşağıdaki tarihli test sayıları ve geliştirme notları ara aşamalara aittir; son kanıt 110 Java testi, 13 runtime grubu ve ayrı PostgreSQL kitap ekleme yarışıdır.

13 Aralık 2026 GitHub kontrolü (PR #23 merge ve kullanıcı kapanışlarından sonra güncellendi). Bunlar yerel taslaklardır; GitHub'a yorum gönderilmedi ve issue kapatılmadı.
Yorumları kendi incelemenizden ve ilgili PR merge edildikten sonra kullanın. Yeni PR açıklamasında
`Refs #1, #6, #7, #8, #9, #10, #11` kullanılabilir; `Closes` otomatik kapanışı özellikle kullanılmıyor.

## Durum

| Issue | GitHub durumu | Bağlantı / sonraki adım |
| --- | --- | --- |
| #1 JPA | Kapalı | Dönüşüm PR #23 merge edildi |
| #2 temel | Kapalı, yorum yok | Gövdesinde başlangıç commit bağlantıları var |
| #3 analiz | Kapalı, 1 yorum | Gövdede C# çalıştırma kutusu işaretli, fakat kanıtımız statik analiz; yanlış anlaşılmayı düzeltmek gerekir |
| #4 DB | Kapalı, 1 yorum | PR #18/#19 bağlantıları var |
| #5 arama | Kapalı, 1 yorum | PR #17 Refs #3/#5; PR #20 Türkçe arama |
| #6 ekleme | Açık, yorum yok | Gerçek PostgreSQL paralel HTTP testi geçti; test PR merge sonrası aşağıdaki #6 yorumu kullanılabilir |
| #7 düzenleme/silme | Kapalı | PR #21 ve #23 merge edildi |
| #8 yazar/kategori | Kapalı | PR #22 ve #23 merge edildi |
| #9 arayüz | Kapalı | PR #23 merge edildi |
| #10 karşılaştırma | Açık | 13/13 runtime grubu geçti; test PR merge sonrası aşağıdaki yorum kullanılabilir |
| #11 belgeler | Kapalı | PR #23 merge edildi |
| #12/#14 refactor | Kapalı, 1'er yorum | PR #13 ve #15 içinde issue referansları var |

## #1 — Kapanış yorumu taslağı

Book, Author, Category ve ortak BaseEntity JPA eşlemeleri tamamlandı. Kimlikler Integer/IDENTITY,
uzun metinler TEXT karşılığı, ilişkilerin sahibi Book olarak belirlendi. DTO'daki ilişki kimlikleri servis
katmanında gerçek entity ilişkisine dönüştürülüyor.

```mermaid
flowchart LR
    Author[Author] -->|1:N| Book[Book: author_id / category_id]
    Category[Category] -->|1:N| Book
    Book --> Schema[Flyway PostgreSQL V1]
```

Hibernate validate ve kayıt/okuma kontrolleri geçti. SQL foreign key cascade ile JPA cascade karıştırılmadı;
uygulama soft delete kullanıyor. Kaynak SQL Server verileri aktarılmadı. Ayrıntılar: `docs/migration-notes.md`.

## #7 — Kapanış yorumu taslağı

Kitap güncelleme ve soft delete PR #21 ile eklendi; teslim branch'inde review bulguları da ele alındı.
PUT işlemi alan/ilişki/tekrar başlığı doğrular; DELETE satırı ve ilişkileri koruyarak active=false/deleted=true yapar.

```mermaid
flowchart LR
    Input[İstek ve resim doğrulama] --> Stage[Yeni görseli hazırla]
    Stage --> Tx[DB transaction: yeniden kontrol ve değişiklik]
    Tx -->|commit| Old[Eski görseli temizle]
    Tx -->|hata| New[Yeni görseli temizlemeyi dene]
```

Commit/temizlik hata testleri geçti. Kaynaktan bilinçli fark: Java pasif kitabı da güncellemez/kaldırmaz.
Dosya sistemi ile DB atomik değil; çökme sonrası uzlaştırma ve paralel güncelleme/silme testi yapılmadı.
Kitap ekleme için gerçek PostgreSQL yarış testi ayrıca #6 kapsamında geçti.
PR #21 ve yeni teslim PR'ı birlikte okunmalı; `docs/book-update-soft-delete.md` güncel kararları açıklar.

## #8 — Kapanış yorumu taslağı

PR #22 ile yazar/kategori yönetimi, biyografi/fotoğraf ve görünür kitap sayıları taşındı.
Listeler bütün kitapları yüklemek yerine SQL özetlerini kullanıyor; detay kitapları sayfalı.
Görünür kitabı bulunan yazar/kategori kaldırılması 409 ile engelleniyor.

```mermaid
flowchart LR
    Controller[Author / Category Controller] --> Service[İş kuralları]
    Service --> Summary[Özet projection / sayfalı kitap]
    Service --> Guard[Görünür kitap varsa silmeyi engelle]
```

Tekrar yazar eklemede mevcut kayıt kullanılır; fotoğraf/biyografi sessizce değiştirilmez, arayüz bunu açıklar.
Görsel yazımı kendi DB transaction'ından önce yapılıyor; ETag/304, görünürlük ve dosya yolu testleri geçti.
Aynı ad-soyad farklı kişileri ayıramaz; bu kaynak kuralının sınırlamasıdır. `docs/author-management.md` ve
`docs/category-management.md` uygulama farklarını ve test kapsamını içerir.

## #9 — Kapanış yorumu taslağı

Kaynak Razor akışları, aynı Spring Boot uygulamasında Thymeleaf ekranlarına bağlandı. Katalog, filtre/arama,
sayfalama, kitap/yazar/kategori detayları, ekleme/düzenleme ve onaylı kaldırma kullanılabiliyor.

```mermaid
flowchart LR
    Browser[Tarayıcı] -->|GET| Page[Page Controller / Thymeleaf]
    Browser -->|fetch| Api[REST Controller]
    Page --> Service[Mevcut servisler]
    Api --> Service
```

Formlar mevcut API'yi kullanıyor; kurallar ikinci kez sayfa controller'ında yazılmadı. Alan/özet hatası,
yükleniyor durumu ve dosya yükleme ele alındı. Mobil 390 px ve masaüstü 1440 px görünüm, klavye ile
silme modalı ve hata odağı kontrol edildi. JavaScript kapalıysa okuma çalışır, yönetim düğmeleri kapalıdır.
Dönüşüm tesliminin doğrulaması 109 test, temiz JAR ve PostgreSQL'de 10 akış grubudur.

## #11 — Kapanış yorumu taslağı

README, kurulum örneği, mimari diyagramlar, davranış matrisi ve karar notları tamamlandı.
Kaynak projenin bağlantısı/lisansı korundu; kaynak README ayrı arşivlendi. Teknik rapor 17 bölümde
Integer/null, ilişkiler, DTO/mapper, transaction, soft delete/cascade, sorgu ve framework kararlarını açıklar.

Her kararın alternatifi, maliyeti ve kanıt düzeyi yazıldı. Graphify yorumları düzeltme/tercih/açık konu olarak
ayrıldı. H2 testi, PostgreSQL denemesi ve kaynak C# statik incelemesi birbirinden ayrılıyor.
C# runtime karşılaştırması sonradan #10 altında 13 grupla doğrulandı; authentication ve containerization
bu dönüşüm PR'ının tamamlanmış özelliği gibi sunulmuyor.

## #10 — Kapanış yorumu taslağı

Kaynak C# uygulamasını değiştirmeden .NET 8 + SQL Server 2022 üzerinde; Java uygulamasını Java 21 +
PostgreSQL 18 üzerinde çalıştırdım. GitHub Linux x64 ortamındaki 13 ortak senaryo grubunun tamamı geçti.
Yazma işlemleri kaynak HTTP formları ve Java REST API üzerinden yapıldı; yardımcılar fiziksel DB sonuçlarını okudu.

```mermaid
flowchart LR
    Cases[Ortak veri ve beklenen sonuçlar] --> CSharp[C# HTTP formları]
    Cases --> Java[Java REST API]
    CSharp --> SQL[SQL Server / EF migration]
    Java --> PG[PostgreSQL / Flyway]
    SQL --> Evidence[İş alanları, ilişkiler, görünürlük ve soft delete karşılaştırması]
    PG --> Evidence
```

Listeleme/detay/arama, ekleme/güncelleme/soft delete, ilişki yönetimi, tekrar başlık, geçersiz ilişki,
bulunamayan kayıt ve uzun Türkçe metinler kontrol edildi. Beklenen HTTP sözleşmesi farkları ayrıca belirtildi.
Kaynağın başarısız inline kitap isteğinde bıraktığı ilişkileri Java'nın bırakmaması ve yıl kuralını sunucuda
uygulaması çalıştırılarak doğrulandı. Kaynak controller ilişkili kitapları hesaplıyor fakat Razor view göstermiyor;
Java'daki sunum bu nedenle birebir kopya olarak anlatılmadı.

Linux koşusunda görülen Türkçe harf karşılaştırması açık SQL eşleme kuralıyla düzeltildi; zaman testi DB'nin
sakladığı hassasiyeti esas alacak şekilde düzeltildi. Güncel Maven verify'da 110 test geçti; PostgreSQL yarış
testi ayrıca geçti. Tüm olası girdiler için eşdeğerlik, yük testi ve mevcut verilerin aktarımı iddia edilmiyor.

[Başarılı Actions koşusu](https://github.com/aydog4nn/library-modernization/actions/runs/49149905087).
Ayrıntı: `docs/runtime-comparison-evidence.md`, `verification/README.md`. Test PR'ı merge edildikten sonra kapatılabilir.

## #3 — İlk analiz ile sonraki doğrulamanın ayrımı

İlk #3 analizi kaynak kod incelemesiydi; o aşamada C# çalıştırılmamıştı. Sonraki #10 çalışmasında
kaynak C# uygulaması SQL Server ile gerçekten çalıştırıldı ve 13 senaryo grubu karşılaştırıldı.
İlk analizin kanıtı ile daha sonra yapılan runtime doğrulaması aynı tarihçe adımı gibi gösterilmemeli.
Kanıt: `docs/runtime-comparison-evidence.md`.

## #6 — Ek doğrulama sonrası kapanış yorumu taslağı

Kitap ekleme akışı gerçek PostgreSQL 18.1 üzerinde çakışan multipart HTTP istekleriyle doğrulandı.
İki transaction aynı başlığı yok olarak okuduktan sonra birlikte ilerletildi; beş turda da bir istek
201, diğeri 409 aldı. Başarısız transaction'ın yeni yazar/kategori satırları geri alındı ve kapağı temizlendi.
Ardından yapılan beş tekrar isteği de 409 aldı; sonunda fiziksel olarak 5 kitap/5 yazar/5 kategori ve 5 kapak kaldı.

```mermaid
flowchart LR
    Requests[İki eş zamanlı istek] --> Tx[SERIALIZABLE transaction]
    Tx -->|commit| Created[201: tek kitap ve ilişkileri]
    Tx -->|çakışma| Rollback[409: rollback ve yeni kapağı temizle]
```

Test kendine ait sıfır DB, kısıtlı kullanıcı ve geçici dosya alanıyla çalışıyor; Flyway V1 ve Hibernate validate geçti.
Güncel Maven verify'da 110 test geçti; PostgreSQL testi ayrıca çalıştırılıp geçti. Transaction ve dosya temizliği
kodunda değişiklik gerekmedi; #10 kapsamında başlık harf eşlemesi düzeltildi ve yarış testi yeniden geçti.
Yük testi, süreç çökmesi ve diğer yazma akışlarının yarışları için güvence iddia edilmiyor.
Ayrıntı ve tekrarlama komutu: `docs/postgresql-concurrency.md`. İlgili test PR'ı merge edildikten sonra kapatılabilir.
