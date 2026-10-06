## What & why / Ne ve neden

<!-- Kısaca değişikliği ve gerekçesini açıklayın. -->

## Checklist / Kontrol listesi

- [ ] `./mvnw verify` geçiyor ve yeni davranış için test eklendi (hata düzeltmesinde: düzeltme olmadan düşen regresyon testi)
- [ ] Yeni/değişen uç nokta **sunucuda** yetkilendirildi (rol + kayıt sahipliği; başkasının kaydı `404`) ve olumsuz durum test edildi
- [ ] Randevu zamanını etkileyen yazma yolu varsa **önce `lockBookings()`**, sonra satır kilidi alınıyor (docs/ARCHITECTURE.md)
- [ ] Arayüzde dinamik her metin `esc()` ile kaçışlandı; satır içi betik/olay yok
- [ ] Arayüz değişikliği varsa 375 px genişlikte taşma yok, klavye ile erişilebilir
- [ ] Sır/parola/anahtar eklenmedi
- [ ] Gerekiyorsa `README` / `docs` / `CHANGELOG` güncellendi
