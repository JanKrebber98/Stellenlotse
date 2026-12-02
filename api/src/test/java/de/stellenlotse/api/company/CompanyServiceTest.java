package de.stellenlotse.api.company;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.stellenlotse.api.common.ConflictException;
import de.stellenlotse.api.common.NotFoundException;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

/** Unit-Test der Service-Logik: Das Repository ist ein Mock, es gibt keine Datenbank. */
@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {

    @Mock
    private CompanyRepository repository;

    @InjectMocks
    private CompanyService service;

    private static final Company COMPANY =
            new Company(1L, "Firma GmbH", null, null, OffsetDateTime.now(), null);

    @Test
    void deleteWithJobsGivesConflictAndDeletesNothing() {
        when(repository.findById(1L)).thenReturn(Optional.of(COMPANY));
        when(repository.countJobs(1L)).thenReturn(3L);
        when(repository.countContacts(1L)).thenReturn(0L);

        assertThatThrownBy(() -> service.delete(1L))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Firma 1 kann nicht gelöscht werden: Es gibt noch 3 Stelle(n) und 0 Kontakt(e).");
        verify(repository, never()).deleteById(anyLong());
    }

    @Test
    void deleteWithContactsOnlyAlsoGivesConflict() {
        when(repository.findById(1L)).thenReturn(Optional.of(COMPANY));
        when(repository.countJobs(1L)).thenReturn(0L);
        when(repository.countContacts(1L)).thenReturn(2L);

        assertThatThrownBy(() -> service.delete(1L)).isInstanceOf(ConflictException.class);
        verify(repository, never()).deleteById(anyLong());
    }

    @Test
    void deleteWithoutReferencesDeletes() {
        when(repository.findById(1L)).thenReturn(Optional.of(COMPANY));
        when(repository.countJobs(1L)).thenReturn(0L);
        when(repository.countContacts(1L)).thenReturn(0L);

        service.delete(1L);

        verify(repository).deleteById(1L);
    }

    @Test
    void deleteUnknownGivesNotFound() {
        when(repository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(9L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Firma mit id 9 existiert nicht.");
    }

    @Test
    void duplicateNameFromDatabaseBecomesConflict() {
        when(repository.insert(any())).thenThrow(new DuplicateKeyException("unique violation"));

        assertThatThrownBy(() -> service.create(new CompanyRequest(" Firma GmbH ", null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Eine Firma mit dem Namen 'Firma GmbH' gibt es schon.");
    }
}
