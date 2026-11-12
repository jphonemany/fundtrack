package com.fundtrack.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "funding_request")
public class FundingRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id")
    private Program program;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "fiscal_year", nullable = false)
    private int fiscalYear;

    @Column(nullable = false, length = 4000)
    private String justification;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status = RequestStatus.DRAFT;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "requester_id")
    private AppUser requester;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected FundingRequest() {
    }

    public FundingRequest(String title, Program program, BigDecimal amount, int fiscalYear,
                          String justification, AppUser requester) {
        this.title = title;
        this.program = program;
        this.amount = amount;
        this.fiscalYear = fiscalYear;
        this.justification = justification;
        this.requester = requester;
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    public void update(String title, Program program, BigDecimal amount, int fiscalYear, String justification) {
        this.title = title;
        this.program = program;
        this.amount = amount;
        this.fiscalYear = fiscalYear;
        this.justification = justification;
        touch();
    }

    public void changeStatus(RequestStatus newStatus) {
        this.status = newStatus;
        touch();
    }

    public boolean isOwnedBy(AppUser user) {
        return requester.getId().equals(user.getId());
    }

    private void touch() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public Program getProgram() { return program; }
    public BigDecimal getAmount() { return amount; }
    public int getFiscalYear() { return fiscalYear; }
    public String getJustification() { return justification; }
    public RequestStatus getStatus() { return status; }
    public AppUser getRequester() { return requester; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
