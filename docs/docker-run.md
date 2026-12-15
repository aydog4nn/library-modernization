# Docker ile yerel demo

Bu ekleme Java uygulamasını ve ayrı PostgreSQL veritabanını Docker Compose ile çalıştırır. Kaynak C# kodu korunur; eski-yeni çalışma zamanı karşılaştırması için mevcut `runtime-comparison.yml` düzeni ayrı kalır. Kod okuyarak analiz yapan bir aracın Docker'ı otomatik çalıştıracağı varsayılmıyor; bu dosyalar çalıştırma yetkisi/ortamı bulunan inceleyiciye tekrarlanabilir kurulum sağlar.

## Başlatma

Docker Engine/Desktop ve Docker Compose gerekir; host üzerinde Java, Maven veya PostgreSQL kurulması gerekmez. Komutları depo kökünde çalıştırın:

```sh
cp .env.docker.example .env.docker
# .env.docker içindeki LIBRARY_DB_PASSWORD değerini kendi demo parolanızla değiştirin.
docker compose --env-file .env.docker up --build -d --wait
```

Uygulama: **http://127.0.0.1:18088**. Portu `LIBRARY_HTTP_PORT` ile değiştirebilirsiniz. Native Java kurulumu için önceki 8085 portu ve `backend-java/.env` düzeni değişmedi; Compose mevcut yerel PostgreSQL sunucunuzu kullanmaz.

İlk build, taban imajları ve Maven bağımlılıkları için internet ister. Build sırasında normal Java testleri çalışır. Özel gerçek PostgreSQL yarış testi bu build'in parçası değildir; önceki ayrı doğrulaması aynı kapsamda kalır.

## Ne neden eklendi?

```mermaid
flowchart LR
    Host[Tarayıcı: 127.0.0.1:18088] --> App[Java 21 JRE / uygulama]
    App -->|Compose DNS: db:5432| DB[PostgreSQL 18]
    App --> Files[(uploads volume)]
    DB --> Data[(db-data volume)]
```

| Dosya/ayar | Görevi ve tercih |
| --- | --- |
| `backend-java/Dockerfile` | Maven/JDK build aşamasında test+JAR üretir; son aşamada JRE ve JAR bulunur. Maven/source/test çıktıları runtime'a kopyalanmaz. |
| `backend-java/.dockerignore` | Build girdilerini Dockerfile, pom.xml ve src ile sınırlar; yerel .env, target, uploads ve editör dosyaları build context'e girmez. |
| `compose.yaml` | App ve DB ağını, sağlık kontrollerini ve kalıcı volume'ları tanımlar. |
| `.env.docker.example` | Yerel demo için kopyalanacak ayar şablonu; gerçek `.env.docker` Git dışındadır. |
| UID/GID 10001 | Uygulama root olmayan kullanıcıyla çalışır; yeni uploads volume'u imajdaki yazılabilir dizin sahibini devralır. |
| `depends_on: service_healthy` | Java başlamadan DB healthcheck'inin geçmesini bekler. Sadece container'ın başlaması DB'nin hazır olduğu anlamına gelmez. |
| App healthcheck | Gerçek kitap liste endpoint'inin HTTP başarısını kontrol eder; JAR sürecinin varlığını yeterli saymaz. |
| Host erişimi | Sadece uygulama portu host loopback'e açılır; DB portu host'a yayınlanmaz. Container içindeki 0.0.0.0 bind ile host'un dış ağa açılması aynı karar değildir. |
| İki named volume | Veritabanı ve yüklenen kapak/fotoğraflar container yaşam döngüsünden ayrı tutulur. |

PostgreSQL 18 imajında veri volume'u `/var/lib/postgresql` konumuna bağlanır; 17 ve öncesinin `/var/lib/postgresql/data` düzenini burada kullanmadım. [Resmi PostgreSQL imajı](https://hub.docker.com/_/postgres), [Compose başlangıç sırası](https://docs.docker.com/compose/how-tos/startup-order/), [Docker multi-stage build](https://docs.docker.com/build/building/multi-stage/).

## Kontrol, log ve durdurma

```sh
docker compose --env-file .env.docker ps
docker compose --env-file .env.docker logs -f app
docker compose --env-file .env.docker down
```

`down` container/ağı kaldırır, named volume'ları korur. Sonraki `up` aynı proje adıyla mevcut veriyi kullanır. `down --volumes` ise bu demo projesinin DB ve görsellerini de siler; normal durdurma komutu olarak kullanılmaz.

### Verileri koruyarak şifre değiştirme

`POSTGRES_PASSWORD` ilk DB oluşturulurken uygulanır. Sonradan `.env.docker` parolasını değiştirirken normal `up` yerine aşağıdaki komutu kullanın:

```sh
sh scripts/rotate_demo_db_password.sh --env-file .env.docker
```

Komut uygulamayı durdurur, DB konteynerini yeni ortam ayarıyla yeniden oluşturur, yerel socket üzerinden DB rolünün parolasını günceller ve uygulamayı yeniden başlatır. Volume silmez. Yeni parola loga veya komut satırına yazılmaz. Bu, resmi PostgreSQL imajının yerel socket yönetim erişimine dayanan yerel demo aracıdır; üretim parola yönetimi değildir. İşlem yarıda kalırsa aynı komut yeniden çalıştırılabilir. DB sağlık kontrolü TCP üzerinden gerçek parola ile bağlantı kurar; ayar ile kayıtlı parola eşleşmiyorsa servis healthy sayılmaz.

### Aynı makinede ikinci kopya

Sabit Compose proje adı kaldırıldı. Varsayılan ad klasör isminden gelir; aynı isimli iki klasör de çakışabileceği için ikinci kurulumda **benzersiz proje adı ve farklı HTTP portu** seçin:

```sh
LIBRARY_HTTP_PORT=18089 docker compose -p library-review-2 --env-file .env.docker up --build -d --wait
```

Bu kurulumun log/durdurma/şifre değiştirme komutlarında da aynı `-p library-review-2` seçeneğini kullanın. Volume'lar proje adına göre ayrılır. Önceki sabit `library-modernization` projesinde veri varsa ona erişmek için `-p library-modernization` kullanın; proje adını değiştirmek eski veriyi taşımaz veya silmez.


## Test ve kapsam

Docker motoru bu Mac'te açılamadığı için gerçek build/çalıştırma doğrulaması 15 Aralık 2026'da GitHub Actions Linux x64 ortamında yapıldı ve geçti. [Başarılı koşu](https://github.com/aydog4nn/library-modernization/actions/runs/49595790658), test edilen commit `e840ca7f1bf92d39385ada1f737d1e36d4008988`. `container-smoke.yml` şunları kontrol etti:

1. Compose modelinin geçerliliği ve testleri içeren imaj build'i.
2. App/DB healthcheck'leri ve gerçek API/medya smoke akışları.
3. App sürecinin UID 10001 ile çalışması.
4. Container'lar kaldırılıp volume'lar korunarak yeniden oluşturulduğunda fiziksel DB kayıtlarının ve yüklenen dosya hash'lerinin aynı kalması.

Gerçek sonuç: imaj build'inde 110 Java testi geçti (111 toplam / 1 özel PG testi atlandı); container'daki uygulamada 10 smoke grubu geçti; app UID 10001 olarak çalıştı. DB ve app container'ları kaldırılıp yeniden oluşturulduktan sonra fiziksel satır toplamı ve kapak/fotoğraf SHA-256 listesi değişmedi; iki servis healthy oldu.

İnceleme artifact'ında `compose-status.txt` ve `compose.log` bulunur; 7 gün saklanır. Bu ölçüm AMD64 Linux içindir, ARM Mac'te yerel çalıştırma kanıtı değildir. C# karşılaştırmasının 13 Aralık'taki 13 grubu ayrı kanıt olarak korunur.

## Kabul edilen maliyetler ve sınırlar

- İmaj indirme/build süresi, Docker disk/RAM kullanımı ve image güncelleme takibi eklenir. Runtime'a ayrı curl sağlık kontrolü aracı eklendi.
- Temurin/Maven/PG etiketleri uyumlu sürüm ailesini seçer; immutable digest sabitlemesi ve tam bit eşdeğer build iddiası yok.
- Resmi PostgreSQL imajı POSTGRES_USER değerini bootstrap yönetici rolü olarak oluşturur. Bu küçük, atılabilir yerel demoda app aynı DB rolünü kullanır. Üretim için ayrı migration/runtime kullanıcıları ve dar yetkiler gerekir.
- Parola ortam değişkeniyle verilir; bu bir secret manager değildir. Örnek değerler gerçek ortamlar için kullanılmaz.
- Sağlık kontrolü bir izleme/otomatik kurtarma sistemi veya sürekli DB erişim garantisi değildir.
- Kullanıcı girişi/rol denetimi, HTTPS, yedekleme, merkezi log/metric ve üretim deployment'ı bu eklemeyle tamamlanmaz.
- AMD64 üzerinde gerçek çalıştırma ölçülür. Platform sabitlenmedi; ARM uyumluluğu yalnız tag adından kanıtlanmış sayılmaz.

## Kaynağı paylaşma

Docker imajlarını, `.git` dizinini, yerel `.env` dosyalarını, target/bin/obj çıktılarını mail arşivine eklemeyin. Kaynak incelemesi için GitHub erişimi veya yalnızca sürüm kontrollü dosyalardan oluşan kaynak ZIP'i yeterlidir. Dockerfile/Compose bu kaynakların içinde bulunur; alıcı imajı kendi ortamında oluşturabilir.
