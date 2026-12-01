package com.insuretechx.customer.dto;

import com.insuretechx.common.enums.CustomerStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class CustomerDtos {

    private CustomerDtos() { }

    public record CustomerRequest(
            @NotBlank String firstName,
            @NotBlank String lastName,
            @Email String email,
            String phone,
            LocalDate dateOfBirth,
            String gender,
            String nationalId,
            String taxId,
            String street,
            String city,
            String state,
            String postalCode,
            String country,
            String occupation,
            BigDecimal annualIncome,
            String notes
    ) { }

    public record CustomerResponse(
            Long id,
            String customerNumber,
            String firstName,
            String lastName,
            String email,
            String phone,
            LocalDate dateOfBirth,
            String gender,
            String nationalId,
            CustomerStatus status,
            String verificationStatus,
            String street,
            String city,
            String state,
            String postalCode,
            String country,
            String occupation,
            BigDecimal annualIncome,
            Long userId,
            Long assignedAgentId,
            String branchName,
            String notes,
            Instant createdAt
    ) { }

    public record VerificationRequest(
            @NotBlank
            @Pattern(regexp = "(?i)PENDING|VERIFIED|REJECTED",
                    message = "verificationStatus must be PENDING, VERIFIED or REJECTED")
            String verificationStatus,
            String notes
    ) { }

    public record AssignmentRequest(Long agentUserId, String branch) { }

    public record StatusRequest(@NotNull CustomerStatus status) { }
}
