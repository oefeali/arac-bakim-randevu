package com.beykent.servisrandevu.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import com.beykent.servisrandevu.security.PasswordChangeRequiredInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * Web yapilandirmasi: kullanicilarin yukledigi gorselleri (uygulama disindaki
 * 'uploads' klasoru) /uploads/** yolundan statik olarak sunar.
 *
 * <p>Yuklenen dosyalar jar icine degil, calisma dizinindeki bir klasore yazilir;
 * boylece yeniden derlemeden kalici olur ve URL ile erisilebilir.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    private final PasswordChangeRequiredInterceptor passwordChangeRequired;

    public WebConfig(PasswordChangeRequiredInterceptor passwordChangeRequired) {
        this.passwordChangeRequired = passwordChangeRequired;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(passwordChangeRequired).addPathPatterns("/api/**");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Mutlak dosya URL'i (Windows/Unix uyumlu) -> file:///.../uploads/
        String location = Paths.get(uploadDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(location)
                .setCachePeriod(3600);
    }
}
