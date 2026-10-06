# Mimari

Bu belge kodu okumadan önce sistemin nasıl düşünüldüğünü anlatır. Neden-kararları ve değiştirmeden önce bilinmesi gereken kurallar vurgulanmıştır.

## Genel bakış

```mermaid
flowchart LR
    B["Tarayıcı<br/>ES-module SPA"] -- "Authorization: Bearer JWT" --> F["Filtre zinciri<br/>CSP · boyut sınırı · JWT"]
    F --> C["Controller<br/>DTO + @Valid"]
    C --> S["Service<br/>iş kuralları + sahiplik"]
    S --> R["Repository<br/>Spring Data JPA"]
    R --> DB[("H2 / MySQL")]
    S -.-> P["BookingPolicy · Clock"]
    S -.-> L["booking_lock<br/>SELECT … FOR UPDATE"]
```

| Katman | Paket | Sorumluluk |
|---|---|---|
| Controller | `controller/` | İstek/yanıt, `@Valid`, HTTP kodları. **İş kuralı yok.** |
| Service | `service/`, `service/impl/` | İş kuralları, **sahiplik denetimi**, işlem sınırı (`@Transactional`). Arayüz + uygulama. |
| Repository | `repository/`, `repository/spec/` | Veri erişimi; dinamik filtre/arama `Specification` ile. |
| Entity | `entity/` | JPA modeli. **API'ye asla doğrudan açılmaz** (DTO'lar var). |
| DTO / Mapper | `dto/`, `mapper/` | Sözleşme ve dönüşüm; elle yazılmış mapper'lar. |
| Güvenlik | `security/`, `config/SecurityConfig` | JWT, mevcut kullanıcı, giriş kilidi, hız sınırı, IP çözümleme, boyut sınırı. |
| Yapılandırma | `config/` | Tipli ayarlar (`*Properties`), seeder'lar, OpenAPI. |
| Ön yüz | `static/` | Derleme adımı olmayan ES modülleri (`js/`) + `css/styles.css`. |

Bağımlılıklar yalnızca **constructor injection** ile alınır.

## Alan modeli

```mermaid
erDiagram
    USERS ||--o| CUSTOMERS : "hesap (CUSTOMER)"
    CUSTOMERS ||--o{ VEHICLES : sahip
    VEHICLES ||--o{ SERVICE_APPOINTMENTS : "servis geçmişi"
    MECHANICS |o--o{ SERVICE_APPOINTMENTS : "atanır"
    BOOKING_LOCK { long id "tek satır (id=1)" }
```

- **`AppUser` (`users`)**: giriş hesabı; `ADMIN` ya da `CUSTOMER`. Müşteri hesabı tam bir `Customer` profiline bağlıdır; yönetici hesabının profili yoktur.
- **`Customer`**: kişi bilgileri. Yönetici, hesabı olmayan (telefonla gelen) müşteri de ekleyebilir.
- **`Vehicle`**: plaka **normalize** edilip benzersiz tutulur (`34mb200` ≡ `34 MB 200`).
- **`ServiceAppointment`**: merkezî varlık. Durum makinesi `AppointmentStatus` içinde; geçiş kuralı enum'un kendisindedir.
- **`BookingLock`**: yalnızca zamanlamayı serileştirmek için tek satırlık kilit (aşağıya bakın).

## Kimlik doğrulama ve yetkilendirme

İki katmanlı:

1. **Filtre zinciri** (`SecurityConfig`): URL/rol kuralları. `/api/v1/admin/**`, `/customers/**`, `/mechanics/**` yalnızca `ADMIN`; kayıt/giriş/gizlilik bilgisi herkese açık; kalan her şey kimlik ister. Her yanıta sıkı CSP, `X-Frame-Options`, `nosniff`, `Permissions-Policy`, CORP/COOP eklenir.
2. **Servis katmanı**: **kayıt bazlı sahiplik.** Müşteri yalnızca kendi araç/randevusuna erişir. Başkasının kaydı `403` değil **`404`** döner — kaydın varlığı sızdırılmaz. `CurrentUser` bileşeni servislerin oturum bilgisine erişim noktasıdır (testte mock'lanır).

**Jeton:** HS256 imzalı JWT; yalnızca `sub` (kullanıcı id), `iss`, `iat`, `exp` ve bilgi amaçlı `role` taşır. **Rol ve hesap durumu her istekte veritabanından** okunur (`JwtAuthConverter`) — jetondaki rol iddiasına güvenilmez; devre dışı bırakılan/silinen hesabın açık jetonu anında geçersiz olur. Bedeli: istek başına bir sorgu (bu ölçekte kabul edilebilir).

Giriş kilidi ve hız sınırları için bkz. [SECURITY_AUDIT.md](SECURITY_AUDIT.md).

### Misafir (demo) modu

`app.demo.guest-enabled=true` iken (`demo` profilinde) `POST /api/v1/auth/guest` her çağrıda **yeni bir `CUSTOMER` hesabı** (`users.guest = true`) açar:
rastgele (kimsenin bilmediği) parola, `…@misafir.invalid` e-posta, 2 örnek araç ve geçmiş randevular (`GuestServiceImpl`). Rol hiçbir yolla `ADMIN` olmaz;
yetki kontrolü normal müşteriyle **aynıdır** (sahiplik, URL kuralları). Fark yalnızca `GuestPolicy`'dedir: dosya yükleme / parola değiştirme / hesap silme `403`,
araç ve aktif randevu **kotası** (`409`). Kötüye kullanım sınırları `GuestServiceImpl` içindedir (IP başına saatlik oturum, genel hesap tavanı); `GuestCleanupJob`
süresi dolan misafirleri (`createdAt + guest-ttl-hours`) verileriyle siler. Kapalıyken uç nokta `404` döner ve zamanlayıcı hiç kurulmaz.

## Randevu kuralları ve eşzamanlılık

`ServiceAppointmentServiceImpl` sistemin kural merkezidir:

- `BookingPolicy`: çalışma saati, öğle arası, kapalı gün, azami ileri tarih (`app.booking.*`); zaman `Clock` bean'inden okunur (testte sabitlenir).
- **Çakışma:** aynı araç aynı saatte iki *iptal-dışı* randevu alamaz; **iptal saati serbest bırakır.**
- **Kapasite:** bir saat dilimindeki randevu sayısı müsait usta sayısıyla sınırlıdır; aynı usta aynı saatte iki işte olamaz; ustasız iş başlatılamaz.
- **Yarış durumu:** "say, sonra ekle" kontrolü tek başına yetmez (ölçüldü: 8 eşzamanlı istek kapasiteyi aşıyordu). Zamanlamayı etkileyen işlemler `booking_lock` satırını `SELECT … FOR UPDATE` ile alır. **Kilit sırası sabit: önce zamanlama kilidi, sonra randevu satırı** — yeni bir yazma yolu eklerseniz bu sırayı bozmayın (kilitlenme riski).
- Durum değiştirme ve düzenleme ayrıca randevu satırını kilitler (`findByIdForUpdate`).

## Hata modeli

`GlobalExceptionHandler` her istisnayı tek biçime çevirir: `{ timestamp, status, error, message, path, validationErrors? }`.
Beklenmeyen hatalarda istemciye **ayrıntı verilmez** (yalnızca sunucu logunda). Filtre zincirinin ürettiği `401/403/413` yanıtları da aynı biçimdedir.

## Ön yüz

- Derleme yok: `static/js/*.js` ES modülleri, `main.js` giriş noktası. **Sıkı CSP** (`script-src 'self'`) nedeniyle satır içi betik/olay yok.
- `core.js`: API istemcisi (jeton + 401 yönetimi), modal (odak tuzağı, Esc), arama kutusu, yardımcılar. **Dinamik metin her zaman `esc()` ile kaçışlanır.**
- Rol bazlı sayfa tablosu `main.js` içindeki `VIEWS`. **Menüyü gizlemek güvenlik değildir**; asıl yetkilendirme sunucudadır.
- Takvim tarihleri **yerel** olarak biçimlendirilir (`isoDate`); `toISOString()` UTC'ye çevirdiği için UTC+3'te günü kaydırırdı.

## Test stratejisi

| Tür | Örnek | Not |
|---|---|---|
| Birim | `AppointmentCreateRulesTest`, `BookingPolicyTest` | Repository'ler mock, `Clock` sabit |
| Tam yığın | `*IntegrationTest` | Gerçek Spring bağlamı + gerçek JWT + bellek içi H2; her test işlemi geri alınır |
| Güvenlik | `SecurityAuditIntegrationTest` | Saldırgan gözüyle |
| Eşzamanlılık | `BookingConcurrencyIntegrationTest` | Gerçek commit gerektirdiğinden `@Transactional` değil, `@DirtiesContext` |

Testler **asla** geliştirme veritabanına dokunmaz (`test` profili bellek içi). Entegrasyon testleri tek işlemde çalıştığı için,
reddedilen (4xx) bir isteğin yarım bıraktığı bellek durumu gerçekte geri alınırdı — bu tür testlerde reddedilen çağrıyı **sona** koyun.

## Sözlük

| Terim | Anlam |
|---|---|
| Randevu (`ServiceAppointment`) | Bir aracın belirli saatteki servis kaydı |
| Usta (`Mechanic`) | Servis teknisyeni; `available` = yeni işe atanabilir |
| Slot / dilim | Randevu başlangıç saati (varsayılan saatlik, öğle arası hariç) |
| Sahiplik | Müşterinin yalnızca kendi kaydına erişebilmesi kuralı |
