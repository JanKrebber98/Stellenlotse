package de.stellenlotse.api.application;

import de.stellenlotse.api.common.InvalidReferenceException;
import de.stellenlotse.api.company.CompanyRepository;
import de.stellenlotse.api.job.JobRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Legt eine Bewerbung samt Firma und Stelle an, wenn die Stelle nicht über job_search gefunden wurde. */
@Service
public class ManualApplicationService {

    private final CompanyRepository companies;
    private final JobRepository jobs;
    private final ApplicationService applications;

    public ManualApplicationService(CompanyRepository companies, JobRepository jobs, ApplicationService applications) {
        this.companies = companies;
        this.jobs = jobs;
        this.applications = applications;
    }

    /** Alles in einer Transaktion: Scheitert ein Schritt, bleibt keine Firma ohne Bewerbung zurück. */
    @Transactional
    public Application create(ManualApplicationRequest request) {
        if (request.channelId() != null && !jobs.channelExists(request.channelId())) {
            throw new InvalidReferenceException("channelId", "Kanal " + request.channelId() + " existiert nicht");
        }
        long companyId = companies.findOrCreateByName(request.companyName());
        long jobId = jobs.findOrCreateManual(
                companyId, request.jobTitle(), request.location(), request.channelId(), request.url());
        return applications.create(new ApplicationRequest(
                jobId, null, request.appliedAt(), request.status(), request.responseAt(), request.notes()));
    }
}
