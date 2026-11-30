package dev.incidentplatform.report;

import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.cfg.EnumFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Extracts the JSON object from the model's final text (models sometimes wrap it in prose or a code
 * fence) and binds it to {@link ModelReport}. Structure only: references are checked by the validator.
 */
@Component
public class ReportParser {

    private final JsonMapper json = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(EnumFeature.READ_UNKNOWN_ENUM_VALUES_USING_DEFAULT_VALUE)
            .build();

    public ModelReport parse(String text) {
        if (text == null) {
            throw new MalformedReportException("Model returned no text");
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new MalformedReportException("No JSON object found in model output");
        }
        try {
            return json.readValue(text.substring(start, end + 1), ModelReport.class);
        } catch (JacksonException e) {
            throw new MalformedReportException("Model output is not a valid report: " + e.getOriginalMessage(), e);
        }
    }
}
