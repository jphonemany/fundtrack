package com.fundtrack.web;

import com.fundtrack.domain.*;
import com.fundtrack.ai.JustificationAnalysis;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Request and response bodies for the REST API. Entities never leave the service layer. */
public final class Dtos {

    private Dtos() {
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    public record UserDto(Long id, String username, String fullName, Role role) {
        public static UserDto of(AppUser u) {
            return new UserDto(u.getId(), u.getUsername(), u.getFullName(), u.getRole());
        }
    }

    public record LoginResponse(String token, UserDto user) {
    }

    public record ProgramDto(Long id, String code, String name, int fiscalYear, BigDecimal allocatedAmount) {
        public static ProgramDto of(Program p) {
            return new ProgramDto(p.getId(), p.getCode(), p.getName(), p.getFiscalYear(), p.getAllocatedAmount());
        }
    }

    public record RequestInput(
            @NotBlank @Size(max = 200) String title,
            @NotNull Long programId,
            @NotNull @DecimalMin(value = "1.00", message = "must be at least $1.00")
            @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @NotNull @Min(2020) @Max(2100) Integer fiscalYear,
            @NotBlank @Size(min = 20, max = 4000, message = "must be between 20 and 4000 characters") String justification) {
    }

    public record DecisionInput(@Size(max = 1000) String comment) {
    }

    public record RequestSummaryDto(Long id, String title, String programCode, String programName,
                                    BigDecimal amount, int fiscalYear, RequestStatus status,
                                    String requesterName, Instant updatedAt) {
        public static RequestSummaryDto of(FundingRequest r) {
            return new RequestSummaryDto(r.getId(), r.getTitle(), r.getProgram().getCode(), r.getProgram().getName(),
                    r.getAmount(), r.getFiscalYear(), r.getStatus(), r.getRequester().getFullName(), r.getUpdatedAt());
        }
    }

    public record EventDto(Long id, RequestEvent.Action action, RequestStatus fromStatus, RequestStatus toStatus,
                           String comment, String actorName, Instant createdAt) {
        public static EventDto of(RequestEvent e) {
            return new EventDto(e.getId(), e.getAction(), e.getFromStatus(), e.getToStatus(), e.getComment(),
                    e.getActor().getFullName(), e.getCreatedAt());
        }
    }

    public record AttachmentDto(Long id, String filename, String contentType, long sizeBytes,
                                String uploadedBy, Instant uploadedAt) {
        public static AttachmentDto of(Attachment a) {
            return new AttachmentDto(a.getId(), a.getFilename(), a.getContentType(), a.getSizeBytes(),
                    a.getUploadedBy().getFullName(), a.getUploadedAt());
        }
    }

    public record RequestDetailDto(Long id, String title, ProgramDto program, BigDecimal amount, int fiscalYear,
                                   String justification, RequestStatus status, UserDto requester,
                                   Instant createdAt, Instant updatedAt, List<EventDto> history,
                                   List<AttachmentDto> attachments, List<String> allowedActions) {
    }

    public record ProgramBudgetDto(Long programId, String code, String name, int fiscalYear,
                                   BigDecimal allocated, BigDecimal approved, BigDecimal pending,
                                   BigDecimal remaining, double utilizationPercent) {
    }

    public record DashboardDto(BigDecimal totalAllocated, BigDecimal totalApproved, BigDecimal totalPending,
                               long awaitingReview, java.util.Map<RequestStatus, Long> countsByStatus,
                               List<ProgramBudgetDto> programs) {
    }

    public record AnalysisDto(String summary, List<String> missingItems, String source) {
        public static AnalysisDto of(JustificationAnalysis a) {
            return new AnalysisDto(a.summary(), a.missingItems(), a.source());
        }
    }
}
