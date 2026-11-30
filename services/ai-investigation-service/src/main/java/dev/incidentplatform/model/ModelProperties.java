package dev.incidentplatform.model;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param provider  "fake" (default, offline, deterministic) or "anthropic"
 * @param modelId   provider model ID; decision D2 (see docs/TECH_STACK.md for cost estimates)
 * @param maxTokens per-response output cap
 * @param effort    Claude effort level (low|medium|high|xhigh|max); controls thinking depth and spend
 */
@ConfigurationProperties("incident.model")
public record ModelProperties(@DefaultValue("fake") String provider,
                              @DefaultValue("claude-opus-5-5") String modelId,
                              @DefaultValue("16000") int maxTokens,
                              @DefaultValue("medium") String effort) {
}
