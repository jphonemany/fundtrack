package com.fundtrack.service;

import com.fundtrack.domain.*;
import com.fundtrack.repo.AppUserRepository;
import com.fundtrack.repo.ProgramRepository;
import com.fundtrack.web.Dtos.RequestInput;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Business rules of the request workflow, run against the real database layer (H2). */
@SpringBootTest
@Transactional
class RequestWorkflowTest {

    @Autowired RequestService service;
    @Autowired AppUserRepository users;
    @Autowired ProgramRepository programs;

    AppUser requester;
    AppUser otherRequester;
    AppUser approver;
    AppUser admin;
    Program program;

    @BeforeEach
    void setUp() {
        requester = users.findByUsername("arivera").orElseThrow();
        otherRequester = users.findByUsername("schen").orElseThrow();
        approver = users.findByUsername("jpatel").orElseThrow();
        admin = users.findByUsername("admin").orElseThrow();
        program = programs.save(new Program("TST-01", "Test Program", 2027, new BigDecimal("100000.00")));
    }

    private RequestInput input(String amount) {
        return new RequestInput("Test request", program.getId(), new BigDecimal(amount), 2027,
                "Justification with enough words to pass validation.");
    }

    private static void assertStatus(Throwable t, HttpStatus status) {
        assertThat(t).isInstanceOf(ApiException.class);
        assertThat(((ApiException) t).getStatus()).isEqualTo(status);
    }

    @Test
    void happyPathCreatesFullAuditTrail() {
        FundingRequest r = service.create(requester, input("40000"));
        assertThat(r.getStatus()).isEqualTo(RequestStatus.DRAFT);

        service.submit(requester, r.getId());
        service.approve(approver, r.getId(), "Looks good");

        assertThat(r.getStatus()).isEqualTo(RequestStatus.APPROVED);
        List<RequestEvent> history = service.history(r);
        assertThat(history).extracting(RequestEvent::getAction).containsExactly(
                RequestEvent.Action.CREATED, RequestEvent.Action.SUBMITTED, RequestEvent.Action.APPROVED);
        assertThat(history.get(2).getComment()).isEqualTo("Looks good");
        assertThat(history.get(2).getActor().getUsername()).isEqualTo("jpatel");
    }

    @Test
    void requesterCannotApprove() {
        FundingRequest r = service.create(requester, input("1000"));
        service.submit(requester, r.getId());
        assertThatThrownBy(() -> service.approve(otherRequester, r.getId(), null))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND)); // cannot even see it
    }

    @Test
    void nobodyApprovesTheirOwnRequest() {
        FundingRequest r = service.create(admin, input("1000"));
        service.submit(admin, r.getId());
        assertThatThrownBy(() -> service.approve(admin, r.getId(), null))
                .satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN))
                .hasMessageContaining("separation of duties");
    }

    @Test
    void approvalCannotExceedRemainingBudget() {
        FundingRequest first = service.create(requester, input("70000"));
        service.submit(requester, first.getId());
        service.approve(approver, first.getId(), null);

        FundingRequest second = service.create(requester, input("40000"));
        service.submit(requester, second.getId());
        assertThatThrownBy(() -> service.approve(approver, second.getId(), null))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT))
                .hasMessageContaining("$30,000.00");
    }

    @Test
    void rejectAndReturnRequireAComment() {
        FundingRequest r = service.create(requester, input("1000"));
        service.submit(requester, r.getId());
        assertThatThrownBy(() -> service.reject(approver, r.getId(), "  "))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> service.returnForChanges(approver, r.getId(), null))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void submittedRequestIsLockedUntilReturned() {
        FundingRequest r = service.create(requester, input("1000"));
        service.submit(requester, r.getId());
        assertThatThrownBy(() -> service.update(requester, r.getId(), input("2000")))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));

        service.returnForChanges(approver, r.getId(), "Add a quote");
        service.update(requester, r.getId(), input("2000"));
        service.submit(requester, r.getId());
        assertThat(r.getStatus()).isEqualTo(RequestStatus.SUBMITTED);
        assertThat(r.getAmount()).isEqualByComparingTo("2000");
    }

    @Test
    void decidedRequestsCannotBeDecidedAgain() {
        FundingRequest r = service.create(requester, input("1000"));
        service.submit(requester, r.getId());
        service.reject(approver, r.getId(), "No");
        assertThatThrownBy(() -> service.approve(approver, r.getId(), null))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT))
                .hasMessage("A rejected request cannot be approved");
    }

    @Test
    void allowedActionsDependOnRoleAndStatus() {
        FundingRequest r = service.create(requester, input("1000"));
        assertThat(service.allowedActions(requester, r)).containsExactly("EDIT", "SUBMIT", "UPLOAD");
        service.submit(requester, r.getId());
        assertThat(service.allowedActions(requester, r)).containsExactly("UPLOAD");
        assertThat(service.allowedActions(approver, r)).containsExactly("APPROVE", "RETURN", "REJECT", "UPLOAD");
    }

    @Test
    void requestersOnlySeeTheirOwnRequests() {
        assertThat(service.list(requester, null)).allMatch(r -> r.isOwnedBy(requester));
        assertThat(service.list(approver, null).size()).isGreaterThan(service.list(requester, null).size());
    }
}
