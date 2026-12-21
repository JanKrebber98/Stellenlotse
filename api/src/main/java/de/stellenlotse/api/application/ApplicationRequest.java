package de.stellenlotse.api.application;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Request-Body für POST und PUT /applications. */
@ValidApplicationDates
public record ApplicationRequest(
        @NotNull(message = "ist Pflicht")
        @Positive(message = "muss positiv sein")
        Long jobId,

        @Positive(message = "muss positiv sein")
        Long contactId,

        LocalDate appliedAt,

        @NotNull(message = "ist Pflicht")
        ApplicationStatus status,

        LocalDate responseAt,

        @Size(max = 2000, message = "darf höchstens 2000 Zeichen lang sein")
        String notes) implements ApplicationDates {}
