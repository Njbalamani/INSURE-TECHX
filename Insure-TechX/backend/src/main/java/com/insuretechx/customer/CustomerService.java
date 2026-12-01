package com.insuretechx.customer;

import com.insuretechx.audit.Audited;
import com.insuretechx.common.ApiException;
import com.insuretechx.common.PageResponse;
import com.insuretechx.common.enums.CustomerStatus;
import com.insuretechx.common.enums.Role;
import com.insuretechx.customer.dto.CustomerDtos.CustomerRequest;
import com.insuretechx.customer.dto.CustomerDtos.CustomerResponse;
import com.insuretechx.customer.entity.Customer;
import com.insuretechx.customer.repository.CustomerRepository;
import com.insuretechx.security.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class CustomerService {

    private final CustomerRepository repository;
    private final com.insuretechx.identity.repository.UserRepository userRepository;

    public CustomerService(CustomerRepository repository,
                           com.insuretechx.identity.repository.UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    @Audited(action = "CUSTOMER_CREATED", entityType = "Customer")
    public CustomerResponse create(CustomerRequest request) {
        if (request.email() != null && repository.existsByEmailIgnoreCase(request.email())) {
            throw ApiException.conflict("A customer with this email already exists");
        }
        if (request.nationalId() != null && repository.existsByNationalId(request.nationalId())) {
            throw ApiException.conflict("A customer with this national ID already exists");
        }
        Customer customer = new Customer();
        apply(request, customer);
        customer.setCustomerNumber(generateCustomerNumber());
        customer.setStatus(CustomerStatus.PROSPECT);
        customer.setVerificationStatus("PENDING");
        return toResponse(repository.save(customer));
    }

    @Audited(action = "CUSTOMER_UPDATED", entityType = "Customer")
    public CustomerResponse update(Long id, CustomerRequest request) {
        Customer customer = findEntity(id);
        apply(request, customer);
        return toResponse(repository.save(customer));
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(Long id) { return toResponse(findEntity(id)); }

    @Transactional(readOnly = true)
    public CustomerResponse getByNumber(String number) {
        return toResponse(repository.findByCustomerNumber(number)
                .orElseThrow(() -> ApiException.notFound("Customer not found: " + number)));
    }

    @Transactional(readOnly = true)
    public Customer findEntity(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Customer not found: " + id));
    }

    public Customer findForCurrentUser() {
        String username = SecurityUtils.currentUsername();
        if (username == null) throw ApiException.forbidden("Authentication required");
        if (!SecurityUtils.hasRole(Role.CUSTOMER)) throw ApiException.forbidden("Customer portal access required");
        return userRepository.findByUsernameIgnoreCase(username)
                .map(com.insuretechx.identity.entity.User::getCustomerId)
                .filter(java.util.Objects::nonNull)
                .flatMap(repository::findById)
                .or(() -> repository.findByEmailIgnoreCase(username))
                .orElseThrow(() -> ApiException.notFound("No customer profile linked to this account"));
    }

    @Transactional(readOnly = true)
    public CustomerResponse me() { return toResponse(findForCurrentUser()); }

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> search(String q, CustomerStatus status, String city, Pageable pageable) {
        Page<Customer> page = repository.search(q, status, city, pageable);
        return PageResponse.from(page, this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> pendingVerification() {
        return repository.findPendingVerification().stream().map(this::toResponse).toList();
    }

    @Audited(action = "CUSTOMER_VERIFIED", entityType = "Customer")
    public CustomerResponse verify(Long id, String verificationStatus, String notes) {
        Customer customer = findEntity(id);
        String status = verificationStatus == null ? "VERIFIED" : verificationStatus.trim().toUpperCase();
        if (!java.util.Set.of("PENDING", "VERIFIED", "REJECTED").contains(status)) {
            throw ApiException.badRequest("verificationStatus must be PENDING, VERIFIED or REJECTED");
        }
        customer.setVerificationStatus(status);
        if ("VERIFIED".equals(customer.getVerificationStatus())) {
            customer.setKycVerifiedAt(Instant.now());
            if (customer.getStatus() == CustomerStatus.PROSPECT) customer.setStatus(CustomerStatus.ACTIVE);
        }
        if (notes != null) customer.setNotes(notes);
        return toResponse(repository.save(customer));
    }

    @Audited(action = "CUSTOMER_STATUS_CHANGED", entityType = "Customer")
    public CustomerResponse changeStatus(Long id, CustomerStatus status) {
        Customer customer = findEntity(id);
        customer.setStatus(status);
        return toResponse(repository.save(customer));
    }

    @Audited(action = "CUSTOMER_ASSIGNED", entityType = "Customer")
    public CustomerResponse assignAgent(Long id, Long agentUserId, String branch) {
        Customer customer = findEntity(id);
        if (agentUserId != null) {
            var agent = userRepository.findById(agentUserId)
                    .orElseThrow(() -> ApiException.notFound("Agent not found: " + agentUserId));
            if (!agent.getRoles().contains(Role.AGENT)) {
                throw ApiException.badRequest("Selected user is not an agent");
            }
        }
        customer.setAssignedAgentId(agentUserId);
        customer.setBranchName(branch);
        return toResponse(repository.save(customer));
    }

    private void apply(CustomerRequest request, Customer customer) {
        customer.setFirstName(request.firstName());
        customer.setLastName(request.lastName());
        customer.setEmail(request.email());
        customer.setPhone(request.phone());
        customer.setDateOfBirth(request.dateOfBirth());
        customer.setGender(request.gender());
        customer.setNationalId(request.nationalId());
        customer.setTaxId(request.taxId());
        customer.setStreet(request.street());
        customer.setCity(request.city());
        customer.setState(request.state());
        customer.setPostalCode(request.postalCode());
        customer.setCountry(request.country());
        customer.setOccupation(request.occupation());
        customer.setAnnualIncome(request.annualIncome() == null ? java.math.BigDecimal.ZERO : request.annualIncome());
        if (request.notes() != null) customer.setNotes(request.notes());
    }

    private String generateCustomerNumber() {
        return "CUS-" + java.time.Year.now().getValue() + "-" +
                UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
    }

    private CustomerResponse toResponse(Customer c) {
        return new CustomerResponse(c.getId(), c.getCustomerNumber(), c.getFirstName(), c.getLastName(),
                c.getEmail(), c.getPhone(), c.getDateOfBirth(), c.getGender(), c.getNationalId(),
                c.getStatus(), c.getVerificationStatus(), c.getStreet(), c.getCity(), c.getState(),
                c.getPostalCode(), c.getCountry(), c.getOccupation(), c.getAnnualIncome(), c.getUserId(),
                c.getAssignedAgentId(), c.getBranchName(), c.getNotes(), c.getCreatedAt());
    }
}
