package de.stellenlotse.api.application;

import java.time.LocalDate;

/** Felder, für die {@link ValidApplicationDates} gilt. So teilen sich mehrere Requests dieselben Datumsregeln. */
public interface ApplicationDates {

    ApplicationStatus status();

    LocalDate appliedAt();

    LocalDate responseAt();
}
