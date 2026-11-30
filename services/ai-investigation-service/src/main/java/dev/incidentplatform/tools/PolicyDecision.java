package dev.incidentplatform.tools;

import tools.jackson.databind.JsonNode;

public record PolicyDecision(boolean allowed, String reason, DiagnosticTool tool, JsonNode arguments) {

    static PolicyDecision allow(DiagnosticTool tool, JsonNode args) {
        return new PolicyDecision(true, null, tool, args);
    }

    static PolicyDecision reject(String reason) {
        return new PolicyDecision(false, reason, null, null);
    }
}
