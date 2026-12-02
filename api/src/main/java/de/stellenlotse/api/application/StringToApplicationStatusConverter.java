package de.stellenlotse.api.application;

import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/**
 * Für Query-Parameter wie ?status=applied. Ohne diesen Converter würde Spring
 * Enum.valueOf("applied") versuchen und an der Kleinschreibung scheitern.
 */
@Component
class StringToApplicationStatusConverter implements Converter<String, ApplicationStatus> {

    @Override
    public ApplicationStatus convert(String source) {
        return ApplicationStatus.fromValue(source.trim());
    }
}
