package de.stellenlotse.api.application;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.stellenlotse.api.common.InvalidReferenceException;
import de.stellenlotse.api.common.NotFoundException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Unit-Test der Service-Logik: Das Repository ist ein Mock, es gibt keine Datenbank. */
@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {

    @Mock
    private ApplicationRepository repository;

    @InjectMocks
    private ApplicationService service;

    private static ApplicationRequest planned(Long jobId, Long contactId) {
        return new ApplicationRequest(jobId, contactId, null, ApplicationStatus.PLANNED, null, null);
    }

    @Test
    void unknownJobIsRejectedBeforeInsert() {
        when(repository.findCompanyIdOfJob(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(planned(99L, null)))
                .isInstanceOf(InvalidReferenceException.class)
                .hasMessage("Stelle 99 existiert nicht")
                .extracting(ex -> ((InvalidReferenceException) ex).getField()).isEqualTo("jobId");
        verify(repository, never()).insert(any());
    }

    @Test
    void contactMustBelongToCompanyOfJob() {
        when(repository.findCompanyIdOfJob(1L)).thenReturn(Optional.of(10L));
        when(repository.findCompanyIdOfContact(5L)).thenReturn(Optional.of(20L));

        assertThatThrownBy(() -> service.create(planned(1L, 5L)))
                .isInstanceOf(InvalidReferenceException.class)
                .hasMessageContaining("gehört nicht zur Firma der Stelle");
        verify(repository, never()).insert(any());
    }

    @Test
    void unknownContactIsRejected() {
        when(repository.findCompanyIdOfJob(1L)).thenReturn(Optional.of(10L));
        when(repository.findCompanyIdOfContact(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(planned(1L, 5L)))
                .isInstanceOf(InvalidReferenceException.class)
                .hasMessage("Kontakt 5 existiert nicht");
    }

    @Test
    void contactOfSameCompanyIsAccepted() {
        when(repository.findCompanyIdOfJob(1L)).thenReturn(Optional.of(10L));
        when(repository.findCompanyIdOfContact(5L)).thenReturn(Optional.of(10L));

        assertThatNoException().isThrownBy(() -> service.checkReferences(planned(1L, 5L)));
    }

    @Test
    void deletingUnknownApplicationGivesNotFound() {
        when(repository.deleteById(7L)).thenReturn(false);

        assertThatThrownBy(() -> service.delete(7L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("Bewerbung mit id 7 existiert nicht.");
    }

    @Test
    void updateChecksExistenceFirst() {
        when(repository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(7L, planned(1L, null))).isInstanceOf(NotFoundException.class);
        verify(repository, never()).update(anyLong(), any());
    }
}
