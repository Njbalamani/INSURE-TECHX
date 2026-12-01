package com.insuretechx.policy;

import com.insuretechx.audit.Audited;
import com.insuretechx.common.ApiException;
import com.insuretechx.common.PageResponse;
import com.insuretechx.common.enums.DocumentCategory;
import com.insuretechx.common.enums.NotificationType;
import com.insuretechx.common.enums.PolicyStatus;
import com.insuretechx.common.enums.Role;
import com.insuretechx.document.DocumentService;
import com.insuretechx.document.dto.DocumentDtos.DocumentResponse;
import com.insuretechx.identity.repository.UserRepository;
import com.insuretechx.notification.repository.NotificationRepository;
import com.insuretechx.notification.NotificationService;
import com.insuretechx.policy.dto.PolicyDtos.PolicyHistoryResponse;
import com.insuretechx.policy.dto.PolicyDtos.PolicyRequest;
import com.insuretechx.policy.dto.PolicyDtos.PolicyResponse;
import com.insuretechx.policy.repository.PolicyRepository;
import com.insuretechx.policy.repository.PolicyHistoryRepository;
import com.insuretechx.premium.PremiumEngine;
import com.insuretechx.premium.dto.PremiumDtos.QuoteRequest;
import com.insuretechx.premium.dto.PremiumDtos.QuoteResponse;
import com.insuretechx.product.ProductService;
import com.insuretechx.product.entity.InsuranceProduct;
import com.insuretechx.security.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class PolicyService {

    private final PolicyRepository repository;
    private final PolicyHistoryRepository historyRepository;
    private final ProductService productService;
    private final PremiumEngine premiumEngine;
    private final NotificationService notificationService;
    private final NotificationRepository notificationRepository;
    private final DocumentService documentService;
    private final UserRepository userRepository;

    public PolicyService(PolicyRepository repository, PolicyHistoryRepository historyRepository,
                         ProductService productService, PremiumEngine premiumEngine,
                         NotificationService notificationService, NotificationRepository notificationRepository,
                         DocumentService documentService, UserRepository userRepository) {
        this.repository = repository;
        this.historyRepository = historyRepository;
        this.productService = productService;
        this.premiumEngine = premiumEngine;
        this.notificationService = notificationService;
        this.notificationRepository = notificationRepository;
        this.documentService = documentService;
        this.userRepository = userRepository;
    }

    @Audited(action = "POLICY_CREATED", entityType = "Policy")
    public PolicyResponse create(PolicyRequest request) {
        InsuranceProduct product = productService.findEntity(request.productId());
        if (!product.isActive()) throw ApiException.badRequest("Product is not active");
        Long customerId = resolveCustomerId(request.customerId());
        BigDecimal sumInsured = request.sumInsured() == null
                ? (product.getSumInsuredMin().compareTo(BigDecimal.ZERO) > 0
                    ? product.getSumInsuredMin() : product.getSumInsuredMax())
                : request.sumInsured();
        if (sumInsured.compareTo(BigDecimal.ZERO) <= 0) throw ApiException.badRequest("Sum insured must be positive");
        if (product.getSumInsuredMax().compareTo(BigDecimal.ZERO) > 0
                && sumInsured.compareTo(product.getSumInsuredMax()) > 0) {
            throw ApiException.badRequest("Sum insured exceeds product maximum");
        }
        int term = request.termMonths() == null ? product.getDefaultTermMonths() : request.termMonths();

        QuoteResponse quote = premiumEngine.calculate(new QuoteRequest(product.getId(), customerId,
                request.coverageIds(), sumInsured, term, null, null, null, null, false));

        com.insuretechx.policy.entity.Policy policy = new com.insuretechx.policy.entity.Policy();
        policy.setPolicyNumber(generatePolicyNumber());
        policy.setCustomerId(customerId);
        policy.setProductId(product.getId());
        policy.setProductVersion(product.getProductVersion());
        policy.setStatus(PolicyStatus.DRAFT);
        policy.setApplicationDate(LocalDate.now());
        policy.setTermMonths(term);
        policy.setSumInsured(sumInsured);
        policy.setTotalPremium(quote.totalPremium());
        policy.setQuoteNumber(quote.quoteNumber());
        policy.setNotes(request.notes());
        if (SecurityUtils.hasRole(Role.AGENT)) {
            policy.setAgentId(userRepository.findByUsernameIgnoreCase(SecurityUtils.currentUsername())
                    .map(com.insuretechx.identity.entity.User::getId).orElse(null));
        }
        com.insuretechx.policy.entity.Policy saved = repository.save(policy);
        addHistory(saved.getId(), null, PolicyStatus.DRAFT.name(), "POLICY_CREATED",
                "Application created from product " + product.getCode());
        return toResponse(saved);
    }

    @Audited(action = "POLICY_SUBMITTED", entityType = "Policy")
    public PolicyResponse submit(Long id) {
        com.insuretechx.policy.entity.Policy policy = findEntity(id);
        assertVisible(policy);
        requireTransition(policy, PolicyStatus.DRAFT, PolicyStatus.SUBMITTED);
        policy.setStatus(PolicyStatus.SUBMITTED);
        addHistory(id, "DRAFT", "SUBMITTED", "POLICY_SUBMITTED", "Application submitted for underwriting");
        notifyCustomer(policy, NotificationType.SYSTEM, "Application submitted",
                "Policy application " + policy.getPolicyNumber() + " has been submitted.");
        return toResponse(repository.save(policy));
    }

    @Audited(action = "POLICY_REVIEW_STARTED", entityType = "Policy")
    public PolicyResponse startReview(Long id) {
        com.insuretechx.policy.entity.Policy policy = findEntity(id);
        requireTransition(policy, PolicyStatus.SUBMITTED, PolicyStatus.UNDER_REVIEW);
        policy.setStatus(PolicyStatus.UNDER_REVIEW);
        addHistory(id, "SUBMITTED", "UNDER_REVIEW", "REVIEW_STARTED", "Underwriting review started");
        return toResponse(repository.save(policy));
    }

    @Audited(action = "POLICY_APPROVED", entityType = "Policy")
    public PolicyResponse approve(Long id, String notes, Long underwriterId) {
        com.insuretechx.policy.entity.Policy policy = findEntity(id);
        if (underwriterId != null) {
            var underwriter = userRepository.findById(underwriterId)
                    .orElseThrow(() -> ApiException.notFound("Underwriter not found: " + underwriterId));
            if (!underwriter.getRoles().contains(Role.UNDERWRITER)) {
                throw ApiException.badRequest("Selected user is not an underwriter");
            }
        }
        if (policy.getStatus() != PolicyStatus.UNDER_REVIEW && policy.getStatus() != PolicyStatus.APPROVED
                && policy.getStatus() != PolicyStatus.SUBMITTED) {
            throw ApiException.badRequest("Policy cannot be approved from status " + policy.getStatus());
        }
        String previous = policy.getStatus().name();
        policy.setStatus(PolicyStatus.ACTIVE);
        policy.setEffectiveDate(LocalDate.now());
        policy.setExpiryDate(LocalDate.now().plusMonths(policy.getTermMonths()));
        if (underwriterId != null) policy.setUnderwriterId(underwriterId);
        if (notes != null) policy.setNotes(notes);
        addHistory(id, previous, "ACTIVE", "POLICY_APPROVED", notes);
        repository.save(policy);
        notifyCustomer(policy, NotificationType.POLICY_APPROVED, "Policy approved",
                "Policy " + policy.getPolicyNumber() + " is now active.");
        generateDocument(id);
        return toResponse(policy);
    }

    @Audited(action = "POLICY_REJECTED", entityType = "Policy")
    public PolicyResponse reject(Long id, String reason) {
        com.insuretechx.policy.entity.Policy policy = findEntity(id);
        if (policy.getStatus() == PolicyStatus.ACTIVE || policy.getStatus() == PolicyStatus.EXPIRED
                || policy.getStatus() == PolicyStatus.CANCELLED) {
            throw ApiException.badRequest("Cannot reject a policy in status " + policy.getStatus());
        }
        String previous = policy.getStatus().name();
        policy.setStatus(PolicyStatus.REJECTED);
        if (reason != null) policy.setNotes(reason);
        addHistory(id, previous, "REJECTED", "POLICY_REJECTED", reason);
        repository.save(policy);
        notifyCustomer(policy, NotificationType.POLICY_REJECTED, "Application not approved",
                "Policy application " + policy.getPolicyNumber() + " was not approved.");
        return toResponse(policy);
    }

    @Audited(action = "POLICY_CANCELLED", entityType = "Policy")
    public PolicyResponse cancel(Long id, String reason) {
        com.insuretechx.policy.entity.Policy policy = findEntity(id);
        assertVisible(policy);
        if (policy.getStatus() != PolicyStatus.ACTIVE && policy.getStatus() != PolicyStatus.APPROVED) {
            throw ApiException.badRequest("Only active policies can be cancelled");
        }
        policy.setStatus(PolicyStatus.CANCELLED);
        policy.setCancellationReason(reason);
        addHistory(id, "ACTIVE", "CANCELLED", "POLICY_CANCELLED", reason);
        repository.save(policy);
        notifyCustomer(policy, NotificationType.SYSTEM, "Policy cancelled",
                "Policy " + policy.getPolicyNumber() + " has been cancelled.");
        return toResponse(policy);
    }

    @Audited(action = "POLICY_RENEWED", entityType = "Policy")
    public PolicyResponse renew(Long id) {
        com.insuretechx.policy.entity.Policy source = findEntity(id);
        assertVisible(source);
        if (source.getStatus() != PolicyStatus.ACTIVE && source.getStatus() != PolicyStatus.EXPIRED) {
            throw ApiException.badRequest("Only active or expired policies can be renewed");
        }
        com.insuretechx.policy.entity.Policy renewal = new com.insuretechx.policy.entity.Policy();
        renewal.setPolicyNumber(generatePolicyNumber());
        renewal.setCustomerId(source.getCustomerId());
        renewal.setProductId(source.getProductId());
        renewal.setProductVersion(source.getProductVersion());
        renewal.setSumInsured(source.getSumInsured());
        renewal.setTermMonths(source.getTermMonths());
        renewal.setQuoteNumber(source.getQuoteNumber());
        renewal.setAgentId(source.getAgentId());
        renewal.setUnderwriterId(source.getUnderwriterId());
        renewal.setRenewalOfId(source.getId());
        renewal.setNotes("Renewal of " + source.getPolicyNumber());
        renewal.setStatus(PolicyStatus.DRAFT);
        renewal.setApplicationDate(LocalDate.now());

        QuoteResponse quote = premiumEngine.calculate(new QuoteRequest(source.getProductId(), source.getCustomerId(),
                List.of(), source.getSumInsured(), source.getTermMonths(), null, null, null, null, true));
        renewal.setTotalPremium(quote.totalPremium());
        renewal.setQuoteNumber(quote.quoteNumber());
        com.insuretechx.policy.entity.Policy saved = repository.save(renewal);
        addHistory(saved.getId(), null, "DRAFT", "POLICY_RENEWED", "Renewal of " + source.getPolicyNumber());
        return toResponse(saved);
    }

    public void expire(Long id) {
        com.insuretechx.policy.entity.Policy policy = findEntity(id);
        if (policy.getStatus() != PolicyStatus.ACTIVE) return;
        policy.setStatus(PolicyStatus.EXPIRED);
        addHistory(id, "ACTIVE", "EXPIRED", "POLICY_EXPIRED", "Policy term ended");
        repository.save(policy);
        notifyCustomer(policy, NotificationType.POLICY_EXPIRY, "Policy expired",
                "Policy " + policy.getPolicyNumber() + " has expired.");
    }

    @Scheduled(fixedDelay = 3600000)
    public void expireAndRemind() {
        for (com.insuretechx.policy.entity.Policy policy
                : repository.findByStatusAndExpiryDateBefore(PolicyStatus.ACTIVE, LocalDate.now())) {
            try { expire(policy.getId()); } catch (Exception ignored) { }
        }
        for (com.insuretechx.policy.entity.Policy policy
                : repository.findByStatusAndExpiryDateBefore(PolicyStatus.ACTIVE, LocalDate.now().plusDays(30))) {
            boolean already = notificationRepository.findFor(null, policy.getCustomerId()).stream()
                    .anyMatch(n -> n.getType() == NotificationType.RENEWAL_REMINDER
                            && policy.getId().equals(n.getEntityId())
                            && n.getCreatedAt().isAfter(java.time.Instant.now().minusSeconds(86400 * 7)));
            if (!already) {
                notificationService.create(NotificationType.RENEWAL_REMINDER, "Renewal reminder",
                        "Policy " + policy.getPolicyNumber() + " expires on " + policy.getExpiryDate(),
                        null, policy.getCustomerId(), "POLICY", policy.getId());
            }
        }
    }

    @Audited(action = "POLICY_DOCUMENT_GENERATED", entityType = "Document")
    public DocumentResponse generateDocument(Long id) {
        com.insuretechx.policy.entity.Policy policy = findEntity(id);
        assertVisible(policy);
        InsuranceProduct product = productService.findEntity(policy.getProductId());
        String content = "INSURETECHX - POLICY SCHEDULE\n"
                + "Policy Number: " + policy.getPolicyNumber() + "\n"
                + "Status: " + policy.getStatus() + "\n"
                + "Customer ID: " + policy.getCustomerId() + "\n"
                + "Product: " + product.getName() + " (v" + policy.getProductVersion() + ")\n"
                + "Sum Insured: " + policy.getSumInsured() + "\n"
                + "Premium: " + policy.getTotalPremium() + "\n"
                + "Term: " + policy.getTermMonths() + " months\n"
                + "Effective: " + policy.getEffectiveDate() + "\n"
                + "Expiry: " + policy.getExpiryDate() + "\n"
                + "Generated: " + java.time.Instant.now() + "\n"
                + "This is a system-generated simulation document, not an insurance contract.\n";
        return documentService.storeGenerated("policy-" + policy.getPolicyNumber() + ".txt", content,
                "POLICY", policy.getId(), DocumentCategory.POLICY_DOCUMENT);
    }

    public void updateRisk(Long policyId, int score, com.insuretechx.common.enums.RiskCategory category) {
        com.insuretechx.policy.entity.Policy policy = findEntity(policyId);
        policy.setRiskScore(score);
        policy.setRiskCategory(category);
        repository.save(policy);
    }

    @Transactional(readOnly = true)
    public com.insuretechx.policy.entity.Policy findEntity(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Policy not found: " + id));
    }

    @Transactional(readOnly = true)
    public PolicyResponse get(Long id) {
        com.insuretechx.policy.entity.Policy policy = findEntity(id);
        assertVisible(policy);
        return toResponse(policy);
    }

    @Transactional(readOnly = true)
    public List<PolicyResponse> myPolicies() {
        return repository.findByCustomerId(currentCustomerId()).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<PolicyResponse> search(Long customerId, PolicyStatus status, Long productId, Pageable pageable) {
        Long effectiveCustomerId = SecurityUtils.isCustomer() ? currentCustomerId() : customerId;
        Page<com.insuretechx.policy.entity.Policy> page = repository.search(effectiveCustomerId, status, productId, pageable);
        return PageResponse.from(page, this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<PolicyHistoryResponse> history(Long id) {
        findEntity(id);
        return historyRepository.findByPolicyIdOrderByCreatedAtDesc(id).stream()
                .map(h -> new PolicyHistoryResponse(h.getFromStatus(), h.getToStatus(), h.getAction(),
                        h.getReason(), h.getActor(), h.getCreatedAt())).toList();
    }

    private void requireTransition(com.insuretechx.policy.entity.Policy policy, PolicyStatus from, PolicyStatus to) {
        if (policy.getStatus() != from) {
            throw ApiException.badRequest("Cannot move policy from " + policy.getStatus() + " to " + to);
        }
    }

    private void assertVisible(com.insuretechx.policy.entity.Policy policy) {
        if (SecurityUtils.isCustomer() && !currentCustomerId().equals(policy.getCustomerId())) {
            throw ApiException.forbidden("Policy does not belong to current customer");
        }
    }

    private Long resolveCustomerId(Long requested) {
        if (SecurityUtils.isCustomer()) {
            Long own = currentCustomerId();
            if (requested != null && !requested.equals(own)) {
                throw ApiException.forbidden("Customers can only create applications for their own profile");
            }
            return own;
        }
        if (requested == null) throw ApiException.badRequest("customerId is required");
        return requested;
    }

    private Long currentCustomerId() {
        String username = SecurityUtils.currentUsername();
        if (username == null) throw ApiException.forbidden("Authentication required");
        return userRepository.findByUsernameIgnoreCase(username)
                .map(com.insuretechx.identity.entity.User::getCustomerId)
                .filter(java.util.Objects::nonNull)
                .orElseThrow(() -> ApiException.notFound("No customer profile linked to this user"));
    }

    private String generatePolicyNumber() {
        return "POL-" + java.time.Year.now().getValue() + "-"
                + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }

    private void addHistory(Long policyId, String from, String to, String action, String reason) {
        com.insuretechx.policy.entity.PolicyHistory history = new com.insuretechx.policy.entity.PolicyHistory();
        history.setPolicyId(policyId);
        history.setFromStatus(from);
        history.setToStatus(to);
        history.setAction(action);
        history.setReason(reason);
        history.setActor(SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername());
        historyRepository.save(history);
    }

    private void notifyCustomer(com.insuretechx.policy.entity.Policy policy, NotificationType type,
                                String title, String message) {
        notificationService.create(type, title, message, null, policy.getCustomerId(), "POLICY", policy.getId());
    }

    private PolicyResponse toResponse(com.insuretechx.policy.entity.Policy p) {
        return new PolicyResponse(p.getId(), p.getPolicyNumber(), p.getCustomerId(), p.getProductId(),
                p.getProductVersion(), p.getStatus(), p.getApplicationDate(), p.getEffectiveDate(),
                p.getExpiryDate(), p.getTermMonths(), p.getSumInsured(), p.getTotalPremium(), p.getQuoteNumber(),
                p.getAgentId(), p.getUnderwriterId(), p.getCancellationReason(), p.getRenewalOfId(), p.getNotes(),
                p.getRiskCategory(), p.getRiskScore(), p.getCreatedAt());
    }
}
