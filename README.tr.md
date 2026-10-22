<div align="center">

<img src="docs/img/logo.svg" alt="AutoServis logosu" width="88">

# AutoServis

**Rol tabanlı araç servis ve bakım randevu sistemi.** Müşteriler randevularını online alıp takip eder;
servis yöneticisi talepleri onaylar, usta atar ve günü bir yönetim panelinden yürütür.

[![CI](https://github.com/manisaedi999-blip/arac-bakim-randevu/actions/workflows/ci.yml/badge.svg)](https://github.com/manisaedi999-blip/arac-bakim-randevu/actions/workflows/ci.yml)
![Java 17](https://img.shields.io/badge/Java-17-orange)
![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-6db33f)
![Spring Security](https://img.shields.io/badge/Spring%20Security-JWT-6db33f)
![Testler](https://img.shields.io/badge/test-225%20ge%C3%A7iyor-brightgreen)
![Kapsam](https://img.shields.io/badge/kapsam-94%25-brightgreen)
![Lisans MIT](https://img.shields.io/badge/lisans-MIT-blue)

🇬🇧 [English README](README.md)

### 🚗 [**Canlı demo → autoservis-randevu.onrender.com**](https://autoservis-randevu.onrender.com)

**‘Misafir olarak dene’** düğmesine basın — kayıt ve parola yok; size özel geçici bir müşteri hesabı açılır.
<sub>Ücretsiz barındırma: boşta kaldıktan sonra ilk yükleme sunucu uyanırken yaklaşık bir dakika sürebilir.</sub>

<img src="docs/screenshots/02-yonetici-panel.png" alt="Yönetici paneli" width="860">

</div>

---

## Problem

Oto servislerinde müşteri, araç ve randevu kayıtları çoğu zaman defter ya da Excel ile tutulur. Sonuç: aynı araca çift randevu, kimin hangi işi
yaptığının belirsizliği, geçmiş servis kayıtlarına ulaşılamaması. **AutoServis** bu süreci dijitalleştirir ve iki farklı kullanıcıya iki farklı deneyim sunar:

| | **Müşteri** | **Yönetici (servis)** |
|---|---|---|
| Amaç | Aracının bakımını aramadan planlamak | Atölyeyi düzenli işletmek |
| Gördüğü | **Yalnızca kendi** araç ve randevuları | Tüm müşteri, araç, usta ve randevular |
| Yaptığı | Kayıt ol, araç ekle, **boş saatleri görerek** randevu al, düzenle, iptal et, durumu ve servis notunu izle, kendi hesabını sil | İşleri **onayla / başlat / tamamla**, **usta ata**, ücret ve müşteriye görünen not gir, günlük programı ve usta iş yükünü izle, kullanıcıları yönet |

## Canlı demo

Proje, ziyaretçinin kayıt olmadan deneyebilmesi için **herkese açık demo modu** içerir:

1. Siteyi açın ve **“Misafir olarak dene”** düğmesine basın.
2. İki örnek araç ve biraz servis geçmişi olan, **size özel geçici bir hesap** açılır — verinizi kimse göremez.
3. Gerçek müşteri gibi randevu alın, düzenleyin, iptal edin. Demoda servis rolünü sunucu oynar: yeni talep **yaklaşık bir dakika
   içinde otomatik onaylanır** (usta, tahmini ücret ve demo onayı olduğunu belirten not).
4. **Servis Paneli**'nde yönetim panelini kendi randevularınızla (salt okunur) görün. Hesap birkaç saat sonra otomatik silinir.

Giriş yapmamış ziyaretçi önce hizmetleri, sürelerini, tahmini ücretleri ve çalışma saatlerini gösteren tanıtım sayfasını görür.

Misafirler **yalnızca müşteridir — yönetici erişimi yoktur** (her yönetici uç noktası `403` döner). Dosya yükleme, parola değiştirme ve hesap silme
misafire kapalıdır; misafir başına kotalar (araç, aktif randevu) ve IP başına sınırlar demoyu herkes için kullanılabilir tutar.

Kendiniz çalıştırabilir ya da kendi kopyanızı yayınlayabilirsiniz (Render blueprint'i dâhil): [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

## Ekran görüntüleri

| Tanıtım sayfası (girişsiz) | Giriş (misafir düğmesiyle) |
|---|---|
| ![Tanıtım sayfası](docs/screenshots/17-tanitim.png) | ![Giriş](docs/screenshots/01-giris.png) |

| Yönetici randevu tablosu | Haftalık usta takvimi (Takvim) |
|---|---|
| ![Randevu yönetimi](docs/screenshots/03-yonetici-randevu-yonetimi.png) | ![Haftalık takvim](docs/screenshots/19-takvim.png) |

| Bakım hatırlatmalı müşteri ana sayfası | Randevularım |
|---|---|
| ![Müşteri ana sayfa](docs/screenshots/05-musteri-ana-sayfa.png) | ![Randevularım](docs/screenshots/06-musteri-randevularim.png) |

| Ücret dökümü ve ek iş onayı | Randevu sihirbazı — hizmet süresine göre saatler |
|---|---|
| ![Ücret dökümü](docs/screenshots/20-ucret-dokumu.png) | ![Randevu al](docs/screenshots/07-musteri-randevu-al.png) |

| Araçlarım | Misafir — Servis Paneli (salt okunur yönetici görünümü) |
|---|---|
| ![Araçlarım](docs/screenshots/08-musteri-araclarim.png) | ![Servis Paneli](docs/screenshots/18-servis-paneli.png) |

| Misafir hesabı — müşteri ana sayfası | Misafir hesabı — araçlar |
|---|---|
| ![Misafir ana sayfa](docs/screenshots/15-misafir-ana-sayfa.png) | ![Misafir araçlar](docs/screenshots/16-misafir-araclarim.png) |

<details><summary>Telefon düzeni (375 px), hatırlatmalar, kullanıcılar, gizlilik / hesap silme, Swagger</summary>

| Giriş | Müşteri ana sayfa | Yönetici tablosu → kartlar |
|---|---|---|
| <img src="docs/screenshots/14-mobil-giris.jpg" width="240"> | <img src="docs/screenshots/12-mobil-musteri-panel.jpg" width="240"> | <img src="docs/screenshots/13-mobil-randevu-yonetimi.jpg" width="240"> |

| Bakım ve muayene hatırlatmaları | Kullanıcılar (etkinleştirme / geçici parola) |
|---|---|
| ![Hatırlatmalar](docs/screenshots/21-hatirlatma.png) | ![Kullanıcılar](docs/screenshots/04-yonetici-kullanicilar.png) |

| Profil ve hesap silme | Gizlilik / KVKK sayfası | Swagger UI |
|---|---|---|
| ![Profil](docs/screenshots/10-profil-hesap-sil.png) | ![Gizlilik](docs/screenshots/11-gizlilik-kvkk.png) | ![Swagger](docs/screenshots/09-swagger.png) |

</details>

## Özellikler

**Müşteri portalı**
- Kayıt / giriş, profil, parola değiştirme, **gizlilik (KVKK) sayfası ve kendi hesabını kalıcı silme** (fotoğraflar dâhil)
- Kendi araçlarını yönetme (fotoğraf yükleme) ve her aracın servis geçmişi
- **Adım adım randevu sihirbazı:** araç → hizmet → tarih/saat → onay. Saat doluluğu seçilen hizmetin **tüm süresine** göre **sunucudan**
  gelir (tahmini bitiş saatiyle); dolu / geçmiş saatler seçilemez
- **Şeffaf ücret:** servisin parça ve işçilik kalemleri, tahmini ücretin yanında **nihai ücret** (onaylı kalemlerin toplamı); servisin önerdiği
  ek iş müşterinin **onay / ret** kararını bekler — onaylanmayan iş yapılmaz, ücrete eklenmez
- *Beklemede* iken randevu düzenleme, iptal; ilerleme çubuğu, atanan usta ve **servis notu**
- **Muayene / bakım hatırlatıcısı:** araç başına opsiyonel sonraki muayene tarihi, sonraki bakım tarihi ve km'si; araç kartında
  "12 gün içinde" / "gecikti" rozetleri, ana sayfada tek dokunuşla randevuya götüren kart (30 gün ya da 1.000 km kala)
- Bekleyen ve onaylı randevu için **takvime ekle (`.ics`)** — `Europe/Istanbul` yerel saati, telefonda 2 saat önce hatırlatma
- **E-posta bildirimleri:** randevu onaylandı, 24 saat kala hatırlatma, "aracınız hazır". SMTP yoksa (`MAIL_HOST` boş) hiçbir şey
  gönderilmez, ileti yalnızca loglanır; demo misafirlerine asla e-posta gitmez
- **Parolamı unuttum:** e-postayla tek kullanımlık, 30 dakikalık bağlantı (hesap olsun olmasın aynı yanıt, hız sınırlı)

**Yönetici paneli**
- Panel: bugün / onay bekleyen / 7 günlük iş / aylık tamamlanan tutar, durum dağılımı, **usta iş yükü** (hepsi sunucuda hesaplanır)
  ve **sonuç bekleyenler** — günü geçmiş onaylı işler: başlatılır ya da "Gelmedi" olarak kapatılır
- **Randevu yönetimi tablosu:** durum / dönem / usta filtresi, plaka-müşteri-telefon araması; satır içi *Onayla → Başlat → Tamamla → İptal*;
  onaylarken usta + ücret + müşteri notu tek adımda
- **Haftalık takvim:** seçilen hafta için usta × gün; iş kartı (saat aralığı, plaka, hizmet, durum), kapalı gün ve öğle arası işaretli,
  çok günlük iş kapladığı her günde; karta dokununca randevu açılır. Telefonda yatay kayar
- **İş kalemleri:** randevuya parça / işçilik ekleme; istenirse müşteri onayı gereken *ek iş* olarak. Nihai ücret = onaylı kalemler
- **Usta önerisi:** uzmanlığı hizmete uyan ustalar listenin başında; uymayan seçilirse uyarı (zorunlu kural değil)
- Müşteri adına randevu (telefonla gelen talepler); müşteri, araç, usta yönetimi (sunucu taraflı arama, sayfalama); hesapları etkinleştir / devre dışı bırak
- Parolasını unutan müşteriye **geçici parola**: bir kez gösterilir, özeti saklanır, kullanıcı ilk girişte değiştirmek zorundadır
- Panelde **muayenesi veya bakımı** 30 gün içinde dolan ya da geciken araçlar (aramak için telefonlarıyla)

**Herkese açık demo modu** (varsayılan kapalı, `demo` profilinde açık)
- Tek tıkla **misafir girişi:** her ziyaretçi için örnek verili, yalıtılmış, *yalnızca müşteri* yetkili yeni bir hesap — asla yönetici değil
- Açık internet için sertleştirildi: IP başına ve genel tavanlar, misafir başına kotalar, kapalı yükleme / parola / hesap silme, rastgele tahmin
  edilemez parola, süresi dolan misafirlerin otomatik temizliği, profilde bilinen hiçbir kimlik bilgisi yok

**Randevu kuralları** (sunucuda uygulanır, yapılandırılabilir)
- Çalışma saatleri 09:00–18:00, saatlik dilimler, 12:00–13:00 öğle arası, **pazar kapalı**, en fazla 60 gün ilerisi
- **Her hizmetin süresi var:** periyodik bakım 2 saat, arıza / lastik / muayene 1 saat, kaporta **2 iş günü**. İş ardışık çalışma dilimlerini
  kaplar; öğle arası ve kapalı günler atlanır, sığmayan kısım sonraki açılışta devam eder (17:00 bakımı ertesi gün 09:00'u da tutar)
- Kapasite, araç ve usta denetimi **işin tüm dilimlerinde**: dilim başına iş ≤ **müsait usta sayısı**; araç da usta da üst üste binen iki işte
  olamaz; **iptal edilen randevu tüm dilimlerini serbest bırakır**; **ustasız iş başlatılamaz**
- Sonuçlanmış randevunun kalemleri değişmez; müşterinin yanıtını bekleyen ek iş varken iş tamamlanamaz
- Durum makinesi `BEKLEMEDE → ONAYLANDI → DEVAM_EDIYOR → TAMAMLANDI` (her aktif durumda iptal); son durumlar değişmez
- **Hiçbir randevu sonsuza kadar "aktif" kalmaz:** kimsenin onaylamadığı talep, günü geçince otomatik iptal edilir; geçmiş güne onay
  verilemez; müşterinin gelmediği onaylı randevu **`GELMEDI`** olarak kapatılır
- Müşteri **onaylanmış** randevusunu saatine **2 saatten** az kala iptal edemez (`app.booking.cancel-cutoff-hours`); bekleyen talebi her zaman
- Aktif randevusu olan müşteri/araç silinemez; **eşzamanlı istekler fazla rezervasyon yapamaz** (veritabanı kilidi)

## Mimari

```mermaid
flowchart LR
    B["Tarayıcı<br/>ES-module SPA"] -- "Bearer JWT" --> F["Filtre zinciri<br/>CSP · boyut sınırı · JWT"]
    F --> C["Controller<br/>DTO + @Valid"]
    C --> S["Service<br/>kurallar + sahiplik"]
    S --> R["Repository<br/>Spring Data JPA"]
    R --> DB[("H2 / MySQL")]
    S -.-> L["booking_lock<br/>SELECT … FOR UPDATE"]
```

Yetkilendirme **iki katmanlıdır:** filtre zincirinde URL/rol kuralları, servis katmanında **kayıt bazlı sahiplik** (müşteri başkasının kaydını isterse `404`
alır, varlığı sızdırılmaz). Rol ve hesap durumu **her istekte** veritabanından okunur; jetondaki rol iddiasına güvenilmez. Ayrıntı: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

```mermaid
stateDiagram-v2
    [*] --> BEKLEMEDE
    BEKLEMEDE --> ONAYLANDI : yönetici onaylar (+usta, +ücret)
    ONAYLANDI --> DEVAM_EDIYOR : başlar (usta zorunlu)
    DEVAM_EDIYOR --> TAMAMLANDI
    BEKLEMEDE --> IPTAL : müşteri / yönetici · günü geçince otomatik
    ONAYLANDI --> IPTAL : müşteri (en geç 2 saat önce) / yönetici
    ONAYLANDI --> GELMEDI : yönetici, saat geçtikten sonra
    DEVAM_EDIYOR --> IPTAL : yalnızca yönetici
    TAMAMLANDI --> [*]
    IPTAL --> [*]
    GELMEDI --> [*]
```

## Teknoloji

Java 17 · Spring Boot 3.5 (Web, Data JPA, Validation, Actuator) · **Spring Security + OAuth2 Resource Server (Nimbus JWT, HS256)** · Hibernate ·
H2 (geliştirme) / MySQL 8 (üretim) · springdoc-openapi · Lombok · JUnit 5, Mockito, MockMvc · JaCoCo · Maven Wrapper · Docker · GitHub Actions.
**Ön yüz:** saf JavaScript (ES modülleri) ve CSS — derleme adımı yok, CDN yok.

## Hızlı başlangıç

**Gereksinim:** JDK 17.

```bash
./mvnw spring-boot:run            # Windows: mvnw.cmd spring-boot:run
# -> http://localhost:8080
```

Windows'ta bir kez derleyip (`mvnw.cmd clean package`) **`baslat.bat`**'a çift tıklayabilirsiniz; Linux/macOS'ta `./baslat.sh`.

### Demo hesapları *(yalnızca `h2` geliştirme profili)*

| Rol | E-posta | Parola |
|---|---|---|
| Yönetici | `admin@autoservis.com` | `Admin123!` |
| Müşteri | `ahmet.yilmaz@example.com` | `Musteri123!` |
| Müşteri | `ayse.kaya@example.com`, `mehmet.demir@example.com` | `Musteri123!` |

> ⚠️ Bunlar **bilinen demo değerleridir**, yalnızca yerel geliştirme içindir; bu profilde uygulama başlarken uyarı loglar. `h2` profilini asla internete açmayın.
> Örnek veri (8 müşteri, 20 araç, 19 randevu) **bugünün tarihine göre** üretilir; `verileri-sifirla.bat` sıfırlar.

### Herkese açık demo profili (Render'ın çalıştırdığı)

```bash
# Windows PowerShell:  $env:JWT_SECRET = "32-veya-daha-uzun-rastgele-bir-metin"
JWT_SECRET=... SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run
```

Bellek içi veritabanı, misafir girişi açık, **yönetici ve bilinen parola yok** (yönetici isterseniz `APP_ADMIN_EMAIL` / `APP_ADMIN_PASSWORD` verin).

### Docker (MySQL)

```bash
cp .env.example .env              # JWT_SECRET, DB_*, APP_ADMIN_* değerlerini doldurun
docker compose up --build
```

Yapılandırma, ters vekil ayarı (`TRUSTED_PROXIES`), yedekleme, yükseltme ve sertleştirme kontrol listesi: [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

## Roller ve yetkiler

| İşlem | Müşteri | Misafir *(demo)* | Yönetici |
|---|:---:|:---:|:---:|
| Kendi araç ve randevularını görme | ✅ | ✅ *(kendi geçici verisi)* | — |
| Tüm müşteri / araç / randevuları görme | ❌ | ❌ | ✅ |
| Randevu oluşturma | ✅ *(kendi aracı)* | ✅ *(en fazla 4 aktif)* | ✅ *(herkes adına)* |
| Randevu düzenleme (*Beklemede*) | ✅ *(kendi)* | ✅ | ✅ |
| Randevu iptali | ✅ *(Beklemede; Onaylandı ise en geç 2 saat önce)* | ✅ | ✅ |
| Onaylama · başlatma · tamamlama · gelmedi | ❌ | ❌ | ✅ |
| Usta atama · ücret · müşteri notu | ❌ | ❌ | ✅ |
| İş kalemi ekleme / silme | ❌ `403` | ❌ `403` | ✅ *(sonuçlanmamış randevuda)* |
| Ek işi onaylama / reddetme | ✅ *(kendi, bir kez)* | ✅ | ❌ `403` |
| Randevu silme | ❌ | ❌ | ✅ *(Beklemede / İptal)* |
| Araç ekle / düzenle / sil | ✅ *(kendi; geçmişi olan silinemez)* | ✅ *(en fazla 4; hazır görseller)* | ✅ *(aktif randevusu olan silinemez)* |
| Fotoğraf yükleme · parola değiştirme · hesap silme | ✅ | ❌ `403` | — |
| Randevuyu `.ics` olarak indirme | ✅ *(kendi; bekleyen / onaylı)* | ✅ | ✅ |
| Parola sıfırlama e-postası | ✅ | ❌ *(bağlantı üretilmez)* | ✅ |
| Geçici parola verme | ❌ `403` | ❌ `403` | ✅ *(misafire ve kendine değil)* |
| Müşteriler, ustalar, kullanıcılar, istatistikler | ❌ `403` | ❌ `403` | ✅ |

## API

Etkileşimli dokümantasyon: **`/swagger-ui.html`** (önce `POST /api/v1/auth/login`, sonra *Authorize*). Postman koleksiyonu:
[`postman_collection.json`](postman_collection.json) (giriş istekleri jetonu otomatik kaydeder).

| Alan | Uç noktalar | Erişim |
|---|---|---|
| Kimlik | `POST /auth/register` · `POST /auth/login` · `POST /auth/guest` *(yalnızca demo, aksi halde `404`)* · `POST /auth/password/forgot` *(her zaman `202`)* · `POST /auth/password/reset` | herkes |
| Hesabım | `GET·PUT·DELETE /auth/me` · `POST /auth/password` | giriş yapmış |
| Randevu | `GET·POST /appointments` · `GET·PUT /appointments/{id}` · `PATCH /{id}/status` · `GET /slots?date=&vehicleId=&serviceType=&appointmentId=` · `GET /{id}/calendar.ics` · `GET /{id}/items` · `PATCH /{id}/items/{itemId}/decision` *(müşteri)* | müşteri (kendi) / yönetici |
| Randevu (yönetici) | `PATCH /appointments/{id}/manage` · `DELETE /appointments/{id}` · `POST /{id}/items` · `DELETE /{id}/items/{itemId}` | yönetici |
| Araç | `GET·POST /vehicles?q=` · `GET·PUT·DELETE /vehicles/{id}` · `GET /vehicles/{id}/appointments` | müşteri (kendi) / yönetici |
| Görsel | `POST /uploads` | giriş yapmış |
| Müşteri · Usta | `/customers/**` · `/mechanics/**` (`?q=`, sayfalama) | yönetici |
| Yönetim | `GET /admin/stats` · `GET /admin/users` · `PATCH /admin/users/{id}/enabled` · `POST /admin/users/{id}/temporary-password` | yönetici |
| Herkese açık | `GET /public/site` · `GET /actuator/health` | herkes |

Hatalar tek biçimdedir: `{ timestamp, status, error, message, path, validationErrors? }` — `400` doğrulama · `401` oturum yok · `403` yetki yok ·
`404` bulunamadı · `409` iş kuralı/çakışma · `413` gövde çok büyük · `415` yanlış içerik türü · `429` çok fazla deneme · `503` sunucu açılıyor (`Retry-After`).

## Güvenlik

Saldırgan gözüyle, **önce yazılan** testlerle öz denetimden geçti (orijinal kodda 23 testin 9'u düştü — bulgular bunlardır):
[**docs/SECURITY_AUDIT.md**](docs/SECURITY_AUDIT.md). Öne çıkanlar:

- **Randevu yarış durumu düzeltildi** — son saat için 8 eşzamanlı istek eskiden *hepsi* başarılıydı; şimdi tam biri başarılı (veritabanı kilidi)
- **Giriş kilidi aşılabiliyordu, düzeltildi** — istemci IP'sini değiştirmek sınırı atlatıyordu; hesap bazlı tavan ve güvenli IP çözümleme eklendi
- Durumsuz JWT; rol **ve** hesap durumu her istekte veritabanından okunur (devre dışı hesabın jetonu anında geçersiz; sahte rol iddiası yok sayılır)
- BCrypt, parola politikası, iki katmanlı kilit, IP başına kayıt / kullanıcı başına yükleme sınırı, 64 KB JSON sınırı
- **Bağımlılıklar:** Spring Boot 3.2.5 (destek dışı) → 3.5.16 ve yamalı Tomcat / Jackson / Log4j / commons-lang3; 96 çalışma zamanı paketinin
  OSV taramasında bilinen açık yok
- Sıkı CSP, `X-Frame-Options`, `nosniff`, `Permissions-Policy`, CORP/COOP; satır içi betik yok; her dinamik metin kaçışlanır
  (her serbest metin alanına saldırı metni konarak gerçek tarayıcıda doğrulandı)
- Yükleme magic-number ile doğrulanır; `imageUrl` yalnızca uygulamanın kendi yollarını kabul eder; hesap silinince fotoğraflar da silinir
- Koda gömülü sır yok: 32 karakterden kısa `JWT_SECRET` ile uygulama başlamaz; varsayılan veritabanı kimlik bilgisi yok
- **İkinci tur — açık internete hazırlık** (ayrıntı denetim belgesinde): **bilinen kimlik bilgisi ve yöneticisi olmayan** ayrı `demo` profili;
  rastgele e-postalarla tarama yapılıp BCrypt ile işlemci yakılamasın diye IP başına giriş tavanı; TLS'i sonlandıran vekilin arkasında da
  `Strict-Transport-Security`; `Server` bilgisi yok; yalnızca müşteri yetkili, kotalı, tahmin edilemez ve otomatik silinen misafir hesapları;
  depoda üçüncü taraf görsel kalmasın diye tüm fotoğraflar özgün SVG çizimlerle değiştirildi

Kalan riskler (e-posta doğrulaması yok, tek sunucu için bellek içi hız sınırı, `localStorage`'da jeton, …) denetim belgesinde dürüstçe listelenmiştir.

## Testler

```bash
./mvnw verify        # 225 test + kapsam raporu (target/site/jacoco/index.html)
```

**~%94 satır kapsamı.** Birim testleri (sabit `Clock` ile randevu kuralları, durum makinesi, politika, plaka normalizasyonu, giriş/hız sınırları, yükleme imzaları);
MockMvc ile **gerçek JWT akışlı** tam yığın entegrasyon testleri (roller, **müşteriler arası izolasyon**, yaşam döngüsü, kapasite ve usta çakışmaları,
silme korumaları, arama kapsamı, istatistikler, KVKK silme); **saldırgan gözüyle güvenlik testleri** (sahte jetonlar, IDOR taraması, toplu atama,
kilit aşma, devasa gövdeler, yol gezintisi); **demo modu testleri** (misafir asla yönetici değil, misafirler birbirini göremez, kotalar, kapalı
işlemler, süre dolumu temizliği, IP / genel tavanlar, `demo` profilinde bilinen hesap yok); **eşzamanlılık testleri** (çok dilimli işler dahil paralel randevu).
Testler bellek içi veritabanı kullanır, verinize dokunmaz.

## Belgeler

[Mimari](docs/ARCHITECTURE.md) · [Yayına alma](docs/DEPLOYMENT.md) · [Güvenlik denetimi](docs/SECURITY_AUDIT.md) · [Yol haritası](docs/ROADMAP.md) ·
[Başlangıç analizi ve düzeltmeler](docs/ANALIZ_VE_YOL_HARITASI.md) · [Değişiklik günlüğü](CHANGELOG.md) · [Katkı rehberi](CONTRIBUTING.md) ·
[Güvenlik politikası](SECURITY.md) · [Üçüncü taraf bildirimleri](THIRD_PARTY_NOTICES.md)

## Lisans

[MIT](LICENSE) © 2026 Mani Mohammadpour Saedi, Efe Ali Ocaklı
