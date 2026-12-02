package de.stellenlotse.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Einstiegspunkt der REST-API. Start: ./mvnw spring-boot:run im Ordner api/.
 *
 * EnableAsync, weil Webhooks im Hintergrund weitergeleitet werden: Der Absender
 * soll nicht auf Retries warten müssen.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableAsync
public class ApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiApplication.class, args);
    }
}
