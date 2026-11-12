package com.fundtrack.ai;

import com.fundtrack.domain.FundingRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reviews a funding justification before an approver reads it.
 *
 * <p>Missing-detail checks are deterministic rules, so they never hallucinate. The summary comes from a
 * language model when one is configured, but it passes a validation layer: if the model states a dollar
 * figure that does not match the request, the summary is discarded and the rule-based one is used.
 */
@Service
public class JustificationAnalyzer {

    private static final Logger log = LoggerFactory.getLogger(JustificationAnalyzer.class);

    private static final Pattern MONEY = Pattern.compile("\\$\\s?([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*([kKmM]|million|thousand)?");

    private static final Map<String, Pattern> REQUIRED_DETAILS = Map.of(
            "Cost basis (how the amount was estimated, e.g. a quote or labor estimate)",
            Pattern.compile("(?i)\\b(quote|estimate|cost|price|pricing|labor|license|rate|vendor)\\b"),
            "Timeline (when the money is needed or the work will happen)",
            Pattern.compile("(?i)\\b(Q[1-4]|quarter|month|week|FY\\s?\\d{2,4}|by (jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)\\w*|deadline|schedule|timeline)\\b"),
            "Mission impact (what happens if this is not funded)",
            Pattern.compile("(?i)\\b(mission|readiness|risk|impact|operational|capability|support|outage|compliance)\\b"));

    private final AiProperties props;
    private final RestClient http;

    public JustificationAnalyzer(AiProperties props, RestClient.Builder builder) {
        this.props = props;
        this.http = builder.build();
    }

    public JustificationAnalysis analyze(FundingRequest request) {
        List<String> missing = findMissingDetails(request.getJustification());
        if (props.enabled()) {
            try {
                String llmSummary = askModel(request);
                if (llmSummary != null && amountsAreConsistent(llmSummary, request.getAmount())) {
                    return new JustificationAnalysis(llmSummary.trim(), missing, "llm");
                }
                log.warn("Discarded model summary for request {}: failed validation", request.getId());
            } catch (Exception e) {
                log.warn("Model call failed, using rule-based summary: {}", e.getMessage());
            }
        }
        return new JustificationAnalysis(ruleSummary(request), missing, "rules");
    }

    List<String> findMissingDetails(String justification) {
        List<String> missing = new ArrayList<>();
        REQUIRED_DETAILS.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> {
                    if (!e.getValue().matcher(justification).find()) {
                        missing.add(e.getKey());
                    }
                });
        if (justification.trim().length() < 150) {
            missing.add("More detail (justification is under 150 characters)");
        }
        return missing;
    }

    /** Every dollar figure the model mentions must equal the requested amount. */
    boolean amountsAreConsistent(String text, BigDecimal requested) {
        Matcher m = MONEY.matcher(text);
        while (m.find()) {
            BigDecimal value = new BigDecimal(m.group(1).replace(",", ""));
            String unit = m.group(2) == null ? "" : m.group(2).toLowerCase(Locale.ROOT);
            if (unit.startsWith("k") || unit.equals("thousand")) {
                value = value.multiply(BigDecimal.valueOf(1_000));
            } else if (unit.startsWith("m")) {
                value = value.multiply(BigDecimal.valueOf(1_000_000));
            }
            if (value.compareTo(requested) != 0) {
                return false;
            }
        }
        return true;
    }

    private String ruleSummary(FundingRequest r) {
        String money = NumberFormat.getCurrencyInstance(Locale.US).format(r.getAmount());
        String firstSentence = r.getJustification().trim().split("(?<=[.!?])\\s+", 2)[0];
        if (firstSentence.length() > 220) {
            firstSentence = firstSentence.substring(0, 217) + "...";
        }
        return "Requests " + money + " from " + r.getProgram().getName() + " for FY" + r.getFiscalYear()
                + ". " + firstSentence;
    }

    @SuppressWarnings("unchecked")
    private String askModel(FundingRequest r) {
        String prompt = """
                Summarize this funding request justification in two sentences for a budget approver.
                Use only facts in the text. The requested amount is exactly %s; do not state any other dollar figure.

                Title: %s
                Justification: %s
                """.formatted(NumberFormat.getCurrencyInstance(Locale.US).format(r.getAmount()),
                r.getTitle(), r.getJustification());

        Map<String, Object> body = Map.of(
                "model", props.model(),
                "temperature", 0.2,
                "messages", List.of(Map.of("role", "user", "content", prompt)));

        RestClient.RequestBodySpec req = http.post()
                .uri(props.baseUrl().replaceAll("/+$", "") + "/chat/completions")
                .contentType(MediaType.APPLICATION_JSON);
        if (props.apiKey() != null && !props.apiKey().isBlank()) {
            req = req.header("Authorization", "Bearer " + props.apiKey());
        }
        Map<String, Object> response = req.body(body).retrieve().body(Map.class);
        if (response == null) {
            return null;
        }
        List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
        if (choices == null || choices.isEmpty()) {
            return null;
        }
        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
        return message == null ? null : (String) message.get("content");
    }
}
