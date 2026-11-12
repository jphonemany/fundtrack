package com.fundtrack.ai;

import java.util.List;

/**
 * @param summary      short plain-language summary of the justification
 * @param missingItems required details the justification does not cover
 * @param source       "llm" when a language model wrote the summary, "rules" for the built-in fallback
 */
public record JustificationAnalysis(String summary, List<String> missingItems, String source) {
}
