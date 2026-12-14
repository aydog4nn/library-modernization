# Yazar yönetimi — issue #8

Güncel birleşik teslim: [süreç ve teknik rapor](teslim-raporu.md) / [PDF](teslim-raporu.pdf). Aşağıdaki tarihli test sayıları ve geliştirme notları ara aşamalara aittir; son kanıt 110 Java testi, 13 runtime grubu ve ayrı PostgreSQL kitap ekleme yarışıdır.

## Mevcut kapsam

`/api/authors` altında oluşturma/listeleme; `/{id}` altında detay, güncelleme ve soft delete eklendi. Oluşturma ve güncelleme JSON veya multipart kabul eder. Multipart'ta `author` parçası `application/json`, isteğe bağlı `photo` parçası resimdir. İstemci DTO'dan doğrudan dosya yolu değiştiremez.

Fotoğraf gönderilmezse mevcut dosya korunur. Aynı adlı mevcut yazarı tekrar oluşturmak fotoğrafını veya biyografisini değiştirmez; yüklenen yeni dosya doğrulanır fakat saklanmaz. Metin ve fotoğraf değişikliği açıkça PUT üzerinden yapılır. Soft delete fotoğrafı silmez.

Liste bir SQL projection ile görünür kitap sayısını getirir; kitap nesnelerini listeye gömmez. Detay kitapları `BookQueryService` üzerinden sayfalanır (varsayılan 12, üst sınır 100). Liste endpoint'inin kendisi henüz sayfalı değildir.

## İş kuralları ve kaynakla farklar

Kaynaklar: [AuthorService](../Business/Services/AuthorService.cs), [AuthorEditDTO](../Core/Concretes/DTOs/Author/AuthorEditDTO.cs), [AuthorsController](../UI.Web/Controllers/AuthorsController.cs).

- Oluşturmada aynı aktif/silinmemiş ad-soyad varsa kaynak uygulamadaki gibi mevcut yazar kullanılır. Yeni kayıt HTTP `201`, mevcut kayıt `200` döner. Tekrar oluşturma isteği mevcut biyografiyi değiştirmez.
- Düzenlemede aynı ad-soyadda başka yazar olmasına kaynak uygulama gibi izin verilir. Kişi adları benzersiz kimlik değildir; asıl kimlik `id`'dir. Oluşturmanın ad-soyadla yeniden kullanma kuralı gerçek hayattaki farklı kişileri karıştırabilir. Birden fazla eşleşme varsa `id ASC` ile ilk kayıt seçilir; sessizce veri birleştirme/silme yapılmaz. Gerçek ürün için bu kimliklendirme kararı yeniden değerlendirilmelidir.
- Yönetim API'sinde ad ve soyad zorunlu, kenar boşlukları temizlendikten sonra en fazla 50 karakter; biyografi isteğe bağlı ve en fazla 1000 karakterdir. Kaynak düzenleme DTO'sunun sınırları oluşturma API'sine de uygulandı; oluşturmadaki sınırlar bilinçli yeni kısıttır.
- Kitap formundaki yeni yazar oluşturma akışı kendi mevcut doğrulamasını kullanmaya devam eder; 50/1000 sınırlarının bütün giriş noktalarında uygulandığı varsayılmamalı. İki akış aynı repository ad eşlemesini kullanır.
- Yalnızca mevcut, aktif ve silinmemiş yazarlar detay/güncelleme/silme işlemine açıktır. Görünür kitabı bulunan yazarda silme `409` döner. Yalnız pasif/silinmiş kitaplar silmeyi engellemez; soft delete kitapları ve fotoğraf yolunu korur.
- PUT düzenlenebilir metin alanlarını birlikte ister; biyografi gönderilmez/null ise mevcut biyografi temizlenir. Kimlik ve sistem alanları dışarıdan değiştirilemez.

## Ortak sorgu kuralı

`AuthorSpecifications` ve `CategorySpecifications`, `TextComparison` yardımcısını kullanır. Kolon ve parametre `I/İ/ı → i`, ardından DB `lower()` dönüşümünden geçer. Kitap ekleme ve yazar oluşturma aynı ad eşlemesini kullanır. Görüntülenen ad bu karşılaştırma için değiştirilmez.

Bu kural bütün Unicode/dil karşılaştırmalarını çözmez; `ı/i` ayrımını bilerek kaldırır ve kaynak SQL Server collation davranışıyla aynı olmak zorunda değildir. Fonksiyonlu karşılaştırmanın indeks maliyeti vardır. Yazar adlarına unique kısıtı konulmadı; böyle bir kısıt aynı adlı farklı kişileri engellerdi.

Yazma işlemleri `SERIALIZABLE`, okuma işlemleri read-only transaction kullanır. Fotoğrafla birlikte oluşturma/güncellemede `TransactionTemplate` ve `REQUIRES_NEW` ile commit sınırı servis tarafından görülür. Eş zamanlılık ve üretim yükü testleri henüz yapılmadı. Yetkilendirme henüz yok; kitap ve kategoriyle birlikte yönetim endpoint'leri korunmalıdır.

## Fotoğraf saklama kararı

`AuthorPhotoStorage`, mevcut `FileSystemCoverStorage` uygulamasını composition ile kullanır. Resim içeriği, uzantı, 5 MiB ve 20 megapiksel kontrolleri kopyalanmaz. Adapter, doğrulama hatasının alanını `photo` olarak sunar. Mevcut `CoverStorage` bean'lerine ikinci bir aynı tip bean eklenmediği için kitap servislerinin bağımlılık seçimi değişmez.

Klasör `library.author-photo-directory` ile ayarlanır; `LIBRARY_AUTHOR_PHOTO_DIRECTORY` verilmezse `${library.upload-directory}/authors` kullanılır. Kapak ve fotoğraf dosyaları ayrı dizinlerde tutulur. DTO'daki `photoPath` dosya adıdır; HTTP üzerinden `GET /api/authors/{id}/photo` kullanılır. Kitap kapağı karşılığı `GET /api/books/{id}/cover` adresidir.

Resim okuması `MediaQueryService` üzerinden görünür kaydın yalnızca dosya yolunu sorgular; entity veya ilişkili kitaplar yüklenmez. Dosya adı/klasör sınırı, symlink ve boyut kontrolleri ortak saklama uygulamasında yapılır. `no-cache, private` ve içerik ETag'i kullanılır. Görünürlük her istekte yeniden kontrol edilir; aynı içerikte 304 gövde indirmesini azaltır. Kullanıcı/rol yetkilendirmesi ayrıca ele alınmalıdır.

```text
Yeni fotoğrafı doğrula → ön kontrol → dosyayı DB transaction dışında hazırla → transaction içinde yazarı yeniden kontrol et/güncelle → DB commit
    ├── başarılı → önceki fotoğrafı temizle
    └── başarısız → yeni fotoğrafı temizle, önceki dosyayı koru
```

Dosya sistemi ve DB ortak transaction değildir. Ani süreç kapanması, belirsiz commit veya dosya silme hatası için mutlak atomiklik yoktur. Commit sonrası eski fotoğraf silinemiyorsa başarılı DB işlemi korunur; hata loglanır. Rollback temizliği başarısızsa asıl hata korunur ve temizlik hatası eklenir/loglanır. Orphan dosya uzlaştırması henüz yoktur. Kaynak C# kodunun eski fotoğrafı DB başarısından önce kaldırabilen sırası bilinçli olarak değiştirildi.

## Doğrulama

H2 ve geçici dosyalar üzerinde toplam 86 test geçti (2026-12-12). 12 yazar testi oluşturma/yeniden kullanım, alan sınırları, görünür kitap sayısı, sayfalı detay, metin güncellemesi, aynı adlı farklı kayıtlar, soft delete ve hatalı kimlikleri kapsıyor. Liste testinde tek SQL ve sıfır Book nesnesi yüklemesi doğrulandı. 11 fotoğraf testi oluşturma/değiştirme, commit sonrası eski dosya silme sırası, tekrar oluşturmada dosya bırakmama, fotoğrafsız güncelleme, geçersiz resim, yazma/commit öncesi hata, temizlik hataları ve soft delete sonrası dosya korumayı doğruluyor. Kategori ve mevcut kitap testleri de geçti.

Gerçek PostgreSQL kontrolü paketlenmiş JAR çalıştırılarak yapıldı (2026-12-12): fotoğraflı oluşturma `201`, aynı ad-soyadı yeniden kullanma `200`, önceki fotoğrafı/biyografiyi koruma, fotoğraf değiştirme, eski dosyayı kaldırma, geçersiz resimde `400`, fotoğrafsız PUT'ta mevcut dosyayı koruma doğrulandı. Liste kitap sayısı ve sayfalı detay da kontrol edildi. Görünür kitabı bulunan yazarda silme `409` döndü; deneme kitabı soft delete edildikten sonra yazar silinebildi ve fotoğraf dosyası korundu.

Yalnızca deneme için açılan yazar 8, kategori 8 ve kitap 26 kullanıldı; kontrol sonunda bu üç kayıt soft delete ile gizlendi. Fotoğraflar ayrı geçici klasörde tutuldu; önceki kullanıcı kayıtlarına dokunulmadı. Doğrulama uygulaması kapatıldı.

**Paketleme kontrolü:** Mevcut repo `target` dizinindeki önceki paketleme takılmasının kesin nedeni belirlenmedi. Aynı güncel `pom.xml` ve `src` dosyaları, `.env` kopyalanmadan temiz bir geçici klasöre alındı. Orada `mvn -o -B -ntp -Dmaven.repo.local=/private/tmp/library-modernization-m2 -Dmaven.test.skip=true package` başarıyla tamamlandı. Oluşan Spring Boot JAR'ı `java -jar` ile PostgreSQL'e bağlandı ve yukarıdaki senaryoları geçti. Yerel DB bilgileri çalıştırma ortamından sağlandı; JAR'a `.env` eklenmedi. Paketleme adımı testleri yeniden çalıştırmadı; 86 testin sonucu ayrı H2 çalıştırmasına aittir.

Resim okuma için eklenen 10 H2/geçici dosya testiyle toplam test sayısı 96 oldu. MIME ve cache başlıkları, dosya içeriği, eksik/pasif/silinmiş kayıt, klasör dışına çıkma, mutlak yol, symlink, boş/büyük dosya ve hatalı kimlikler kontrol edildi. İki resim isteği için iki scalar SQL sorgusu ve sıfır entity yüklemesi doğrulandı.

12 Aralık tarihli temiz kaynak kopyasında `mvn clean verify` 96 test ve Spring Boot JAR paketlemesiyle geçti. Mockito'nun Java agent kurulumu `pom.xml` içine alındı; özel `-DargLine` gerekmiyor. Yaklaşım [Mockito'nun açık agent kurulumu](https://github.com/mockito/mockito/blob/main/mockito-core/src/main/java/org/mockito/Mockito.java) yönergesine dayanıyor; dependency plugin JAR yolunu çözüyor, Surefire agent'ı test JVM'ine ekliyor. Çalışan uygulamaya test agent'ı eklenmiyor.

Bu son JAR PostgreSQL ile tekrar çalıştırıldı: kapak ve fotoğraf GET yanıtlarının byte içeriği, `image/png`, `nosniff`, `no-store`, resim değişiminden sonra yeni byte içeriğinin gelmesi ve soft delete sonrasında iki resim endpoint'inin `404` vermesi doğrulandı. Yalnızca yeni deneme yazarı 9, kategorisi 9 ve kitabı 27 kullanıldı; sonunda üçü de soft delete ile gizlendi ve geçici uygulama kapatıldı. Bu manuel uçtan uca kontroldür; kalıcı otomatik PostgreSQL testi değildir.

Hata testleri yapay commit öncesi hataları kullanır; her gerçek ağ/commit arızasını temsil etmez. PostgreSQL'de eş zamanlılık, gerçek DB commit/ağ arızaları ve kaynak C# ile canlı karşılaştırma bekliyor.


13 Aralık inceleme güncellemesi: fotoğraf diske kendi DB transaction'ı başlamadan yazılır; transaction içinde
yazar tekrar kontrol edilir. Aynı yazarı eş zamanlı oluşturma dalında kullanılmayan hazırlanmış fotoğraf temizlenir.
Hata mesajları `ImagePurpose.AUTHOR_PHOTO` ile üretilir. Eski 96-test/no-store kayıtları önceki doğrulamanın tarihsel sonucudur;
güncel doğrulama ve cache davranışı [karşılaştırma belgesinde](behavior-comparison.md#dogrulama).
