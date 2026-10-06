# Analiz ve Yol Haritası

Bu belge, projenin başlangıç durumunun (v0.0.1) denetimini, tespit edilen eksikleri ve
bunları kapatan yol haritasını içerir. Durum sütunu: ✅ tamamlandı · ⏭️ bilinçli olarak ertelendi.

## 1. Proje hangi problemi çözüyor?

Oto servislerinde müşteri, araç, usta ve randevu kayıtları çoğunlukla defter/Excel ile tutulur.
Sonuç: aynı araca çift randevu, kimin hangi işi yaptığının belirsizliği, geçmiş servis kayıtlarına
ulaşamama. Proje bu süreci dijitalleştirir: **müşteri** kendi aracı için online randevu alır ve
takip eder; **servis yöneticisi** randevuları onaylar, usta atar, iş akışını (beklemede → onaylandı →
devam ediyor → tamamlandı) yönetir.

## 2. Başlangıç değerlendirmesi

**İyi olanlar:** katmanlı mimari (controller → service → repository), Entity/DTO ayrımı,
merkezi hata modeli, durum geçiş makinesi (`AppointmentStatus`), Specification ile filtreleme,
sayfalama, Swagger, sade ve tutarlı bir arayüz. CRUD ve temel iş kuralları çalışıyordu.

**Temel sorun:** uygulama bir *demo CRUD* seviyesindeydi; gerçek bir sistemi taşıyan üç şey yoktu:
kimlik/rol, randevu iş kurallarının derinliği ve otomatik test/CI. Aşağıdaki eksiklerin çoğu bu üçünden türüyor.

## 3. Eksikler (madde madde)

Önem: 🔴 kritik · 🟠 yüksek · 🟡 orta · 🔵 düşük. "Doğrulandı" = çalışan uygulamada gözlemlendi.

### A. Güvenlik ve yetkilendirme
| # | Önem | Eksik | Durum |
|---|---|---|---|
| A1 | 🔴 | **Kimlik doğrulama yok.** Tüm `/api/**` anonim erişime açık; herkes `DELETE`/`PUT` ile veri silebilir/değiştirebilir. *(doğrulandı)* | ✅ |
| A2 | 🔴 | **Rol yok.** Yönetici de müşteri de aynı sayfaları görüyor; müşteri başkasının araç/randevusunu görebilir ve silebilir. | ✅ |
| A3 | 🟠 | Kişisel veriler (ad, telefon, e-posta, adres) anonim olarak listelenebiliyor (KVKK riski). *(doğrulandı)* | ✅ |
| A4 | 🟠 | H2 web konsolu açık ve korumasız (`/h2-console`) — veritabanına doğrudan erişim. | ✅ |
| A5 | 🟡 | Görsel yükleme yalnızca istemcinin gönderdiği `Content-Type`'a güveniyor (sahte olabilir), kimlik istemiyor; `imageUrl` serbest metin (CSS/HTML enjeksiyonu riski). | ✅ |
| A6 | 🟡 | 500 hatalarında `ex.getMessage()` istemciye sızıyor; bilinmeyen yol 500 dönüyor (`/uploads/` → 500). *(doğrulandı)* | ✅ |
| A7 | 🟡 | Sayfa boyutu sınırsız (`?size=100000` kabul ediliyor) → bellek/DoS. *(doğrulandı)* | ✅ |
| A8 | 🔵 | Güvenlik başlıkları (CSP vb.), parola politikası, kaba kuvvet koruması yok. | ✅ |
| A9 | 🔵 | MySQL profilinde varsayılan `root/root` kimlik bilgisi ve gizli anahtar yönetimi yok. | ✅ |

### B. İş kuralları ve veri bütünlüğü
| # | Önem | Eksik | Durum |
|---|---|---|---|
| B1 | 🟠 | **İptal edilen randevu saati kilitli kalıyor:** Javadoc "iptal dışı" diyor, kod `IPTAL`'i saymıyor. | ✅ |
| B2 | 🟠 | Usta çift rezervasyonu denetlenmiyor; `available` bayrağı hiçbir yerde uygulanmıyor; ustasız iş başlatılabiliyor. | ✅ |
| B3 | 🟠 | Çalışma saati, kapalı gün, kapasite ve ileri tarih sınırı yok; sunucu her tarihi kabul ediyor. | ✅ |
| B4 | 🟠 | Müşteri/araç silmek, aktif randevuları sessizce cascade ile siliyor. | ✅ |
| B5 | 🟡 | Aynı randevuya eşzamanlı durum değişikliğinde yarış durumu (kilit yok). | ✅ |
| B6 | 🟡 | E-posta benzersiz değil; plaka normalize edilmiyor (`34 MB 200` ≠ `34MB200`). | ✅ |
| B7 | 🟡 | Seed verisi geçmiş tarihli; düzenleme `@Future` ile reddediliyor; `ALTER ... RESTART` H2'ye özgü. | ✅ |
| B8 | 🔵 | Zaman kaynağı (`Clock`) enjekte edilmiyor → zamana bağlı kurallar test edilemez. | ✅ |
| B9 | 🔵 | Randevu için oluşturma/güncelleme zamanı ve yönetici notu yok. | ✅ |

### C. Arayüz
| # | Önem | Eksik | Durum |
|---|---|---|---|
| C1 | 🔴 | **Yöneticiye özel sayfa yok:** randevu yönetimi (onay, usta atama, ücret, iş akışı), günlük plan, kullanıcılar. | ✅ |
| C2 | 🔴 | **Müşteriye özel sayfa yok:** yalnızca kendi araç/randevuları, iptal, profil, parola değiştirme. | ✅ |
| C3 | 🟠 | Giriş/kayıt ekranı ve oturum yönetimi yok. | ✅ |
| C4 | 🟠 | **Takvim tarih hatası:** `toISOString()` yerel geceyi UTC'ye çevirdiği için UTC+3'te seçilen gün bir önceki güne kayıyor. | ✅ |
| C5 | 🟠 | Saat slotları sabit ve müsaitlik bilgisi yok; dolu saat ancak gönderince `409` veriyor. | ✅ |
| C6 | 🟡 | Panel `size=200` randevu çekip istemcide sayıyor; "Aktif randevu" aslında *tüm* randevular. Ölçeklenmez. | ✅ |
| C7 | 🟡 | Seçim kutuları tüm listeyi çekiyor (`size=200`); sayfa sınırı gelince bozulur. Sunucu tarafı arama yok. | ✅ |
| C8 | 🟡 | Listelerde arama yok; müşteri/araç/randevu kartlarında N+1 sorgu. | ✅ |
| C9 | 🔵 | Tek 860 satırlık `app.js`; erişilebilirlik (ARIA, odak yönetimi, Esc ile kapatma) zayıf. | ✅ |

### D. Kalite, test ve dağıtım
| # | Önem | Eksik | Durum |
|---|---|---|---|
| D1 | 🟠 | Entegrasyon/güvenlik/controller testi yok (yalnızca 19 birim test). → **139 test** (~%94 kapsam) | ✅ |
| D2 | 🟠 | `contextLoads` testi **geliştirme dosya veritabanına** bağlanıyor; uygulama açıkken kilit hatasıyla düşüyor. *(doğrulandı)* | ✅ |
| D3 | 🟡 | CI yok, Dockerfile yok, lisans yok. | ✅ |
| D4 | 🟡 | Şema yönetimi `ddl-auto=update`; sürümlü migration (Flyway) yok. | ⏭️ |
| D5 | 🔵 | Sağlık ucu (actuator) yok; beklenmeyen hatalar loglanmıyordu. | ✅ |

### E. Depo ve dokümantasyon
| # | Önem | Eksik | Durum |
|---|---|---|---|
| E1 | 🟠 | Git deposu değil; `.gitignore` kişisel dosyaları (`.claude/`, ders raporu) kapsamıyor. | ✅ |
| E2 | 🟡 | README yanlış bilgi içeriyor (`data.sql`, `jdbc:h2:mem`, "3 müşteri") ve rol/oturum anlatmıyor. | ✅ |
| E3 | 🟡 | Ekran görüntüleri eski arayüze ait; Postman koleksiyonu kimlik doğrulamasız. | ✅ |

> **D4 neden ertelendi:** Flyway şeması hem H2 hem MySQL'de doğrulanmadan yayımlamak, hiç migration
> olmamasından daha riskli. MySQL'e karşı Testcontainers ile doğrulanabildiğinde yapılmalı (bkz. Faz 7).

## 4. Yol haritası

| Faz | Kapsam | Kapatılan maddeler |
|---|---|---|
| **0 – Temel** | Test izolasyonu (in-memory test profili), `Clock`, sayfa boyutu sınırı, hata yönetimi sertleştirme | D2, A6, A7, B8 |
| **1 – Kimlik ve roller** | `AppUser` + `ADMIN`/`CUSTOMER` rolleri, JWT, kayıt/giriş/profil/parola, giriş denemesi sınırı, güvenlik başlıkları, H2 konsolunu kapatma | A1–A4, A8, A9 |
| **2 – Sahiplik kuralları** | Müşteri yalnızca kendi araç/randevusunu görür/değiştirir; yönetici her şeyi yönetir | A2, A3 |
| **3 – Randevu iş kuralları** | Çalışma saati/kapasite politikası, slot müsaitliği API'si, usta çakışması + `available`, `IPTAL` slotu serbest bırakır, aktif randevusu olan kaydın silinmesini engelleme, satır kilidi, yönetici notu, zaman damgaları | B1–B6, B9, C5 |
| **4 – Yönetici API'si** | İstatistik ucu, kullanıcı yönetimi, arama/filtre (`q`, usta, tarih aralığı), N+1 giderme | C6–C8 |
| **5 – Arayüz** | Giriş/kayıt, role göre menü ve sayfalar: müşteri portalı + yönetici paneli (randevu yönetimi tablosu, günlük plan, kullanıcılar), sunucu taraflı arama, takvim hatası düzeltmesi, modüler JS, erişilebilirlik | C1–C4, C6–C9 |
| **6 – Test, CI, yayın** | Entegrasyon + güvenlik testleri, GitHub Actions, Dockerfile, README, Postman, ekran görüntüleri, lisans, `.gitignore` | D1, D3, D5, E1–E3 |
| **7 – Sonraki adımlar** | Flyway + MySQL Testcontainers, e-posta/SMS bildirimi, ödeme/fatura, soft-delete, yenileme jetonu (refresh token), HttpOnly çerez ile oturum | D4 |

## 5. Tasarım kararları

- **Oturum:** durumsuz (stateless) JWT (HS256, Spring'in Nimbus desteği). Swagger/Postman ile test edilebilir.
  Jeton tarayıcıda `localStorage`'da tutulur; XSS'e karşı tüm dinamik metin kaçışlanır ve sıkı bir CSP uygulanır.
  Daha sıkı model (HttpOnly çerez + CSRF) Faz 7'de.
- **Yetki:** iki katman — `SecurityFilterChain` (URL/rol) + servis katmanında sahiplik denetimi.
  Başkasının kaydına erişim `403` yerine `404` döner (kaydın varlığı sızdırılmaz).
- **Roller:** `ADMIN` (servis yöneticisi), `CUSTOMER` (kayıt olan müşteri). Müşteri kaydı = kullanıcı + `Customer` profili.
- **Randevu kapasitesi:** bir saat diliminde eşzamanlı randevu sayısı, *müsait usta sayısıyla* sınırlıdır.

## 6. Doğrulanan sonuçlar

Aşağıdakiler çalışan uygulamada ve otomatik testlerle **doğrulanmıştır**:

| Ölçüt | Önce | Sonra |
|---|---|---|
| Anonim `GET /api/v1/customers` (telefon, e-posta) | `200` — tüm kişisel veri açık | `401` |
| Müşteri hesabıyla `/customers`, `/mechanics`, `/admin/*` | (rol yoktu) | `403` |
| Müşteri başkasının aracı/randevusu | görülür, değiştirilir, silinir | `404` (varlığı sızdırılmaz) |
| Yönetici ile müşteri arayüzü | aynı sayfalar | ayrı menü, ayrı sayfalar; yönetici tablosu, onay/usta atama akışı, panel |
| `?size=100000` | kabul ediliyordu | en fazla 100 |
| `/uploads/` | `500` | `404` |
| H2 konsolu | açık, korumasız | kapalı |
| İptal edilen randevu saati | kilitli kalıyordu | serbest bırakılıyor |
| UTC+3'te takvimde gün seçimi | bir gün kayıyordu | seçilen gün doğru |
| Otomatik test | 19 (yalnızca birim), `contextLoads` geliştirme DB'sine bağlanıyordu | **139** (birim + tam yığın entegrasyon + saldırgan gözüyle güvenlik + eşzamanlılık), ~%94 satır kapsamı, bellek içi DB |
| Eski `data/` veritabanından yükseltme | — | eski şemalı DB ile denendi: şema otomatik genişledi, mevcut veri korundu, yönetici + demo hesaplar oluştu |

**Bilinçli olarak yapılmayanlar:** Flyway (D4, gerekçe yukarıda), Docker imajının ve MySQL profilinin bu ortamda çalıştırılarak denenmesi (Docker/MySQL kurulu değildi; `Dockerfile` ve `docker-compose.yml` standart yapıdadır ama **çalıştırılıp doğrulanmamıştır**), GitHub Actions iş akışının çalıştırılması (depo henüz GitHub'da değil).

> **Sonraki adım:** bu analizden sonra ayrıca bağımsız bir **güvenlik denetimi** yapıldı (yarış durumu, giriş kilidi aşma, bağımlılık açıkları vb. bulundu ve düzeltildi): [SECURITY_AUDIT.md](SECURITY_AUDIT.md). İleriye dönük plan: [ROADMAP.md](ROADMAP.md).
