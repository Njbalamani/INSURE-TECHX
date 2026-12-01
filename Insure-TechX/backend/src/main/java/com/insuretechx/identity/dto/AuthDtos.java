package com.insuretechx.identity.dto;

import com.insuretechx.common.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

public final class AuthDtos {

    private AuthDtos() { }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) { }

    public record RegisterRequest(
            @NotBlank String username,
            @Email @NotBlank String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank String fullName,
            String phone,
            Set<Role> roles
    ) { }

    public record AuthResponse(
            String accessToken,
            String tokenType,
            String username,
            String fullName,
            Set<Role> roles,
            Long userId,
            Long customerId,
            long expiresInSeconds
    ) { }

    public record UserDto(
            Long id,
            String username,
            String email,
            String fullName,
            String phone,
            String branchName,
            Long customerId,
            boolean enabled,
            Set<Role> roles
    ) { }

    public record PasswordChangeRequest(@NotBlank String currentPassword,
                                         @NotBlank @Size(min = 8, max = 128) String newPassword) { }

    public record RolesRequest(@NotEmpty Set<Role> roles) { }

    public record EnabledRequest(@NotNull Boolean enabled) { }

    public record CustomerRegistration(
            @NotBlank String username,
            @Email @NotBlank String email,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotBlank String fullName,
            String phone,
            String nationalId,
            String dateOfBirth,
            String city,
            String country
    ) { }
}
