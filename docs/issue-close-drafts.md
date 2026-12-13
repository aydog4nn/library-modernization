# Issue takibi ve kapanış taslakları

13 Aralık 2026 GitHub kontrolü. Bunlar yerel taslaklardır; GitHub'a yorum gönderilmedi ve issue kapatılmadı.
Yorumları kendi incelemenizden ve ilgili PR merge edildikten sonra kullanın. Yeni PR açıklamasında
`Refs #1, #6, #7, #8, #9, #10, #11` kullanılabilir; `Closes` otomatik kapanışı özellikle kullanılmıyor.

## Durum

| Issue | GitHub durumu | Bağlantı / sonraki adım |
| --- | --- | --- |
| #1 JPA | Açık, yorum yok | Eşlemeler tamam; şema notlarıyla kapanış hazırlanabilir |
| #2 temel | Kapalı, yorum yok | Gövdesinde başlangıç commit bağlantıları var |
| #3 analiz | Kapalı, 1 yorum | Gövdede C# çalıştırma kutusu işaretli, fakat kanıtımız statik analiz; yanlış anlaşılmayı düzeltmek gerekir |
| #4 DB | Kapalı, 1 yorum | PR #18/#19 bağlantıları var |
| #5 arama | Kapalı, 1 yorum | PR #17 Refs #3/#5; PR #20 Türkçe arama |
| #6 ekleme | Açık, yorum yok | Gerçek PostgreSQL paralel HTTP testi geçti; test PR merge sonrası aşağıdaki #6 yorumu kullanılabilir |
| #7 düzenleme/silme | Açık, yorum yok | PR #21 Refs #7; güncel review düzeltmeleri teslim branch'inde |
| #8 yazar/kategori | Açık, yorum yok | PR #22 Refs #8; güncel review düzeltmeleri teslim branch'inde |
| #9 arayüz | Açık, yorum yok | feature/library-web-ui; PR merge sonrası kapanabilir |
| #10 karşılaştırma | Açık, yorum yok | Çalışan C# karşılaştırması bekliyor; açık kalmalı |
| #11 belgeler | Açık, yorum yok | Belgeler teslim branch'inde; PR merge sonrası kapanabilir |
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
Dosya sistemi ile DB atomik değil; çökme sonrası uzlaştırma ve gerçek paralel PostgreSQL testi yapılmadı.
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
Kaynak projenin bağlantısı/lisansı korundu; kaynak README ayrı arşivlendi. Teknik rapor 16 bölümde
Integer/null, ilişkiler, DTO/mapper, transaction, soft delete/cascade, sorgu ve framework kararlarını açıklar.

Her kararın alternatifi, maliyeti ve kanıt düzeyi yazıldı. Graphify yorumları düzeltme/tercih/açık konu olarak
ayrıldı. H2 testi, PostgreSQL denemesi ve kaynak C# statik incelemesi birbirinden ayrılıyor.
C# runtime karşılaştırması, authentication ve containerization dönüşümün tamamlanmış özelliği gibi sunulmuyor.

## #10 — İlerleme yorumu taslağı; henüz kapatma

Java akışları ve gerçek PostgreSQL paralel kitap ekleme testi tamamlandı. Çalışan kaynak C# uygulamasıyla
aynı veri/senaryo karşılaştırması henüz yapılmadı; #10 açık kalıyor. ARM Mac dışında SQL Server
çalıştırabilecek bir doğrulama ortamı gerekli. Kaynak incelemesi runtime karşılaştırması sayılmıyor.

## #3 — Doğruluk düzeltmesi taslağı

Bir netleştirme: kaynak C# uygulamasını bu ortamda çalıştırmadım. Analiz kaynak kod okumaya dayanıyor;
çalıştırdığım ve test ettiğim taraf Java uygulaması. Issue gövdesindeki “C# uygulamasını çalıştır” kutusu
bu nedenle işaretlenmemeli. Çalışan iki uygulamanın karşılaştırması #10 altında takip edilmeli.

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
Normal Maven verify'da 109 test geçti; PostgreSQL testi ayrıca çalıştırılıp geçti. Üretim kodunda değişiklik gerekmedi.
Yük testi, süreç çökmesi ve diğer yazma akışlarının yarışları için güvence iddia edilmiyor.
Ayrıntı ve tekrarlama komutu: `docs/postgresql-concurrency.md`. İlgili test PR'ı merge edildikten sonra kapatılabilir.
