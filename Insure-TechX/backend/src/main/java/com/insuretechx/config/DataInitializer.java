package com.insuretechx.config;

import com.insuretechx.audit.entity.AuditLog;
import com.insuretechx.audit.repository.AuditLogRepository;
import com.insuretechx.claims.entity.Claim;
import com.insuretechx.claims.repository.ClaimRepository;
import com.insuretechx.common.enums.ClaimStatus;
import com.insuretechx.common.enums.CustomerStatus;
import com.insuretechx.common.enums.NotificationType;
import com.insuretechx.common.enums.PolicyStatus;
import com.insuretechx.common.enums.ProductType;
import com.insuretechx.common.enums.RiskCategory;
import com.insuretechx.common.enums.Role;
import com.insuretechx.customer.entity.Customer;
import com.insuretechx.customer.repository.CustomerRepository;
import com.insuretechx.identity.entity.User;
import com.insuretechx.identity.repository.UserRepository;
import com.insuretechx.notification.entity.Notification;
import com.insuretechx.notification.repository.NotificationRepository;
import com.insuretechx.payment.entity.Payment;
import com.insuretechx.payment.repository.PaymentRepository;
import com.insuretechx.policy.entity.Policy;
import com.insuretechx.policy.repository.PolicyRepository;
import com.insuretechx.product.entity.Coverage;
import com.insuretechx.product.entity.InsuranceProduct;
import com.insuretechx.product.repository.ProductRepository;
import com.insuretechx.risk.entity.RiskRule;
import com.insuretechx.risk.repository.RiskRuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
public class DataInitializer {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);
    private static final String DEMO_PASSWORD = "Password123!";

    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final PolicyRepository policyRepository;
    private final ClaimRepository claimRepository;
    private final PaymentRepository paymentRepository;
    private final RiskRuleRepository riskRuleRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${insuretechx.seed.enabled:true}")
    private boolean seedEnabled;

    public DataInitializer(UserRepository userRepository, CustomerRepository customerRepository,
                           ProductRepository productRepository, PolicyRepository policyRepository,
                           ClaimRepository claimRepository, PaymentRepository paymentRepository,
                           RiskRuleRepository riskRuleRepository, NotificationRepository notificationRepository,
                           AuditLogRepository auditLogRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.policyRepository = policyRepository;
        this.claimRepository = claimRepository;
        this.paymentRepository = paymentRepository;
        this.riskRuleRepository = riskRuleRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void seed() {
        if (!seedEnabled) return;
        try {
            seedUsers();
            seedProducts();
            seedRiskRules();
            List<Customer> customers = seedCustomers();
            List<Policy> policies = seedPolicies(customers);
            seedClaims(policies);
            seedPayments(policies);
            seedNotifications(customers);
            seedAudit();
            log.info("InsureTechX demo data initialized. Demo password: {}", DEMO_PASSWORD);
        } catch (Exception ex) {
            log.warn("Seed data initialization skipped: {}", ex.getMessage());
        }
    }

    private void seedUsers() {
        if (userRepository.count() > 0) return;
        createUser("superadmin", "superadmin@insuretechx.local", "Super Administrator", Set.of(Role.SUPER_ADMIN));
        createUser("admin", "admin@insuretechx.local", "Company Administrator", Set.of(Role.COMPANY_ADMIN));
        createUser("manager", "manager@insuretechx.local", "Branch Manager", Set.of(Role.BRANCH_MANAGER));
        createUser("agent", "agent@insuretechx.local", "Insurance Agent", Set.of(Role.AGENT));
        createUser("underwriter", "underwriter@insuretechx.local", "Senior Underwriter", Set.of(Role.UNDERWRITER));
        createUser("claims", "claims@insuretechx.local", "Claims Officer", Set.of(Role.CLAIMS_OFFICER));
        createUser("finance", "finance@insuretechx.local", "Finance Officer", Set.of(Role.FINANCE_OFFICER));
        createUser("auditor", "auditor@insuretechx.local", "Compliance Auditor", Set.of(Role.AUDITOR));
        createUser("customer", "customer@insuretechx.local", "Demo Customer", Set.of(Role.CUSTOMER));
    }

    private void createUser(String username, String email, String fullName, Set<Role> roles) {
        if (userRepository.existsByUsernameIgnoreCase(username)) return;
        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(fullName);
        user.setPhone("+10005550100");
        user.setPasswordHash(passwordEncoder.encode(DEMO_PASSWORD));
        user.setRoles(new LinkedHashSet<>(roles));
        user.setBranchName("Head Office");
        userRepository.save(user);
    }

    private void seedProducts() {
        if (productRepository.count() > 0) return;
        createProduct("HLT-100", "Health Protect Plus", ProductType.HEALTH, "Individual and family medical coverage",
                new BigDecimal("420.00"), new BigDecimal("50000"), new BigDecimal("500000"),
                List.of(coverage("HL-BASIC", "Hospitalization Cover", "180000", "0.85", true, false),
                        coverage("HL-DENT", "Dental Cover", "20000", "1.20", false, true)));
        createProduct("LIF-100", "Life Secure Term", ProductType.LIFE, "Term life protection",
                new BigDecimal("310.00"), new BigDecimal("100000"), new BigDecimal("2000000"),
                List.of(coverage("LF-DEATH", "Death Benefit", "100000", "0.40", true, false),
                        coverage("LF-ACC", "Accidental Death", "50000", "0.60", false, true)));
        createProduct("VEH-100", "Vehicle Shield", ProductType.VEHICLE, "Motor vehicle damage and liability",
                new BigDecimal("520.00"), new BigDecimal("20000"), new BigDecimal("300000"),
                List.of(coverage("VH-COLL", "Collision Cover", "120000", "1.10", true, false),
                        coverage("VH-THEFT", "Theft Cover", "80000", "0.55", false, true)));
        createProduct("PRP-100", "Property Guard", ProductType.PROPERTY, "Residential and commercial property",
                new BigDecimal("640.00"), new BigDecimal("50000"), new BigDecimal("1500000"),
                List.of(coverage("PR-FIRE", "Fire and Perils", "400000", "0.35", true, false),
                        coverage("PR-FLOOD", "Flood Cover", "150000", "0.80", false, true)));
        createProduct("TRV-100", "Travel Companion", ProductType.TRAVEL, "Travel medical and trip interruption",
                new BigDecimal("180.00"), new BigDecimal("10000"), new BigDecimal("150000"),
                List.of(coverage("TR-MED", "Travel Medical", "50000", "1.50", true, false),
                        coverage("TR-BAG", "Baggage Cover", "5000", "2.00", false, true)));
        createProduct("BUS-100", "Business Continuity", ProductType.BUSINESS, "Commercial liability and interruption",
                new BigDecimal("1250.00"), new BigDecimal("100000"), new BigDecimal("5000000"),
                List.of(coverage("BS-LIAB", "General Liability", "1000000", "0.25", true, false),
                        coverage("BS-CYBR", "Cyber Incident", "200000", "0.95", false, true)));
    }

    private Coverage coverage(String code, String name, String sumInsured, String rate,
                              boolean mandatory, boolean addOn) {
        Coverage coverage = new Coverage();
        coverage.setCode(code);
        coverage.setName(name);
        coverage.setSumInsured(new BigDecimal(sumInsured));
        coverage.setRatePercent(new BigDecimal(rate));
        coverage.setMandatory(mandatory);
        coverage.setAddOn(addOn);
        coverage.setActive(true);
        return coverage;
    }

    private void createProduct(String code, String name, ProductType type, String description,
                               BigDecimal basePremium, BigDecimal min, BigDecimal max, List<Coverage> coverages) {
        InsuranceProduct product = new InsuranceProduct();
        product.setCode(code);
        product.setName(name);
        product.setType(type);
        product.setCategory(type.name().toLowerCase());
        product.setDescription(description + " (demonstration product configuration).");
        product.setBasePremium(basePremium);
        product.setSumInsuredMin(min);
        product.setSumInsuredMax(max);
        product.setDefaultTermMonths(12);
        product.setPremiumRules(ProductServiceRules.defaultRules());
        product.setEligibilityRules("Applicant must be at least 18 years old and provide valid identification.");
        product.setExclusions(new LinkedHashSet<>(List.of("Pre-existing conditions", "Intentional damage",
                "War and civil unrest")));
        product.setEffectiveFrom(LocalDate.now().minusMonths(6));
        product.setCreatedBy("system");
        product.getCoverages().addAll(coverages);
        productRepository.save(product);
    }

    static final class ProductServiceRules {
        static String defaultRules() {
            return "{\"pricingModel\":\"simulation-v1\",\"ageFactors\":[{\"min\":0,\"max\":18,\"factor\":0.90},"
                    + "{\"min\":19,\"max\":35,\"factor\":1.00},{\"min\":36,\"max\":55,\"factor\":1.15},"
                    + "{\"min\":56,\"max\":200,\"factor\":1.35}],\"sumInsuredLoadingPer100000\":0.50,"
                    + "\"defaultDiscountPercent\":0,\"defaultTaxPercent\":0,"
                    + "\"note\":\"Demonstration configuration only; not an insurer quotation.\"}";
        }
    }

    private void seedRiskRules() {
        if (riskRuleRepository.count() > 0) return;
        addRule("RR-01", "Multiple claims in 12 months", "CLAIM", "CLAIM_COUNT_12M", "3", 20,
                "Three or more claims reported within twelve months.");
        addRule("RR-02", "Potential duplicate claim", "CLAIM", "DUPLICATE_CLAIM_INDICATOR", "1", 25,
                "Similar claim category and incident date for the same customer.");
        addRule("RR-03", "High claim amount", "CLAIM", "CLAIM_AMOUNT_ABOVE", "100000", 20,
                "Claim amount above configured threshold.");
        addRule("RR-04", "High policy sum insured", "BOTH", "POLICY_AMOUNT_ABOVE", "1000000", 10,
                "Policy sum insured above configured threshold.");
        addRule("RR-05", "Young applicant", "POLICY", "CUSTOMER_AGE_BELOW", "21", 10,
                "Applicant younger than configured age.");
        addRule("RR-06", "Senior applicant", "POLICY", "CUSTOMER_AGE_ABOVE", "60", 10,
                "Applicant older than configured age.");
        addRule("RR-07", "Missing documents", "BOTH", "MISSING_DOCUMENTS", "1", 15,
                "One or more documents awaiting review.");
        addRule("RR-08", "Policy expiring soon", "BOTH", "POLICY_EXPIRING_SOON", "30", 5,
                "Policy expires within configured days.");
        addRule("RR-09", "Prior claim rejections", "CLAIM", "PRIOR_REJECTIONS", "1", 15,
                "Customer has a previously rejected claim.");
        addRule("RR-10", "Manual review flag", "BOTH", "MANUAL_REVIEW_FLAG", "1", 30,
                "Manual review requested by staff.");
    }

    private void addRule(String code, String name, String appliesTo, String condition, String threshold,
                         int points, String description) {
        RiskRule rule = new RiskRule();
        rule.setCode(code);
        rule.setName(name);
        rule.setAppliesTo(appliesTo);
        rule.setConditionType(condition);
        rule.setThreshold(new BigDecimal(threshold));
        rule.setPoints(points);
        rule.setEnabled(true);
        rule.setDescription(description);
        riskRuleRepository.save(rule);
    }

    private List<Customer> seedCustomers() {
        if (customerRepository.count() > 0) return customerRepository.findAll();
        String[][] data = {
                {"Aarav", "Sharma", "ACTIVE", "VERIFIED", "Mumbai"},
                {"Priya", "Verma", "ACTIVE", "VERIFIED", "Delhi"},
                {"Rohan", "Mehta", "ACTIVE", "VERIFIED", "Bengaluru"},
                {"Sneha", "Iyer", "ACTIVE", "PENDING", "Chennai"},
                {"Vikram", "Singh", "VERIFICATION_PENDING", "PENDING", "Hyderabad"},
                {"Ananya", "Rao", "ACTIVE", "VERIFIED", "Pune"},
                {"Kabir", "Khan", "PROSPECT", "PENDING", "Kolkata"},
                {"Meera", "Nair", "ACTIVE", "VERIFIED", "Jaipur"}
        };
        List<Customer> customers = new java.util.ArrayList<>();
        for (int i = 0; i < data.length; i++) {
            String[] row = data[i];
            Customer customer = new Customer();
            customer.setCustomerNumber("CUS-2026-" + String.format("%04d", i + 1));
            customer.setFirstName(row[0]);
            customer.setLastName(row[1]);
            customer.setEmail(row[0].toLowerCase() + "." + row[1].toLowerCase() + "@example.com");
            customer.setPhone("+91-98" + String.format("%08d", 10000000 + i));
            customer.setDateOfBirth(LocalDate.of(1980 + i, (i % 12) + 1, (i % 27) + 1));
            customer.setGender(i % 2 == 0 ? "MALE" : "FEMALE");
            customer.setNationalId("NAT-" + (100000 + i));
            customer.setStatus(CustomerStatus.valueOf(row[2]));
            customer.setVerificationStatus(row[3]);
            if ("VERIFIED".equals(row[3])) customer.setKycVerifiedAt(Instant.now().minusSeconds(86400L * 10));
            customer.setCity(row[4]);
            customer.setCountry("India");
            customer.setOccupation(i % 3 == 0 ? "Engineer" : i % 3 == 1 ? "Teacher" : "Consultant");
            customer.setAnnualIncome(new BigDecimal("800000").add(BigDecimal.valueOf(i * 75000)));
            customer.setBranchName("Head Office");
            customer.setNotes("Seeded demonstration customer");
            customers.add(customerRepository.save(customer));
        }
        userRepository.findByUsernameIgnoreCase("customer").ifPresent(user -> {
            user.setCustomerId(customers.get(0).getId());
            user.setEmail(customers.get(0).getEmail());
            userRepository.save(user);
        });
        return customers;
    }

    private List<Policy> seedPolicies(List<Customer> customers) {
        if (policyRepository.count() > 0) return policyRepository.findAll();
        List<InsuranceProduct> products = productRepository.findAll();
        PolicyStatus[] statuses = {PolicyStatus.ACTIVE, PolicyStatus.ACTIVE, PolicyStatus.ACTIVE,
                PolicyStatus.ACTIVE, PolicyStatus.ACTIVE, PolicyStatus.ACTIVE, PolicyStatus.SUBMITTED,
                PolicyStatus.SUBMITTED, PolicyStatus.UNDER_REVIEW, PolicyStatus.EXPIRED,
                PolicyStatus.CANCELLED, PolicyStatus.REJECTED};
        List<Policy> policies = new java.util.ArrayList<>();
        for (int i = 0; i < statuses.length; i++) {
            InsuranceProduct product = products.get(i % products.size());
            Policy policy = new Policy();
            policy.setPolicyNumber("POL-2026-" + String.format("%05d", i + 1));
            policy.setCustomerId(customers.get(i % customers.size()).getId());
            policy.setProductId(product.getId());
            policy.setProductVersion(product.getProductVersion());
            policy.setStatus(statuses[i]);
            policy.setApplicationDate(LocalDate.now().minusMonths(3).plusDays(i));
            policy.setTermMonths(12);
            policy.setSumInsured(product.getSumInsuredMin().multiply(BigDecimal.valueOf(2)));
            policy.setTotalPremium(product.getBasePremium().multiply(BigDecimal.valueOf(2 + (i % 3))));
            policy.setQuoteNumber("PRQ-SEED-" + (i + 1));
            policy.setNotes("Seeded demonstration policy");
            policy.setRiskCategory(i % 4 == 0 ? RiskCategory.MEDIUM : RiskCategory.LOW);
            policy.setRiskScore(i % 4 == 0 ? 25 : 10);
            if (statuses[i] == PolicyStatus.ACTIVE || statuses[i] == PolicyStatus.EXPIRED
                    || statuses[i] == PolicyStatus.CANCELLED) {
                policy.setEffectiveDate(LocalDate.now().minusMonths(2));
                policy.setExpiryDate(LocalDate.now().plusMonths(10));
            }
            if (statuses[i] == PolicyStatus.CANCELLED) policy.setCancellationReason("Customer requested cancellation");
            if (i == 0) policy.setRenewalOfId(null);
            policies.add(policyRepository.save(policy));
        }
        return policies;
    }

    private void seedClaims(List<Policy> policies) {
        if (claimRepository.count() > 0) return;
        ClaimStatus[] statuses = {ClaimStatus.SUBMITTED, ClaimStatus.REGISTERED, ClaimStatus.UNDER_INVESTIGATION,
                ClaimStatus.PENDING_DOCUMENTS, ClaimStatus.UNDER_REVIEW, ClaimStatus.APPROVED,
                ClaimStatus.SETTLED, ClaimStatus.CLOSED, ClaimStatus.REJECTED};
        String[] categories = {"Health", "Vehicle", "Property", "Travel", "Business", "Life", "Health", "Vehicle", "Property"};
        String[] descriptions = {
                "Hospitalization claim submitted with invoices", "Vehicle collision claim",
                "Fire damage assessment pending", "Trip cancellation documentation",
                "Business interruption loss review", "Life benefit documentation",
                "Medical claim approved for settlement", "Vehicle repair settlement completed",
                "Property claim rejected due to exclusions"
        };
        for (int i = 0; i < statuses.length; i++) {
            Policy policy = policies.get(i % policies.size());
            Claim claim = new Claim();
            claim.setClaimNumber("CLM-2026-" + String.format("%05d", i + 1));
            claim.setPolicyId(policy.getId());
            claim.setCustomerId(policy.getCustomerId());
            claim.setClaimCategory(categories[i]);
            claim.setIncidentDate(LocalDate.now().minusDays(30 - i * 2));
            claim.setDescription(descriptions[i]);
            claim.setIncidentLocation("Registered branch office");
            claim.setAmountClaimed(new BigDecimal("25000").add(BigDecimal.valueOf(i * 7500)));
            claim.setStatus(statuses[i]);
            claim.setRiskCategory(i % 3 == 0 ? RiskCategory.MEDIUM : RiskCategory.LOW);
            claim.setRiskScore(i % 3 == 0 ? 25 : 10);
            if (statuses[i] == ClaimStatus.APPROVED || statuses[i] == ClaimStatus.SETTLED
                    || statuses[i] == ClaimStatus.CLOSED) {
                claim.setAmountApproved(claim.getAmountClaimed().multiply(new BigDecimal("0.90")));
            }
            if (statuses[i] == ClaimStatus.SETTLED || statuses[i] == ClaimStatus.CLOSED) {
                claim.setSettlementAmount(claim.getAmountApproved());
                claim.setClosedAt(Instant.now().minusSeconds(86400L * (i + 1)));
            }
            if (statuses[i] == ClaimStatus.REJECTED) {
                claim.setRejectionReason("Loss falls under configured policy exclusion");
            }
            claimRepository.save(claim);
        }
    }

    private void seedPayments(List<Policy> policies) {
        if (paymentRepository.count() > 0) return;
        for (int i = 0; i < policies.size(); i++) {
            Policy policy = policies.get(i);
            if (policy.getStatus() != PolicyStatus.ACTIVE && policy.getStatus() != PolicyStatus.EXPIRED) continue;
            Payment payment = new Payment();
            payment.setPaymentReference("PAY-SEED-" + String.format("%05d", i + 1));
            payment.setPaymentType("PREMIUM");
            payment.setPolicyId(policy.getId());
            payment.setCustomerId(policy.getCustomerId());
            payment.setAmount(policy.getTotalPremium());
            payment.setMethod("SANDBOX");
            payment.setStatus(com.insuretechx.common.enums.PaymentStatus.COMPLETED);
            payment.setProvider("SANDBOX");
            payment.setProviderReference("SBX-SEED-" + (i + 1));
            payment.setPaidAt(Instant.now().minusSeconds(86400L * (i + 2)));
            payment.setRemarks("Seeded sandbox simulation. No real payment performed.");
            paymentRepository.save(payment);
        }
    }

    private void seedNotifications(List<Customer> customers) {
        if (notificationRepository.count() > 0) return;
        String[] titles = {"Policy approved", "Claim status update", "Renewal reminder", "Payment received"};
        NotificationType[] types = {NotificationType.POLICY_APPROVED, NotificationType.CLAIM_STATUS_UPDATE,
                NotificationType.RENEWAL_REMINDER, NotificationType.PAYMENT_RECEIVED};
        for (int i = 0; i < customers.size(); i++) {
            Notification notification = new Notification();
            notification.setType(types[i % types.length]);
            notification.setTitle(titles[i % titles.length]);
            notification.setMessage("Seeded notification for demonstration purposes.");
            notification.setCustomerId(customers.get(i).getId());
            notification.setStatus(i % 2 == 0 ? "PENDING" : "READ");
            notification.setChannel("IN_APP");
            notification.setEntityType("SYSTEM");
            notification.setEntityId((long) (i + 1));
            if (i % 2 != 0) notification.setReadAt(Instant.now());
            notificationRepository.save(notification);
        }
    }

    private void seedAudit() {
        if (auditLogRepository.count() > 0) return;
        String[] actions = {"SYSTEM_STARTED", "SEED_DATA_LOADED", "USER_CREATED", "POLICY_CREATED"};
        for (String action : actions) {
            AuditLog logEntry = new AuditLog();
            logEntry.setActor("system");
            logEntry.setAction(action);
            logEntry.setEntityType("SYSTEM");
            logEntry.setDetails("Seeded audit event");
            logEntry.setOccurredAt(Instant.now().minusSeconds(3600));
            auditLogRepository.save(logEntry);
        }
    }
}
