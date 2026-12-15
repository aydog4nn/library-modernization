# Kitap güncelleme ve soft delete

Güncel birleşik teslim: [süreç ve teknik rapor](teslim-raporu.md) / [PDF](teslim-raporu.pdf). Aşağıdaki tarihli test sayıları ve geliştirme notları ara aşamalara aittir; son kanıt 110 Java testi, 13 runtime grubu ve ayrı PostgreSQL kitap ekleme yarışıdır.

İlgili iş: [#7](https://github.com/aydog4nn/library-modernization/issues/7). Tarih: 2026-12-11.

## Mimari ve kurallar

```text
HTTP PUT → BookController → BookUpdateServiceImpl → Validator + Repository
                                  ↓
                         TransactionTemplate
                                  ↓
                       PostgreSQL + CoverStorage

HTTP DELETE → BookController → BookDeleteServiceImpl → Repository → UPDATE
```

Güncelleme DTO'su yalnızca başlık, yayın yılı, mevcut yazar/kategori kimlikleri ve açıklamayı taşır. Kitap kimliği URL'den gelir. Kapak ayrı multipart parçasıdır; istemci doğrudan dosya yolu gönderemez.

- Düzenlenecek/silinecek kitap aktif ve silinmemiş olmalı; aksi durumda `404`.
- Güncellemede başlık/yıl/ilişkiler zorunlu. Yıl 1800 ile mevcut yıl arasında olmalı.
- Seçilen yazar ve kategori mevcut, aktif ve silinmemiş olmalı.
- Tekrar başlık kontrolünde kitabın kendi kimliği dışlanır; silinmemiş başka kitapla çakışma `409`. Pasif ama silinmemiş kitap da tekrarı engeller.
- Başlık kenarlarındaki boşluklar temizlenir. Kitap başlığında tekrar kontrolü de açık `translate + lower` I/İ/ı/i eşlemesini kullanır; diğer Unicode/collation kurallarının bütünüyle eşit olduğu varsayılmaz.
- PUT düzenlenebilir alanları birlikte ister. `description=null` veya açıklamanın gönderilmemesi mevcut açıklamayı temizler. PATCH uygulanmadı.
- Soft delete `deleted=true`, `active=false` yapar. Yazar/kategori ve kapak korunur. FK cascade tetiklenmez; SQL DELETE yapılmaz.

## Kapak işleminin sırası

```text
İstek ve yeni resim doğrulanır
    ↓
Ön kontrol: kitap, başlık ve ilişkiler
    ↓
Yeni dosya DB transaction dışında hazırlanır
    ↓
Transaction: kurallar tekrar kontrol edilir, kitap yeni dosyaya bağlanır
    ↓
DB commit
    ├── Başarılı → eski dosya silinir
    └── Başarısız → yeni dosya temizlenir, eski dosyaya dokunulmaz
```

Yeni kapak yoksa mevcut dosya yolu korunur. Dosya kuralları eklemeyle ortak `CoverStorage` üzerinden uygulanır: gerçek resim/uzantı uyumu, 5 MiB ve 20 megapiksel sınırı.

`TransactionTemplate`, commit sınırını servis kodundan görmemizi sağlar. `REQUIRES_NEW` bağımsız commit sınırı oluşturur; ileride bu servis daha geniş bir işleme katılacaksa bu tercih yeniden değerlendirilmeli. Metin güncellemesi de aynı servis akışını kullanır. `SERIALIZABLE` seçildi; çakışmada geri alma ve yeniden deneme maliyeti vardır.

**Sınır:** Dosya sistemi ve PostgreSQL ortak transaction değildir. Ani süreç kapanması, belirsiz commit sonucu veya silme hatasında mutlak atomiklik yoktur. Commit sonrası eski dosya silinemiyorsa başarılı kitap güncellemesi korunur ve hata loglanır; orphan dosya kalabilir. Rollback sonrası yeni dosya silinemiyorsa asıl hata korunur, temizlik hatası loglanır. Kalıcı temizlik kuyruğu/uzlaştırma işi henüz yoktur.

## Kaynak C# uygulamasından farklar

Kaynaklar: [BookService](../Business/Services/BookService.cs), [BooksController](../UI.Web/Controllers/BooksController.cs).

- Kaynağın güncelleme sorgusu yalnızca `!Deleted` kontrol eder; Java ayrıca aktiflik ister. Bu bilinçli erişim kuralı farkıdır.
- Kaynakta kapak değişiminde eski dosya DB işlemi tamamlanmadan silinebilir. Java eski dosyayı commit sonrasına bırakır.
- Seçilen yazar/kategori için Java açık kullanılabilirlik kontrolü yapar; hatayı foreign key ihlaline bırakmaz.
- Java kontrollü JSON durumları üretir; kaynak MVC ekranına yönlendirme yapar.

## Doğrulama

H2 + geçici dosya sistemi: toplam 48 test geçti. Bunun 4'ü soft delete, 7'si metin/ilişki güncellemesi, 8'i kapak güncellemesi için eklendi. Diğer 29 test mevcut ekleme/sorgu davranışlarını kontrol eder.

Kapak testlerinde başarılı değişim ve commit sonrası eski dosya silme sırası, kapaksız PUT, geçersiz resim, dosya yazma hatası, commit öncesi hata sonrası geri alma, eski/yeni dosya temizleme hataları ve olmayan kitap kontrol edildi. Test hataları yapay olarak oluşturuldu; üretimdeki her commit/ağ arızasını temsil etmez.

Gerçek PostgreSQL'de ayrıca HTTP üzerinden metin güncelleme, tekrar başlık, geçersiz ilişki ve soft delete doğrulandı. Kapaklı kontrol ayrı geçici upload klasöründe yürütülür; deneme kaydı kontrol sonunda soft delete ile gizlenir. Kullanıcıya ait eski kayıtlara dokunulmaz.

PostgreSQL eş zamanlılık/commit arızası testleri, kaynak C# uygulamasını çalıştırarak birebir karşılaştırma ve dosyaları HTTP ile sunan endpoint bu çalışmada tamamlanmadı. Otomatik testler PostgreSQL migration'ını çalıştırmaz.


13 Aralık inceleme güncellemesi: yeni kapak kendi DB transaction'ı dışında hazırlanır. Ön kontrolden sonra
iş kuralları transaction içinde tekrar kontrol edilir; commit başarısızsa yeni dosya temizliği korunur.
Yayın yılı üst sınırı artık yapılandırılmış Clock üzerinden gelir. Kaynak servisten farklı olarak Java,
pasif kitapların hem güncellenmesini hem kaldırılmasını engeller; görünür kayıtlarla tutarlı yönetim için bilinçli tercihtir.
