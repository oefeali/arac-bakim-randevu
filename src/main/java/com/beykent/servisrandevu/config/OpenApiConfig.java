package com.beykent.servisrandevu.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI / OpenAPI dokumantasyon yapilandirmasi.
 *
 * <p>springdoc-openapi otomatik olarak uc noktalari tarar; burada ust bilgiler ve JWT (Bearer)
 * guvenlik semasi tanimlanir. Swagger UI'da "Authorize" dugmesine {@code /api/v1/auth/login}
 * yanitindaki {@code token} degeri yapistirilir.
 * Arayuz: {@code http://localhost:8080/swagger-ui.html}
 */
@Configuration
public class OpenApiConfig {

    private static final String BEARER = "bearerAuth";

    @Bean
    public OpenAPI servisRandevuOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("AutoServis - Araç Servis ve Bakım Randevu API")
                        .description("Müşteri, araç, usta ve servis randevuları için rol tabanlı (ADMIN / CUSTOMER) RESTful API. "
                                + "Önce /api/v1/auth/login ile jeton alın, ardından 'Authorize' ile girin. "
                                + "Herkese açık demoda parolasız deneme için POST /api/v1/auth/guest (yalnızca müşteri yetkisi) kullanılabilir.")
                        .version("v1")
                        .contact(new Contact().name("AutoServis"))
                        .license(new License().name("MIT").url("https://opensource.org/licenses/MIT")))
                .components(new Components().addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER));
    }
}
