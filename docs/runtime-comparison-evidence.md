# Çalışan C# ve Java karşılaştırma kanıtı — #10

13 Aralık 2026. **13/13 senaryo grubu başarılı.**

- [Başarılı GitHub Actions koşusu](https://github.com/aydog4nn/library-modernization/actions/runs/49149905087), test edilen commit `e9296aa669fb3833c420db8a2d40dd036cd262c8`.
- Linux x64 / Ubuntu 24.04: kaynak .NET 8 + SQL Server 2022; Java 21 + PostgreSQL 18.
- Kaynak C# uygulaması derlendi; orijinal EF Core migration'ları boş SQL Server DB'ye uygulandı.
- Java Maven verify: 111 test bulundu; 110 geçti, özel PostgreSQL yarış testi env verilmediği için atlandı.
  O özel test Mac'te PostgreSQL 18.1 üzerinde ayrıca çalıştırılıp geçti; [#6 kanıtı](postgresql-concurrency.md).
- İş kuralları gerçek HTTP istekleriyle çalıştırıldı. SQL okuma yardımcıları yalnızca fiziksel son durumu karşılaştırdı.
- Geçici veritabanları/container'lar kullanıldı; gerçek kullanıcı verisi ve yerel .env kullanılmadı.
- JSON/Markdown sonuçları ve loglar Actions artifact'ında 7 gün saklanır; bu dosya özetin kalıcı kaydıdır.

```mermaid
flowchart LR
    Case[Ortak örnek ve beklenen sonuç] --> CSharp[Kaynak Razor HTTP formları]
    Case --> Java[Java REST HTTP API]
    CSharp --> SQL[SQL Server: orijinal EF migration]
    Java --> PG[PostgreSQL: Flyway]
    SQL --> Compare[İş alanları + ilişkiler + active/deleted karşılaştırması]
    PG --> Compare
    Compare --> Report[Korunan davranış / açıkça belirtilen fark]
```

# C# / Java runtime karşılaştırması

Kaynak C# değiştirilmeden .NET 8 + SQL Server; Java 21 + PostgreSQL. İşlemler HTTP üzerinden.
Kimlik ve oluşturma zamanı eşitliği beklenmez; iş alanları, ilişkiler ve soft delete bayrakları karşılaştırılır.

| Senaryo | Sonuç | Tür | Açıklama |
| --- | --- | --- | --- |
| Yeni kitap ve inline yazar/kategori oluşturma; mevcut ilişkileri kullanma | PASS | korundu |  |
| Görünür kitap listesi | PASS | korundu |  |
| Detay ve 255/2000 karakteri aşan Türkçe metin | PASS | korundu |  |
| İlişkili kitapların sunulması | PASS | bilinçli arayüz farkı | Kaynak controller hesaplar fakat Razor ekranı göstermez; Java API ilişkili kitapları sunar. |
| Başlık/açıklama/yazar araması, yıl/ilişki filtresi ve filtreli sayfalama | PASS | korundu |  |
| Tekrar başlık ve geçersiz ilişki reddi; yan etki olmaması | PASS | korundu |  |
| Bulunamayan kayıt | PASS | HTTP sözleşmesi farklı | C# listeye yönlendirir; Java API 404 döner. |
| Kitap güncelleme ve uzun açıklamayı koruma | PASS | korundu |  |
| Yazar biyografisi ve kategori güncelleme | PASS | korundu |  |
| Görünür kitabı olan yazar/kategori silinememesi | PASS | korundu |  |
| Soft delete, fiziksel satırları koruma ve artık boş ilişkileri kaldırma | PASS | korundu |  |
| Başarısız inline kitap isteğinde atomiklik farkı | PASS | bilinçli iyileştirme | C# ayrı ilişki commitleri bırakır; Java kitap+yazar+kategoriyi birlikte geri alır/önceden reddeder. |
| Sunucuda yayın yılı doğrulaması | PASS | bilinçli iyileştirme | Kaynak HTML min alanı doğrudan HTTP isteğini engellemez; Java 1800..iş yılı kuralını sunucuda uygular. |

Kapsam sınırı: bu sonlu senaryo kümesi tam biçimsel eşdeğerlik veya yük testi değildir.
Görsel güvenliği, tüm kültür/collation kombinasyonları, authentication ve üretim dağıtımı bu karşılaştırmanın kapsamı dışındadır.

## Test sırasında düzeltilenler ve öğrenilenler

1. İlk koşu container sağlık kontrolündeki tırnak biçiminden durdu; uygulama testine gelmeden düzeltildi.
2. Linux/Java 21 koşusunda Türkçe `i/İ` içeren tekrar kitap başlığı testi başarısız oldu. Spring Data'nın
   türetilmiş IgnoreCase sorgusuna güvenmek yerine yazar/kategoriyle aynı açık SQL `translate + lower`
   karşılaştırması kitap başlıklarına da uygulandı. `I/İ/ı/i` varyantları artık aynı kabul edilir.
   Bu, bütün Unicode veya SQL Server collation kurallarının birebir taşındığı anlamına gelmez.
3. Linux saatinin ürettiği nanosaniye değerini DB'nin sakladığı mikrosaniyeli değerle karşılaştıran test
   başarısızdı. Üretim kodu zamanı değiştirmiyordu. Test, güncelleme öncesi DB'den okunan zamanı
   güncelleme sonrası DB değeriyle karşılaştıracak şekilde düzeltildi; "oluşturma tarihi korunur" kuralı gevşetilmedi.
4. Karşılaştırmanın ilk beklentisi kaynak detay ekranında ilişkili kitapların gösterildiği yönündeydi.
   Çalıştırma ve Razor incelemesi bunun yanlış olduğunu gösterdi: controller hesaplıyor, view göstermiyor.
   Kaynak değiştirilmedi; bu fark testte açıkça assert edildi ve Java'nın sunum farkı olarak kayda geçti.
5. Kaynakta başarısız tekrar kitap isteği yeni inline yazar/kategoriyi bırakabiliyor; Java'da bırakmıyor.
   Kaynak doğrudan HTTP ile yıl=0 kabul ederken Java sunucu kuralıyla 400 döndürüyor. İki fark da
   yalnızca kaynak okumasından çıkarılmadı; çalışan uygulamalar üzerinde doğrulandı.

## Kapsam sınırı

13 gruptaki davranışlar karşılaştırıldı; tüm endpoint/giriş/kültür kombinasyonları veya üretim koşulları
kanıtlanmış sayılmaz. Gerçek SQL Server verilerini PostgreSQL'e aktarma/ID koruma yapılmadı.
Kimlik sayıları ve oluşturma zamanı iki bağımsız DB'de aynı olmak zorunda değil; iş alanları/ilişkiler/bayraklar
karşılaştırıldı. Görsel güvenliği ve hata temizliği Java entegrasyon testleriyle ayrıca ele alındı.

Tekrarlama düzeni: [verification/README.md](../verification/README.md).
