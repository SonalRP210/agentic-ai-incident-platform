package dev.incidentplatform.investigation;

import java.util.Optional;

/** Persistence port. In-memory for the MVP (ADR-0004); Postgres later. */
public interface InvestigationStore {
    void save(Investigation investigation);

    Optional<Investigation> find(String id);

    void remove(String id);
}
