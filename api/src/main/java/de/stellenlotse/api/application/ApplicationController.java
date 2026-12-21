package de.stellenlotse.api.application;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** CRUD-Endpunkte für Bewerbungen. */
@RestController
@RequestMapping("/applications")
public class ApplicationController {

    private final ApplicationService service;
    private final ManualApplicationService manualService;

    public ApplicationController(ApplicationService service, ManualApplicationService manualService) {
        this.service = service;
        this.manualService = manualService;
    }

    /** Alle Bewerbungen, optional gefiltert: GET /applications?status=applied */
    @GetMapping
    public List<Application> list(@RequestParam(required = false) ApplicationStatus status) {
        return service.findAll(status);
    }

    @GetMapping("/{id}")
    public Application get(@PathVariable long id) {
        return service.get(id);
    }

    @PostMapping
    public ResponseEntity<Application> create(@Valid @RequestBody ApplicationRequest request) {
        Application created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    /** Bewerbung auf eine Stelle, die noch nicht in der Datenbank steht. Location zeigt auf /applications/{id}. */
    @PostMapping("/manual")
    public ResponseEntity<Application> createManual(@Valid @RequestBody ManualApplicationRequest request) {
        Application created = manualService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/applications/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public Application update(@PathVariable long id, @Valid @RequestBody ApplicationRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
