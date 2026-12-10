# Yerel PostgreSQL ortamı

İlgili iş: [#4](https://github.com/aydog4nn/library-modernization/issues/4). Karar gerekçesi: [ADR 001](adr/001-postgresql-development-database.md).

## Ortam seçimi

2026-12-09 tarihinde Mac üzerinde Postgres.app ile çalışan **PostgreSQL 18.1 / ARM64** bulundu. Docker Desktop uygulaması çalıştırılabilir dosya eksikliği nedeniyle açılamadı. Bu adım için ikinci bir PostgreSQL kurulumu yerine mevcut sunucuda projeye özel veritabanı ve kullanıcı hazırlamayı seçtik. Docker, PostgreSQL kullanmak için zorunlu değil; ileride tekrar üretilebilir konteyner kurulumu ayrıca eklenebilir.

Bu ortam, diğer projelerin veritabanlarından ayrı tutulur:

| Ayar | Değer |
| --- | --- |
| Sunucu | `127.0.0.1:5432` |
| Veritabanı | `library_modernization` |
| Kullanıcı | `library_dev` |
| Bağlantı | `jdbc:postgresql://127.0.0.1:5432/library_modernization` |
| Yerel bağlantı dosyası | `backend-java/.env` — Git dışında |

`library_dev`, yalnızca bu iş için açılan veritabanının sahibidir; superuser, veritabanı oluşturma ve rol oluşturma yetkileri verilmez. Bu kullanıcı ileride migration çalıştıracak. Üretimde migration ve uygulama kullanıcılarının ayrı yetkilerle yönetilmesi ayrıca değerlendirilmelidir.

Şifre rastgele üretilir ve `.env` dosyasında tutulur; dosya sahibi dışında okuma/yazma izni verilmez. `.env` şifreli bir kasa değildir. Yerel PostgreSQL'in bağlantı doğrulama kuralları bu adımda değiştirilmez; bağlantının başarılı olması tek başına sunucunun şifre doğrulaması yaptığını göstermez.

## Bu adım neyi yapar?

Boş bir PostgreSQL veritabanı hazırlar. Kaynak C# uygulamasının SQL Server yapılandırmasını veya başka projelerin verilerini değiştirmez. Mevcut SQL Server verilerini taşımaz.

Java uygulaması henüz PostgreSQL'e uyarlanmadı. JDBC ve Flyway bağımlılıkları, entity türleri ve migration dosyası sonraki adımda değiştirilecek. `.env` dosyası da Spring tarafından kendiliğinden yüklenmez; sonraki çalıştırma adımında ortam değişkenleri olarak sağlanacak.

## Kontrol

Postgres.app açıkken, proje kökünden şifreyi ekrana yazmadan bağlantıyı kontrol etmek için:

```sh
(
  set -a
  . backend-java/.env
  set +a
  PGPASSWORD="$DB_PASSWORD" /Applications/Postgres.app/Contents/Versions/18/bin/psql \
    -X -w -h 127.0.0.1 -U "$DB_USERNAME" -d library_modernization \
    -c 'SELECT current_database(), current_user;' \
    -c 'SHOW server_encoding;'
)
```

Yalnızca kendi hazırladığımız yerel `.env` dosyası bu şekilde yüklenir. Sunucu kapalıysa Postgres.app üzerinden başlatılır. Bu PostgreSQL sunucusunu durdurmak aynı sunucuyu kullanan diğer projeleri de etkiler.

Şema, UTF-8/Türkçe metinlerin gerçek kayıt/okuma davranışı, foreign key'ler ve transaction testleri henüz bu adımla doğrulanmış olmaz.
