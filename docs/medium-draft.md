# Bir C# uygulamasını Java'ya taşırken asıl neyi dönüştürdüm?

> Yayımlanmamış taslak. Teknik ayrıntılar bu depodaki uygulamaya dayanıyor. Yayımlamadan önce kendi
> anlatımınla düzenle; repo private olduğu için ekran görüntülerini ve paylaşacağın bağlantıları ayrıca seç.

Bir kütüphane uygulamasında kitap eklemek, yazar seçmek ve kategori değiştirmek ilk bakışta küçük işler.
Ben bu akışları ASP.NET Core'dan Spring Boot'a taşırken işin zor kısmının karşılık gelen Java sınıfını
bulmak olmadığını gördüm. Zor olan, eski sistemin hangi davranışını koruduğumu ve hangi davranışını
bilinçli olarak değiştirdiğimi açıklayabilmekti.

Bu çalışma için açık kaynak [LibraryManagement](https://github.com/snurdal/LibraryManagement)
projesini başlangıç aldım. Kaynak kodu ve MIT lisansını korudum. Java uygulamasını geliştirirken önce
akışları, sonra veri modelini, en son da bu davranışların ekranlarını ele aldım.

## Önce çalışan işin sınırını tarif etmek

Bir kitap kaydı yalnızca başlık ve yıldan oluşmuyordu. Bir yazarı, bir kategorisi ve isteğe bağlı kapağı vardı.
Kullanıcı mevcut yazarı seçebiliyor veya kitap eklerken yeni yazar oluşturabiliyordu. Aynı başlığın yeniden
kaydedilmesi engelleniyor; görünür kitabı olan yazarın silinmesine izin verilmiyordu.

Bunlar, framework değişse bile karar verilmeden kaybolmaması gereken iş kurallarıydı. Controller'ı
okumak tek başına yeterli değildi: kontrolün bir kısmı serviste, bir kısmı form modelinde, dosya işlemleri
ise başka bir yerdeydi. Bu nedenle her akış için giriş, doğrulama, veri değişikliği, hata ve yanıtı ayrı yazdım.

Burada kullandığım kavram **davranış eşdeğerliği**: aynı iş girdisinin aynı anlamdaki sonucu üretmesi.
İki dildeki kodun benzemesi bu eşdeğerliği kanıtlamıyor. Eski sistemin davranışını testlerle kaydetmeye
characterization testing deniyor; bu çalışmada kaynak uygulamayı çalıştırmadığım için Java testlerimi
kaynağın çalıştırılmış davranışının kanıtı gibi sunmadım.

## Katmanları taşımak, her dosyayı birebir kopyalamak değildi

Kaynak uygulama ASP.NET Core MVC, Business servisleri, repository/UnitOfWork, EF Core ve SQL Server
kullanıyordu. Hedefte Spring MVC, servis sözleşmeleri, Spring Data JPA ve PostgreSQL kullandım.

```text
Tarayıcı → Page Controller → Sorgu servisi → Repository → PostgreSQL
                              ↓
                           Yanıt DTO → Thymeleaf → HTML

Form → küçük JavaScript katmanı → REST Controller → Yazma servisi
                                                     ↓
                                             Transaction + dosya deposu
```

Bu hâlâ tek uygulama olarak dağıtılan bir monolit. Dosya adının sonunda Service olması o sınıfı mikroservis
yapmıyor. Bu ölçek için ayrı süreçler ve mesaj aracısı eklemek, çözmeye çalıştığım dönüşüm probleminden
çok dağıtık sistem işletme problemi yaratacaktı.

Servis interface'lerini kullandım; ama bunu “interface yoksa mimari kötüdür” diye savunmuyorum.
Controller'ın iş sözleşmesine bağlanmasını ve sorumlulukların okunmasını istedim. Karşılığında daha çok
dosya ve gezinme maliyeti oluştu. Tek görevi olan mapper/validator için ayrıca interface üretmedim.

## AuthorId nereye gitti?

C# modelinde hem `AuthorId` hem `Author` görmek ilk başta Java'da da ikisini taşımam gerektiğini
düşündürüyordu. Java entity'sinde nesne ilişkisini tuttum:

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "author_id", nullable = false)
private Author author;
```

Bu, veritabanındaki foreign key'in kaybolduğu anlamına gelmiyor. Hibernate ilişkiyi `author_id` sütununa
eşliyor. İkinci bir yazılabilir kimlik alanı ekleseydim nesne ve kimliğin birbirinden kopmamasını da
sağlamam gerekecekti. İstek DTO'sunda `authorId` bulunması ise farklı bir sorumluluk: kullanıcı ilişkiyi
kimlikle seçiyor, servis ilgili yazarı bulup entity'ye bağlıyor.

Entity'yi doğrudan JSON olarak döndürmek yerine DTO kullandım. Böylece veritabanı modelinin tamamını
API sözleşmesine çevirmedim; lazy ilişkileri ve döngüsel referansları dışarıya taşımayı sınırladım.

## Veritabanını değiştirmek ek bir dönüşümdür

Mac ortamımda PostgreSQL hazırdı. SQL Server'ı kullanmaya devam etmek daha az değişken anlamına
gelebilirdi; PostgreSQL seçmek ise yerel geliştirmeyi kolaylaştırdı. Bu kararın ücretsiz olmadığını not ettim.

Örneğin `nvarchar(max)` alanının Java tarafında sessizce 255 karaktere düşmemesi gerekiyordu.
Kimlik üretimi, tarih ve boolean alanları, foreign key davranışı ve indeksler yeniden incelendi.
Türkçe `I/İ/ı/i` eşleşmesinde kaynak collation davranışını otomatik kazanmadım; hedef arama davranışını
ayrıca tanımlayıp kontrol ettim.

Flyway ile sürümlü SQL kullandım; Hibernate'i şemayı kendi kendine değiştirmesi yerine doğrulaması için
ayarladım. Bu yaklaşım migration dosyası yazma disiplini istiyor; karşılığında şemanın nasıl oluştuğu depoda
okunabiliyor. Mevcut SQL Server verilerini taşıma işi bununla kendiliğinden çözülmüyor.

## Küçük CRUD'da bile performans kararı var

Kaynak aramada bütün eşleşmeler alınıp sonra bellekte sayfa seçiliyordu. Java'da sayfalamayı veritabanına
taşıdım. Buradaki fark, aynı on iki kitabı göstermekten önce on bin kaydı uygulama belleğine almak zorunda
kalmamak. Sabit sıralama ve sayfa boyutu üst sınırı da ekledim.

Bu tek başına arama performansını garantilemiyor. Büyük offset veya metin araması yine pahalı olabilir.
Ayrıca her kitabın yazarını ayrı sorguyla yüklemek N+1 problemi doğurabilir. Gereken ilişkileri fetch planıyla
yüklemek ve yazar/kategori listelerinde yalnızca özet alanlarla kitap sayısını almak bu yüzden önemliydi.

## En öğretici sınır: veritabanı ve dosya sistemi

Kitap kapağını değiştirdiğimde iki kaynak değişiyor: veritabanındaki dosya yolu ve diskteki resim.
Bunlar aynı transaction'ın parçası değil.

Eski resmi önce silip DB güncellemesi başarısız olursa, veritabanı artık var olmayan bir dosyayı gösterebilir.
Bu nedenle yeni görseli kendi DB transaction'ım açılmadan doğrulayıp diske hazırlıyorum. DB içinde
kuralları tekrar kontrol edip kaydı değiştiriyorum; eski resmi commit sonrasında siliyorum. DB işi başarısızsa yeni dosyayı temizlemeyi deniyorum.

Bu bir **compensating cleanup** yaklaşımı. Dosya sistemiyle veritabanına ortak atomiklik kazandırmıyor.
İşlem aniden kapanırsa yetim dosya kalabilir; temizlik de başarısız olabilir. Daha büyük bir sistemde kalıcı
uzlaştırma veya farklı bir depolama tasarımı gerekir. Spring'in deklaratif ve programatik transaction
seçenekleri bu iş sınırını kurmaya yardımcı oluyor; [transaction belgeleri](https://docs.spring.io/spring-framework/reference/data-access/transaction.html)
seçeneklerin ayrımını açıklıyor.

Soft delete de benzer bir trade-off. Satırı fiziksel silmemek ilişkileri koruyor; ama veri birikiyor, bütün
sorguların görünürlük filtresini unutmaması gerekiyor. Foreign key'deki cascade, flag güncellemesiyle
çalışmıyor; fiziksel silme ve soft delete aynı kavram değil.

## Arayüzü neden ayrıca bir SPA yapmadım?

Kaynak Razor kullanıyordu. Java'da [Thymeleaf](https://www.thymeleaf.org/doc/tutorials/3.1/usingthymeleaf.html)
ile sunucuda HTML üretmeye devam ettim. Liste ve detayları controller hazırlıyor; yönetim formları mevcut
REST API'lerine küçük bir JavaScript katmanından gidiyor.

Bu seçim ayrı bir Node build'i ve istemci durum yönetimi gerektirmedi. Karşılığında filtreler sayfayı
tekrar yüklüyor, yazma işlemleri JavaScript istiyor. Formda düğmeyi kilitlemek çift tıklamayı azaltıyor;
ancak gerçek idempotency anahtarı veya ağda tam bir kez işlem garantisi sağlamıyor. Bağlantı koparsa
kayıt tamamlanmış olabileceği için otomatik tekrar göndermiyorum.

## İnceleme araçlarının söylediği her şey aynı türde bulgu değil

Graphify incelemesinde dosya I/O'sunun açık transaction'ı uzattığı bulgusunu uygulamayı değiştirerek ele aldım.
Birleşen noktalı Türkçe arama girdisi, saat dilimine bağlı yayın yılı ve her ekranda tekrar indirilen resimler de
somut test/düzeltme konuları oldu. Ancak “açıklama mutlaka 2000 karakter olmalı” önerisini kaynağa bakmadan
uygulamadım: sınır eski edit ekranında vardı; ilgili DTO, servis ve veritabanı bunu evrensel bir sunucu kuralı
olarak uygulamıyordu. Bir aracın önerisini kabul etmek de reddetmek de kod ve gereksinim kanıtı istemeli.

## “Bitti” derken neyi kastettim?

Güncel Linux derlemesinde 110 test geçti ve çalıştırılabilir JAR oluştu. H2 testlerine ek olarak çalışan JAR'ı yerel
PostgreSQL'e bağlayıp on akış grubunu tekrar çalıştırılabilir bir komutla kontrol ettim. Tarayıcıda kayıt,
düzenleme, fotoğraf yükleme, sahte görselin reddedilmesi, silme engeli ve mobil düzeni de denedim.

Sonradan kaynak C# + SQL Server ile Java + PostgreSQL'i GitHub Linux x64 ortamında aynı HTTP
senaryolarıyla karşılaştırdım; 13 grup geçti. PostgreSQL'de beş çakışan kitap ekleme çifti de ayrıca geçti.
Bu süreç Türkçe harf eşleme ve DB zaman hassasiyetiyle ilgili iki taşınabilirlik sorununu görünür yaptı.
Ayrıntılı kanıt `runtime-comparison-evidence.md` içinde. Bunlar tüm girdiler için tam runtime eşdeğerliği
veya üretime hazırlık iddiası değil. Kullanıcı/rol kontrolü,
gerçek eş zamanlılık testleri ve mevcut verinin taşınması bu teslimde yok. Kimlik doğrulama olmadan
çalışan yönetim API'sinin dış kullanıma açılmaması gerektiğini de kapsam notuna yazdım.

Bu dönüşümden çıkardığım en yararlı alışkanlık her karara aynı soruları sormak oldu: neyi koruyorum,
neyi değiştiriyorum, neden, alternatif ne ve kanıtım hangi seviyede? Kodun yanına bu cevapları koyduğumda,
projeyi hem açıklamak hem de eksiklerini dürüstçe tartışmak daha kolay oldu.
