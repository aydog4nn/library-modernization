# Kategori yönetimi — issue #8

Güncel birleşik teslim: [süreç ve teknik rapor](teslim-raporu.md) / [PDF](teslim-raporu.pdf). Aşağıdaki tarihli test sayıları ve geliştirme notları ara aşamalara aittir; son kanıt 110 Java testi, 13 runtime grubu ve ayrı PostgreSQL kitap ekleme yarışıdır.

Branch: `feature/author-category-management`. Yazar yönetimi ve fotoğraf akışı: [yazar notları](author-management.md).

## API

| İstek | Davranış |
| --- | --- |
| `POST /api/categories` | `{"name":"Roman"}`; başarılı kayıt `201`, tekrar aktif ad `409` |
| `GET /api/categories` | Aktif/silinmemiş kategori özetleri ve aktif/silinmemiş kitap sayısı |
| `GET /api/categories/{id}?page=1&pageSize=12` | Kategori ve veritabanında sayfalanan görünür kitaplar |
| `PUT /api/categories/{id}` | `{"name":"Öykü"}`; kendi adı kabul, başka aktif kategoriyle çakışma `409` |
| `DELETE /api/categories/{id}` | Aktif/silinmemiş kitabı varsa `409`; aksi hâlde soft delete, `204` |

Kategori adı zorunlu, kenar boşlukları temizlendikten sonra en fazla 100 karakter. Pasif/silinmiş kategori detay/güncelleme/silmede `404`; pozitif olmayan kimlik `400`. Detay kitapları varsayılan 12, en fazla 100 kayıtlık sayfalarda döner. Kategori listesinin kendisi henüz sayfalı değil.

Kaynakta olduğu gibi yalnızca pasif/silinmiş kitap bağlantıları kategorinin soft delete edilmesini engellemez. Bu işlem kategori ve kitap satırlarını fiziksel silmez. Yeni kitapta kullanılacak kategori ise aktif/silinmemiş olmalı.

## Karşılaştırma kararı

`CategorySpecifications.visibleWithName`, kayıtlı ada ve sorgu parametresine aynı DB işlemini uygular:

```text
I, İ, ı → i → lower() → eşitlik karşılaştırması
```

Oluşturma, güncelleme ve kitap oluştururken mevcut kategoriyi bulma aynı specification'ı kullanır. Kategori yönetiminde tekrar ad reddedilir; kitap eklemede mevcut kategori yeniden kullanılır. Karşılaştırma için yapılan dönüşüm saklanan/gösterilen adı değiştirmez.

Bu bir iş kuralı tercihidir: `Ilık` ve `ilik` aynı kabul edilir. Bütün Unicode/aksan eşitliklerini çözmez; diğer harflerin küçültülmesi DB dil kurallarına bağlı olabilir. Kaynak SQL Server collation davranışıyla birebir eşitlik garanti edilmez. İlk kategori değişikliğinde kitap başlığı karşılaştırması ayrıydı; güncel sürümde yazar/kategori ve kitap başlığı tekrar kontrolü açık harf katlaması kullanır.

**Maliyet:** Sorguda sütuna fonksiyon uygulanması sıradan bir ad indeksinin kullanımını zorlaştırabilir. Veriler büyüdüğünde normalize edilmiş sütun/uyumlu fonksiyonel indeks değerlendirilmeli. Mevcut veride bu yeni kurala göre zaten eşit olan iki aktif kayıt varsa otomatik birleştirme veya silme yapılmaz; mevcut kategori seçimi `id ASC` ile belirlenir. Yeni eklemeler kontrol edilir. DB düzeyinde normalize-ad unique kısıtı henüz yok; yazma işlemleri `SERIALIZABLE` kullanır. Gerçek eş zamanlılık testleri bekliyor.

## Mimari iyileştirmeler ve kaynak farkları

- Liste, JPQL constructor projection ile doğrudan `CategoryListResponse` üretir; kitapları Java nesneleri olarak yüklemeden SQL'de sayar. H2 testinde tek SQL ve sıfır Book yüklemesi doğrulandı.
- Kaynak kategori listesine kitapları gömüyordu. Java liste yanıtı özet/sayı taşır; kitaplar sayfalı detayda veya kitap filtre endpoint'inde alınır. Yanıt sözleşmesi bilinçli değiştirildi.
- Detay mevcut `BookQueryService` sayfalamasını kullanır; her kategori için ayrı bir kitap sorgu mekanizması yazılmaz. Bu katmanlı bir monolit içi servis çağrısıdır, HTTP çağrısı değildir.
- DTO yalnızca ad alanını değiştirilebilir kılar; kimlik, oluşturulma tarihi ve durum alanlarını istemci belirlemez.
- Soft delete öncesinde ilişkili kitapları yüklemek yerine `exists` sorgusu yapılır. Bu sorgu yalnızca engelleyici bir kitap olup olmadığını sorar.

## Doğrulama ve sınırlar

H2 + geçici dosya testleri toplam 63 test ile geçti (2026-12-12); bunun 15'i kategori testidir. Alan sınırları, tekrar ad, Türkçe I varyantları, kitap eklemede kategori yeniden kullanımı, sayfalı detay, görünür kitap sayısı ve silme engeli kontrol edildi.

PostgreSQL'de HTTP üzerinden ayrıca doğrulandı: `bilim/BILIM/BİLİM/bılım` ile tekrar kategori oluşturma `409`, aynı kategoriyi güncelleme `200`; kitap eklerken dört varyant da aynı kategoriye bağlandı. Detayda dört kitabın ikişer kayıtlık sayfalaması ve görünür kitabı olan kategorinin silinememesi kontrol edildi. Deneme kitapları soft delete edildikten sonra kategori silinebildi; pasif/silinmiş kategori adı yeniden kullanılabildi. Yalnızca bu kontrol için açılan 6 ve 7 numaralı kategoriler ile 22–25 numaralı kitaplar kullanıldı; kontrol sonunda hepsi soft delete ile gizlendi. Önceki kayıtlara dokunulmadı.

Yerel JAR paketleme işlemi beklenmedik biçimde beklediği için bu PostgreSQL kontrolü testte derlenen güncel `target/classes` ve aynı bağımlılıklar üzerinden yapıldı; paketlenmiş JAR testi olarak değerlendirilmemeli. Geçici doğrulama uygulaması kapatıldı. Eş zamanlı işlemler, gerçek kaynak C# karşılaştırması ve yetkilendirme bu testlerle tamamlanmış sayılmaz.

Sonraki temiz kaynak kopyasında `mvn clean verify` ile toplam 96 test ve JAR paketleme geçti. O JAR üzerinden PostgreSQL'de yazar/kategori/kitap oluşturma ve soft delete ile resim okuma uçtan uca kontrolü de yapıldı; ayrıntılar yazar notlarında. Önceki repo `target` klasöründeki takılmanın kesin nedeni henüz belirlenmedi.

Kategori yazma endpoint'lerinde henüz giriş/rol kontrolü yoktur. Kitap endpoint'leri için Graphify'da görülen yetkilendirme bulgusu kategori/yazar yazma işlemlerini de kapsayacak şekilde ele alınmalı; API bu hâliyle herkese açık bir yönetim servisi olarak sunulmamalı.
