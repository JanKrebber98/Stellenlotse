package de.stellenlotse.api.application;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Prüft die Datumsregeln einer Bewerbung, die mehrere Felder betreffen.
 * Spiegelt die CHECK-Constraints aus db/schema.sql, damit der Aufrufer eine
 * verständliche 400-Antwort bekommt statt eines Datenbankfehlers.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ApplicationDatesValidator.class)
public @interface ValidApplicationDates {

    String message() default "ungültige Datumsangaben";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
