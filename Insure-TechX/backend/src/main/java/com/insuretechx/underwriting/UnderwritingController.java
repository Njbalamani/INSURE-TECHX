package com.insuretechx.underwriting;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.common.enums.UnderwritingDecision;
import com.insuretechx.underwriting.dto.UnderwritingDtos.AssignRequest;
import com.insuretechx.underwriting.dto.UnderwritingDtos.CaseResponse;
import com.insuretechx.underwriting.dto.UnderwritingDtos.DecisionRequest;
import com.insuretechx.underwriting.dto.UnderwritingDtos.NoteRequest;
import com.insuretechx.underwriting.dto.UnderwritingDtos.NoteResponse;
import com.insuretechx.underwriting.dto.UnderwritingDtos.VerifyRequest;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/underwriting")
@CrossOrigin
public class UnderwritingController {

    private final UnderwritingService service;

    public UnderwritingController(UnderwritingService service) { this.service = service; }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER','AUDITOR')")
    public ApiResponse<List<CaseResponse>> list(@RequestParam(required = false) String status) {
        return ApiResponse.ok(service.list(status));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER','AUDITOR')")
    public ApiResponse<CaseResponse> get(@PathVariable Long id) { return ApiResponse.ok(service.get(id)); }

    @GetMapping("/policy/{policyId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER','AUDITOR')")
    public ApiResponse<CaseResponse> byPolicy(@PathVariable Long policyId) {
        return ApiResponse.ok(service.byPolicy(policyId));
    }

    @PostMapping("/policy/{policyId}/open")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER')")
    public ApiResponse<CaseResponse> open(@PathVariable Long policyId) {
        return ApiResponse.ok("Case opened", service.openCase(policyId));
    }

    @PatchMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER')")
    public ApiResponse<CaseResponse> assign(@PathVariable Long id, @Valid @RequestBody AssignRequest request) {
        return ApiResponse.ok("Underwriter assigned", service.assign(id, request.underwriterId()));
    }

    @PatchMapping("/{id}/start-review")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER')")
    public ApiResponse<CaseResponse> start(@PathVariable Long id) {
        return ApiResponse.ok("Review started", service.startReview(id));
    }

    @PostMapping("/{id}/notes")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER','AUDITOR')")
    public ApiResponse<NoteResponse> note(@PathVariable Long id, @Valid @RequestBody NoteRequest request) {
        return ApiResponse.ok("Note added", service.addNote(id, request.note()));
    }

    @GetMapping("/{id}/notes")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER','AUDITOR')")
    public ApiResponse<List<NoteResponse>> notes(@PathVariable Long id) { return ApiResponse.ok(service.notes(id)); }

    @PatchMapping("/{id}/documents")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER')")
    public ApiResponse<CaseResponse> verify(@PathVariable Long id, @Valid @RequestBody VerifyRequest request) {
        return ApiResponse.ok("Document review saved", service.verifyDocuments(id, request.documentsVerified(), request.notes()));
    }

    @PatchMapping("/{id}/decision")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER')")
    public ApiResponse<CaseResponse> decide(@PathVariable Long id, @Valid @RequestBody DecisionRequest request) {
        return ApiResponse.ok("Decision recorded", service.decide(id, request.decision(), request.reason()));
    }
}
