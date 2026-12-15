# Graphify bulgularının değerlendirilmesi

13 Aralık 2026. İncelenen GitHub kayıtları: [PR #20](https://github.com/aydog4nn/library-modernization/pull/20),
[PR #21](https://github.com/aydog4nn/library-modernization/pull/21), [PR #22](https://github.com/aydog4nn/library-modernization/pull/22).
#15, #17 ve #18 yorumları da kontrol edildi; bu sorguda satır içi bulgu dönmedi.
Yorumlar GitHub bağlantısından okundu. İlk tarayıcı bağlantısı başarısız oldu; ardından Chrome oturumunda #22 yorumları ve güncel katalog ayrıca doğrulandı.

Bu belge Graphify'nin yeni commit'i tekrar inceleyip onayladığı anlamına gelmez.
Düzeltmeler teslim/test dalına push edildi; bu kayıt botun güncel commit'i yeniden onayladığı veya
eski notunun/puanının değiştiği iddiası değildir. Güncel birleşik anlatım: [README](../README.md).

## Düzeltmeler

| Bulgu | Karar ve uygulama | Kanıt |
| --- | --- | --- |
| #20: ayrıştırılmış İ girdisi başlıkla eşleşmiyor | Arama girdisi katlamadan önce NFC normalleştirilir | `decomposedTurkishCapitalISearchMatchesPrecomposedTitle` |
| #21/#22: görsel yazımı açık SERIALIZABLE transaction'ını uzatıyor | Yeni dosya kendi DB transaction'ımızdan önce hazırlanır; kısa ön kontrolden sonra kurallar DB içinde tekrar kontrol edilir | Üç create/update fotoğraf/kapak akışında yazım sırasında transaction olmadığını kontrol eden testler |
| #21: yayın yılı OS saat dilimine bağlı | Form ve iki validator ortak Clock kullanır; ayarlanabilir iş saat dilimi, varsayılan Europe/Istanbul | UTC 31 Aralık / İstanbul 1 Ocak sınır testi |
| #22: no-store aynı resmi tekrar indirtiyor | SHA-256 içerik ETag'i, `no-cache, private`; koşullu GET'e 304 | Aynı içerik 304, değişen içerik yeni ETag/200, silinmiş kayıt eski ETag'le 404 |
| #22: fotoğraf hata metni literal kapak metnine bağımlı | `ImagePurpose` alan/etiket/özet bağlamını verir; metin üzerinde replace kaldırıldı | Fotoğraf doğrulama testleri ve aynı süitte kapak testleri |

Dosya yazımının dışarı alınmasıyla commit arızası testleri, disk store çağrısı yerine gerçek transaction
başlangıcına hata senkronizasyonu bağlayacak şekilde güncellendi. Eski dosyanın korunması, yeni dosyanın
hata durumunda temizliği ve temizlik hatasının asıl hatayı gizlememesi doğrulanıyor.

Yazımı dışarı almak “bedelsiz” değil: ön kontrol tekrar okunur; DB işlemi başarısızsa hazırlanmış dosya
silinmeye çalışılır. Süreç çökmesi için hâlâ kalıcı uzlaştırma yok. Aynı yazarı başka istek oluşturduğunda
kullanılmayan hazırlanmış fotoğrafın temizliği ayrıca simüle edildi.

Graphify'nin “SERIALIZABLE bütün okunan satırları kilitli tutar” açıklamasını PostgreSQL için evrensel
kabul etmedik. Doğrulanan sorun transaction/bağlantının I/O boyunca açık kalmasıydı; SSI'nin ayrıntısı
ve yarış davranışı sağlayıcıya göre değerlendirilir. Sonraki #6 doğrulamasında gerçek PostgreSQL
kitap ekleme yarışı beş çiftle geçti; diğer akışlar için aynı güvence genellenmiyor.

## Korunan tercihler / varsayımsal uyumluluk

| Bulgu | Neden öneri aynen uygulanmadı? |
| --- | --- |
| #22: aynı yazar eklenince fotoğraf kullanılmıyor | Kaynak ekleme kuralı mevcut yazarı yeniden kullanır; bir create isteğiyle mevcut kişinin biyografisini/fotoğrafını değiştirmemek doğru. 201 yeni / 200 mevcut sinyali korunur. Form uyarısı ve dönüş ekranı bu durumu açıklar. Değişiklik için PUT/düzenleme kullanılır. |
| #22: eski repository isimleri kaldırılmış | Depo içindeki bütün çağrılar yeni metotlara geçirildi ve derleme/testler geçiyor. Bu uygulama yayımlanmış bir Java SDK değil; belgelenmiş dış Java SPI uyumluluk sözü yok. Gerçek bir dış tüketici varsa adapter/deprecation gerekecektir. HTTP API ile repository metodu aynı sözleşme değildir. |
| #22: CoverStorage.read yeni implementasyon şartı | Depodaki somut implementasyon yeni sözleşmeyi karşılıyor. Harici implementasyon kanıtı yok. Sırf derlensin diye hatayı çalışma zamanına erteleyen boş/default read eklenmedi. Dış SPI yayımlanırsa sürümleme/migration gerekir. |
| #22: alan başına bir doğrulama mesajı | `errors: Map<String,String>` mevcut istemci sözleşmesi. Bütün kurallar çalışır, hatalı istek reddedilir; bir alanın bütün mesajlarını listeleme sözü yok. List<String> değişikliği API/JS sözleşmesi değişikliği olurdu. Çoklu mesaj gereksiniminde sürümlü değişiklik yapılmalı. |
| #21: açıklamaya 2000 sınırı eklenmeli | 2000 kaynak edit ekranının HTML maxlength değeridir. C# BookEditDTO/BookService/DB aynı sunucu sınırını tanımlamıyor; create ekranı da aynı sınırı kullanmıyor. Java API'ye evrensel sınır uydurmak uzun eski veriyi reddedebilir. Uzun açıklamayı kesmeden güncelleme testi eklendi. Java formunda edit sınırı tekrarlanmadı; bilinçli UI farkı belgelendi. İstek kaynak limiti üretim öncesi ayrıca ele alınmalı. |

## Açık güvenlik konusu

#21 ve #22'nin giriş/yetki bulguları **gerçek ve açık**. Tekrarlanan başlıklar aynı eksikliğin farklı uçlarını
anlatıyor. Kaynak C#'ta da yönetim için gerçek authentication/authorization katmanı bulunmadı;
`UseAuthorization()` tek başına kullanıcı/rol politikası oluşturmaz.

Dönüşüm tesliminde yeni kullanıcı modülü eklemek yerine kapsam ayrı tutuldu. Varsayılan sunucu adresi
`127.0.0.1` yapıldı: uygulama istemeden bütün ağ arayüzlerine açılmaz. Bu **yetkilendirme düzeltmesi değildir**;
aynı makinede API'ye ulaşabilen istemci yazma işlemi yapabilir. `SERVER_ADDRESS` ile dış erişim açmak
ayrıca güvenlik/dağıtım tasarımı gerektirir. Mevcut sürüm yerel değerlendirme demosudur.

## C#–Java karşılaştırmasında özellikle not edilmesi gerekenler

- Java pasif kitabın hem güncellenmesini hem kaldırılmasını engelliyor; kaynak servisler yalnızca !Deleted arıyor.
- C# create DTO'daki AuthorId/CategoryId zaten int?; bütün nullable değişimini yeni buluş gibi anlatmıyoruz.
- `ShortContent` bazı kaynak DTO/view model'lerinde var ama Book entity'sinde, kalıcılık eşlemesinde ve
  iş akışında kullanılmıyor. Hedefte kullanılmayan alan taşınmadı. Kısa açıklama ise `ShortDescription`:
  açıklamadan 500 karakter + üç nokta üretilir; API ve katalog önizlemesinde korunur.
- JSON sözleşmesi eski MVC IResult/DataResult sarmalayıcısını birebir kopyalamıyor; HTTP durum kodları ve DTO/ProblemDetail kullanıyor.
- Yazar/kategori listesi bütün kitapları içeren ağacı değil özetleri getiriyor; kitaplar detayda sayfalı.
- İlişki/silme/tekrar kuralları korunurken dosya sırası, metin normalizasyonu ve sayfalama bilinçli değişti.

Kaynak kodu değiştirmedik. Yerel fark denetimi `UI.Web`, `Core`, `Business`, `Data`, `Utilities` ve lisans
üzerinde değişiklik olmadığını kontrol eder. Sonraki #10 doğrulamasında çalışan kaynak C# + SQL Server
ile Java + PostgreSQL arasında 13 senaryo grubu geçti; tüm girdiler için tam eşdeğerlik iddiası yok.
[Runtime kanıtı](runtime-comparison-evidence.md).
