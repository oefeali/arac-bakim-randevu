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

## Sıradaki

| Fikir | Neden |
|---|---|
| Flyway + MySQL Testcontainers | Sürümlü şema; MySQL profilini CI'da gerçekten doğrulamak |
| E-posta doğrulaması + bildirimler (onay/hatırlatma) | Hesap sahteciliğini azaltır; müşteri randevu durumunu e-postayla öğrenir |
| Parola sıfırlama | Şu an yalnızca "parolamı değiştir" var |
| HttpOnly çerez + CSRF veya yenileme jetonu | Jetonu `localStorage`'dan çıkarmak, oturum iptali |
| Paylaşımlı hız sınırı deposu (Redis) | Çoklu sunucuda giriş/kayıt sınırlarının genel olması |
| Soft-delete + denetim kaydı (audit log) | Silinen/değişen kayıtların izi; "kim neyi onayladı" |
| Fatura / ödeme | Tamamlanan işten fatura; tahmini ücret yanında nihai ücret |
| Usta takvimi / vardiya | Kapasiteyi "müsait usta sayısı"ndan gerçek vardiyaya taşımak |
| Playwright uçtan uca testleri | Arayüz etkileşimlerini (sihirbaz, modal) CI'da doğrulamak |
| Demo için kalıcı veritabanı (ücretsiz Postgres) + `postgres` profili | Uyku/yeniden başlatmada verinin silinmemesi (şimdilik bellek içi) |
