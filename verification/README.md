# C# / Java çalışma zamanı karşılaştırması — #10

Bu düzen kaynak C# uygulamasını **değiştirmeden** çalıştırır. `SourceDatabase` yalnızca orijinal
EF Core migration'larını uygular ve test sonunda fiziksel veriyi okur; iş işlemlerini yapmaz.
Ekleme/güncelleme/silme istekleri kaynak Razor controller'larına HTTP formu olarak gider.
Java tarafında aynı işlemler REST API üzerinden PostgreSQL'e uygulanır.

## Ortam

- GitHub Actions `ubuntu-24.04`, Linux x64; .NET 8, Java 21.
- SQL Server 2022 Developer, yalnızca geçici test amacıyla; PostgreSQL 18.
- Aynı örnek alan değerleri, ayrı ve sıfır veritabanları; mevcut kullanıcı verisi kullanılmaz.
- Kaynak C# bağımlılık sürümleri değiştirilmez. Java'nın mevcut Maven testleri de çalışır.
- Test hesabı bilgileri yalnızca bu geçici ortamın herkesçe görülebilir demo değerleridir;
  gerçek ortamların .env veya GitHub secret değerleri kullanılmaz.

ARM Mac'te SQL Server emülasyonu yerine bu ortam seçildi: Microsoft SQL Server container'larını
Intel/AMD x86-64 Linux üzerinde destekliyor; Rosetta/QEMU desteklenmiyor.
[Microsoft açıklaması](https://learn.microsoft.com/en-us/sql/linux/sql-server-linux-docker-container-deployment?view=sql-server-ver17).
[GitHub service container modeli](https://docs.github.com/en/actions/tutorials/use-containerized-services/create-postgresql-service-containers).

## Senaryolar ve hata ölçütü

- Yeni kitap, inline yeni yazar/kategori, mevcut isimleri kullanma.
- Liste/detay/ilişkili kitaplar; uzun Türkçe açıklama, başlık/açıklama/yazar araması,
  yıl/ilişki filtreleri ve filtreli sayfalama.
- Tekrar kitap, geçersiz ilişki, olmayan detay.
- Kitap, yazar biyografisi, kategori güncelleme; bağlı ilişkileri silme engeli.
- Kitap soft delete ve sonrasında boş ilişkileri kaldırma; fiziksel satırları koruma.
- Bilinçli fark: kaynak controller ayrı ilişki commitleri bırakabilir; Java başarısız kitap isteğinde
  ilişki bırakmaz. Kaynakta doğrudan HTTP ile yıl=0 kabul edilebilir; Java sunucuda reddeder.

Korunacak davranış farklıysa iş başarısız olur. Bilinçli farklar için de iki tarafın beklenen farklı
sonuçları assert edilir; her fark otomatik olarak "iyileştirme" sayılmaz.
Kimlik değerleri/zaman damgaları normalize edilir; iş alanları, ilişki isimleri ve bayraklar korunur.

## Çalıştırma ve kanıt

Workflow yalnızca `test/csharp-java-runtime-comparison` test dalına ilgili dosya push edildiğinde
veya elle tetiklendiğinde çalışır. Ana dala deployment yapmaz; yalnızca `contents: read` izni vardır.
20 dakika zaman sınırı, aynı dalda önceki koşuyu iptal etme ve 7 günlük artifact saklama uygulanır.
Başarılı/başarısız sonuç tablosu JSON/Markdown, uygulama logları ve Java test raporları artifact olur.

Bu düzen Linux x64 üzerinde çalıştırıldı; 13/13 grup geçti. Koşu bağlantısı, gerçek sonuç tablosu
ve düzeltmeler `docs/runtime-comparison-evidence.md` içinde. Düzenin varlığı tek başına kanıt sayılmadı.

Bu test tüm olası girişler için eşdeğerlik kanıtı değildir. Dosya yükleme güvenliği Java testleriyle ayrıca
kontrol edilir; bütün kültür/collation farkları, performans, süreç çökmesi ve authentication bu kümede yoktur.
