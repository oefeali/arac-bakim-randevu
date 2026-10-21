# Yayına alma

Dört yol: **yerel (H2)**, **Render (ücretsiz herkese açık demo)**, **Docker + MySQL**, **herhangi bir Java sunucusu**.

> ⚠️ **`h2` profilini internete açmayın.** Bu profil bilinen demo yönetici parolası ve JWT anahtarıyla gelir (yalnızca yerel geliştirme içindir; başlarken uyarı loglar).
> İnternete açık demo için ayrı, güvenli varsayılanlı **`demo` profili** vardır (aşağıda).

## 1. Yerel geliştirme

```bash
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

Veriler `./data/servisdb.mv.db` dosyasındadır; `verileri-sifirla.bat` (veya `data/` + `uploads/` klasörlerini silmek) sıfırlar.

## 2. Render — ücretsiz, herkese açık demo

[`render.yaml`](../render.yaml) bir Docker web servisi tanımlar (ücretsiz plan, Frankfurt bölgesi). **Demo profili** ile çalışır:

| Özellik | Davranış |
|---|---|
| Ziyaretçi girişi | **“Misafir olarak dene”**: her ziyaretçiye ayrı, geçici, **yalnızca müşteri** yetkili hesap + örnek veri. Yönetici yetkisi verilemez. |
| Kimlik bilgileri | **Bilinen/varsayılan parola yok.** `JWT_SECRET` her dağıtımda Render tarafından rastgele üretilir. Yönetici hesabı **yoktur** (aşağıdaki isteğe bağlı değişkenlerle açılır). |
| Veritabanı | Bellekte (H2). Kalıcı veri yok; uyku/yeniden dağıtım sonrası temiz örnek veriyle açılır. |
| Dosya yükleme | Misafire kapalı; kayıtlı hesaplar yükleyebilir ama disk geçicidir (`/tmp`). |
| Sınırlar | IP başına saatte 5 misafir oturumu, aynı anda en fazla 150 misafir hesabı, misafir başına 4 araç / 4 aktif randevu, IP başına dakikada 30 giriş denemesi, saatte 20 kayıt. |
| Temizlik | Süresi dolan (6 saat) misafirler verileriyle birlikte 10 dakikada bir silinir. |

**Adımlar**

1. Depoyu GitHub'a gönderin (özel de olabilir). Render hesabınızı GitHub'a bağlayın.
2. Render → **New → Blueprint** → depoyu seçin → **Apply**. İlk dağıtım birkaç dakika sürer (Docker imajı derlenir).
3. Bitince `https://<servis-adı>.onrender.com/actuator/health` → `{"status":"UP"}` dönmeli; ana sayfada **Misafir olarak dene** görünmeli.
4. Adresi README'ye ve GitHub deposunun *Website* alanına yazın.

**İsteğe bağlı** (Render panelinde *Environment*; değerleri depoya YAZMAYIN):

| Değişken | Ne için |
|---|---|
| `SITE_CONTACT_EMAIL` | Gizlilik/KVKK sayfasındaki iletişim e-postası |
| `APP_ADMIN_EMAIL` + `APP_ADMIN_PASSWORD` | Demoda yönetici hesabı isterseniz. **Güçlü, benzersiz** bir parola kullanın; yönetici giriş ekranı internete açıktır (giriş denemeleri sınırlıdır). |
| `SWAGGER_ENABLED=false` | API dokümantasyonunu kapatır |
| `GUEST_LOGIN_ENABLED=false` | Misafir girişini kapatır (uç nokta `404` döner) |

**Ücretsiz plan sınırları (beklenen davranış, hata değil):** servis boşta ~15 dakika sonra uyur, uyandıktan sonraki ilk istek **yaklaşık bir dakika**
sürer (Spring Boot soğuk başlangıcı); bellek 512 MB'tır (`JAVA_OPTS` buna göre düşük ayarlıdır); veri ve yüklenen dosyalar yeniden başlatmada silinir;
aylık ücretsiz çalışma saati sınırı vardır. Gerçek kullanım için `mysql` profili + yönetilen MySQL + ücretli plan kullanın.

**İstemci IP'si (Render):** `render.yaml` `TRUSTED_PROXIES=1` verir: istemci adresi `X-Forwarded-For` başlığının **en sağındaki** değerdir (yalnızca en yakın
vekilin yazabildiği). Bu, Render'ın vekil zincirinde hem kardeş projede (Sahne Arkası) hem de bu uygulamanın canlı dağıtımında (2026-10-06) ölçülerek doğrulandı:
aynı e-postaya her istekte farklı `X-Forwarded-For` ile yanlış parola gönderildiğinde 6. denemede `429` alındı ([SECURITY_AUDIT.md](SECURITY_AUDIT.md)). Sayı gerçekten küçükse yalnızca aynı vekilin arkasındaki kullanıcılar sınırları paylaşır;
büyükse sahte başlığa güvenilir — bu yüzden artırmayın.

## 3. Docker + MySQL

```bash
cp .env.example .env            # değerleri doldurun
docker compose up --build       # http://localhost:8080
```

`.env` içinde **zorunlu:** `DB_USERNAME`, `DB_PASSWORD`, `DB_ROOT_PASSWORD`, `JWT_SECRET` (≥ 32 karakter), `APP_ADMIN_EMAIL`, `APP_ADMIN_PASSWORD`.
Eksikse `docker compose` açıkça hata verir; `JWT_SECRET` kısaysa uygulama **başlamaz**.

Yüklenen fotoğraflar `uploads` hacminde (`/app/uploads`), veritabanı `db-data` hacmindedir — ikisini de yedekleyin.

> Docker imajı GitHub Actions'ta her gönderimde derlenir ve duman testinden geçer (`h2` ve `demo` profilleri; bkz. `.github/workflows/ci.yml`).
> `docker-compose.yml` (MySQL) ve `mysql` profili geliştirme ortamında **çalıştırılıp doğrulanmamıştır**; ilk yayında `/actuator/health` ile kontrol edin.

## 4. Herhangi bir Java sunucusu

```bash
./mvnw clean package            # target/servis-randevu-*.jar
export SPRING_PROFILES_ACTIVE=mysql
export DB_URL='jdbc:mysql://host:3306/servisdb?serverTimezone=Europe/Istanbul'
export DB_USERNAME=... DB_PASSWORD=... JWT_SECRET=... APP_ADMIN_EMAIL=... APP_ADMIN_PASSWORD=...
java -jar target/servis-randevu-*.jar
```

## Yapılandırma özeti

| Değişken | Açıklama |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `h2` (varsayılan, yalnızca geliştirme) / `demo` (herkese açık demo) / `mysql` (üretim) |
| `JWT_SECRET` | İmza anahtarı, ≥ 32 karakter, rastgele (`demo` ve `mysql` için **zorunlu**) |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | MySQL bağlantısı (kullanıcı/parola için varsayılan yok) |
| `APP_ADMIN_EMAIL` / `APP_ADMIN_PASSWORD` | İlk yönetici (yoksa oluşturulur; varsa dokunulmaz) |
| `TRUSTED_PROXIES` | Önünüzdeki ters vekil sayısı (varsayılan `0`; `demo` profilinde `1`) — aşağıya bakın |
| `PORT` | Dinlenecek port (Render/Heroku verir; varsayılan `8080`) |
| `JAVA_OPTS` | JVM bayrakları (Docker imajı; varsayılan `-XX:MaxRAMPercentage=75`) |
| `SITE_NAME` / `SITE_CONTACT_EMAIL` | Gizlilik/KVKK sayfasında görünen veri sorumlusu bilgisi |
| `SITE_ADDRESS` / `SITE_PHONE` | Tanıtım sayfasındaki adres ve telefon (boşsa satır gösterilmez) |
| `GUEST_AUTO_APPROVE_SECONDS` | Demoda misafir talebinin otomatik onay gecikmesi (varsayılan `45`, `-1` kapalı) |
| `MAIL_HOST` | SMTP sunucusu. **Boşsa hiçbir e-posta gönderilmez**; iletiler (parola sıfırlama bağlantısı dâhil) yalnızca sunucu loguna yazılır |
| `MAIL_PORT` / `MAIL_USERNAME` / `MAIL_PASSWORD` | SMTP portu (varsayılan `587`) ve kimlik bilgileri |
| `MAIL_FROM` | Gönderen adresi (varsayılan `MAIL_USERNAME`) |
| `MAIL_SMTP_AUTH` / `MAIL_STARTTLS` | SMTP kimlik doğrulama ve STARTTLS (varsayılan ikisi de `true`; 465 portu için `spring.mail.properties.mail.smtp.ssl.enable=true` verin) |
| `APP_BASE_URL` | E-postadaki bağlantıların taban adresi, sonda `/` olmadan (ör. `https://autoservis-randevu.onrender.com`). `Host` başlığından **üretilmez** |
| `SWAGGER_ENABLED` | `false` → OpenAPI/Swagger kapanır (gerçek üretimde önerilir) |
| `GUEST_LOGIN_ENABLED` | Misafir girişi (varsayılan `false`; `demo` profilinde `true`) |
| `GUEST_TTL_HOURS` / `GUEST_MAX_ACTIVE` / `GUEST_MAX_PER_HOUR_PER_IP` | Misafir ömrü (6), eşzamanlı tavan (150), IP başına saatlik oturum (5) |
| `app.security.*` | Giriş/kayıt/yükleme sınırları, IP başına dakikalık giriş tavanı, JSON gövde sınırı |
| `app.demo.*` | Misafir kotaları (araç, aktif randevu), oturum süresi |
| `app.booking.*` | Çalışma saati, dilim, öğle arası, kapalı günler, azami ileri gün |
| `app.mail.reminders-enabled` | Onaylı randevuya 24 saat kala hatırlatma işi (varsayılan `true`) |

### E-posta (opsiyonel)

E-posta bildirimleri (randevu onaylandı, 24 saat kala hatırlatma, aracınız hazır) ve "parolamı unuttum" bağlantısı için bir SMTP hesabı gerekir.
Ayarlanmazsa uygulama normal çalışır; iletiler loga `E-posta (SMTP ayarli degil, GONDERILMEDI)` satırıyla yazılır (alıcı maskeli). Bu durumda
parola sıfırlama bağlantısı **yalnızca log erişimi olan işletmeci** tarafından görülebilir; müşteriler için asıl yol yöneticinin verdiği geçici parolasıdır.
SMTP hatası (yanlış parola, ulaşılamayan sunucu) isteği bozmaz, loga `E-posta gonderilemedi` yazılır; `/actuator/health` SMTP'ye bakmaz.
Demo misafirlerine (`@misafir.invalid`) hiçbir zaman e-posta gönderilmez.

> **Doğrulanmadı:** bazı ücretsiz barındırma planları giden SMTP portlarını (25/465/587) engelleyebilir. Render'da gerçek gönderim bu sürümde
> denenmedi; engelliyse HTTP API'li bir e-posta servisi gerekir (yol haritası).

## Ters vekil (nginx, bulut yük dengeleyici) ve istemci IP'si

Giriş ve kayıt hız sınırları istemci IP'sini kullanır. `X-Forwarded-For` başlığını **istemci istediği gibi yazabilir**, bu yüzden:

- **Vekil yoksa:** `TRUSTED_PROXIES=0` (varsayılan). Başlık hiç okunmaz.
- **Bir vekil varsa:** `TRUSTED_PROXIES=1` — adres başlığın **sağından** okunur (yalnızca en yakın vekilin eklediği değer güvenilirdir).
- İki vekil: `2`, vb. **Gerçekten olandan büyük bir sayı vermeyin**; sahte başlığa güvenmek demektir.

Sayıyı doğrulamak için: aynı hesaba farklı `X-Forwarded-For` ile art arda yanlış giriş deneyin; 5. denemede (aynı IP) kilit görmelisiniz.
Hesap bazlı tavan (20 hata) vekil zincirinden bağımsız olarak her zaman korur. Vekilin kendisi `X-Forwarded-For` eklemeli ve **TLS'i sonlandırmalıdır** (HTTPS zorunlu).

## Yedekleme ve yükseltme

- **Yükseltmeden önce** veritabanını yedekleyin (H2: `data/` klasörünü kopyalayın — uygulama kapalıyken; MySQL: `mysqldump`) ve `uploads/` klasörünü saklayın.
- Şema `ddl-auto=update` ile **otomatik genişler** (yeni tablo/sütun eklenir, veri korunur). Eski şemalı bir veritabanıyla yükseltme **denenmiştir** (mevcut veriler korundu). Sütun silme/yeniden adlandırma otomatik yapılmaz; sürümlü migration (Flyway) yol haritasındadır.
- Eski kayıtlarda `created_at` boş olabilir (arayüz bunu "—" gösterir).
- `users.guest` sütunu `false` varsayılanıyla eklenir; eski örnek araç fotoğraf adresleri (`/img/cars/cNN.jpg`) ilk açılışta yeni SVG adreslerine (`cNN.svg`) çevrilir.
- **1.2.0 (`GELMEDI` durumu):** Hibernate, `service_appointments.status` sütununu ilk oluştururken izinli değerleri sabitler (H2: CHECK kısıtı ya da
  ENUM, MySQL: `enum(...)`) ve `ddl-auto=update` yeni değeri eklemez. Uygulama açılırken `AppointmentStatusColumnMigration` eski listeyi bir kez
  kaldırır (H2'de kısıt silinir / ENUM `varchar(20)` olur; MySQL'de `enum` → `varchar(20)`); log'da `service_appointments.status: …` satırı görünür.
  Göç başarısız olursa uygulama yine açılır, yalnızca "Gelmedi" işaretleme hata verir; MySQL'de elle düzeltme:
  `ALTER TABLE service_appointments MODIFY status VARCHAR(20) NOT NULL;`
- Onaylanmamış eski talepler ilk açılıştan ~1 dakika sonra otomatik iptal edilir (eski veritabanında log'da adet yazılır).
- **1.4.0 (hatırlatma, e-posta, parola kurtarma):** yeni sütunlar `ddl-auto=update` ile eklenir, elle göç gerekmez: `vehicles.inspection_date`,
  `next_service_date`, `next_service_mileage`, `service_appointments.reminder_sent_at`, `users.reset_token_hash`, `reset_token_expires_at` (hepsi boş
  olabilir) ve `users.must_change_password` (`false` varsayılanıyla). Enum sütunlarına dokunulmadı. Mevcut bir H2 dosya veritabanında denendi.
  Yükseltmeden sonra ilk hatırlatma turu ~2 dakika sonra çalışır: önümüzdeki 24 saatteki onaylı randevular için bir kez hatırlatma üretilir.
- **1.5.0 (hizmet süresi, iş kalemleri, takvim):** yalnızca **yeni tablo** `appointment_items` eklenir (`ddl-auto=update`); mevcut tablolara sütun
  ya da enum değeri eklenmez, elle göç gerekmez. Mevcut bir H2 dosya veritabanında açılış denendi. **Davranış değişikliği:** kapasite artık hizmet
  süresine göre hesaplanır (bakım 2 saat, kaporta 2 iş günü). Eski randevular yeni süreyle değerlendirilir; bu yüzden geçmişte kabul edilmiş üst üste
  binen işler takvimde yan yana görünebilir (silinmez, yalnızca yeni randevu o dilimlere alınamaz). Uygulama açılırken birkaç saniye `/api/**`
  istekleri `503 + Retry-After: 5` alır; tarayıcı arayüzü bekleyip yeniden dener, sağlık ucu (`/actuator/health`) etkilenmez.

## Sağlık ve izleme

`GET /actuator/health` → `{"status":"UP"}` (ayrıntı yok). Beklenmeyen hatalar sunucu logunda tam yığın izi ile, istemciye genel mesajla döner.

## Sertleştirme kontrol listesi

- [ ] HTTPS (TLS) zorunlu *(Render zorlar; uygulama ayrıca her yanıtta HSTS başlığı gönderir)*
- [ ] `JWT_SECRET` rastgele ve gizli; `.env` depoya girmiyor
- [ ] `h2` profili üretimde **kullanılmıyor**; demo hesaplar yok
- [ ] `APP_ADMIN_PASSWORD` güçlü; ilk girişte değiştirin
- [ ] `SWAGGER_ENABLED=false` *(herkese açık demoda portföy değeri için bilerek açık bırakılabilir)*
- [ ] `TRUSTED_PROXIES` doğru
- [ ] Veritabanı ve `uploads/` yedeği çalışıyor
- [ ] `SITE_NAME` / `SITE_CONTACT_EMAIL` dolu; KVKK metni hukuki gözden geçirildi
- [ ] Bağımlılıklar güncel (Dependabot PR'larını izleyin)
- [ ] Herkese açık demoda: misafir girişi yalnızca gerçekten gerekliyse açık; `GUEST_MAX_ACTIVE` ve IP sınırları ortama uygun
