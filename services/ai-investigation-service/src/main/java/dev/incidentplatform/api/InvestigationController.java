package dev.incidentplatform.api;

import java.net.URI;
import java.util.Map;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.incidentplatform.api.dto.CreateInvestigationRequest;
import dev.incidentplatform.api.dto.InvestigationView;
import dev.incidentplatform.api.dto.ReviewRequest;
import dev.incidentplatform.investigation.InvestigationService;
import dev.incidentplatform.investigation.Review;

@RestController
@RequestMapping("/api/v1/investigations")
public class InvestigationController {

    private final InvestigationService service;

    public InvestigationController(InvestigationService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(@Valid @RequestBody CreateInvestigationRequest body) {
        var created = service.submit(body.toDomain());
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/investigations/" + created.id()))
                .body(Map.of("investigationId", created.id(), "status", created.status()));
    }

    @GetMapping("/{id}")
    public InvestigationView get(@PathVariable String id) {
        return InvestigationView.from(service.get(id));
    }

    /** Records a human decision. This endpoint never executes any recommendation (FR-04). */
    @PostMapping("/{id}/review")
    public Review review(@PathVariable String id, @Valid @RequestBody ReviewRequest body) {
        return service.review(id, body.decision(), body.reviewer(), body.notes());
    }
}
