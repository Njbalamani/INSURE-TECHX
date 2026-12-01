package com.insuretechx.underwriting;

import com.insuretechx.audit.Audited;
import com.insuretechx.common.ApiException;
import com.insuretechx.common.enums.NotificationType;
import com.insuretechx.common.enums.Role;
import com.insuretechx.common.enums.UnderwritingDecision;
import com.insuretechx.document.DocumentService;
import com.insuretechx.identity.repository.UserRepository;
import com.insuretechx.document.dto.DocumentDtos.DocumentResponse;
import com.insuretechx.notification.NotificationService;
import com.insuretechx.policy.PolicyService;
import com.insuretechx.policy.dto.PolicyDtos.PolicyResponse;
import com.insuretechx.policy.entity.Policy;
import com.insuretechx.risk.RiskEngine;
import com.insuretechx.risk.dto.RiskDtos.RiskAssessmentResponse;
import com.insuretechx.risk.dto.RiskDtos.RiskContext;
import com.insuretechx.security.SecurityUtils;
import com.insuretechx.underwriting.dto.UnderwritingDtos.CaseResponse;
import com.insuretechx.underwriting.dto.UnderwritingDtos.NoteResponse;
import com.insuretechx.underwriting.entity.UnderwritingCase;
import com.insuretechx.underwriting.entity.UnderwritingNote;
import com.insuretechx.underwriting.repository.UnderwritingCaseRepository;
import com.insuretechx.underwriting.repository.UnderwritingNoteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class UnderwritingService {

    private final UnderwritingCaseRepository caseRepository;
    private final UnderwritingNoteRepository noteRepository;
    private final PolicyService policyService;
    private final RiskEngine riskEngine;
    private final DocumentService documentService;
    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public UnderwritingService(UnderwritingCaseRepository caseRepository, UnderwritingNoteRepository noteRepository,
                               PolicyService policyService, RiskEngine riskEngine, DocumentService documentService,
                               NotificationService notificationService, UserRepository userRepository) {
        this.caseRepository = caseRepository;
        this.noteRepository = noteRepository;
        this.policyService = policyService;
        this.riskEngine = riskEngine;
        this.documentService = documentService;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    @Audited(action = "UNDERWRITING_CASE_CREATED", entityType = "UnderwritingCase")
    public CaseResponse openCase(Long policyId) {
        if (caseRepository.findByPolicyId(policyId).isPresent()) {
            throw ApiException.conflict("An underwriting case already exists for this policy");
        }
        Policy policy = policyService.findEntity(policyId);
        UnderwritingCase uwCase = new UnderwritingCase();
        uwCase.setCaseNumber("UW-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        uwCase.setPolicyId(policyId);
        uwCase.setStatus("PENDING");
        applyRisk(uwCase, policy);
        return toResponse(caseRepository.save(uwCase));
    }

    @Transactional(readOnly = true)
    public CaseResponse get(Long id) { return toResponse(findEntity(id)); }

    @Transactional(readOnly = true)
    public CaseResponse byPolicy(Long policyId) {
        return caseRepository.findByPolicyId(policyId).map(this::toResponse)
                .orElseThrow(() -> ApiException.notFound("Underwriting case not found for policy"));
    }

    @Transactional(readOnly = true)
    public List<CaseResponse> list(String status) {
        List<UnderwritingCase> cases = status == null || status.isBlank()
                ? caseRepository.findAll() : caseRepository.findByStatus(status);
        return cases.stream().map(this::toResponse).toList();
    }

    @Audited(action = "UNDERWRITER_ASSIGNED", entityType = "UnderwritingCase")
    public CaseResponse assign(Long id, Long underwriterId) {
        UnderwritingCase uwCase = findEntity(id);
        if (underwriterId == null) throw ApiException.badRequest("Underwriter ID is required");
        var underwriter = userRepository.findById(underwriterId)
                .orElseThrow(() -> ApiException.notFound("Underwriter not found: " + underwriterId));
        if (!underwriter.getRoles().contains(Role.UNDERWRITER)) {
            throw ApiException.badRequest("Assigned user is not an underwriter");
        }
        uwCase.setUnderwriterId(underwriterId);
        return toResponse(caseRepository.save(uwCase));
    }

    @Audited(action = "UNDERWRITING_REVIEW_STARTED", entityType = "UnderwritingCase")
    public CaseResponse startReview(Long id) {
        UnderwritingCase uwCase = findEntity(id);
        uwCase.setStatus("IN_REVIEW");
        policyService.startReview(uwCase.getPolicyId());
        return toResponse(caseRepository.save(uwCase));
    }

    @Audited(action = "UNDERWRITING_NOTE_ADDED", entityType = "UnderwritingNote")
    public NoteResponse addNote(Long id, String note) {
        UnderwritingCase uwCase = findEntity(id);
        UnderwritingNote entity = new UnderwritingNote();
        entity.setCaseId(uwCase.getId());
        entity.setAuthor(currentUser());
        entity.setNote(note);
        return toResponse(noteRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> notes(Long id) {
        findEntity(id);
        return noteRepository.findByCaseIdOrderByCreatedAtDesc(id).stream().map(this::toResponse).toList();
    }

    @Audited(action = "DOCUMENTS_VERIFIED", entityType = "UnderwritingCase")
    public CaseResponse verifyDocuments(Long id, boolean verified, String notes) {
        UnderwritingCase uwCase = findEntity(id);
        uwCase.setDocumentsVerified(verified);
        if (notes != null) uwCase.setNotes(notes);
        if (!verified) {
            notificationService.create(NotificationType.MISSING_DOCUMENT, "Additional documents required",
                    "Underwriting case " + uwCase.getCaseNumber() + " has missing documents.",
                    null, policyService.findEntity(uwCase.getPolicyId()).getCustomerId(), "UNDERWRITING", uwCase.getId());
        }
        return toResponse(caseRepository.save(uwCase));
    }

    @Audited(action = "UNDERWRITING_DECISION", entityType = "UnderwritingCase")
    public CaseResponse decide(Long id, UnderwritingDecision decision, String reason) {
        UnderwritingCase uwCase = findEntity(id);
        if (decision == null) throw ApiException.badRequest("Decision is required");
        Policy policy = policyService.findEntity(uwCase.getPolicyId());
        uwCase.setDecision(decision);
        uwCase.setDecisionReason(reason);
        uwCase.setDecidedAt(Instant.now());
        uwCase.setStatus(decision.name());

        switch (decision) {
            case APPROVE -> {
                policyService.approve(policy.getId(), reason, uwCase.getUnderwriterId());
            }
            case REJECT -> {
                if (reason == null || reason.isBlank()) {
                    throw ApiException.badRequest("A rejection reason is required");
                }
                policyService.reject(policy.getId(), reason);
                notificationService.create(NotificationType.POLICY_REJECTED, "Application not approved",
                        "Reason: " + reason, null, policy.getCustomerId(), "POLICY", policy.getId());
            }
            case REQUEST_INFO -> {
                notificationService.create(NotificationType.MISSING_DOCUMENT, "Additional information requested",
                        reason == null ? "Please provide additional information." : reason,
                        null, policy.getCustomerId(), "UNDERWRITING", uwCase.getId());
            }
            case REFER -> {
                notificationService.create(NotificationType.RISK_ALERT, "Case referred for manual review",
                        reason == null ? "Referred for manual review." : reason,
                        null, policy.getCustomerId(), "UNDERWRITING", uwCase.getId());
            }
        }
        return toResponse(caseRepository.save(uwCase));
    }

    private void applyRisk(UnderwritingCase uwCase, Policy policy) {
        long pendingDocuments = documentService.list("POLICY", policy.getId()).stream()
                .filter(d -> "PENDING".equalsIgnoreCase(d.reviewStatus())).count();
        RiskAssessmentResponse assessment = riskEngine.evaluate(new RiskContext(
                "POLICY", policy.getId(), 0, false, BigDecimal.ZERO, policy.getSumInsured(),
                30, (int) pendingDocuments, 365, 0, false));
        uwCase.setRiskScore(assessment.score());
        uwCase.setRiskCategory(assessment.category());
        uwCase.setRiskFactors(assessment.explanation());
        policyService.updateRisk(policy.getId(), assessment.score(), assessment.category());
    }

    private UnderwritingCase findEntity(Long id) {
        return caseRepository.findById(id).orElseThrow(() -> ApiException.notFound("Underwriting case not found"));
    }

    private String currentUser() {
        return SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername();
    }

    private CaseResponse toResponse(UnderwritingCase c) {
        return new CaseResponse(c.getId(), c.getCaseNumber(), c.getPolicyId(), c.getUnderwriterId(), c.getStatus(),
                c.getDecision(), c.getDecisionReason(), c.getNotes(), c.getRiskScore(), c.getRiskCategory(),
                c.getRiskFactors(), c.isDocumentsVerified(), c.getSubmittedAt(), c.getDecidedAt());
    }

    private NoteResponse toResponse(UnderwritingNote n) {
        return new NoteResponse(n.getId(), n.getCaseId(), n.getAuthor(), n.getNote(), n.getCreatedAt());
    }
}
