package com.insuretechx.investigation;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.document.dto.DocumentDtos.DocumentResponse;
import com.insuretechx.investigation.dto.InvestigationDtos.AssignRequest;
import com.insuretechx.investigation.dto.InvestigationDtos.ChecklistRequest;
import com.insuretechx.investigation.dto.InvestigationDtos.ChecklistResponse;
import com.insuretechx.investigation.dto.InvestigationDtos.ChecklistUpdateRequest;
import com.insuretechx.investigation.dto.InvestigationDtos.DecisionRequest;
import com.insuretechx.investigation.dto.InvestigationDtos.FindingsRequest;
import com.insuretechx.investigation.dto.InvestigationDtos.InvestigationResponse;
import com.insuretechx.investigation.dto.InvestigationDtos.NoteRequest;
import com.insuretechx.investigation.dto.InvestigationDtos.NoteResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/investigations")
@CrossOrigin
public class InvestigationController {

    private final InvestigationService service;

    public InvestigationController(InvestigationService service) { this.service = service; }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','CLAIMS_OFFICER','AUDITOR')")
    public ApiResponse<List<InvestigationResponse>> list(@RequestParam(required = false) String status) {
        return ApiResponse.ok(service.list(status));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','CLAIMS_OFFICER','AUDITOR')")
    public ApiResponse<InvestigationResponse> get(@PathVariable Long id) { return ApiResponse.ok(service.get(id)); }

    @GetMapping("/claim/{claimId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','CLAIMS_OFFICER','AUDITOR')")
    public ApiResponse<InvestigationResponse> byClaim(@PathVariable Long claimId) {
        return ApiResponse.ok(service.byClaim(claimId));
    }

    @PostMapping("/claim/{claimId}/open")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<InvestigationResponse> open(@PathVariable Long claimId) {
        return ApiResponse.ok("Investigation opened", service.open(claimId));
    }

    @PatchMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER')")
    public ApiResponse<InvestigationResponse> assign(@PathVariable Long id,
                                                     @Valid @RequestBody AssignRequest request) {
        return ApiResponse.ok("Investigator assigned", service.assign(id, request.investigatorId()));
    }

    @PatchMapping("/{id}/start")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<InvestigationResponse> start(@PathVariable Long id) {
        return ApiResponse.ok("Investigation started", service.start(id));
    }

    @GetMapping("/{id}/checklist")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER','AUDITOR')")
    public ApiResponse<List<ChecklistResponse>> checklist(@PathVariable Long id) {
        return ApiResponse.ok(service.checklist(id));
    }

    @PostMapping("/{id}/checklist")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<ChecklistResponse> addChecklist(@PathVariable Long id,
                                                       @Valid @RequestBody ChecklistRequest request) {
        return ApiResponse.ok("Checklist item added", service.addChecklistItem(id, request.item()));
    }

    @PatchMapping("/{id}/checklist/{itemId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<ChecklistResponse> updateChecklist(@PathVariable Long id, @PathVariable Long itemId,
                                                          @Valid @RequestBody ChecklistUpdateRequest request) {
        return ApiResponse.ok("Checklist updated", service.updateChecklistItem(id, itemId, request));
    }

    @PostMapping("/{id}/notes")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER','AUDITOR')")
    public ApiResponse<NoteResponse> note(@PathVariable Long id, @Valid @RequestBody NoteRequest request) {
        return ApiResponse.ok("Note added", service.addNote(id, request.note()));
    }

    @GetMapping("/{id}/notes")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER','AUDITOR')")
    public ApiResponse<List<NoteResponse>> notes(@PathVariable Long id) { return ApiResponse.ok(service.notes(id)); }

    @GetMapping("/{id}/evidence")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER','AUDITOR')")
    public ApiResponse<List<DocumentResponse>> evidence(@PathVariable Long id) {
        return ApiResponse.ok(service.evidence(id));
    }

    @PatchMapping("/{id}/findings")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<InvestigationResponse> findings(@PathVariable Long id,
                                                       @Valid @RequestBody FindingsRequest request) {
        return ApiResponse.ok("Findings saved", service.findings(id, request));
    }

    @PatchMapping("/{id}/decision")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','CLAIMS_OFFICER')")
    public ApiResponse<InvestigationResponse> decision(@PathVariable Long id,
                                                       @Valid @RequestBody DecisionRequest request) {
        return ApiResponse.ok("Decision recorded", service.decide(id, request.decision()));
    }
}
