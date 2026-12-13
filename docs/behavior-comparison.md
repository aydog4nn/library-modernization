# Davranış karşılaştırması ve teslim kanıtları

Tarih: 13 Aralık 2026. İlgili işler: #3, #9, #10, #11.

**Kanıt ayrımı:** Aşağıdaki geniş matris kaynak kod incelemesi ile Java uygulama/test kararlarını açıklar.
Ek olarak kaynak C# + SQL Server ve Java + PostgreSQL GitHub Linux x64 ortamında çalıştırıldı:
**13/13 ortak senaryo grubu geçti.** Hangi maddelerin runtime kanıtı olduğu ve bilinçli farklar
[runtime kanıtında](runtime-comparison-evidence.md) ayrı gösterilir. Bu sonlu küme bütün tablonun
her varyasyonu için tam eşdeğerlik iddiası değildir.

| Senaryo | Kaynak C# kodundan beklenen | Java sonucu / kanıt | Değişiklik |
| --- | --- | --- | --- |
| Görünür kitap | active ve deleted filtresi | Liste, detay ve medya filtresi; Query/Delete/Media testleri | Korundu |
| Filtresiz kitap listesi | GetAllAsync ile bütün görünür kitaplar | İlk sayfa 12; sayfa boyutu en fazla 100 | Bilinçli sınırlama |
| Arama sayfalaması | Eşleşmeler alındıktan sonra bellekte Skip/Take | Pageable ile DB'de; sabit id sırası | Performans ve kararlılık |
| Yayın yılı takvimi | Kaynak DateTime.Now / sunucu takvimi | Ayarlanabilir Clock; varsayılan Europe/Istanbul | İş takvimi açık ve test edilebilir |
| Metin arama | Başlık, açıklama, yazar adı/soyadı; ToLower | Aynı alanlar; trim ve I/İ/ı/i katlama | Collation birebir eşdeğer değil |
| Aramada özel karakter | Kaynak veri sağlayıcısının davranışı | LIKE kaçışları testte kontrol ediliyor | Açık davranış |
| Detay | Görünür kitap; controller en fazla 4 ilişkili kitap hesaplar ancak Razor view bunları göstermez | EntityGraph, sınırlı ilişkili kitap sorgusu ve API/arayüzde sunum | Sorgu ve sunum farkı açık |
| Tekrar kitap başlığı | Silinmemiş kitapta büyük/küçük harf kontrolü | 409; kendi kaydını güncellerken hariç tutma | HTTP hatası açık |
| Eksik/geçersiz ilişki | Controller/servis yollarında kontroller | Validator ve aktif/silinmemiş ilişki denetimi, 400 | Sunucuda toplandı |
| Yeni ilişkiyle kitap | Controller ilişkileri ayrı servislerle hazırlıyor | Yeni ilişkiler ve kitap tek DB transaction'ında | Yarım kayıt riski azaltıldı |
| Aynı isimli yazar ekleme | Aktif/silinmemiş mevcut yazarı kullanır | 200 ve mevcut DTO; bio/foto değişmez | Korundu, formda açıklanıyor |
| Aynı isimli yazar güncelleme | Tekrar ad-soyad kontrolü yok | Güncellemede aynı isim mümkün | Korundu |
| Kategori tekrar adı | Ayrı eklemede/güncellemede engel | Folded isim ve 409; kitap içinden mevcut kategori kullanılır | Giriş yolu farkı açık |
| Yazar/kategori karakter sınırları | Kaynak form ve servis yolları farklı | Ayrı yazar 50/50/1000, kategori 100; inline ilişki yolu farklı | Evrensel tek sınır iddiası yok |
| Pasif kitap güncelleme/kaldırma | Her iki kaynak servis !Deleted arıyor | Java her ikisinde active ve !deleted istiyor | Görünür kayıtlarla tutarlı, bilinçli daha dar yönetim |
| Soft delete | Deleted=true ve Active=false | 204; tekrar silme/detay 404 | Korundu, durum kodu açık |
| Yazarı/kategoriyi silme | Görünür kitabı varsa engel | 409; arayüzde açıklamalı modal | Korundu |
| Görsel yükleme | Boyut/uzantı denetimi ve controller dosya işlemleri | 5 MiB, 20 MP, decode ve içerik/uzantı eşleşmesi | Daha sıkı doğrulama |
| Görsel değiştirme | Bazı kaynak yollarında önce eski dosyayı silme | Eski dosya commit sonrası; yeni dosya hata temizliği | Tutarlılık iyileştirmesi |
| Şema/veri | SQL Server, EF migration geçmişi | Ayrı PostgreSQL DB, Flyway V1, Hibernate validate | Veriler otomatik taşınmadı |
| HTTP/DTO biçimi | MVC IResult/DataResult ve Razor | REST DTO / ProblemDetail ve Thymeleaf | Eski istemciye birebir wire-format sözü yok |
| Kullanılmayan ShortContent | DTO/view model'de var, Book entity ve akışta yok | Yeni veri alanı eklenmedi; ShortDescription önizlemesi korunur | Kullanılmayan alan mekanik taşınmadı |
| Hata ayrıntıları | Bazı sonuçlara exception metni ekleniyor | Kontrollü ProblemDetail/HTML, detay logda | İç ayrıntıyı sınırlama |

## Ortak deneme senaryosu

Aynı senaryoyu ileride çalışan C# üzerinde de uygulamak için:

1. Ayrı geliştirme veritabanı kur; mevcut gerçek verileri kullanma.
2. `Deneme Yazar`, `Deneme Kategori`, `Deneme Kitap` (yıl 2000) oluştur.
3. 600 karakter Türkçe açıklamayı kaydet ve geri oku.
4. Aynı başlıkla ikinci kitap dene; yazar tekrar oluşturmayı ayrıca dene.
5. Olmayan yazar/kategori kimliği, boş başlık, gelecek yıl ve hatalı sayfa gönder.
6. Başlığı ve yılı değiştir, gerçek bir PNG yükle, ardından `.png` uzantılı sahte içerik gönder.
7. Kitap varken yazarı/kategoriyi silmeyi dene; kitabı kaldırıp yeniden dene.
8. Kaldırılan kitabı liste, detay ve medya üzerinden sorgula.
9. Sayfalama/trim/karakter sınırları gibi bilinçli farkları hata diye değerlendirme; sonuçları ayrı kaydet.

Kaynak uygulama `UI.Web`, servisleri `Business/Services`, veri bağlamı `Data/Contexts` altında.
.NET 8 + SQL Server ortamı sağlanınca bu liste gerçek iki sistemin çıktılarıyla tamamlanmalı.

<a id="dogrulama"></a>
## Doğrulama

### Kalıcı otomatik testler

`cd backend-java && mvn clean verify` komutu 13 Aralık'ta **109 test**, 0 failure, 0 error ile tamamlandı;
çalıştırılabilir JAR üretildi. Süit H2 ve geçici dosyaları kullanır:

- BookCreate, BookQuery, BookUpdate, BookDelete ve BookCoverUpdate entegrasyon testleri.
- Author, Category, AuthorPhoto ve Media entegrasyon testleri.
- LibraryPage entegrasyon testi: HTML üretimi, kaçış, görünürlük, filtreli sayfalama, hata ayrımı,
  altı oluşturma/düzenleme formunun render edilmesi.

Bu test sayısı tek başına performans, güvenlik, tam kapsama veya kaynak eşdeğerliği ölçütü değildir.

### Çalışan JAR ve PostgreSQL

JAR, yerel PostgreSQL'e bağlanarak `http://127.0.0.1:18085` adresinde çalıştırıldı.
Depo kökünden `python3 scripts/smoke_java_flow.py --base-url http://127.0.0.1:18085` çalıştı.
10 akış grubu son JAR üzerinde tekrar geçti: create/reuse, fotoğraf byte içeriği, kitap/ilişkiler/uzun Türkçe metin ve koşullu GET/304, tekrar ve
geçersiz ilişki, NFC girdisiyle arama/sayfalama, bağlı kayıt silme engeli, geçersiz/geçerli kapak değişimi,
yazar/kategori güncelleme, HTML ekranları ve soft delete sonrası görünürlük.

Kontrol paylaşılan **geliştirme** veritabanında yalnızca kendisinin oluşturduğu rastgele adlandırılmış
kayıtları kullandı; sonunda bu kayıtlar soft delete edildi. SQL Server verisi aktarılmadı.
Bu ilk smoke kontrolü concurrency kanıtı değildir. Sonradan #6 kapsamında sıfır PostgreSQL DB + Flyway ve çakışan HTTP kayıt testleri ayrıca geçti: `postgresql-concurrency.md`.

### Tarayıcı ve erişilebilirlik kontrolü

Tarayıcıdan yeni yazar/kategoriyle kitap oluşturuldu; kitap başlığı, yazar biyografisi/fotoğrafı ve
kategori adı değiştirildi. Bağlı yazarı kaldırmada hata, sahte PNG'de alan/özet hatası ve kitabı kaldırmada
listeye dönüş görüldü. Geçici kayıtlar daha sonra kaldırıldı.

390×844 mobil katalog ve form, 1440×1000 masaüstü katalog incelendi. Ölçülen sayfalarda yatay taşma yok.
Silme modalında Escape ile kapatma ve odağın açan düğmeye dönmesi denendi. Etiketler, görünür odak,
skip link, hata özeti ve disabled/busy durumları var. Bu bir WCAG sertifikasyonu veya bütün cihaz testi değildir.

### İnceleme sonrası ek kanıtlar

- Yayın yılı sabit Clock ile İstanbul yılbaşı sınırında test edildi.
- Aramada ayrıştırılmış `I + U+0307` girdisinin tek karakterli `İ` içeren başlıkla eşleşmesi test edildi.
- Üç görsel yazma akışında kendi DB transaction'ımızın yazım sırasında açık olmadığı kontrol edildi.
- Commit arızası testleri transaction yöneticisine bağlandı; yeni dosya temizliği/eski dosyanın korunması doğrulandı.
- Aynı yazarı yarış halinde yeniden kullanma dalındaki hazırlanmış fotoğraf temizliği simüle edildi; bu gerçek paralel PostgreSQL testi değildir.
- ETag: aynı içerikte 304, değişen içerikte yeni ETag/200 ve silinmiş kayıtta eski ETag'le 404 test edildi.
- Kaynak C# DTO/servisinde olmayan 2000 açıklama sınırı Java API'ye eklenmedi; uzun metin güncelleme testi eklendi.

### Açık kalanlar

- Mevcut SQL Server verilerinin PostgreSQL'e taşınması ve kimlik/ilişki koruma.
- Kitap ekleme dışındaki PostgreSQL yarışları ve yük testi.
- Kullanıcı kimliği, roller, yetkilendirme ve üretim güvenliği/dağıtımı.
- Dosya/DB uzlaştırma, kalıcı dosya temizliği ve geri alma arayüzü.
- Büyük yazar/kategori listelerinin sayfalaması ve aramalı seçim.
