package dev.incidentplatform.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.incidentplatform.TestSupport;
import dev.incidentplatform.evidence.EvidenceLedger;

class ReportValidatorTest {

    private final ReportValidator validator = new ReportValidator(TestSupport.validator());
    private final ReportParser parser = new ReportParser();
    private EvidenceLedger ledger;

    @BeforeEach
    void ledgerWithTwoItems() {
        ledger = new EvidenceLedger(Clock.systemUTC());
        ledger.record("get_consumer_metrics", "fixture:x", "{}", "s1", "{}");   // EV-1
        ledger.record("get_consumer_metrics", "fixture:x", "{}", "s2", "{}");   // EV-2
    }

    @Test
    void keepsGroundedHypotheses() {
        var r = validator.validate(report(hyp(1, "EV-1", "EV-2")), ledger);
        assertThat(r.outcome()).isEqualTo(Outcome.ROOT_CAUSE_IDENTIFIED);
        assertThat(r.hypotheses()).singleElement().extracting(Hypothesis::evidenceIds)
                .isEqualTo(List.of("EV-1", "EV-2"));
        assertThat(r.validationIssues()).isEmpty();
    }

    /** Acceptance test 5 (unit level): fabricated citation is removed and recorded. */
    @Test
    void dropsUnknownEvidenceAndRemovesHypothesisLeftWithNone() {
        var r = validator.validate(report(hyp(1, "EV-1", "EV-9"), hyp(2, "EV-9")), ledger);

        assertThat(r.hypotheses()).singleElement().satisfies(h -> {
            assertThat(h.rank()).isEqualTo(1);
            assertThat(h.evidenceIds()).containsExactly("EV-1");
        });
        assertThat(r.validationIssues()).extracting(ValidationIssue::code)
                .containsExactly("UNKNOWN_EVIDENCE_REF", "UNKNOWN_EVIDENCE_REF", "UNSUPPORTED_HYPOTHESIS");
    }

    @Test
    void abstainsWhenNothingIsGrounded() {
        var r = validator.validate(report(hyp(1, "EV-7")), ledger);
        assertThat(r.outcome()).isEqualTo(Outcome.INSUFFICIENT_EVIDENCE);
        assertThat(r.hypotheses()).isEmpty();
    }

    @Test
    void reRanksAndDropsRecommendationsForRemovedHypotheses() {
        var report = new ModelReport(List.of(hyp(1, "EV-9"), hyp(2, "EV-2")),
                List.of(new Recommendation("check A", 1, Risk.LOW), new Recommendation("check B", 2, Risk.LOW)),
                null);
        var r = validator.validate(report, ledger);
        assertThat(r.hypotheses()).singleElement().extracting(Hypothesis::rank).isEqualTo(1);
        assertThat(r.recommendations()).singleElement().satisfies(rec -> {
            assertThat(rec.action()).isEqualTo("check B");
            assertThat(rec.relatedHypothesis()).isEqualTo(1);
        });
        assertThat(r.validationIssues()).extracting(ValidationIssue::code).contains("ORPHAN_RECOMMENDATION");
    }

    @Test
    void missingRequiredFieldIsMalformed() {
        var bad = new Hypothesis(1, "", CauseCategory.OTHER, "why", List.of("EV-1"), Uncertainty.LOW, null);
        assertThatThrownBy(() -> validator.validate(new ModelReport(List.of(bad), List.of(), null), ledger))
                .isInstanceOf(MalformedReportException.class)
                .hasMessageContaining("cause");
    }

    @Test
    void parserFindsJsonInsideProseAndMapsUnknownCategoryToOther() {
        var parsed = parser.parse("""
                Here is my report:
                ```json
                {"hypotheses":[{"rank":1,"cause":"c","category":"COSMIC_RAYS","rationale":"r",
                  "evidenceIds":["EV-1"],"uncertainty":"HIGH"}],"recommendations":[]}
                ```""");
        assertThat(parsed.hypotheses().getFirst().category()).isEqualTo(CauseCategory.OTHER);
    }

    @Test
    void parserRejectsNonJson() {
        assertThatThrownBy(() -> parser.parse("I think it is the database."))
                .isInstanceOf(MalformedReportException.class);
    }

    private static Hypothesis hyp(int rank, String... ids) {
        return new Hypothesis(rank, "cause " + rank, CauseCategory.SLOW_PROCESSING, "because", List.of(ids),
                Uncertainty.MEDIUM, null);
    }

    private static ModelReport report(Hypothesis... hs) {
        return new ModelReport(List.of(hs), List.of(), List.of());
    }
}
