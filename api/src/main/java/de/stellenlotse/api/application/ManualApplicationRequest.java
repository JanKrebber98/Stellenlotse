package de.stellenlotse.api.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Request-Body für POST /applications/manual: eine Bewerbung auf eine Stelle, die noch nicht
 * in der Datenbank steht. Statt einer jobId kommen die Angaben zu Firma und Stelle mit.
 */
@ValidApplicationDates
public record ManualApplicationRequest(
        @NotBlank(message = "ist Pflicht")
        @Size(max = 200, message = "darf höchstens 200 Zeichen lang sein")
        String companyName,

        @NotBlank(message = "ist Pflicht")
        @Size(max = 300, message = "darf höchstens 300 Zeichen lang sein")
        String jobTitle,

        @Size(max = 200, message = "darf höchstens 200 Zeichen lang sein")
        String location,

        @Positive(message = "muss positiv sein")
        Long channelId,

        @Size(max = 2000, message = "darf höchstens 2000 Zeichen lang sein")
        // Nur http(s): Die Oberfläche macht daraus einen Link, "javascript:..." wäre gefährlich
        @Pattern(regexp = "(https?://\\S+)?", message = "muss mit http:// oder https:// beginnen")
        String url,

        LocalDate appliedAt,

        @NotNull(message = "ist Pflicht")
        ApplicationStatus status,

        LocalDate responseAt,

        @Size(max = 2000, message = "darf höchstens 2000 Zeichen lang sein")
        String notes) implements ApplicationDates {}
