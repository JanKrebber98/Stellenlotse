package de.stellenlotse.api.application;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Unit-Test der Datumsregeln, ganz ohne Spring und Datenbank. */
class ApplicationDatesValidatorTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    private static List<String> invalidFields(ApplicationRequest request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .sorted()
                .toList();
    }

    private static ApplicationRequest request(ApplicationStatus status, LocalDate appliedAt, LocalDate responseAt) {
        return new ApplicationRequest(1L, null, appliedAt, status, responseAt, null);
    }

    @Test
    void plannedWithoutDateIsValid() {
        assertThat(invalidFields(request(ApplicationStatus.PLANNED, null, null))).isEmpty();
    }

    @Test
    void appliedWithoutDateIsInvalid() {
        assertThat(invalidFields(request(ApplicationStatus.APPLIED, null, null))).containsExactly("appliedAt");
    }

    @Test
    void responseOnSameDayIsValid() {
        LocalDate day = LocalDate.of(2026, 11, 2);
        assertThat(invalidFields(request(ApplicationStatus.REJECTED, day, day))).isEmpty();
    }

    @Test
    void responseBeforeApplicationIsInvalid() {
        assertThat(invalidFields(request(
                ApplicationStatus.REJECTED, LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 1))))
                .containsExactly("responseAt");
    }

    @Test
    void responseWithoutApplicationDateIsInvalid() {
        // planned ohne appliedAt ist ok, eine Antwort ohne Bewerbungsdatum aber nicht
        assertThat(invalidFields(request(ApplicationStatus.PLANNED, null, LocalDate.of(2026, 11, 1))))
                .containsExactly("responseAt");
    }

    @Test
    void bothRulesCanFailAtOnce() {
        assertThat(invalidFields(request(ApplicationStatus.OFFER, null, LocalDate.of(2026, 11, 1))))
                .containsExactly("appliedAt", "responseAt");
    }

    @Test
    void missingStatusIsReportedByNotNullOnly() {
        assertThat(invalidFields(request(null, null, null))).containsExactly("status");
    }
}
