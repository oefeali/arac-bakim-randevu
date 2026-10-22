# Güvenlik denetimi — 2026-10-03

**Summary (EN):** The application was audited end-to-end with attacker-style tests. Tests were written *first* and run against the
unfixed code: **9 of 23 failed**, and those failures are the findings below (two high severity: a booking **race condition** that
allowed over-booking, and a **login lockout bypass** by rotating the client IP). All were fixed and are now guarded by regression
tests. The dependency scan found 16 advisories in 5 libraries (3 critical in Tomcat); all were fixed by pinning patched versions.
Residual risks are listed honestly at the end. This is a self-audit, not a substitute for an independent penetration test.

**Round 2 (2026-10-06, before publishing a public demo):** the new attack surface — an unauthenticated *guest login* on an internet-facing
site — was designed threat-first. Findings and fixes are in the second table below: a dedicated `demo` profile with **no known credentials and
no admin**, a per-IP login ceiling (BCrypt CPU exhaustion), guest accounts that are customer-only / quota-limited / unguessable / auto-deleted,
HSTS behind a TLS-terminating proxy, and removal of all photos whose licence could not be documented.

**Kapsam:** tüm depo (uygulama kodu, JavaScript arayüzü, yapılandırma, Docker/CI dosyaları) ve çalışan uygulama (yerel, bellek içi veritabanı).
Bu bir **öz denetimdir**; uygulama gerçek kişisel veri tutacaksa bağımsız bir sızma testinin yerini tutmaz.

## Yöntem

1. **El ile inceleme:** her controller, servis, filtre, yapılandırma ve arayüz modülü.
2. **Saldırgan gözüyle yazılmış testler** (`SecurityAuditIntegrationTest`, `RateLimitIntegrationTest`, `BookingConcurrencyIntegrationTest`):
   önce **düzeltmeler yapılmadan** çalıştırıldı; düşenler aşağıdaki bulgulardır, düzeltmeden sonra geçerler ve gerilemeye karşı korur.
3. **Bağımlılık taraması:** çalışma zamanı bağımlılıklarının tamamı (96 paket) [OSV](https://osv.dev) veritabanına karşı sorgulandı
   (sorgunun çalıştığı, bilinen zafiyetli bir sürümle doğrulandı).
4. **Ön yüz XSS taraması:** HTML'e gömülen her `${…}` ifadesi tek tek incelendi; ardından **gerçek tarayıcıda** her serbest metin alanına
   saldırı metni yerleştirilip tüm sayfalar gezildi.
5. **Mobil denetim:** 375 px genişlikte yatay taşma ve dokunma hedefleri ölçüldü.

## Bulgular (hepsi düzeltildi)

| # | Önem | Bulgu | Kanıt (düzeltmeden önce) | Düzeltme |
|---|------|-------|--------------------------|----------|
| 1 | **Yüksek** | **Yarış durumu: kapasite ve araç çakışması aşılabiliyordu.** "Say, sonra ekle" kontrolü atomik değildi; aynı anda gelen istekler aynı boş yeri görüp hepsi ekliyordu. | 1 usta (kapasite 1), aynı saate 8 eşzamanlı istek → **8'i de `201`**. Aynı araç, 6 eşzamanlı istek → **6'sı `201`** (çift rezervasyon). | Randevu zamanını değiştiren işlemler tek satırlık bir `booking_lock` kaydını `SELECT … FOR UPDATE` ile kilitler (veritabanı düzeyinde; çoklu sunucuda da geçerli). Kilit sırası sabit (önce zamanlama kilidi, sonra randevu satırı) — kilitlenme (deadlock) olmaz. Şimdi 8 istekten **tam 1'i** `201`. |
| 2 | **Yüksek** | **Giriş kilidi IP değiştirilerek aşılabiliyordu.** Kilit yalnızca `e-posta + IP` bazlıydı; her denemede başka IP (ör. sahte `X-Forwarded-For`) ile sınırsız parola denenebilirdi. Ayrıca MySQL profilindeki `forward-headers-strategy=framework` ayarı **istemcinin yazabildiği en soldaki** `X-Forwarded-For` değerine güveniyordu. | 40 denemede hesap kilidi hiç devreye girmedi. | **Hesap bazlı ikinci tavan** (IP'den bağımsız, 20 hata / 15 dk) + `ClientIpResolver`: `X-Forwarded-For` varsayılan olarak **hiç okunmaz**; güvenilir vekil sayısı (`TRUSTED_PROXIES`) verilirse adres **sağdan** okunur. `forward-headers-strategy` kaldırıldı. |
| 3 | Orta | **Kayıt ve yükleme için hız sınırı yoktu:** sınırsız spam hesap ve disk tüketimi. | Sınırsız 201/200. | IP başına saatlik kayıt sınırı (20), kullanıcı başına saatlik yükleme sınırı (60); ayarlanabilir. |
| 4 | Orta | **Devasa JSON gövdesi önce tamamen ayrıştırılıp sonra reddediliyordu** (bellek/CPU). | 400 KB gövde `413` yerine `400`. | `RequestSizeLimitFilter`: JSON gövdesi için üst sınır (64 KB); `Content-Length` biliniyorsa doğrudan `413`, değilse okuma sırasında sayılır. |
| 5 | Orta | **Bağımlılıklarda bilinen açıklar:** Spring Boot 3.2.5 destek dışıydı; güncel 3.5.16'da bile 5 pakette 16 bildirim vardı — **3'ü Tomcat'te kritik** (DIGEST/FORM kimlik doğrulama atlatma, erişim denetimi), 7'si yüksek (Jackson DoS/ReDoS). | OSV taraması. | Spring Boot 3.5.16'ya yükseltildi; Tomcat 10.1.60, Jackson 2.21.7, Log4j 2.25.5, commons-lang3 3.21.0 sabitlendi → **96 paketin hiçbirinde bildirim yok**. Dependabot eklendi. |
| 6 | Düşük | Yanlış `Content-Type` (form/text) **`500`** dönüyordu ve hata loguna yazılıyordu. | `415` beklenirken `500`. | `415` / `406` işleyicileri. |
| 7 | Düşük | `Permissions-Policy`, `Cross-Origin-Resource-Policy`, `Cross-Origin-Opener-Policy` başlıkları yoktu. | Başlık yok. | Eklendi. |
| 8 | Düşük | **Parola tahmini, çalınmış jetonla** hesap silme / parola değiştirme uç noktaları üzerinden sınırsız denenebilirdi (yeni özellik tasarlanırken fark edildi). | — | Aynı kilit mekanizması bu uç noktaların parola doğrulamasını da sayar. |

(Ayrıca mobil denetimde: profil sayfası 475 px'e taşıyor, müşteri ana sayfası 392 px, randevu tarih/saat adımı 1222 px'e taşıyordu; dokunma
hedefleri 33–35 px idi. Düzeltildi; ayrıntı CHANGELOG'da.)

## Test edildi ve güvenli bulundu (değişiklik gerekmedi)

- **Jeton sahteciliği:** yanlış anahtarla imzalı `ADMIN`, süresi dolmuş, yanlış yayınlayan (issuer), `sub` yok / sayı değil / negatif / olmayan kullanıcı,
  `alg: none` → hepsi `401`. **Geçerli imzalı jetonda `role: ADMIN` iddiası olsa bile** rol veritabanından okunur → `403` (yetki yükseltme yok).
- **Toplu atama (mass assignment):** kayıtta `role`, `enabled`, `id`, `customerId`, `passwordHash` gönderilse de yok sayılır.
- **IDOR taraması:** bir müşteri, diğerinin araç/randevu/müşteri/hesap kaynaklarına **14 farklı istekle** (GET/PUT/PATCH/DELETE, slot sorgusu dâhil) saldırdı: hepsi `403/404`, hedef veri değişmedi.
- **XSS:** hem statik inceleme hem **gerçek tarayıcı**: ad, soyad, adres, araç marka/model, randevu açıklaması ve yönetici notuna `<img onerror>`, `<svg onload>`, `<script>` yerleştirildi;
  yönetici panelinin tüm sayfaları ve randevu detayı gezildi → metinler **düz yazı** olarak görünür, DOM'a eleman enjekte edilmez, betik çalışmaz (`window.__xss` hiç tetiklenmedi).
  Sıkı CSP (`script-src 'self'`) satır içi betiği ayrıca engeller. `imageUrl` yalnızca `/uploads/…`, `/img/…` yollarını kabul eder (CSS/HTML enjeksiyonu yok).
- **CORS:** yabancı origin'e `Access-Control-Allow-Origin` verilmez. **Jeton adres çubuğunda (`?access_token=`) kabul edilmez.**
- **Actuator:** yalnızca `/health` açık, ayrıntı yok; `env`, `beans`, `heapdump`, `loggers`, `mappings`, `configprops`, `threaddump` kapalı.
- **Yol gezintisi (path traversal):** `..%2f`, `%2e%2e`, `\..\`, çift kodlama denemeleri `/uploads` ve `/img` altında dosya sızdırmaz.
- **Yükleme:** magic-number doğrulaması, sunucu tarafı dosya adı; sahte `Content-Type` ile HTML yüklemesi reddedilir. Hesap/müşteri silinince fotoğraflar diskten de silinir (yalnızca sunucunun ürettiği ad biçimiyle eşleşenler; `../` ile başka dosya silinemez).
- **Hata yanıtları:** bozuk JSON, geçersiz enum/tarih/sayı, olmayan kaynak → ayrıntı (sınıf adı, SQL, yığın izi) sızdırmaz. Hiçbir yanıtta parola özeti yok; doğrulama hatasında parola değeri geri yansıtılmaz.
- **Sayfalama / sıralama kötüye kullanımı:** devasa sayfa no, negatif, sayı olmayan değerler `5xx` üretmez; `sort` alanına SQL/ifade enjeksiyonu `400`.
- **Kullanıcı numaralandırma (giriş):** yanlış parola ile var olmayan kullanıcı **aynı** `401` mesajını ve benzer süreyi verir.
- **Gizli bilgiler:** koda gömülü üretim sırrı yok; `JWT_SECRET` kısaysa uygulama **başlamaz**; MySQL kullanıcı/parolası için varsayılan yok; `.env` git'e girmez.

## İkinci tur — herkese açık demo öncesi (2026-10-06)

**Kapsam:** "Misafir olarak dene" girişi ve internete açık dağıtım (Render). Yeni yüzey: kimliksiz bir uç nokta (`POST /auth/guest`) hesap, veri ve
CPU tüketir. Tasarım **önce tehdit modeliyle** yapıldı; her önlem bir testle korunur (`GuestLoginIntegrationTest`, `GuestLimitsIntegrationTest`,
`GuestDisabledIntegrationTest`, `DemoProfileIntegrationTest`, `LoginFloodIntegrationTest`, `LegacyImageMigrationIntegrationTest`).

| # | Önem | Bulgu / tehdit | Düzeltme (ve doğrulama) |
|---|------|----------------|--------------------------|
| 9 | **Yüksek** *(yayın engelleyici)* | **Bilinen kimlik bilgileri internete çıkabilirdi.** `h2` profili `admin@autoservis.com / Admin123!` ve sabit bir JWT anahtarıyla gelir; profil yanlış seçilirse (ya da Render'da varsayılan kalırsa) herkes yönetici olabilirdi. | Ayrı **`demo` profili:** `JWT_SECRET` zorunlu (varsayılan yok), yönetici ve bilinen parolalı hesap **yok**, H2 konsolu kapalı. Test: bilinen kimlik bilgileriyle giriş `401`, `users` tablosu boş. CI, Docker imajında da `demo` profilini doğrular. |
| 10 | Orta | **Giriş ucu CPU tüketimine açıktı.** Kilit yalnızca *başarısız* denemeleri ve (e-posta, IP) çiftini sayıyordu; farklı e-postalarla yapılan sınırsız deneme, her seferinde bir BCrypt hesabı (ücretsiz planın küçük işlemcisinde pahalı) yaptırabilirdi. | IP başına **dakikada 30 giriş denemesi** (başarılı/başarısız fark etmez) → `429`. `LoginFloodIntegrationTest`: her seferinde farklı e-posta ile 5 denemeden sonra `429`, doğru kimlik bilgisi de sayılır, başka IP etkilenmez. |
| 11 | Orta | **Misafir girişi kötüye kullanımı:** hesap/veri şişirme, tüm saatleri doldurma, rastgele kişilerin sunucuya dosya koyması, misafir hesabına parola denemesi, yetki yükseltme. | **Yalnızca müşteri rolü** (yönetici hiçbir yolla verilmez; rol her istekte veritabanından okunur). IP başına saatte 5 oturum + genel tavan 150 (dolunca önce süresi dolanlar temizlenir, sonra `429`); misafir başına en fazla 4 araç ve 4 aktif randevu; **dosya yükleme, parola değiştirme, hesap silme `403`**; parola 24 bayt rastgele ve hiçbir yerde saklanmaz/gösterilmez, e-posta `.invalid` uzantılı → parola ile girilemez; 6 saat sonra veriyle birlikte otomatik silinir; misafir jetonu 2 saat. |
| 12 | Düşük | **HSTS hiç gönderilmiyordu.** TLS'i vekil sonlandırınca istek uygulamaya HTTP görünür ve Spring varsayılan olarak başlığı yalnızca güvenli isteklerde yazar. | Her yanıtta `Strict-Transport-Security: max-age=31536000; includeSubDomains` (HTTP üzerinden gelen HSTS'yi tarayıcılar zaten yok sayar, yerel geliştirmeyi etkilemez). `SecurityAuditIntegrationTest`'te doğrulanır. |
| 13 | Düşük *(telif)* | **Kaynağı/lisansı belgelenemeyen fotoğraflar** (`hero.jpg`, `cars/c01–c20.jpg`) herkese açık sitede ve depoda yer alacaktı. | Hepsi çıkarıldı; yerine özgün SVG çizimler (`scripts/generate_car_art.py`). Mevcut veritabanlarındaki eski `.jpg` adresleri ilk açılışta yeni adreslere çevrilir. |

Sertleştirme (bulgu değil): `Server` yanıt başlığı açıkça kapatıldı, `server.shutdown=graceful`, JVM belleği 512 MB'lık ücretsiz plana göre sınırlandı.

**Test edildi ve güvenli bulundu (ikinci tur):** misafir **hiçbir yönetici uç noktasına giremez** (`/customers`, `/mechanics`, `/admin/*` → `403`; misafir
jetonuyla `PATCH /admin/users/{id}/enabled` de `403`); **iki misafir birbirinin araç/randevusunu göremez** (`404`); misafir hesabına yaygın parolalarla ve
kendi e-postasıyla giriş `401`; kayıtlı müşterilere misafir kotaları **uygulanmaz**; süresi dolan misafir silinince jetonu `401` olur, yeni misafir ve kayıtlı
hesaplar etkilenmez; `demo` profilinde `/h2-console` `200` dönmez ve misafir yalnızca kendi 2 aracını görür (8 örnek müşterinin araçları görünmez).

## Üçüncü tur — parola kurtarma ve e-posta (2026-10-21, v1.4)

**Kapsam:** analizdeki K5 bulgusu (parolasını unutan kullanıcının hesabını kaybetmesi) ve randevu e-postaları. Yeni yüzey: kimliksiz iki uç nokta
(`POST /auth/password/forgot`, `POST /auth/password/reset`), yöneticinin parola koyabilmesi ve dışarıya giden e-posta. Tehdit modeli önce yazıldı;
her önlem testle korunur (`PasswordRecoveryIntegrationTest`, `MailNotifierTest`, `MailAfterCommitTest`, `AppointmentMailIntegrationTest`, `CalendarIntegrationTest`, `IcsCalendarTest`).

| Tehdit | Önlem | Test |
|---|---|---|
| Hesap numaralandırma ("bu e-posta kayıtlı mı?") | `forgot` her durumda **aynı gövdeyle `202`** döner (var / yok / misafir / devre dışı) | var ve yok için yanıt metni birebir aynı |
| Jetonun tahmini veya veritabanından çalınması | 32 bayt `SecureRandom` (256 bit); veritabanında yalnızca **SHA-256 özeti**; 30 dakika; **tek kullanımlık**; yeni istek ve parola değişikliği eskisini geçersiz kılar | özet 64 karakter ve jetonu içermez; ikinci kullanım `400`; süresi geçmiş `400`; uydurma jeton `400` |
| Jetonun loglara / üçüncü taraflara sızması | Bağlantı `#parola-sifirla/<jeton>`: jeton URL **parçasında**, tarayıcı sunucuya, vekile veya `Referer` ile göndermez; ön yüz jetonu hemen adres çubuğundan siler | — (tasarım) |
| Host başlığı zehirlemesi (bağlantının saldırgan alan adına üretilmesi) | Taban adres `APP_BASE_URL` ayarından; istek başlıklarından hiç okunmaz | e-postadaki bağlantı ayarlı adresle başlar |
| E-posta bombardımanı / kaba kuvvet | IP başına saatte 10, **e-posta başına saatte 3** istek; `reset` IP başına saatte 20 (`RateLimiter`, `429` + `Retry-After`) | 4. istek `429` (farklı IP'lerden de) |
| Misafir hesaplarının ele geçirilmesi | Misafire jeton üretilmez, geçici parola verilmez (`409`); `.invalid` adreslere e-posta gönderilmez | misafir için olay yok; `409`; `MailNotifierTest` |
| Geçici parolanın kalıcı olarak kullanılması | 12 karakter, `SecureRandom`, yalnızca yanıtta **bir kez** (`Cache-Control: no-store`), BCrypt ile saklanır, loglanmaz; hesap `must_change_password` olur ve parolayı değiştirene kadar `GET /auth/me` ve `POST /auth/password` dışındaki her API `403` | özet BCrypt, eski parola `401`, araç listesi `403` → değişiklikten sonra `200` |
| Yetki yükseltme | Geçici parola yalnızca yönetici (`/admin/**` URL kuralı + `@PreAuthorize`); yönetici kendi parolasını bu yolla değiştiremez | müşteri jetonuyla `403`, kendi hesabı `409` |
| E-posta akışı ana işlemi bozması / yanlış e-posta | İçerik işlem içinde üretilir, gönderim `AFTER_COMMIT` + `@Async`; SMTP hatası yutulup loglanır; geri alınan işlem e-posta göndermez | commit edilen gönderilir, geri alınan gönderilmez |
| Takvim dosyasında başkasının randevusu / alan enjeksiyonu | `.ics` aynı sahiplik kuralıyla (`404`); metinde `\` `;` `,` ve satır sonu kaçışlanır | başka müşteri `404`; `STATUS:CANCELLED` enjeksiyonu yeni satır açamaz |

**Bilinçli ödünleşimler (kalan risk):**
- **SMTP yokken bağlantı loga yazılır.** Log erişimi olan herkes (işletmeci) o hesabın parolasını sıfırlayabilir. Log erişimi zaten yönetici düzeyinde
  kabul edildi; gerçek kullanımda SMTP ayarlanmalı.
- **Zamanlama farkı:** var olan hesapta jeton üretimi ve veritabanı yazımı yapılır, olmayanda yapılmaz (e-posta ayrı iş parçacığında gittiği için fark
  milisaniyeler düzeyindedir). Hız sınırı toplu taramayı zaten keser.
- **Parola değişince/sıfırlanınca açık oturumlar düşmez** (durumsuz JWT, 8 saat). Hesap devre dışı bırakmak jetonu hemen geçersiz kılar.
- **Geçici parolanın süresi yoktur;** yönetici yeni bir tane üretince eskisi geçersiz olur. Kullanıcıya güvenli kanaldan (telefonda kimlik doğrulayarak) iletilmelidir.
- **Kayıtta e-posta doğrulaması hâlâ yok:** e-postalar yalnızca kullanıcının kendi girdiği adrese gider; yanlış adres yazan kullanıcı bildirim alamaz.

## Kalan riskler ve öneriler

- **Kayıtta e-posta doğrulaması yok.** Hesap herhangi bir adresle açılabilir (artık hız sınırlı). v1.4 e-posta bildirimleri bu adrese gider; başkasının adresiyle açılan hesap o kişiye randevu e-postası gönderebilir (içerik yalnızca randevu bilgisidir). E-posta doğrulaması öncelikli öneri olarak kalıyor.
- **Kayıt uç noktası e-posta kayıtlı mı bilgisini verir (`409`).** Giriş numaralandırmaya karşı korumalı olsa da kayıt bunu açığa çıkarır; e-posta doğrulamasıyla birlikte çözülür.
- **Hesap bazlı kilidin bedeli:** hesap adını bilen biri o hesabı 15 dk kilitleyebilir (20 hata). Sınırsız tahmine karşı bilinçli bir ödünleşimdir; `app.security.login-max-per-account` ile ayarlanır.
- **Hız sınırları bellek içidir (tek sunucu).** Çoklu sunucuda paylaşımlı depo (Redis vb.) gerekir. `booking_lock` ise veritabanında olduğundan çoklu sunucuda da çalışır.
- **İstemci IP'si vekil zincirinize bağlıdır.** Varsayılan `TRUSTED_PROXIES=0` güvenlidir (başlık okunmaz) ama vekil arkasında tüm kullanıcılar tek IP gibi görünür; doğru sayıyı verin (çok büyük değer sahte başlığa güvenmek demektir). Hesap tavanı her durumda korur.
- **Jeton `localStorage`'da** (XSS'e karşı kaçışlama + sıkı CSP ile korunur). HttpOnly çerez + CSRF modeli daha sağlamdır; yol haritasında.
- **Oturum iptali yok** (yenileme jetonu yok): jeton süresi 8 saattir; hesabı devre dışı bırakmak jetonu anında geçersiz kılar (rol/durum her istekte okunur), parola değişiminde diğer jetonlar iptal **edilmez**.
- **Dosya yükleme:** yalnızca resim kabul edilir; yine de gerçek kullanıcıya açılacaksa görüntü yeniden kodlama (metadata/polyglot temizliği) ve antivirüs düşünülmeli.
- **Swagger/OpenAPI herkese açık** (varsayılan). Gerçek üretimde `SWAGGER_ENABLED=false` önerilir (herkese açık demoda portföy değeri için bilerek açık bırakılabilir).
- **Demo: misafirler paylaşılan kapasiteyi geçici olarak doldurabilir.** Kotalar tek misafiri sınırlar; çok sayıda IP'den toplam 150 misafir × 4 randevu aynı saatleri
  tutabilir. Etkisi, demonun 6 saatlik temizliğine kadar sürer ve veri zararı yoktur; saldırı sürerse `GUEST_LOGIN_ENABLED=false` ile kapatılır.
- **Demoda kayıt da açıktır** (IP başına saatte 20 hesap, bellek içi veritabanı). Ziyaretçilere gerçek kişisel veri girmemeleri söylenmelidir.
- **Render'da `TRUSTED_PROXIES=1`** canlıda doğrulandı (2026-10-06, `https://autoservis-randevu.onrender.com`): aşağıdaki deneyde 8 denemenin sonucu `401 401 401 401 401 429 429 429`
  oldu — sahte `X-Forwarded-For` kilidi aşmadı. Hız sınırı sayaçları bellek içidir: yeniden başlatmada sıfırlanır.
- **MySQL profili ve Docker bu ortamda çalıştırılıp doğrulanmadı** (Docker/MySQL kurulu değildi).
- **Şema yönetimi `ddl-auto=update`:** sürümlü migration (Flyway) yok; üretimde şema değişikliklerini elle gözden geçirin ve yedek alın.
- **Bağımlılık sabitlemeleri** (`pom.xml` içindeki `tomcat.version` vb.) Spring Boot kendi sürümünü güncelleyince kaldırılmalıdır.

## Kontrolleri yeniden çalıştırma

```bash
./mvnw test -Dtest='SecurityAuditIntegrationTest,RateLimitIntegrationTest,BookingConcurrencyIntegrationTest'
./mvnw test -Dtest='Guest*IntegrationTest,DemoProfileIntegrationTest,LoginFloodIntegrationTest'   # ikinci tur (demo)
./mvnw verify          # tüm testler + kapsam raporu (target/site/jacoco/index.html)
```

**Canlı dağıtımda istemci-IP deneyi** (yalnızca uydurma bir e-posta için yanlış giriş yapar; her seferinde **yeni bir e-posta** kullanın): aynı e-postaya, her istekte
*farklı* `X-Forwarded-For` ile art arda yanlış parola gönderin. Beklenen: 6. denemede `429` ("çok fazla deneme"). Başlık sahteciliği işe yarasaydı hiç kilitlenmezdi.
Deneyi yeni sürüm tamamen yayına girdikten sonra yapın (dağıtım sürerken eski ve yeni örnek ayrı sayaçlarla yanıtlayabilir).

Bağımlılık taraması (OSV) için çalışma zamanı bağımlılıklarını listeleyip [api.osv.dev](https://google.github.io/osv.dev/api/) toplu sorgusuna gönderebilirsiniz
(`./mvnw dependency:list -DincludeScope=runtime -DoutputFile=deps.txt`).
