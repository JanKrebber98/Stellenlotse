package de.stellenlotse.api.job;

import de.stellenlotse.api.common.NotFoundException;
import de.stellenlotse.api.common.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Durchsuchen der gefundenen Stellen (nur lesend). Neue Stellen kommen über
 * das Python-Tool job_search in die Datenbank oder zusammen mit einer Bewerbung
 * (POST /applications/manual, Webhook).
 */
@RestController
@RequestMapping("/jobs")
public class JobController {

    static final int MAX_PAGE_SIZE = 100;

    private final JobRepository repository;

    public JobController(JobRepository repository) {
        this.repository = repository;
    }

    /**
     * Beispiel: GET /jobs?query=java&location=köln&notApplied=true&page=0&size=20
     * Die Constraints an page und size prüft Spring automatisch (Fehler → 400).
     */
    @GetMapping
    public PageResponse<Job> search(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) @Positive(message = "muss positiv sein") Long channelId,
            @RequestParam(required = false) @Positive(message = "muss positiv sein") Long roleCategoryId,
            @RequestParam(defaultValue = "false") boolean notApplied,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "darf nicht negativ sein") int page,
            @RequestParam(defaultValue = "20")
            @Min(value = 1, message = "muss mindestens 1 sein")
            @Max(value = MAX_PAGE_SIZE, message = "darf höchstens " + MAX_PAGE_SIZE + " sein") int size) {

        JobSearchCriteria criteria = new JobSearchCriteria(query, location, channelId, roleCategoryId, notApplied);
        long total = repository.count(criteria);
        return PageResponse.of(repository.search(criteria, page, size), page, size, total);
    }

    @GetMapping("/{id}")
    public Job get(@PathVariable long id) {
        return repository.findById(id).orElseThrow(() -> NotFoundException.of("Stelle", id));
    }
}
