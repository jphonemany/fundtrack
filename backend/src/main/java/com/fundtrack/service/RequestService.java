package com.fundtrack.service;

import com.fundtrack.domain.*;
import com.fundtrack.domain.RequestEvent.Action;
import com.fundtrack.repo.*;
import com.fundtrack.storage.FileStorage;
import com.fundtrack.web.Dtos.RequestInput;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Funding request workflow:
 * <pre>
 *   DRAFT --submit--> SUBMITTED --approve--> APPROVED
 *     ^                  |  |
 *     |                  |  +--reject--> REJECTED
 *  RETURNED <--return----+
 * </pre>
 * Rules enforced here: only the owner edits or submits; only approvers decide; nobody approves their own
 * request; approvals cannot push a program past its allocation; every change writes an audit event.
 */
@Service
@Transactional
public class RequestService {

    private static final Set<String> ALLOWED_UPLOAD_TYPES = Set.of(
            "application/pdf", "image/png", "image/jpeg", "text/plain", "text/csv",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private final FundingRequestRepository requests;
    private final ProgramRepository programs;
    private final RequestEventRepository events;
    private final AttachmentRepository attachments;
    private final FileStorage storage;

    public RequestService(FundingRequestRepository requests, ProgramRepository programs,
                          RequestEventRepository events, AttachmentRepository attachments, FileStorage storage) {
        this.requests = requests;
        this.programs = programs;
        this.events = events;
        this.attachments = attachments;
        this.storage = storage;
    }

    // ---------- queries ----------

    @Transactional(readOnly = true)
    public List<FundingRequest> list(AppUser user, RequestStatus status) {
        List<FundingRequest> all = user.canReview()
                ? requests.findAllByOrderByUpdatedAtDesc()
                : requests.findByRequesterOrderByUpdatedAtDesc(user);
        if (status == null) {
            return all;
        }
        return all.stream().filter(r -> r.getStatus() == status).toList();
    }

    @Transactional(readOnly = true)
    public FundingRequest get(AppUser user, Long id) {
        FundingRequest r = requests.findById(id).orElseThrow(() -> ApiException.notFound("Request " + id));
        if (!r.isOwnedBy(user) && !user.canReview()) {
            // Hide existence of other people's requests from requesters.
            throw ApiException.notFound("Request " + id);
        }
        return r;
    }

    @Transactional(readOnly = true)
    public List<RequestEvent> history(FundingRequest r) {
        return events.findByRequestOrderByCreatedAtAscIdAsc(r);
    }

    @Transactional(readOnly = true)
    public List<Attachment> attachments(FundingRequest r) {
        return attachments.findByRequestOrderByUploadedAtAsc(r);
    }

    /** What the current user may do next; the UI shows only these buttons. */
    public List<String> allowedActions(AppUser user, FundingRequest r) {
        List<String> actions = new ArrayList<>();
        boolean owner = r.isOwnedBy(user);
        if (owner && r.getStatus().isEditable()) {
            actions.add("EDIT");
            actions.add("SUBMIT");
        }
        if (user.canReview() && !owner && r.getStatus() == RequestStatus.SUBMITTED) {
            actions.add("APPROVE");
            actions.add("RETURN");
            actions.add("REJECT");
        }
        if (owner || user.canReview()) {
            actions.add("UPLOAD");
        }
        return actions;
    }

    // ---------- commands ----------

    public FundingRequest create(AppUser user, RequestInput in) {
        Program program = program(in.programId());
        FundingRequest r = requests.save(new FundingRequest(in.title().trim(), program, in.amount(),
                in.fiscalYear(), in.justification().trim(), user));
        record(r, user, Action.CREATED, null, RequestStatus.DRAFT, null);
        return r;
    }

    public FundingRequest update(AppUser user, Long id, RequestInput in) {
        FundingRequest r = get(user, id);
        requireOwner(user, r, "edit");
        if (!r.getStatus().isEditable()) {
            throw ApiException.conflict("Only draft or returned requests can be edited");
        }
        r.update(in.title().trim(), program(in.programId()), in.amount(), in.fiscalYear(), in.justification().trim());
        record(r, user, Action.UPDATED, r.getStatus(), r.getStatus(), null);
        return r;
    }

    public FundingRequest submit(AppUser user, Long id) {
        FundingRequest r = get(user, id);
        requireOwner(user, r, "submit");
        return transition(r, user, Action.SUBMITTED, RequestStatus.SUBMITTED, null,
                RequestStatus.DRAFT, RequestStatus.RETURNED);
    }

    public FundingRequest approve(AppUser user, Long id, String comment) {
        FundingRequest r = get(user, id);
        requireReviewer(user, r);
        BigDecimal approved = requests.sumAmount(r.getProgram(), RequestStatus.APPROVED);
        BigDecimal remaining = r.getProgram().getAllocatedAmount().subtract(approved);
        if (r.getAmount().compareTo(remaining) > 0) {
            throw ApiException.conflict("Approving this request would exceed the program's remaining budget of "
                    + NumberFormat.getCurrencyInstance(Locale.US).format(remaining));
        }
        return transition(r, user, Action.APPROVED, RequestStatus.APPROVED, comment, RequestStatus.SUBMITTED);
    }

    public FundingRequest reject(AppUser user, Long id, String comment) {
        FundingRequest r = get(user, id);
        requireReviewer(user, r);
        requireComment(comment, "rejecting");
        return transition(r, user, Action.REJECTED, RequestStatus.REJECTED, comment, RequestStatus.SUBMITTED);
    }

    public FundingRequest returnForChanges(AppUser user, Long id, String comment) {
        FundingRequest r = get(user, id);
        requireReviewer(user, r);
        requireComment(comment, "returning");
        return transition(r, user, Action.RETURNED, RequestStatus.RETURNED, comment, RequestStatus.SUBMITTED);
    }

    public Attachment addAttachment(AppUser user, Long id, MultipartFile file) throws IOException {
        FundingRequest r = get(user, id);
        if (!allowedActions(user, r).contains("UPLOAD")) {
            throw ApiException.forbidden("You cannot add files to this request");
        }
        if (file.isEmpty()) {
            throw ApiException.badRequest("File is empty");
        }
        String type = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
        if (!ALLOWED_UPLOAD_TYPES.contains(type)) {
            throw ApiException.badRequest("Unsupported file type: " + type);
        }
        String filename = StringUtils.cleanPath(file.getOriginalFilename() == null ? "file" : file.getOriginalFilename());
        filename = filename.replaceAll("[^A-Za-z0-9._ -]", "_");
        String key = "requests/" + r.getId() + "/" + UUID.randomUUID() + "-" + filename;
        try (InputStream in = file.getInputStream()) {
            storage.put(key, in, file.getSize(), type);
        }
        Attachment a = attachments.save(new Attachment(r, filename, type, file.getSize(), key, user));
        record(r, user, Action.ATTACHMENT_ADDED, r.getStatus(), r.getStatus(), filename);
        return a;
    }

    @Transactional(readOnly = true)
    public Attachment attachment(AppUser user, Long requestId, Long attachmentId) {
        FundingRequest r = get(user, requestId);
        Attachment a = attachments.findById(attachmentId).orElseThrow(() -> ApiException.notFound("Attachment"));
        if (!a.getRequest().getId().equals(r.getId())) {
            throw ApiException.notFound("Attachment");
        }
        return a;
    }

    public InputStream open(Attachment a) throws IOException {
        return storage.get(a.getStorageKey());
    }

    // ---------- helpers ----------

    private FundingRequest transition(FundingRequest r, AppUser actor, Action action, RequestStatus to,
                                      String comment, RequestStatus... allowedFrom) {
        RequestStatus from = r.getStatus();
        if (!List.of(allowedFrom).contains(from)) {
            throw ApiException.conflict("A " + from.name().toLowerCase(Locale.ROOT) + " request cannot be "
                    + action.name().toLowerCase(Locale.ROOT));
        }
        r.changeStatus(to);
        record(r, actor, action, from, to, comment);
        return r;
    }

    private void record(FundingRequest r, AppUser actor, Action action, RequestStatus from, RequestStatus to,
                        String comment) {
        String clean = StringUtils.hasText(comment) ? comment.trim() : null;
        events.save(new RequestEvent(r, actor, action, from, to, clean));
    }

    private Program program(Long id) {
        return programs.findById(id).orElseThrow(() -> ApiException.badRequest("Unknown program " + id));
    }

    private static void requireOwner(AppUser user, FundingRequest r, String verb) {
        if (!r.isOwnedBy(user)) {
            throw ApiException.forbidden("Only the requester can " + verb + " this request");
        }
    }

    private static void requireReviewer(AppUser user, FundingRequest r) {
        if (!user.canReview()) {
            throw ApiException.forbidden("Only approvers can make decisions on requests");
        }
        if (r.isOwnedBy(user)) {
            throw ApiException.forbidden("You cannot review your own request (separation of duties)");
        }
    }

    private static void requireComment(String comment, String verb) {
        if (!StringUtils.hasText(comment)) {
            throw ApiException.badRequest("A comment is required when " + verb + " a request");
        }
    }
}
