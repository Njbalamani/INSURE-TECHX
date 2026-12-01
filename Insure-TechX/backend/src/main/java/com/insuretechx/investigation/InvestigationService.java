package com.insuretechx.investigation;

import com.insuretechx.audit.Audited;
import com.insuretechx.common.ApiException;
import com.insuretechx.common.enums.NotificationType;
import com.insuretechx.common.enums.Role;
import com.insuretechx.document.DocumentService;
import com.insuretechx.document.dto.DocumentDtos.DocumentResponse;
import com.insuretechx.notification.NotificationService;
import com.insuretechx.claims.repository.ClaimRepository;
import com.insuretechx.investigation.dto.InvestigationDtos.ChecklistResponse;
import com.insuretechx.investigation.dto.InvestigationDtos.ChecklistUpdateRequest;
import com.insuretechx.investigation.dto.InvestigationDtos.DecisionRequest;
import com.insuretechx.investigation.dto.InvestigationDtos.FindingsRequest;
import com.insuretechx.investigation.dto.InvestigationDtos.InvestigationResponse;
import com.insuretechx.investigation.dto.InvestigationDtos.NoteRequest;
import com.insuretechx.investigation.dto.InvestigationDtos.NoteResponse;
import com.insuretechx.investigation.entity.ChecklistItem;
import com.insuretechx.investigation.entity.Investigation;
import com.insuretechx.investigation.entity.InvestigationNote;
import com.insuretechx.investigation.repository.ChecklistRepository;
import com.insuretechx.investigation.repository.InvestigationNoteRepository;
import com.insuretechx.investigation.repository.InvestigationRepository;
import com.insuretechx.identity.repository.UserRepository;
import com.insuretechx.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class InvestigationService {

    private final InvestigationRepository repository;
    private final ChecklistRepository checklistRepository;
    private final InvestigationNoteRepository noteRepository;
    private final ClaimRepository claimRepository;
    private final DocumentService documentService;
    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public InvestigationService(InvestigationRepository repository, ChecklistRepository checklistRepository,
                                InvestigationNoteRepository noteRepository, ClaimRepository claimRepository,
                                DocumentService documentService, NotificationService notificationService,
                                UserRepository userRepository) {
        this.repository = repository;
        this.checklistRepository = checklistRepository;
        this.noteRepository = noteRepository;
        this.claimRepository = claimRepository;
        this.documentService = documentService;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    @Audited(action = "INVESTIGATION_OPENED", entityType = "Investigation")
    public InvestigationResponse open(Long claimId) {
        if (repository.findByClaimId(claimId).isPresent()) {
            throw ApiException.conflict("Investigation already exists for this claim");
        }
        var claim = claimRepository.findById(claimId)
                .orElseThrow(() -> ApiException.notFound("Claim not found"));
        Investigation investigation = new Investigation();
        investigation.setCaseNumber("INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        investigation.setClaimId(claimId);
        investigation.setStatus("OPEN");
        Investigation saved = repository.save(investigation);
        seedChecklist(saved.getId());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public InvestigationResponse get(Long id) { return toResponse(findEntity(id)); }

    @Transactional(readOnly = true)
    public InvestigationResponse byClaim(Long claimId) {
        return repository.findByClaimId(claimId).map(this::toResponse)
                .orElseThrow(() -> ApiException.notFound("Investigation not found for claim"));
    }

    @Transactional(readOnly = true)
    public List<InvestigationResponse> list(String status) {
        List<Investigation> list = status == null || status.isBlank()
                ? repository.findAll() : repository.findByStatus(status);
        return list.stream().map(this::toResponse).toList();
    }

    @Audited(action = "INVESTIGATOR_ASSIGNED", entityType = "Investigation")
    public InvestigationResponse assign(Long id, Long investigatorId) {
        Investigation investigation = findEntity(id);
        if (investigatorId == null) throw ApiException.badRequest("Investigator ID is required");
        var investigator = userRepository.findById(investigatorId)
                .orElseThrow(() -> ApiException.notFound("Investigator not found: " + investigatorId));
        if (!investigator.getRoles().contains(Role.CLAIMS_OFFICER)) {
            throw ApiException.badRequest("Assigned user is not a claims officer");
        }
        investigation.setInvestigatorId(investigatorId);
        var claim = claimRepository.findById(investigation.getClaimId()).orElse(null);
        if (claim != null) claim.setInvestigatorId(investigatorId);
        return toResponse(repository.save(investigation));
    }

    @Audited(action = "INVESTIGATION_STARTED", entityType = "Investigation")
    public InvestigationResponse start(Long id) {
        Investigation investigation = findEntity(id);
        investigation.setStatus("IN_PROGRESS");
        investigation.setStartedAt(Instant.now());
        return toResponse(repository.save(investigation));
    }

    @Transactional(readOnly = true)
    public List<ChecklistResponse> checklist(Long id) {
        findEntity(id);
        return checklistRepository.findByInvestigationIdOrderById(id).stream().map(this::toResponse).toList();
    }

    @Audited(action = "CHECKLIST_ITEM_ADDED", entityType = "ChecklistItem")
    public ChecklistResponse addChecklistItem(Long id, String item) {
        findEntity(id);
        ChecklistItem entity = new ChecklistItem();
        entity.setInvestigationId(id);
        entity.setItem(item);
        return toResponse(checklistRepository.save(entity));
    }

    @Audited(action = "CHECKLIST_UPDATED", entityType = "ChecklistItem")
    public ChecklistResponse updateChecklistItem(Long id, Long itemId, ChecklistUpdateRequest request) {
        findEntity(id);
        ChecklistItem entity = checklistRepository.findById(itemId)
                .orElseThrow(() -> ApiException.notFound("Checklist item not found"));
        if (!entity.getInvestigationId().equals(id)) throw ApiException.forbidden("Item belongs to another case");
        entity.setCompleted(request.completed());
        entity.setNotes(request.notes());
        entity.setCompletedBy(request.completed() ? currentUser() : null);
        return toResponse(checklistRepository.save(entity));
    }

    @Audited(action = "INVESTIGATION_NOTE_ADDED", entityType = "InvestigationNote")
    public NoteResponse addNote(Long id, String note) {
        findEntity(id);
        InvestigationNote entity = new InvestigationNote();
        entity.setInvestigationId(id);
        entity.setAuthor(currentUser());
        entity.setNote(note);
        return toResponse(noteRepository.save(entity));
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> notes(Long id) {
        findEntity(id);
        return noteRepository.findByInvestigationIdOrderByCreatedAtDesc(id).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> evidence(Long id) {
        Investigation investigation = findEntity(id);
        var claim = claimRepository.findById(investigation.getClaimId())
                .orElseThrow(() -> ApiException.notFound("Claim not found"));
        List<DocumentResponse> docs = documentService.list("CLAIM", claim.getId());
        String summary = docs.stream().map(DocumentResponse::name).collect(Collectors.joining(", "));
        Investigation managed = repository.findById(id).orElseThrow();
        managed.setEvidenceSummary(summary);
        return docs;
    }

    @Audited(action = "INVESTIGATION_FINDINGS", entityType = "Investigation")
    public InvestigationResponse findings(Long id, FindingsRequest request) {
        Investigation investigation = findEntity(id);
        investigation.setFindings(request.findings());
        investigation.setRecommendation(request.recommendation());
        investigation.setEvidenceSummary(request.evidenceSummary());
        return toResponse(repository.save(investigation));
    }

    @Audited(action = "INVESTIGATION_DECISION", entityType = "Investigation")
    public InvestigationResponse decide(Long id, String decision) {
        Investigation investigation = findEntity(id);
        if (decision == null || decision.isBlank()) throw ApiException.badRequest("Decision is required");
        investigation.setDecision(decision);
        investigation.setStatus("COMPLETED");
        investigation.setDecidedAt(Instant.now());
        investigation.setClosedAt(Instant.now());
        Investigation saved = repository.save(investigation);
        var claim = claimRepository.findById(investigation.getClaimId()).orElse(null);
        if (claim != null) {
            notificationService.create(NotificationType.CLAIM_STATUS_UPDATE, "Investigation completed",
                    "Investigation " + investigation.getCaseNumber() + " recommendation: " + decision,
                    null, claim.getCustomerId(), "CLAIM", claim.getId());
        }
        return toResponse(saved);
    }

    private void seedChecklist(Long investigationId) {
        List.of("Verify policy coverage and dates", "Review claim documents",
                "Check for duplicate claim indicators", "Record witness or third-party statements",
                "Assess quantum of loss", "Prepare findings and recommendation")
                .forEach(item -> {
                    ChecklistItem entity = new ChecklistItem();
                    entity.setInvestigationId(investigationId);
                    entity.setItem(item);
                    checklistRepository.save(entity);
                });
    }

    private Investigation findEntity(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Investigation not found"));
    }

    private String currentUser() {
        return SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername();
    }

    private InvestigationResponse toResponse(Investigation i) {
        return new InvestigationResponse(i.getId(), i.getCaseNumber(), i.getClaimId(), i.getInvestigatorId(),
                i.getStatus(), i.getFindings(), i.getRecommendation(), i.getEvidenceSummary(), i.getDecision(),
                i.getStartedAt(), i.getDecidedAt(), i.getClosedAt());
    }

    private ChecklistResponse toResponse(ChecklistItem c) {
        return new ChecklistResponse(c.getId(), c.getInvestigationId(), c.getItem(), c.isCompleted(),
                c.getNotes(), c.getCompletedBy());
    }

    private NoteResponse toResponse(InvestigationNote n) {
        return new NoteResponse(n.getId(), n.getInvestigationId(), n.getAuthor(), n.getNote(), n.getCreatedAt());
    }
}
