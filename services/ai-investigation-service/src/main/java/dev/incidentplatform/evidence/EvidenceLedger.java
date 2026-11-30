package dev.incidentplatform.evidence;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Per-investigation, append-only record of evidence. The ledger, not the model, assigns IDs, so
 * the validator can check every citation against what was actually collected.
 */
public class EvidenceLedger {

    public static final int MAX_PAYLOAD_CHARS = 8_192;

    private final Clock clock;
    private final List<Evidence> entries = new ArrayList<>();

    public EvidenceLedger(Clock clock) {
        this.clock = clock;
    }

    public synchronized Evidence record(String tool, String source, String arguments, String summary,
                                        String payload) {
        boolean truncated = payload.length() > MAX_PAYLOAD_CHARS;
        String stored = truncated ? payload.substring(0, MAX_PAYLOAD_CHARS) : payload;
        var evidence = new Evidence("EV-" + (entries.size() + 1), tool, source, clock.instant(), arguments,
                summary, stored, truncated);
        entries.add(evidence);
        return evidence;
    }

    public synchronized boolean contains(String evidenceId) {
        return entries.stream().anyMatch(e -> e.id().equals(evidenceId));
    }

    public synchronized Optional<Evidence> find(String evidenceId) {
        return entries.stream().filter(e -> e.id().equals(evidenceId)).findFirst();
    }

    public synchronized List<Evidence> all() {
        return List.copyOf(entries);
    }
}
