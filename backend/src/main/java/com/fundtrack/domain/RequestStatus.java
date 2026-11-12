package com.fundtrack.domain;

public enum RequestStatus {
    DRAFT,
    SUBMITTED,
    RETURNED,
    APPROVED,
    REJECTED;

    /** A requester may edit or submit only while the request is back in their hands. */
    public boolean isEditable() {
        return this == DRAFT || this == RETURNED;
    }
}
