package dev.incidentplatform.model;

/**
 * Port to a language model (ADR-0002). One call = one model turn. The gateway never executes tools:
 * it returns tool-call *requests* and the orchestrator decides what happens (ADR-0003).
 */
public interface ModelGateway {

    ModelTurn next(ModelRequest request);

    /** e.g. "fake", "anthropic". Recorded on every investigation. */
    String provider();

    String modelId();
}
