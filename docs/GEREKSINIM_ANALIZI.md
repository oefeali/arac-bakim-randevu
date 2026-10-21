# Gereksinim analizi — gerçek kullanıcı gözünden (2026-10-21)

Amaç: yeni eklentilere başlamadan önce **kimin, hangi işi yaparken nerede takıldığını** bulmak ve yalnızca gerçekten işe yarayacakları seçmek.
Yöntem: (1) uygulama yerelde müşteri ve yönetici hesabıyla baştan sona gezildi, (2) bulgular kodda doğrulandı, (3) piyasadaki servis yazılımları ve
müşteri anketleriyle karşılaştırıldı. Kod yazılmadı.

> Kanıt etiketleri: **[gözlem]** uygulamada görüldü · **[kod]** kaynakta doğrulandı · **[piyasa]** dış kaynak (çoğu satıcı yayını; gösterge niteliğinde) · **[çıkarım]** yorum.

---

## 1. Kullanıcılar ve yapmaya çalıştıkları iş

| Kullanıcı | Gerçek hayattaki hâli | Asıl işi (job-to-be-done) | Bugün sistemde mi? |
|---|---|---|---|
| **Araç sahibi (müşteri)** | Çalışıyor, yılda 1–3 kez servise gelir, telefonla aramaktan kaçınır | "Aracımı aramadan servise sokayım, **ne zaman hazır, ne kadar tutacak** bileyim" | ✅ Var |
| **Servis danışmanı / atölye sahibi (yönetici)** | Gün boyu telefon, tezgâh, usta arasında koşturur | "Günü planlayayım, **gelmeyenleri ve sarkan işleri** göreyim, telefon yükü azalsın" | ✅ Var |
| **Usta (teknisyen)** | Elleri yağlı, masada değil, telefonu var | "Bugün hangi araçlar bende, ne yapılacak; bitince işaretleyeyim" | ❌ **Kullanıcı değil**, yalnızca kayıt |
| **Demo ziyaretçisi / işe alımcı** | CV'deki bağlantıya tıklar, 1–2 dakika ayırır | "Bu proje ne yapıyor, ne kadar iyi — hemen göreyim" | ⚠️ Yalnızca müşteri tarafını görür |

---

## 2. Kullanıcı yolculukları ve sürtünme noktaları

### 2.1 Müşteri

| Adım | Bugün | Sürtünme |
|---|---|---|
| Siteyi ilk açış | Doğrudan giriş/kayıt ekranı **[gözlem]** | Hizmetler, fiyat aralığı, adres, çalışma saatleri, telefon **giriş yapmadan görülemiyor**. Yeni müşteri "bu servis nerede, ne yapıyor" sorusunun yanıtını alamadan kayıt olmaya zorlanıyor. |
| Kayıt | Ad, soyad, telefon, e-posta, parola | Telefon yalnızca rakam kabul ediyor (`^[0-9]{10,15}$`); `+90 (532) …` yazan kullanıcı hata alır **[kod]** `RegisterRequest.java:35` (boşluklar ön yüzde temizleniyor, `+` ve parantez temizlenmiyor). |
| Parolayı unutma | **Çözüm yok** | "Parolamı unuttum" bağlantısı yok; yönetici de parola sıfırlayamıyor (yalnızca hesabı aç/kapat) **[kod]**. Unutan müşteri yeni hesap açmak zorunda kalır → araç ve geçmiş kaybolur. |
| Randevu alma | Araç → hizmet → tarih/saat → onay sihirbazı, dolu saatler kapalı **[gözlem]** | Hizmet kartlarında **süre ve fiyat aralığı yok**. Tek randevuda **tek hizmet** seçilebiliyor ("bakım + lastik" birlikte alınamıyor). "İlk boş saat" kısayolu yok. |
| Randevu sonrası | Durum yalnızca **siteye girince** görülür | **Hiç bildirim yok** (e-posta/SMS): onaylandı, yarın randevunuz var, aracınız hazır. Ankette katılımcıların %62'si elektronik durum güncellemesini değerli buluyor **[piyasa: FenderBender]**. Takvime ekle (.ics) yok. |
| İptal | Beklemede/Onaylandı iken her an iptal edilebilir | **Son dakika kuralı yok** — onaylanmış randevu 5 dakika kala iptal edilebilir, usta boşa bekler **[kod]** `ServiceAppointmentServiceImpl.java:202-207`. |
| Servis sırasında | Tek alanlı "servis notu" + tek "tahmini ücret" | **Ek iş onayı yok** ("balatalar da bitmiş, değiştirelim mi?" → müşteri onay/ret). Parça/işçilik kalemi yok. Müşteriler en çok **şeffaflık ve sürpriz ücret olmamasını** istiyor: 5 kişiden 4'ü şeffaflığı "çok önemli" buluyor **[piyasa: Meineke/Maru]**. |
| Servis bitince | Durum "Tamamlandı" olur | İş emri/fatura özeti (PDF/yazdır) yok, puan/yorum yok, **sonraki bakım önerisi yok**. |
| Araç bilgisi | Plaka, marka, model, yıl, km, görsel | **Muayene tarihi, sigorta/kasko bitişi** yok — Türkiye'de muayene hatırlatması gerçek ve tekrarlayan bir ihtiyaç **[çıkarım]**. |
| Tutarsız görünüm | Ana sayfada "Aktif randevum **0**", aynı sayfada tarihi geçmiş bir randevu **"Beklemede"** **[gözlem]** | Bkz. bulgu K1. |

### 2.2 Servis yöneticisi

| Adım | Bugün | Sürtünme |
|---|---|---|
| Sabah paneli açar | Bugün / onay bekleyen / 7 gün / aylık tutar, durum dağılımı, usta iş yükü **[gözlem]** | "Onay bekleyen **10**" kutusundaki talepler **4 ay öncesine** ait; "Devam ediyor 3" iş aylardır açık. **Sarkan iş uyarısı yok.** |
| Randevu tablosu | Varsayılan filtre **"Yaklaşan"** | Panel 10 bekleyen diyor, tablo "Bu kriterlere uygun randevu yok" diyor **[gözlem]**. Yönetici eski talepleri bulmak için filtreyi kendi değiştirmek zorunda. |
| Onaylama | Usta + ücret + not tek adımda | **Geçmiş tarihli randevu da onaylanabiliyor**: zaman denetimi yalnızca oluşturma/güncellemede var **[kod]** `ServiceAppointmentServiceImpl.java:106,167`. "Gelmedi" (no-show) durumu yok. |
| Usta atama | Listeden seçim | Uzmanlık alanı (Lastik, Boya…) **yalnızca etiket**; hizmet türüyle eşleştirme/öneri yok **[kod]** (`specialization` yalnızca mapper'da). Lastik işine boya ustası atanabilir. |
| Kapasite | Saat başına kapasite = müsait usta sayısı; her iş **1 saatlik dilim** | **Kaporta/boya günler sürer**, periyodik bakım 1–2 saat; hizmete göre süre yok → takvim gerçeği yansıtmıyor. Usta "Meşgul/Müsait" **elle** işaretlenen bayrak; izin/vardiya yok. |
| Günü görmek | Liste + "Bugünün programı" | **Usta × saat takvim (hafta) görünümü yok** — atölye planlamasının ana aracı. |
| Araç kabul / teslim | Yok | Kabul anında km, hasar fotoğrafı, "teslim alındı / teslim edildi" zamanı tutulmuyor. Rakip yazılımların hemen hepsinde **dijital araç muayenesi (fotoğraflı)** var **[piyasa: AutoLeap, Autoflow, GarageBox, AutoSoftWay]**. |
| Para | Tek "tahmini ücret" alanı | Nihai ücret, kalemler, tahsil edildi/edilmedi yok; aylık tutar tahmini ücret üzerinden hesaplanıyor **[çıkarım]**. |
| Raporlama / iz | Yok | Dışa aktarma (CSV/Excel) yok; "kim onayladı, kim ücreti değiştirdi" **denetim kaydı yok** (ROADMAP'te de açık). |

### 2.3 Usta

Usta sisteme giriş yapamaz; işleri yönetici başlatıp bitirir. Gerçek atölyede bu, yöneticinin her durum değişikliği için ustaya gitmesi demek.
"Bugünkü işlerim, not/fotoğraf ekle, başladım/bitti" ekranı **piyasada standart** (teknisyen mobil uygulaması) **[piyasa: Türkçe satıcı sayfaları]**.

### 2.4 Demo ziyaretçisi (CV açısından en kritik kullanıcı)

| Sorun | Etki |
|---|---|
| **Canlı demoda yönetici paneli görülemiyor** — misafir yalnızca müşteri | Projenin en güçlü kısmı (panel, iş akışı, usta ataması, istatistik) işe alımcıya **görünmüyor**. README'deki ekran görüntüleri tek kanıt. |
| Misafirin aldığı randevu **hiç ilerlemiyor** (onaylayacak yönetici yok) | Durum makinesinin yarısı (Onaylandı → Devam → Tamamlandı, usta notu) canlıda deneyimlenemiyor. |
| Ücretsiz sunucu uykuda: ilk açılış **~1 dakika** | Ziyaretçinin bir kısmı sayfa açılmadan çıkar **[çıkarım]**. |

---

## 3. Doğruluk hataları (yeni özellikten önce düzeltilmeli)

| # | Bulgu | Kanıt | Kullanıcıya etkisi |
|---|---|---|---|
| **K1** | Tarihi geçmiş **Beklemede / Onaylandı / Devam ediyor** randevular sonsuza kadar açık kalıyor; otomatik kapanış veya "Gelmedi" durumu yok | [gözlem] panel "10 onay bekleyen" (Haziran tarihli) · [kod] `AppointmentStatus.java` | Panel sayıları yanlış; müşteri ana sayfası kendisiyle çelişiyor; yönetici geçmişi onaylayabiliyor |
| **K2** | Geçmiş randevuya onay/başlat geçişi engellenmiyor | [kod] `ServiceAppointmentServiceImpl.java:106,167` (yalnızca oluşturma/güncelleme) | Hatalı kayıt, yanlış istatistik |
| **K3** | Panel ↔ randevu tablosu filtre uyuşmazlığı ("10 bekleyen" ↔ "kayıt yok") | [gözlem] | Yönetici bekleyen işi kaçırır |
| **K4** | Onaylı randevuya iptal için son süre yok | [kod] `ServiceAppointmentServiceImpl.java:202-207` | Boş kalan usta saati |
| **K5** | Parola kurtarma yolu hiç yok (ne kullanıcı ne yönetici) | [kod] `AuthServiceImpl.java:168` tek parola yazımı | Kalıcı hesap kaybı |

---

## 4. Piyasa karşılaştırması (servis yazılımlarında "olmazsa olmaz")

| Özellik | Piyasada | AutoServis |
|---|---|---|
| Online randevu | Hepsinde | ✅ (sunucu taraflı doluluk, yarış korumalı — **rakiplerden güçlü**) |
| Otomatik hatırlatma (SMS/e-posta) — gelmeyeni azaltmak için | AutoLeap, Autoflow, Eligant, Karbook | ❌ |
| Durum bildirimi (araç hazır, parça geldi, ek iş onayı) | Türkçe satıcıların çoğu; SMS/e-posta/WhatsApp | ❌ |
| Dijital araç muayenesi (fotoğraf/video) | AutoLeap, Autoflow, GarageBox, AutoSoftWay | ❌ |
| Teklifi müşterinin onaylaması (SMS/e-posta ile) | GarageBox | ❌ |
| İş emri, iş kartı | Hepsinde | ⚠️ Yalnızca randevu + not |
| Müşteri ve araç geçmişi (CRM) | Hepsinde | ✅ |
| Stok, muhasebe, e-fatura | Türkçe satıcıların çoğu | ❌ (bkz. kapsam dışı) |
| Rol bazlı güvenlik, sahiplik izolasyonu, denetlenmiş güvenlik | Belirtilmiyor | ✅ **Ayırt edici** |

Sonuç **[çıkarım]**: AutoServis'in randevu çekirdeği ve güvenliği piyasa düzeyinin üstünde. Eksik olan, **randevudan sonraki iletişim** (bildirim, onay, şeffaflık) ve **atölyenin gerçek zamanı** (süre, takvim, sarkan işler).

---

## 5. Önceliklendirme (ICE = Etki × Güven ÷ Efor, 1–5)

Kısıtlar: **para harcanmayacak** (ücretsiz barındırma, ücretli SMS yok), iki kişilik ekip, CV/demo değeri öncelikli, mevcut güvenlik seviyesi korunmalı.

| Sıra | Aday | Kime | E | G | Ef | **ICE** | Not |
|---:|---|---|:-:|:-:|:-:|:-:|---|
| 1 | **Herkese açık tanıtım bölümü** (hizmetler, süre/fiyat aralığı, çalışma saatleri, adres, iletişim) | Müşteri, ziyaretçi | 4 | 4 | 1 | **16** | Mevcut `SiteProperties` + `public/site` genişler |
| 2 | **Sarkan randevuların ele alınması** (K1–K3: geçmişe onay yok, "Gelmedi" durumu, otomatik kapanış, panel/tablo uyumu) | Yönetici, müşteri | 5 | 5 | 2 | **12.5** | Hata düzeltmesi; diğer her şeyin temeli |
| 3 | **Canlı demoda servis tarafını görme** (misafire ayrı, yalıtılmış "demo atölye" yöneticiliği *veya* salt okunur panel) | Ziyaretçi | 5 | 4 | 2 | **10** | Güvenlik tasarımı şart: gerçek yönetici yetkisi değil |
| 4 | **Demo'da randevunun kendiliğinden ilerlemesi** (birkaç dakikada onaylanır → başlar → tamamlanır, usta notuyla) | Ziyaretçi | 4 | 4 | 2 | **8** | 3 ile birlikte veya onun yerine |
| 5 | **Muayene / bakım hatırlatıcısı** (araca muayene tarihi + sonraki bakım km/tarih; panelde "yaklaşanlar") | Müşteri | 4 | 4 | 2 | **8** | Bildirim olmadan da ekranda değer üretir |
| 6 | **Takvime ekle (.ics)** | Müşteri | 2 | 4 | 1 | **8** | Ücretsiz "hatırlatma" — telefon takvimi hatırlatır |
| 7 | **CSV dışa aktarma** (randevular, müşteriler) | Yönetici | 2 | 4 | 1 | **8** | |
| 8 | **E-posta bildirimleri + parola sıfırlama** (onay, 24 saat önce hatırlatma, araç hazır) | Müşteri | 5 | 4 | 3 | **6.7** | Ücretsiz SMTP servisi gerekir; ücretsiz barındırmada giden e-posta kısıtı **doğrulanmalı** |
| 9 | **Haftalık usta × saat takvimi** | Yönetici | 4 | 4 | 3 | **5.3** | Salt görünüm; veri zaten var |
| 10 | **İş kalemleri + ek iş onayı** (müşteri onay/ret, nihai ücret) | Müşteri, yönetici | 5 | 4 | 4 | **5** | En büyük şeffaflık kazancı |
| 11 | **Hizmete göre süre + uzmanlık eşleşmesi** (kaporta çok dilim, usta önerisi) | Yönetici | 4 | 4 | 4 | **4** | Kapasite algoritmasına dokunur; testleri geniş |
| 12 | Denetim kaydı (kim neyi değiştirdi) | Yönetici | 3 | 4 | 3 | 4 | ROADMAP'te |
| 13 | Araç kabul/teslim (km, hasar fotoğrafı) + servis özeti yazdır/PDF | Yönetici, müşteri | 3 | 3 | 3 | 3 | |
| 14 | Puan/yorum | Müşteri | 2 | 3 | 2 | 3 | |
| 15 | Usta rolü + "bugünkü işlerim" | Usta | 3 | 3 | 4 | 2.3 | Yeni rol = yeni güvenlik yüzeyi |

### Önerilen paketler

- **Paket A — "Doğru ve dürüst" (önce bu):** 2 (sarkan randevular) + K4 (iptal son süresi) + telefon formatı. Küçük, test edilebilir, panel sayıları güvenilir olur.
- **Paket B — "Canlı demo kendini anlatsın" (CV etkisi en yüksek):** 1 + 3 veya 4. İşe alımcı 1 dakikada hem müşteri hem servis tarafını görür.
- **Paket C — "Müşteri randevudan sonra da bilgilensin":** 5 + 6, sonra 8 (e-posta altyapısı hazır olunca).
- **Paket D — "Atölyenin gerçek zamanı":** 9, sonra 10 ve 11.

---

## 6. Kapsam dışı (bilinçli olarak yapılmayacaklar)

- **Online ödeme** — gerçek para, yasal yük, demo için anlamsız.
- **SMS / WhatsApp** — ücretli; e-posta ve .ics ücretsiz karşılığı.
- **Stok, muhasebe, e-fatura** — ayrı bir ERP ürünü; projeyi dağıtır.
- **Çoklu şube, yerel mobil uygulama** — mobil web (375 px) zaten denetlendi.
- **Yapay zekâ sohbet botu** — kanıtlanmış ihtiyaç yok.

## 7. Başarı nasıl ölçülür

| Paket | Ölçüt |
|---|---|
| A | Panelde tarihi geçmiş "aktif" randevu sayısı = 0; geçmişe onay girişimi `409` döner (testle) |
| B | Ziyaretçi siteyi açtıktan sonra **tek tıkla** hem müşteri hem servis ekranını görebiliyor; misafirin randevusu demo süresi içinde "Tamamlandı"ya ulaşıyor |
| C | Her onaylı randevu için hatırlatma üretiliyor; .ics dosyası telefon takvimine eklenebiliyor |
| D | Yönetici bir haftayı tek ekranda görüyor; çok günlük iş takvimde doğru sayıda dilim tutuyor |

## 8. Bu analizde yapılmayanlar / sınırlar

- Gerçek servis çalışanı veya müşteriyle görüşme yapılmadı; kullanıcı ihtiyaçları gözlem, kod ve dış anketlerden çıkarıldı.
- Mobil (375 px) ve erişilebilirlik bu turda yeniden denetlenmedi (v1.0'da yapılmıştı).
- Piyasa kaynaklarının çoğu satıcı yayını; rakamlar gösterge niteliğinde.
- Yerel h2 veritabanındaki tarihler eski (Haziran); K1 bu yüzden görünür oldu, ancak aynı durum gerçek kullanımda her gelmeyen müşteride oluşur.

## Kaynaklar

- [FenderBender — müşterilerin %62'si elektronik durum güncellemesini değerli buluyor](https://www.fenderbender.com/running-a-shop/finance/article/33035248/study-shops-insurers-need-to-build-trust-communication-with-customers)
- [Meineke / Maru anketi — şeffaflık "çok önemli"](https://www.aftermarketnews.com/meineke-study-70-percent-say-transparency-is-very-important-when-picking-a-repair-shop/)
- [Shopmonkey — online randevu, durum güncellemesi, dijital teklif onayı](https://www.shopmonkey.io/blog/how-to-provide-a-better-auto-care-experience-for-customers)
- [Repairer Driven News / J.D. Power — gecikme ve "onay bekleme" memnuniyeti düşürüyor](https://www.repairerdrivennews.com/2018/11/08/j-d-power-repair-process-doing-pretty-well-for-auto-insurer-satisfaction-avoid-delays-lack-of-updates/) *(2018; eski veri, sigorta onarımı)*
- [Revmo — müşterilerin çoğu servis güncellemesini SMS ile tercih ediyor](https://wp.revmo.ai/wp-content/uploads/2025/02/keep-auto-shop-clients-happy_V2.pdf)
- Rakip özellikleri: [AutoLeap](https://platform.softwareone.com/product/autoleap/PCP-4533-6837) · [Autoflow](https://www.extruct.ai/hub/autoflow-com/) · [GarageBox](https://www.g2.com/products/garagebox/discuss) · [Eligant](https://www.g2.com/products/eligant/discuss) · [AutoSoftWay](https://capterra.com/p/230031/AutoServ1/) · [Karbook](https://www.softwareadvice.com.au/software/244909/karbook)
- Türkiye: [Oto bayi & servis otomasyonu (satıcı sayfası)](https://nordflux.de/tr/hizmetler/oto-galeri-servis-otomasyonu)
