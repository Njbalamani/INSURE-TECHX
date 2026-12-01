package com.insuretechx.claims;

import com.insuretechx.audit.Audited;
import com.insuretechx.common.ApiException;
import com.insuretechx.common.PageResponse;
import com.insuretechx.common.enums.ClaimStatus;
import com.insuretechx.common.enums.NotificationType;
import com.insuretechx.common.enums.Role;
import com.insuretechx.claims.dto.ClaimDtos.ClaimRequest;
import com.insuretechx.claims.dto.ClaimDtos.ClaimResponse;
import com.insuretechx.claims.dto.ClaimDtos.TimelineResponse;
import com.insuretechx.claims.entity.Claim;
import com.insuretechx.claims.entity.ClaimTimeline;
import com.insuretechx.claims.repository.ClaimRepository;
import com.insuretechx.claims.repository.ClaimTimelineRepository;
import com.insuretechx.identity.repository.UserRepository;
import com.insuretechx.investigation.InvestigationService;
import com.insuretechx.notification.NotificationService;
import com.insuretechx.payment.PaymentService;
import com.insuretechx.policy.entity.Policy;
import com.insuretechx.policy.repository.PolicyRepository;
import com.insuretechx.risk.RiskEngine;
import com.insuretechx.risk.dto.RiskDtos.RiskAssessmentResponse;
import com.insuretechx.risk.dto.RiskDtos.RiskContext;
import com.insuretechx.security.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ClaimService {

    private final ClaimRepository repository;
    private final ClaimTimelineRepository timelineRepository;
    private final PolicyRepository policyRepository;
    private final RiskEngine riskEngine;
    private final NotificationService notificationService;
    private final InvestigationService investigationService;
    private final PaymentService paymentService;
    private final UserRepository userRepository;

    public ClaimService(ClaimRepository repository, ClaimTimelineRepository timelineRepository,
                        PolicyRepository policyRepository, RiskEngine riskEngine,
                        NotificationService notificationService, InvestigationService investigationService,
                        PaymentService paymentService, UserRepository userRepository) {
        this.repository = repository;
        this.timelineRepository = timelineRepository;
        this.policyRepository = policyRepository;
        this.riskEngine = riskEngine;
        this.notificationService = notificationService;
        this.investigationService = investigationService;
        this.paymentService = paymentService;
        this.userRepository = userRepository;
    }

    @Audited(action = "CLAIM_SUBMITTED", entityType = "Claim")
    public ClaimResponse submit(ClaimRequest request) {
        Policy policy = policyRepository.findById(request.policyId())
                .orElseThrow(() -> ApiException.notFound("Policy not found"));
        if (policy.getStatus() != com.insuretechx.common.enums.PolicyStatus.ACTIVE) {
            throw ApiException.badRequest("Claims can only be submitted for active policies");
        }
        Long customerId = resolveCustomerId(policy);
        if (request.incidentDate().isAfter(LocalDate.now())) {
            throw ApiException.badRequest("Incident date cannot be in the future");
        }
        if (policy.getEffectiveDate() != null && request.incidentDate().isBefore(policy.getEffectiveDate())) {
            throw ApiException.badRequest("Incident date precedes policy effective date");
        }
        BigDecimal amount = request.amountClaimed() == null ? BigDecimal.ZERO : request.amountClaimed();
        if (amount.compareTo(BigDecimal.ZERO) < 0) throw ApiException.badRequest("Claim amount cannot be negative");

        List<Claim> similar = repository.findSimilar(customerId, request.claimCategory(),
                request.incidentDate().minusDays(30), request.incidentDate().plusDays(30));
        boolean duplicate = !similar.isEmpty();
        int recentClaims = (int) repository.findByCustomerId(customerId).stream()
                .filter(c -> c.getReportedDate().isAfter(LocalDate.now().minusMonths(12))).count();
        int priorRejections = (int) repository.findByCustomerId(customerId).stream()
                .filter(c -> c.getStatus() == ClaimStatus.REJECTED).count();
        long daysToExpiry = policy.getExpiryDate() == null
                ? 365 : java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), policy.getExpiryDate());

        Claim claim = new Claim();
        claim.setClaimNumber(generateClaimNumber());
        claim.setPolicyId(policy.getId());
        claim.setCustomerId(customerId);
        claim.setClaimCategory(request.claimCategory());
        claim.setIncidentDate(request.incidentDate());
        claim.setReportedDate(LocalDate.now());
        claim.setDescription(request.description());
        claim.setIncidentLocation(request.incidentLocation());
        claim.setAmountClaimed(amount);
        claim.setStatus(ClaimStatus.SUBMITTED);
        claim.setDuplicateIndicator(duplicate);
        Claim saved = repository.save(claim);
        RiskAssessmentResponse assessment = riskEngine.evaluate(new RiskContext(
                "CLAIM", saved.getId(), recentClaims, duplicate, amount, policy.getSumInsured(),
                30, 0, (int) Math.max(0, daysToExpiry), priorRejections, false));
        saved.setRiskScore(assessment.score());
        saved.setRiskCategory(assessment.category());
        saved = repository.save(saved);
        addTimeline(saved.getId(), null, "SUBMITTED", "CLAIM_SUBMITTED",
                "Claim submitted. Risk score " + assessment.score() + " (" + assessment.category() + "). Advisory only.");
        notificationService.create(NotificationType.CLAIM_STATUS_UPDATE, "Claim submitted",
                "Claim " + saved.getClaimNumber() + " was submitted and will be registered.",
                null, customerId, "CLAIM", saved.getId());
        if (assessment.score() >= 50) {
            notificationService.create(NotificationType.RISK_ALERT, "Risk indicators on new claim",
                    "Claim " + saved.getClaimNumber() + " scored " + assessment.score() + ". " + assessment.recommendation(),
                    null, customerId, "CLAIM", saved.getId());
        }
        return toResponse(saved);
    }

    @Audited(action = "CLAIM_REGISTERED", entityType = "Claim")
    public ClaimResponse register(Long id) {
        Claim claim = findEntity(id);
        transition(claim, ClaimStatus.SUBMITTED, ClaimStatus.REGISTERED, "CLAIM_REGISTERED", "Claim registered");
        return toResponse(repository.save(claim));
    }

    @Audited(action = "CLAIM_ASSIGNED", entityType = "Claim")
    public ClaimResponse assign(Long id, Long officerId) {
        Claim claim = findEntity(id);
        if (officerId == null) throw ApiException.badRequest("Officer ID is required");
        var officer = userRepository.findById(officerId)
                .orElseThrow(() -> ApiException.notFound("Officer not found: " + officerId));
        if (!officer.getRoles().contains(Role.CLAIMS_OFFICER)) {
            throw ApiException.badRequest("Assigned user is not a claims officer");
        }
        claim.setAssignedOfficerId(officerId);
        addTimeline(id, claim.getStatus().name(), claim.getStatus().name(), "CLAIM_ASSIGNED",
                "Claim assigned to officer " + officerId);
        return toResponse(repository.save(claim));
    }

    @Audited(action = "INVESTIGATION_STARTED", entityType = "Claim")
    public ClaimResponse startInvestigation(Long id) {
        Claim claim = findEntity(id);
        transition(claim, ClaimStatus.REGISTERED, ClaimStatus.UNDER_INVESTIGATION,
                "INVESTIGATION_STARTED", "Investigation workflow started");
        repository.save(claim);
        investigationService.open(id);
        return toResponse(claim);
    }

    @Audited(action = "DOCUMENTS_REQUESTED", entityType = "Claim")
    public ClaimResponse requestDocuments(Long id, String reason) {
        Claim claim = findEntity(id);
        transition(claim, ClaimStatus.UNDER_INVESTIGATION, ClaimStatus.PENDING_DOCUMENTS,
                "DOCUMENTS_REQUESTED", reason);
        repository.save(claim);
        notificationService.create(NotificationType.MISSING_DOCUMENT, "Documents required",
                reason == null ? "Additional documents are required for claim " + claim.getClaimNumber() : reason,
                null, claim.getCustomerId(), "CLAIM", claim.getId());
        return toResponse(claim);
    }

    @Audited(action = "DOCUMENTS_RECEIVED", entityType = "Claim")
    public ClaimResponse documentsReceived(Long id) {
        Claim claim = findEntity(id);
        transition(claim, ClaimStatus.PENDING_DOCUMENTS, ClaimStatus.UNDER_REVIEW,
                "DOCUMENTS_RECEIVED", "Documents received; review started");
        return toResponse(repository.save(claim));
    }

    @Audited(action = "CLAIM_REVIEW_STARTED", entityType = "Claim")
    public ClaimResponse review(Long id) {
        Claim claim = findEntity(id);
        transition(claim, ClaimStatus.UNDER_INVESTIGATION, ClaimStatus.UNDER_REVIEW,
                "REVIEW_STARTED", "Claim review started");
        return toResponse(repository.save(claim));
    }

    @Audited(action = "CLAIM_APPROVED", entityType = "Claim")
    public ClaimResponse approve(Long id, BigDecimal approvedAmount, String reason) {
        Claim claim = findEntity(id);
        if (claim.getStatus() != ClaimStatus.UNDER_REVIEW && claim.getStatus() != ClaimStatus.UNDER_INVESTIGATION) {
            throw ApiException.badRequest("Claim cannot be approved from status " + claim.getStatus());
        }
        BigDecimal amount = approvedAmount == null ? claim.getAmountClaimed() : approvedAmount;
        if (amount.compareTo(BigDecimal.ZERO) < 0) {
            throw ApiException.badRequest("Approved amount cannot be negative");
        }
        if (amount.compareTo(claim.getAmountClaimed()) > 0) {
            throw ApiException.badRequest("Approved amount cannot exceed claimed amount");
        }
        String previous = claim.getStatus().name();
        claim.setStatus(ClaimStatus.APPROVED);
        claim.setAmountApproved(amount);
        addTimeline(id, previous, "APPROVED", "CLAIM_APPROVED", reason);
        repository.save(claim);
        notificationService.create(NotificationType.CLAIM_STATUS_UPDATE, "Claim approved",
                "Claim " + claim.getClaimNumber() + " was approved for " + amount,
                null, claim.getCustomerId(), "CLAIM", claim.getId());
        return toResponse(claim);
    }

    @Audited(action = "CLAIM_REJECTED", entityType = "Claim")
    public ClaimResponse reject(Long id, String reason) {
        Claim claim = findEntity(id);
        if (reason == null || reason.isBlank()) throw ApiException.badRequest("Rejection reason is required");
        if (claim.getStatus() == ClaimStatus.APPROVED || claim.getStatus() == ClaimStatus.SETTLED
                || claim.getStatus() == ClaimStatus.CLOSED) {
            throw ApiException.badRequest("Claim cannot be rejected from status " + claim.getStatus());
        }
        String previous = claim.getStatus().name();
        claim.setStatus(ClaimStatus.REJECTED);
        claim.setRejectionReason(reason);
        addTimeline(id, previous, "REJECTED", "CLAIM_REJECTED", reason);
        repository.save(claim);
        notificationService.create(NotificationType.CLAIM_STATUS_UPDATE, "Claim rejected",
                "Claim " + claim.getClaimNumber() + " was rejected. Reason: " + reason,
                null, claim.getCustomerId(), "CLAIM", claim.getId());
        return toResponse(claim);
    }

    @Audited(action = "CLAIM_SETTLED", entityType = "Claim")
    public ClaimResponse settle(Long id) {
        Claim claim = findEntity(id);
        if (claim.getStatus() != ClaimStatus.APPROVED) {
            throw ApiException.badRequest("Only approved claims can be settled");
        }
        paymentService.settleClaim(claim.getId(), claim.getAmountApproved());
        claim.setStatus(ClaimStatus.SETTLED);
        addTimeline(id, "APPROVED", "SETTLED", "CLAIM_SETTLED",
                "Settlement simulated via sandbox payment provider");
        return toResponse(repository.save(claim));
    }

    @Audited(action = "CLAIM_CLOSED", entityType = "Claim")
    public ClaimResponse close(Long id) {
        Claim claim = findEntity(id);
        if (claim.getStatus() != ClaimStatus.SETTLED && claim.getStatus() != ClaimStatus.REJECTED) {
            throw ApiException.badRequest("Only settled or rejected claims can be closed");
        }
        String previous = claim.getStatus().name();
        claim.setStatus(ClaimStatus.CLOSED);
        claim.setClosedAt(Instant.now());
        addTimeline(id, previous, "CLOSED", "CLAIM_CLOSED", "Claim closed");
        return toResponse(repository.save(claim));
    }

    @Transactional(readOnly = true)
    public ClaimResponse get(Long id) {
        Claim claim = findEntity(id);
        assertVisible(claim);
        return toResponse(claim);
    }

    @Transactional(readOnly = true)
    public List<ClaimResponse> myClaims() {
        return repository.findByCustomerId(currentCustomerId()).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ClaimResponse> search(Long customerId, ClaimStatus status, Long policyId,
                                              String category, Pageable pageable) {
        Long effective = SecurityUtils.isCustomer() ? currentCustomerId() : customerId;
        Page<Claim> page = repository.search(effective, status, policyId, category, pageable);
        return PageResponse.from(page, this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<TimelineResponse> timeline(Long id) {
        Claim claim = findEntity(id);
        assertVisible(claim);
        return timelineRepository.findByClaimIdOrderByCreatedAtDesc(id).stream()
                .map(t -> new TimelineResponse(t.getFromStatus(), t.getToStatus(), t.getAction(),
                        t.getDetails(), t.getActor(), t.getCreatedAt())).toList();
    }

    private void transition(Claim claim, ClaimStatus from, ClaimStatus to, String action, String details) {
        if (claim.getStatus() != from) {
            throw ApiException.badRequest("Cannot move claim from " + claim.getStatus() + " to " + to);
        }
        claim.setStatus(to);
        addTimeline(claim.getId(), from.name(), to.name(), action, details);
    }

    private Claim findEntity(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Claim not found: " + id));
    }

    private void assertVisible(Claim claim) {
        if (SecurityUtils.isCustomer() && !currentCustomerId().equals(claim.getCustomerId())) {
            throw ApiException.forbidden("Claim does not belong to current customer");
        }
    }

    private Long resolveCustomerId(Policy policy) {
        if (SecurityUtils.isCustomer()) {
            Long own = currentCustomerId();
            if (!own.equals(policy.getCustomerId())) {
                throw ApiException.forbidden("Customers can only submit claims for their own policies");
            }
            return own;
        }
        return policy.getCustomerId();
    }

    private Long currentCustomerId() {
        String username = SecurityUtils.currentUsername();
        if (username == null) throw ApiException.forbidden("Authentication required");
        return userRepository.findByUsernameIgnoreCase(username)
                .map(com.insuretechx.identity.entity.User::getCustomerId)
                .filter(java.util.Objects::nonNull)
                .orElseThrow(() -> ApiException.notFound("No customer profile linked to this user"));
    }

    private String generateClaimNumber() {
        return "CLM-" + java.time.Year.now().getValue() + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    private void addTimeline(Long claimId, String from, String to, String action, String details) {
        ClaimTimeline timeline = new ClaimTimeline();
        timeline.setClaimId(claimId);
        timeline.setFromStatus(from);
        timeline.setToStatus(to);
        timeline.setAction(action);
        timeline.setDetails(details);
        timeline.setActor(SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername());
        timelineRepository.save(timeline);
    }

    private ClaimResponse toResponse(Claim c) {
        return new ClaimResponse(c.getId(), c.getClaimNumber(), c.getPolicyId(), c.getCustomerId(),
                c.getClaimCategory(), c.getIncidentDate(), c.getReportedDate(), c.getDescription(),
                c.getIncidentLocation(), c.getAmountClaimed(), c.getAmountApproved(), c.getStatus(),
                c.getAssignedOfficerId(), c.getInvestigatorId(), c.getRejectionReason(), c.getSettlementAmount(),
                c.isDuplicateIndicator(), c.getRiskScore(), c.getRiskCategory(), c.getCreatedAt(), c.getClosedAt());
    }
}
