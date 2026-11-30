package dev.incidentplatform.report;

import com.fasterxml.jackson.annotation.JsonEnumDefaultValue;

/** Coarse root-cause classes; the evaluation harness scores top-1 accuracy on these. */
public enum CauseCategory {
    SLOW_PROCESSING, CONSUMER_IMBALANCE, POD_INSTABILITY, DOWNSTREAM_LATENCY, DB_POOL_EXHAUSTION,
    DEPLOYMENT_REGRESSION, TLS_FAILURE,
    @JsonEnumDefaultValue OTHER
}
