package de.stellenlotse.api.company;

import de.stellenlotse.api.common.ConflictException;
import de.stellenlotse.api.common.NotFoundException;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Geschäftslogik für Firmen: Existenz prüfen, Konflikte erkennen. */
@Service
public class CompanyService {

    private final CompanyRepository repository;

    public CompanyService(CompanyRepository repository) {
        this.repository = repository;
    }

    public List<Company> findAll() {
        return repository.findAll();
    }

    public Company get(long id) {
        return repository.findById(id).orElseThrow(() -> NotFoundException.of("Firma", id));
    }

    public Company create(CompanyRequest request) {
        try {
            return repository.insert(request);
        } catch (DuplicateKeyException ex) {
            throw duplicateName(request);
        }
    }

    public Company update(long id, CompanyRequest request) {
        try {
            return repository.update(id, request).orElseThrow(() -> NotFoundException.of("Firma", id));
        } catch (DuplicateKeyException ex) {
            throw duplicateName(request);
        }
    }

    /**
     * Löscht die Firma. Hängen noch Stellen oder Kontakte daran, gibt es 409 statt
     * eines Datenbankfehlers: Der Aufrufer erfährt, warum es nicht geht.
     */
    @Transactional
    public void delete(long id) {
        get(id);
        long jobs = repository.countJobs(id);
        long contacts = repository.countContacts(id);
        if (jobs > 0 || contacts > 0) {
            throw new ConflictException("Firma " + id + " kann nicht gelöscht werden: Es gibt noch "
                    + jobs + " Stelle(n) und " + contacts + " Kontakt(e).");
        }
        repository.deleteById(id);
    }

    private static ConflictException duplicateName(CompanyRequest request) {
        return new ConflictException("Eine Firma mit dem Namen '" + request.name().trim() + "' gibt es schon.");
    }
}
