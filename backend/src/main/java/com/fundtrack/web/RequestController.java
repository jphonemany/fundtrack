package com.fundtrack.web;

import com.fundtrack.ai.JustificationAnalyzer;
import com.fundtrack.domain.AppUser;
import com.fundtrack.domain.Attachment;
import com.fundtrack.domain.FundingRequest;
import com.fundtrack.domain.RequestStatus;
import com.fundtrack.security.CurrentUser;
import com.fundtrack.service.RequestService;
import com.fundtrack.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/requests")
public class RequestController {

    private final RequestService service;
    private final JustificationAnalyzer analyzer;
    private final CurrentUser currentUser;

    public RequestController(RequestService service, JustificationAnalyzer analyzer, CurrentUser currentUser) {
        this.service = service;
        this.analyzer = analyzer;
        this.currentUser = currentUser;
    }

    @GetMapping
    public List<RequestSummaryDto> list(@RequestParam(required = false) RequestStatus status) {
        return service.list(currentUser.get(), status).stream().map(RequestSummaryDto::of).toList();
    }

    @GetMapping("/{id}")
    public RequestDetailDto get(@PathVariable Long id) {
        AppUser user = currentUser.get();
        return detail(user, service.get(user, id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RequestDetailDto create(@Valid @RequestBody RequestInput body) {
        AppUser user = currentUser.get();
        return detail(user, service.create(user, body));
    }

    @PutMapping("/{id}")
    public RequestDetailDto update(@PathVariable Long id, @Valid @RequestBody RequestInput body) {
        AppUser user = currentUser.get();
        return detail(user, service.update(user, id, body));
    }

    @PostMapping("/{id}/submit")
    public RequestDetailDto submit(@PathVariable Long id) {
        AppUser user = currentUser.get();
        return detail(user, service.submit(user, id));
    }

    @PostMapping("/{id}/approve")
    public RequestDetailDto approve(@PathVariable Long id, @Valid @RequestBody(required = false) DecisionInput body) {
        AppUser user = currentUser.get();
        return detail(user, service.approve(user, id, comment(body)));
    }

    @PostMapping("/{id}/reject")
    public RequestDetailDto reject(@PathVariable Long id, @Valid @RequestBody DecisionInput body) {
        AppUser user = currentUser.get();
        return detail(user, service.reject(user, id, comment(body)));
    }

    @PostMapping("/{id}/return")
    public RequestDetailDto returnForChanges(@PathVariable Long id, @Valid @RequestBody DecisionInput body) {
        AppUser user = currentUser.get();
        return detail(user, service.returnForChanges(user, id, comment(body)));
    }

    @PostMapping("/{id}/analysis")
    public AnalysisDto analyze(@PathVariable Long id) {
        return AnalysisDto.of(analyzer.analyze(service.get(currentUser.get(), id)));
    }

    @PostMapping(path = "/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public AttachmentDto upload(@PathVariable Long id, @RequestParam("file") MultipartFile file) throws IOException {
        return AttachmentDto.of(service.addAttachment(currentUser.get(), id, file));
    }

    @GetMapping("/{id}/attachments/{attachmentId}")
    public ResponseEntity<InputStreamResource> download(@PathVariable Long id, @PathVariable Long attachmentId)
            throws IOException {
        Attachment a = service.attachment(currentUser.get(), id, attachmentId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(a.getContentType()))
                .contentLength(a.getSizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(a.getFilename()).build().toString())
                .body(new InputStreamResource(service.open(a)));
    }

    private RequestDetailDto detail(AppUser user, FundingRequest r) {
        return new RequestDetailDto(r.getId(), r.getTitle(), ProgramDto.of(r.getProgram()), r.getAmount(),
                r.getFiscalYear(), r.getJustification(), r.getStatus(), UserDto.of(r.getRequester()),
                r.getCreatedAt(), r.getUpdatedAt(),
                service.history(r).stream().map(EventDto::of).toList(),
                service.attachments(r).stream().map(AttachmentDto::of).toList(),
                service.allowedActions(user, r));
    }

    private static String comment(DecisionInput body) {
        return body == null ? null : body.comment();
    }
}
