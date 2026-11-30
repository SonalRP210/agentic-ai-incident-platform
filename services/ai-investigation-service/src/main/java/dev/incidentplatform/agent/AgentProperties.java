package dev.incidentplatform.agent;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Hard limits on one investigation (NFR Reliability/Cost).
 *
 * @param maxSteps       maximum model turns before forcing a final answer
 * @param maxTotalTokens input+output tokens across all turns (only enforced when the provider reports usage)
 * @param maxDuration    wall clock for the whole loop
 * @param toolTimeout    per tool call
 */
@ConfigurationProperties("incident.agent")
public record AgentProperties(@DefaultValue("8") int maxSteps,
                              @DefaultValue("60000") long maxTotalTokens,
                              @DefaultValue("120s") Duration maxDuration,
                              @DefaultValue("2s") Duration toolTimeout) {
}
