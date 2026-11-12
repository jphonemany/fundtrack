package com.fundtrack.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** Immutable audit-trail entry: who did what to a request, and when. */
@Entity
@Table(name = "request_event")
public class RequestEvent {

    public enum Action { CREATED, UPDATED, SUBMITTED, APPROVED, REJECTED, RETURNED, ATTACHMENT_ADDED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id")
    private FundingRequest request;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private AppUser actor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Action action;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 20)
    private RequestStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", length = 20)
    private RequestStatus toStatus;

    @Column(length = 1000)
    private String comment;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RequestEvent() {
    }

    public RequestEvent(FundingRequest request, AppUser actor, Action action,
                        RequestStatus fromStatus, RequestStatus toStatus, String comment) {
        this.request = request;
        this.actor = actor;
        this.action = action;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.comment = comment;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public FundingRequest getRequest() { return request; }
    public AppUser getActor() { return actor; }
    public Action getAction() { return action; }
    public RequestStatus getFromStatus() { return fromStatus; }
    public RequestStatus getToStatus() { return toStatus; }
    public String getComment() { return comment; }
    public Instant getCreatedAt() { return createdAt; }
}
