# Yol haritası

## v1.0 — yayınlandı

Başlangıç prototipinin (kimlik/rol yok, tek tip arayüz, 19 birim test) rol tabanlı bir ürüne dönüştürülmesi. Ayrıntı: [ANALIZ_VE_YOL_HARITASI.md](ANALIZ_VE_YOL_HARITASI.md).

- **Güvenlik:** JWT + `ADMIN`/`CUSTOMER`, kayıt bazlı sahiplik (`404`), BCrypt, iki katmanlı giriş kilidi, hız sınırları, sıkı CSP, yükleme doğrulaması, sırlar ortam değişkeninde. Bağımsız öz denetim: [SECURITY_AUDIT.md](SECURITY_AUDIT.md).
- **Ürün:** müşteri portalı + yönetici paneli; randevu sihirbazı (sunucudan saat doluluğu), onay/usta atama/tamamlama akışı, günlük program, usta iş yükü, kullanıcı yönetimi, **KVKK sayfası ve hesap silme**.
- **Doğruluk:** randevu politikası (çalışma saati, kapasite, usta çakışması), iptal saati serbest bırakır, **yarış durumuna karşı veritabanı kilidi**, aktif randevusu olanın silinememesi.
- **Mühendislik:** 139 test (~%94 satır kapsamı), JaCoCo, CI, Dockerfile + Compose, Dependabot, bağımlılık taraması (OSV) temiz, belgeler.
- **Arayüz:** mobil (375 px) denetimi, erişilebilirlik (odak yönetimi, Esc, ARIA, ≥ 44 px dokunma hedefi), takvim saat dilimi hatası düzeltildi.

## v1.1 — herkese açık demo

- **Ziyaretçi (misafir) girişi:** parolasız, her ziyaretçiye ayrı geçici **müşteri** hesabı + örnek veri; yönetici yetkisi yok; kotalar, IP/genel tavanlar, otomatik temizlik.
- **`demo` profili + `render.yaml`:** bilinen kimlik bilgisi/yönetici yok, bellek içi veritabanı, tek tıkla Render dağıtımı; Docker imajı CI'da `demo` profiliyle de doğrulanır.
- **Güvenlik (ikinci tur):** IP başına giriş tavanı (BCrypt CPU tüketimi), HSTS, sertleştirilmiş varsayılanlar — [SECURITY_AUDIT.md](SECURITY_AUDIT.md).
- **Görseller:** belgelenemeyen lisanslı fotoğraflar çıkarıldı; özgün SVG çizimler (`scripts/generate_car_art.py`).
- **Mühendislik:** 158 test (~%95 satır kapsamı).

## Sıradaki — kullanıcı odaklı paketler

Kaynak: [GEREKSINIM_ANALIZI.md](GEREKSINIM_ANALIZI.md) (gerçek kullanıcı gözünden analiz, 2026-10-21). Sıra, etki × güven ÷ efor puanına ve
"para harcanmayacak" kısıtına göredir. Her paket kendi başına yayınlanabilir.

| Sürüm | Paket | İçerik | Kimin sorununu çözer | Durum |
|---|---|---|---|---|
| **v1.2** | **A — Doğru ve dürüst** | "Gelmedi" durumu · onaylanmamış geçmiş taleplerin otomatik iptali · geçmişe onay yok · panelde *sonuç bekleyen* randevular · onaylı randevuya iptal son süresi · `+90 (532) …` biçimli telefon | Yönetici (yanlış sayılar), müşteri (çelişkili ekran) | ✅ Tamamlandı (170 test) — [plan](plans/2026-10-21-paket-a.md) |
| v1.3 | B — Canlı demo kendini anlatsın | Herkese açık tanıtım bölümü (hizmetler, süre/fiyat aralığı, saatler, adres) · misafirin servis tarafını da görmesi · misafir randevusunun kendiliğinden ilerlemesi | Demo ziyaretçisi / işe alımcı, yeni müşteri | ✅ Tamamlandı (172 test) — [plan](plans/2026-10-21-paket-b.md) |
| v1.4 | C — Randevudan sonra da bilgilendir | Muayene / bakım hatırlatıcısı · takvime ekle (`.ics`) · e-posta bildirimleri (onay, hatırlatma, araç hazır) · parola sıfırlama | Müşteri | ✅ Tamamlandı (200 test) — [plan](plans/2026-10-21-paket-c.md) |
| v1.5 | D — Atölyenin gerçek zamanı | Haftalık usta × saat takvimi · iş kalemleri + müşterinin ek iş onayı · hizmete göre süre + uzmanlık eşleşmesi | Yönetici, müşteri (şeffaflık) | ✅ Tamamlandı (225 test) — [plan](plans/2026-10-21-paket-d.md) |

**Bilinçli olarak kapsam dışı:** online ödeme, SMS/WhatsApp (ücretli), stok/muhasebe/e-fatura, çoklu şube, yerel mobil uygulama.

## Teknik borç (paketlerle birlikte ele alınır)

| Fikir | Neden |
|---|---|
| Flyway + MySQL Testcontainers | Sürümlü şema; MySQL profilini CI'da gerçekten doğrulamak |
| E-posta doğrulaması | Hesap sahteciliğini azaltır (C paketinin e-posta altyapısıyla) |
| HttpOnly çerez + CSRF veya yenileme jetonu | Jetonu `localStorage`'dan çıkarmak, oturum iptali |
| Paylaşımlı hız sınırı deposu (Redis) | Çoklu sunucuda giriş/kayıt sınırlarının genel olması |
| Soft-delete + denetim kaydı (audit log) | Silinen/değişen kayıtların izi; "kim neyi onayladı" |
| Playwright uçtan uca testleri | Arayüz etkileşimlerini (sihirbaz, modal) CI'da doğrulamak |
| Demo için kalıcı veritabanı (ücretsiz Postgres) + `postgres` profili | Uyku/yeniden başlatmada verinin silinmemesi (şimdilik bellek içi) |
