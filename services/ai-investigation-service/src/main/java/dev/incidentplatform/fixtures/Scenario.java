package dev.incidentplatform.fixtures;

/**
 * Synthetic scenario metadata. Defines the investigation scope (service, namespace, consumer group).
 * Deliberately contains no answer: labels live in evaluation/datasets/, outside the application.
 */
public record Scenario(String scenarioId, String service, String namespace, String consumerGroup, String topic) {
}
