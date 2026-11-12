package com.fundtrack.ai;

import com.fundtrack.domain.AppUser;
import com.fundtrack.domain.FundingRequest;
import com.fundtrack.domain.Program;
import com.fundtrack.domain.Role;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class JustificationAnalyzerTest {

    private final JustificationAnalyzer analyzer =
            new JustificationAnalyzer(new AiProperties(null, null, null), RestClient.builder());

    private final Program program = new Program("CLD-27", "Enterprise Cloud Migration", 2027, new BigDecimal("1000000"));
    private final AppUser user = new AppUser("arivera", "x", "Alex Rivera", Role.REQUESTER);

    @Test
    void completeJustificationHasNoMissingItems() {
        String text = "Replace 40 workstations past end of life. Hardware estimate is from two vendor quotes. "
                + "Needed by Q2 so training is not cancelled, which would affect readiness for incoming staff.";
        assertThat(analyzer.findMissingDetails(text)).isEmpty();
    }

    @Test
    void flagsEachMissingDetail() {
        assertThat(analyzer.findMissingDetails("Upgrade the system to the current supported version."))
                .hasSize(4)
                .anyMatch(s -> s.startsWith("Cost basis"))
                .anyMatch(s -> s.startsWith("Timeline"))
                .anyMatch(s -> s.startsWith("Mission impact"))
                .anyMatch(s -> s.startsWith("More detail"));
    }

    @Test
    void acceptsSummaryWhoseDollarFiguresMatchTheRequest() {
        BigDecimal amount = new BigDecimal("1200000.00");
        assertThat(analyzer.amountsAreConsistent("Requests $1,200,000 for servers.", amount)).isTrue();
        assertThat(analyzer.amountsAreConsistent("Requests $1.2M for servers.", amount)).isTrue();
        assertThat(analyzer.amountsAreConsistent("Requests new servers.", amount)).isTrue();
    }

    @Test
    void rejectsSummaryThatInventsADifferentAmount() {
        BigDecimal amount = new BigDecimal("1200000.00");
        assertThat(analyzer.amountsAreConsistent("Requests $1,500,000 for servers.", amount)).isFalse();
        assertThat(analyzer.amountsAreConsistent("Requests $1.2M now and $300k later.", amount)).isFalse();
    }

    @Test
    void fallsBackToRuleSummaryWhenNoModelIsConfigured() {
        FundingRequest r = new FundingRequest("Server migration", program, new BigDecimal("640000.00"), 2027,
                "Move 14 servers to the cloud. Vendor quote attached.", user);
        JustificationAnalysis result = analyzer.analyze(r);
        assertThat(result.source()).isEqualTo("rules");
        assertThat(result.summary()).startsWith("Requests $640,000.00 from Enterprise Cloud Migration for FY2027.");
    }
}
