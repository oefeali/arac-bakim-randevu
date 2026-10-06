-- ============================================================
--  BASLANGIC ORNEK VERILERI (seed) - sadece H2 (gelistirme) profilinde calisir
--  Musteri / arac / usta burada; ORNEK RANDEVULAR ve giris hesaplari
--  DemoDataSeeder.java tarafindan bugunun tarihine gore uretilir.
-- ============================================================

-- ----- Musteriler -----
INSERT INTO customers (id, first_name, last_name, phone, email, address) VALUES
 (1, 'Ahmet', 'Yilmaz', '5321112233', 'ahmet.yilmaz@example.com', 'Atasehir, Istanbul'),
 (2, 'Ayse', 'Kaya', '5339998877', 'ayse.kaya@example.com', 'Cankaya, Ankara'),
 (3, 'Mehmet', 'Demir', '5445556677', 'mehmet.demir@example.com', 'Konak, Izmir'),
 (4, 'Zeynep', 'Aydin', '5301234567', 'zeynep.aydin@example.com', 'Bornova, Izmir'),
 (5, 'Mustafa', 'Sahin', '5358889900', 'mustafa.sahin@example.com', 'Nilufer, Bursa'),
 (6, 'Elif', 'Yildiz', '5367778811', 'elif.yildiz@example.com', 'Muratpasa, Antalya'),
 (7, 'Can', 'Ozturk', '5376665522', 'can.ozturk@example.com', 'Kadikoy, Istanbul'),
 (8, 'Selin', 'Arslan', '5389990011', 'selin.arslan@example.com', 'Cekmekoy, Istanbul');

-- ----- Araclar (her biri kendi marka/model gorseli ile) -----
INSERT INTO vehicles (id, plate, brand, model, model_year, mileage, image_url, customer_id) VALUES
 (1,  '34 MB 200', 'Mercedes-Benz', 'C 200',   2021, 45000, '/img/cars/c01.svg', 1),
 (2,  '34 MB 300', 'Mercedes-Benz', 'GLC 300', 2022, 30000, '/img/cars/c02.svg', 2),
 (3,  '06 BM 320', 'BMW',           '320i',    2020, 60000, '/img/cars/c03.svg', 3),
 (4,  '06 BM 500', 'BMW',           'X5',      2021, 38000, '/img/cars/c04.svg', 4),
 (5,  '35 AU 040', 'Audi',          'A4',      2019, 72000, '/img/cars/c05.svg', 5),
 (6,  '35 AU 700', 'Audi',          'Q7',      2022, 25000, '/img/cars/c06.svg', 6),
 (7,  '34 VW 100', 'Volkswagen',    'Golf',    2018, 95000, '/img/cars/c07.svg', 7),
 (8,  '34 VW 200', 'Volkswagen',    'Passat',  2020, 68000, '/img/cars/c08.svg', 8),
 (9,  '16 TY 010', 'Toyota',        'Corolla', 2021, 41000, '/img/cars/c09.svg', 1),
 (10, '16 TY 040', 'Toyota',        'RAV4',    2022, 28000, '/img/cars/c10.svg', 2),
 (11, '41 HN 016', 'Honda',         'Civic',   2019, 80000, '/img/cars/c11.svg', 3),
 (12, '35 FR 350', 'Ford',          'Focus',   2020, 64000, '/img/cars/c12.svg', 4),
 (13, '34 FR 500', 'Ford',          'Mustang', 2021, 22000, '/img/cars/c13.svg', 5),
 (14, '06 RN 120', 'Renault',       'Clio',    2018, 110000,'/img/cars/c14.svg', 6),
 (15, '34 PR 911', 'Porsche',       '911',     2022, 15000, '/img/cars/c15.svg', 7),
 (16, '34 TS 003', 'Tesla',         'Model 3', 2023, 18000, '/img/cars/c16.svg', 8),
 (17, '06 VL 600', 'Volvo',         'XC60',    2020, 54000, '/img/cars/c17.svg', 1),
 (18, '35 HY 020', 'Hyundai',       'i20',     2019, 88000, '/img/cars/c18.svg', 2),
 (19, '16 FT 016', 'Fiat',          'Egea',    2021, 47000, '/img/cars/c19.svg', 3),
 (20, '34 NS 100', 'Nissan',        'Qashqai', 2020, 73000, '/img/cars/c20.svg', 4);

-- ----- Ustalar -----
INSERT INTO mechanics (id, first_name, last_name, specialization, available) VALUES
 (1, 'Hasan', 'Celik',  'Motor',    TRUE),
 (2, 'Ali',   'Sahin',  'Kaporta',  TRUE),
 (3, 'Veli',  'Yildiz', 'Elektrik', FALSE),
 (4, 'Murat', 'Kara',   'Lastik',   TRUE),
 (5, 'Cem',   'Aksoy',  'Mekanik',  TRUE),
 (6, 'Deniz', 'Polat',  'Boya',     FALSE);

-- IDENTITY sayaclarini ileri tasi
ALTER TABLE customers ALTER COLUMN id RESTART WITH 100;
ALTER TABLE vehicles ALTER COLUMN id RESTART WITH 100;
ALTER TABLE mechanics ALTER COLUMN id RESTART WITH 100;
