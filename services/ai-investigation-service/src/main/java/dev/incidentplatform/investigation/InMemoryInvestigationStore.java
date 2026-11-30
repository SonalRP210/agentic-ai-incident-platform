package dev.incidentplatform.investigation;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Repository;

/** State is lost on restart (documented limitation, ADR-0004). */
@Repository
public class InMemoryInvestigationStore implements InvestigationStore {

    private final ConcurrentMap<String, Investigation> byId = new ConcurrentHashMap<>();

    @Override
    public void save(Investigation investigation) {
        byId.put(investigation.id(), investigation);
    }

    @Override
    public Optional<Investigation> find(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public void remove(String id) {
        byId.remove(id);
    }
}
