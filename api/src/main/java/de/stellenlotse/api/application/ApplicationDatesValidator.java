package de.stellenlotse.api.application;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Regeln (wie in db/schema.sql):
 * <ul>
 *   <li>applied_requires_date: Nur Status "planned" darf ohne appliedAt sein.</li>
 *   <li>response_after_applied: responseAt nur mit appliedAt und nicht davor.</li>
 * </ul>
 * Der Fehler wird dem jeweiligen Feld zugeordnet, nicht dem ganzen Objekt.
 */
public class ApplicationDatesValidator implements ConstraintValidator<ValidApplicationDates, ApplicationRequest> {

    @Override
    public boolean isValid(ApplicationRequest request, ConstraintValidatorContext context) {
        if (request == null) {
            return true;
        }
        boolean valid = true;
        context.disableDefaultConstraintViolation();

        if (request.status() != null && request.status() != ApplicationStatus.PLANNED && request.appliedAt() == null) {
            addViolation(context, "appliedAt", "ist Pflicht, außer bei Status planned");
            valid = false;
        }
        if (request.responseAt() != null) {
            if (request.appliedAt() == null) {
                addViolation(context, "responseAt", "geht nur zusammen mit appliedAt");
                valid = false;
            } else if (request.responseAt().isBefore(request.appliedAt())) {
                addViolation(context, "responseAt", "darf nicht vor appliedAt liegen");
                valid = false;
            }
        }
        return valid;
    }

    private static void addViolation(ConstraintValidatorContext context, String field, String message) {
        context.buildConstraintViolationWithTemplate(message).addPropertyNode(field).addConstraintViolation();
    }
}
