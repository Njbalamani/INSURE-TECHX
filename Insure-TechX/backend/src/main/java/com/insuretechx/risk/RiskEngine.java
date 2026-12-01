package com.insuretechx.risk;

import com.insuretechx.audit.Audited;
import com.insuretechx.common.ApiException;
import com.insuretechx.common.enums.RiskCategory;
import com.insuretechx.risk.dto.RiskDtos.RiskAssessmentResponse;
import com.insuretechx.risk.dto.RiskDtos.RiskContext;
import com.insuretechx.risk.dto.RiskDtos.RiskRuleRequest;
import com.insuretechx.risk.dto.RiskDtos.RiskRuleResponse;
import com.insuretechx.risk.entity.RiskAssessment;
import com.insuretechx.risk.entity.RiskRule;
import com.insuretechx.risk.repository.RiskAssessmentRepository;
import com.insuretechx.risk.repository.RiskRuleRepository;
import com.insuretechx.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class RiskEngine {

    private static final String MODEL_VERSION = "rule-engine-v1";

    private final RiskRuleRepository ruleRepository;
    private final RiskAssessmentRepository assessmentRepository;

    public RiskEngine(RiskRuleRepository ruleRepository, RiskAssessmentRepository assessmentRepository) {
        this.ruleRepository = ruleRepository;
        this.assessmentRepository = assessmentRepository;
    }

    @Audited(action = "RISK_ASSESSED", entityType = "RiskAssessment")
    public RiskAssessmentResponse evaluate(RiskContext context) {
        if (context.entityType() == null || context.entityType().isBlank() || context.entityId() == null) {
            throw ApiException.badRequest("entityType and entityId are required for risk assessment");
        }
        List<RiskRule> rules = ruleRepository.findByEnabledTrue();
        List<String> factors = new ArrayList<>();
        int score = 0;
        for (RiskRule rule : rules) {
            String applies = rule.getAppliesTo() == null ? "BOTH" : rule.getAppliesTo().toUpperCase();
            if (!"BOTH".equals(applies) && !applies.equalsIgnoreCase(context.entityType())) continue;
            if (matches(rule, context)) {
                score += rule.getPoints();
                factors.add(rule.getCode() + " [" + rule.getName() + "] triggered: +" + rule.getPoints()
                        + " points (threshold " + rule.getThreshold() + ")");
            }
        }
        score = Math.max(0, Math.min(100, score));
        RiskCategory category = categorize(score);

        RiskAssessment assessment = new RiskAssessment();
        assessment.setEntityType(context.entityType());
        assessment.setEntityId(context.entityId());
        assessment.setScore(score);
        assessment.setCategory(category);
        assessment.setFactors(String.join("\n", factors.isEmpty()
                ? List.of("No enabled rule matched the supplied context") : factors));
        assessment.setExplanation("Score = sum of points from enabled rules that matched. " +
                "Banding: 0-24 LOW, 25-49 MEDIUM, 50-74 HIGH, 75-100 CRITICAL. " +
                "Rules evaluated: " + rules.size() + "; triggered: " + factors.size() + ". " +
                "The score is advisory and never automatically rejects a claim.");
        assessment.setRecommendation(recommendation(category));
        assessment.setAssessedBy(SecurityUtils.currentUsername() == null ? "system" : SecurityUtils.currentUsername());
        assessment.setModelVersion(MODEL_VERSION);
        return toResponse(assessmentRepository.save(assessment));
    }

    private boolean matches(RiskRule rule, RiskContext ctx) {
        BigDecimal threshold = rule.getThreshold() == null ? BigDecimal.ZERO : rule.getThreshold();
        return switch (rule.getConditionType() == null ? "" : rule.getConditionType().toUpperCase()) {
            case "CLAIM_COUNT_12M" -> ctx.claimCount12m() >= threshold.intValue();
            case "DUPLICATE_CLAIM_INDICATOR" -> ctx.duplicateClaimIndicator();
            case "CLAIM_AMOUNT_ABOVE" -> ctx.claimAmount() != null && ctx.claimAmount().compareTo(threshold) >= 0;
            case "POLICY_AMOUNT_ABOVE" -> ctx.policySumInsured() != null && ctx.policySumInsured().compareTo(threshold) >= 0;
            case "CUSTOMER_AGE_BELOW" -> ctx.customerAge() > 0 && ctx.customerAge() < threshold.intValue();
            case "CUSTOMER_AGE_ABOVE" -> ctx.customerAge() > threshold.intValue();
            case "MISSING_DOCUMENTS" -> ctx.missingDocuments() >= threshold.intValue();
            case "POLICY_EXPIRING_SOON" -> ctx.daysToExpiry() >= 0 && ctx.daysToExpiry() <= threshold.intValue();
            case "PRIOR_REJECTIONS" -> ctx.priorRejections() >= threshold.intValue();
            case "MANUAL_REVIEW_FLAG" -> ctx.manualReviewFlag();
            default -> false;
        };
    }

    private RiskCategory categorize(int score) {
        if (score >= 75) return RiskCategory.CRITICAL;
        if (score >= 50) return RiskCategory.HIGH;
        if (score >= 25) return RiskCategory.MEDIUM;
        return RiskCategory.LOW;
    }

    private String recommendation(RiskCategory category) {
        return switch (category) {
            case LOW -> "Standard processing. No additional review required.";
            case MEDIUM -> "Supervisor review recommended before final decision.";
            case HIGH -> "Manual investigation recommended before any approval or rejection.";
            case CRITICAL -> "Escalate to risk committee; mandatory manual investigation.";
        };
    }

    @Transactional(readOnly = true)
    public List<RiskAssessmentResponse> history(String entityType, Long entityId) {
        return assessmentRepository.findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType, entityId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<RiskRuleResponse> rules() {
        return ruleRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Audited(action = "RISK_RULE_SAVED", entityType = "RiskRule")
    public RiskRuleResponse saveRule(RiskRuleRequest request) {
        RiskRule rule;
        if (request.code() == null) throw ApiException.badRequest("Rule code is required");
        rule = ruleRepository.findAll().stream()
                .filter(r -> r.getCode().equalsIgnoreCase(request.code()))
                .findFirst().orElse(new RiskRule());
        rule.setCode(request.code());
        rule.setName(request.name());
        rule.setAppliesTo(request.appliesTo() == null ? "BOTH" : request.appliesTo());
        rule.setConditionType(request.conditionType());
        rule.setThreshold(request.threshold() == null ? BigDecimal.ZERO : request.threshold());
        rule.setPoints(request.points());
        rule.setEnabled(request.enabled());
        rule.setDescription(request.description());
        return toResponse(ruleRepository.save(rule));
    }

    private RiskRuleResponse toResponse(RiskRule r) {
        return new RiskRuleResponse(r.getId(), r.getCode(), r.getName(), r.getAppliesTo(), r.getConditionType(),
                r.getThreshold(), r.getPoints(), r.isEnabled(), r.getDescription());
    }

    private RiskAssessmentResponse toResponse(RiskAssessment a) {
        return new RiskAssessmentResponse(a.getId(), a.getEntityType(), a.getEntityId(), a.getScore(),
                a.getCategory(), a.getFactors(), a.getExplanation(), a.getRecommendation(),
                a.getAssessedBy(), a.getCreatedAt());
    }
}
