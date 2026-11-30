package dev.incidentplatform.investigation;

/** Token counts are nullable: not every provider/fake reports them. */
public record Usage(int modelCalls, int toolCalls, Long inputTokens, Long outputTokens, long durationMs) {
    public static final Usage NONE = new Usage(0, 0, null, null, 0);
}
