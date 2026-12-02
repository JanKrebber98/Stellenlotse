package de.stellenlotse.api.application;

import de.stellenlotse.api.common.InvalidReferenceException;
import de.stellenlotse.api.common.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Geschäftslogik für Bewerbungen. Die Datumsregeln prüft schon die Validierung
 * ({@link ValidApplicationDates}); hier geht es um Verweise auf andere Tabellen.
 */
@Service
public class ApplicationService {

    private final ApplicationRepository repository;

    public ApplicationService(ApplicationRepository repository) {
        this.repository = repository;
    }

    public List<Application> findAll(ApplicationStatus status) {
        return repository.findAll(status);
    }

    public Application get(long id) {
        return repository.findById(id).orElseThrow(() -> NotFoundException.of("Bewerbung", id));
    }

    @Transactional
    public Application create(ApplicationRequest request) {
        checkReferences(request);
        long id = repository.insert(request);
        return get(id);
    }

    @Transactional
    public Application update(long id, ApplicationRequest request) {
        get(id);
        checkReferences(request);
        repository.update(id, request);
        return get(id);
    }

    public void delete(long id) {
        if (!repository.deleteById(id)) {
            throw NotFoundException.of("Bewerbung", id);
        }
    }

    /**
     * Die Stelle muss existieren. Ein Kontakt ist optional, muss dann aber existieren
     * und zur selben Firma gehören wie die Stelle (das prüft die Datenbank nicht).
     */
    void checkReferences(ApplicationRequest request) {
        long jobCompanyId = repository.findCompanyIdOfJob(request.jobId())
                .orElseThrow(() -> new InvalidReferenceException(
                        "jobId", "Stelle " + request.jobId() + " existiert nicht"));

        if (request.contactId() != null) {
            long contactCompanyId = repository.findCompanyIdOfContact(request.contactId())
                    .orElseThrow(() -> new InvalidReferenceException(
                            "contactId", "Kontakt " + request.contactId() + " existiert nicht"));
            if (contactCompanyId != jobCompanyId) {
                throw new InvalidReferenceException(
                        "contactId", "Kontakt " + request.contactId() + " gehört nicht zur Firma der Stelle");
            }
        }
    }
}
