package dev.incidentplatform.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import dev.incidentplatform.TestSupport;
import dev.incidentplatform.api.dto.InvestigationView;
import dev.incidentplatform.investigation.InvestigationService;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * REAL MODEL CALL: costs money. Runs only with {@code mvn verify -Plive} and ANTHROPIC_API_KEY set.
 * Writes the full result to target/live-smoke.json; record tokens/latency in docs/LEARNING_LOG.md.
 * Asserts only what must hold for any model output: a terminal status and valid citations.
 */
@Tag("live")
@EnabledIfEnvironmentVariable(named = "ANTHROPIC_API_KEY", matches = ".+")
@SpringBootTest
@ActiveProfiles("anthropic")
class LiveAnthropicSmokeTest {

    @Autowired
    InvestigationService service;
    @Autowired
    JsonMapper json;

    @Test
    void realModelInvestigatesSlowConsumerScenario() throws Exception {
        String id = service.submit(TestSupport.request()).id();
        await().atMost(Duration.ofMinutes(3)).pollInterval(Duration.ofSeconds(2))
                .until(() -> service.get(id).status().isTerminal());

        InvestigationView view = InvestigationView.from(service.get(id));
        Path out = Path.of("target", "live-smoke.json");
        Files.writeString(out, json.writer().with(SerializationFeature.INDENT_OUTPUT).writeValueAsString(view));
        System.out.printf("%nLIVE SMOKE: status=%s outcome=%s usage=%s%nfull result: %s%n",
                view.status(), view.outcome(), view.usage(), out.toAbsolutePath());

        assertThat(view.model().provider()).isEqualTo("anthropic");
        assertThat(view.status().isTerminal()).isTrue();
        var collected = view.evidence().stream().map(InvestigationView.EvidenceView::id).toList();
        view.hypotheses().forEach(h -> assertThat(collected).containsAll(h.evidenceIds()));
    }
}
