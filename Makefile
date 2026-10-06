.PHONY: help run demo art test verify package docker-up docker-down clean

help:  ## Bu yardim metni
	@grep -E '^[a-z-]+:.*##' $(MAKEFILE_LIST) | awk 'BEGIN {FS = ":.*## "}; {printf "  %-12s %s\n", $$1, $$2}'

run:  ## Gelistirme sunucusunu baslat (h2, ornek veri) -> http://localhost:8080
	./mvnw spring-boot:run

demo:  ## Herkese acik demo profilini yerelde calistir (JWT_SECRET ortam degiskeni gerekir; misafir girisi acik)
	SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run

art:  ## Arac gorsellerini (SVG) yeniden uret
	python scripts/generate_car_art.py

test:  ## Birim + entegrasyon + guvenlik testleri
	./mvnw -B test

verify:  ## Testler + kapsam raporu (target/site/jacoco/index.html)
	./mvnw -B verify

package:  ## Calistirilabilir jar uret (testsiz)
	./mvnw -B clean package -DskipTests

docker-up:  ## MySQL ile birlikte Docker'da calistir (.env gerekir)
	docker compose up --build

docker-down:  ## Docker ortamini durdur
	docker compose down

clean:  ## Derleme ciktilarini temizle
	./mvnw -B clean
