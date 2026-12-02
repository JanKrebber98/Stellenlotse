package de.stellenlotse.api.company;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request-Body für POST und PUT /companies. id und Zeitstempel vergibt die Datenbank. */
public record CompanyRequest(
        @NotBlank(message = "ist Pflicht")
        @Size(max = 200, message = "darf höchstens 200 Zeichen lang sein")
        String name,

        @Size(max = 500, message = "darf höchstens 500 Zeichen lang sein")
        String address,

        @Size(max = 500, message = "darf höchstens 500 Zeichen lang sein")
        // Leer ist erlaubt (= keine Website), sonst muss es eine http(s)-Adresse sein
        @Pattern(regexp = "(https?://\\S+)?", message = "muss mit http:// oder https:// beginnen")
        String website) {

    /** Leere Strings als "nicht angegeben" speichern, damit in der DB NULL steht. */
    String addressOrNull() {
        return blankToNull(address);
    }

    String websiteOrNull() {
        return blankToNull(website);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
