package com.insuretechx.risk;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.risk.dto.RiskDtos.RiskAssessmentResponse;
import com.insuretechx.risk.dto.RiskDtos.RiskContext;
import com.insuretechx.risk.dto.RiskDtos.RiskRuleRequest;
import com.insuretechx.risk.dto.RiskDtos.RiskRuleResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/risk")
@CrossOrigin
public class RiskController {

    private final RiskEngine engine;

    public RiskController(RiskEngine engine) { this.engine = engine; }

    @GetMapping("/rules")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER','CLAIMS_OFFICER','AUDITOR')")
    public ApiResponse<List<RiskRuleResponse>> rules() { return ApiResponse.ok(engine.rules()); }

    @PostMapping("/rules")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN')")
    public ApiResponse<RiskRuleResponse> saveRule(@Valid @RequestBody RiskRuleRequest request) {
        return ApiResponse.ok("Rule saved", engine.saveRule(request));
    }

    @PostMapping("/assess")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','UNDERWRITER','CLAIMS_OFFICER')")
    public ApiResponse<RiskAssessmentResponse> assess(@Valid @RequestBody RiskContext context) {
        return ApiResponse.ok("Assessment complete", engine.evaluate(context));
    }

    @GetMapping("/assessments/{entityType}/{entityId}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','UNDERWRITER','CLAIMS_OFFICER','AUDITOR')")
    public ApiResponse<List<RiskAssessmentResponse>> history(@PathVariable String entityType, @PathVariable Long entityId) {
        return ApiResponse.ok(engine.history(entityType, entityId));
    }
}
