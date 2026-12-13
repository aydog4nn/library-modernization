# Gerçek PostgreSQL eş zamanlı kitap ekleme testi — #6

13 Aralık 2026, PostgreSQL 18.1 (ARM64), yerel geçici veritabanı; Java/Spring uygulaması gerçek HTTP portunda çalıştırıldı.

## Neyi doğruladık?

İki isteğin art arda çalışması yarış koşulunu kanıtlamaz. Teste özel repository aracı,
ikisi de SERIALIZABLE transaction içinde aynı başlığın bulunmadığını okuduktan sonra
iki isteği bir bariyerde buluşturuyor. Üretim koduna bekleme veya test dalı eklenmedi.
Ardından iki istek de kapak, yeni yazar ve yeni kategoriyle kaydetmeye devam ediyor.

```mermaid
sequenceDiagram
    participant A as İstek A
    participant DB as PostgreSQL
    participant B as İstek B
    A->>DB: Başlık var mı? (SERIALIZABLE)
    DB-->>A: Yok
    B->>DB: Başlık var mı? (SERIALIZABLE)
    DB-->>B: Yok
    Note over A,B: Test bariyeri: iki okuma da tamamlandı
    A->>DB: Yazar + kategori + kitap; commit
    B->>DB: Yazar + kategori + kitap; commit denemesi
    Note over A,B: Kazananın hangi istek olduğu garanti edilmez
    DB-->>A: Bir işlem commit olur → 201
    DB-->>B: Diğeri serialization failure → rollback → 409
    Note over B: Kaybeden işlemin kapak dosyası temizlenir
```

## Gerçek sonuç

- Beş farklı başlık için beş çakışan çift: 10 multipart HTTP isteği, her çiftte tam bir 201 ve bir 409.
- Her çiftin ardından aynı isteğin tekrarı da 409: toplam 15 HTTP isteği.
- Her turda fiziksel SQL satır sayıları kontrol edildi; sonunda 5 kitap, 5 yazar, 5 kategori.
- Diskte yalnızca commit edilen kitaplara ait 5 kapak kaldı; artık dosya yok.
- Flyway V1 sıfır veritabanına uygulandı, Hibernate şemayı validate etti.
- Test bitiminde yalnızca bu çalıştırma için oluşturulan DB, kullanıcı ve geçici görseller temizlendi.
- Normal Maven verify: 109 test geçti, bu özel test ortam değişkeni yokken atlandı (110 toplam / 1 skipped).
- Ayrı PostgreSQL çalıştırması: özel test geçti (1 test; içinde 5 yarış turu).

## Tekrarlama

Yerel PostgreSQL ve DB/rol oluşturabilen yerel kullanıcı gerekir. Uygulamanın .env dosyası okunmaz;
script kendi rastgele parolalı, superuser olmayan test kullanıcısını oluşturur.

```sh
python3 scripts/test_postgres_concurrency.py --pg-bin /Applications/Postgres.app/Contents/Versions/18/bin
```

psql PATH'teyse --pg-bin gerekmez. İsteğe bağlı --offline ve --maven-repo-local seçenekleri vardır.
Test yalnızca localhost/127.0.0.1 üzerinde library_concurrency_* adlı DB'leri kabul eder.

## Sonuç ve sınır

İlk koşuda mevcut transaction/temizlik/hata çevirme kodu bu yarışı geçti. Daha sonra #10 Linux
doğrulamasında başlık kontrolüne açık Türkçe harf eşlemesi eklendi; aynı PostgreSQL testi yeniden çalıştırıldı ve geçti.
SERIALIZABLE işlemleri sıraya koyan bir mutex değildir: veritabanı bazı çakışmaları reddeder.
409 alan istemci yeniden deneyebilir; otomatik yeniden deneme eklenmedi. Kimlik dizilerinde boşluk olması normaldir.

Bu bir yük veya performans testi değildir. Kitap güncelleme/silme yarışları, farklı kitaplarla aynı
yazarın eş zamanlı oluşturulması ve süreç çökmesi sonrası dosya uzlaştırması bu testin kapsamı değildir.

Son güncel normal test koşusu: 110 başarılı, özel PostgreSQL testi ayrı (111 toplam / 1 skipped). Önceki 109 sayısı yeni harf eşleme testi eklenmeden önceki koşudur.
