package de.stellenlotse.api.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * CORS: Das Frontend läuft auf einem anderen Port (z. B. 5500) als die API (8080).
 * Für den Browser ist das ein anderer "Origin", und ohne diese Freigabe blockiert er
 * die Antworten der API. Erlaubt werden nur die eingetragenen Origins, nicht "*".
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    private final String[] allowedOrigins;

    public CorsConfig(@Value("${cors.allowed-origins}") String[] allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "DELETE")
                .allowedHeaders("Content-Type")
                // Location-Header (z. B. nach POST) für JavaScript lesbar machen
                .exposedHeaders("Location");
    }
}
