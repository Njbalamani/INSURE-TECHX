package com.insuretechx.identity;

import com.insuretechx.common.ApiResponse;
import com.insuretechx.common.PageResponse;
import com.insuretechx.common.enums.Role;
import com.insuretechx.identity.dto.AuthDtos.AuthResponse;
import com.insuretechx.identity.dto.AuthDtos.CustomerRegistration;
import com.insuretechx.identity.dto.AuthDtos.EnabledRequest;
import com.insuretechx.identity.dto.AuthDtos.LoginRequest;
import com.insuretechx.identity.dto.AuthDtos.PasswordChangeRequest;
import com.insuretechx.identity.dto.AuthDtos.RegisterRequest;
import com.insuretechx.identity.dto.AuthDtos.RolesRequest;
import com.insuretechx.identity.dto.AuthDtos.UserDto;
import com.insuretechx.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin
public class IdentityController {

    private final IdentityService service;

    public IdentityController(IdentityService service) { this.service = service; }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok("Login successful", service.login(request));
    }

    @PostMapping("/register/customer")
    public ApiResponse<AuthResponse> registerCustomer(@Valid @RequestBody CustomerRegistration request) {
        return ApiResponse.ok("Registration successful", service.registerCustomer(request));
    }

    @PostMapping("/register")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN')")
    public ApiResponse<UserDto> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok("User created", service.register(request));
    }

    @GetMapping("/users")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AUDITOR')")
    public ApiResponse<PageResponse<UserDto>> users(
            @RequestParam(required = false) String q,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.ok(service.search(q, pageable));
    }

    @GetMapping("/users/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN','BRANCH_MANAGER','AUDITOR')")
    public ApiResponse<UserDto> user(@PathVariable Long id) { return ApiResponse.ok(service.get(id)); }

    @PatchMapping("/users/{id}/roles")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<UserDto> roles(@PathVariable Long id, @Valid @RequestBody RolesRequest request) {
        return ApiResponse.ok("Roles updated", service.updateRoles(id, request.roles()));
    }

    @PatchMapping("/users/{id}/enabled")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','COMPANY_ADMIN')")
    public ApiResponse<UserDto> enabled(@PathVariable Long id, @Valid @RequestBody EnabledRequest request) {
        return ApiResponse.ok("Status updated", service.setEnabled(id, request.enabled()));
    }

    @PostMapping("/change-password")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        service.changePassword(SecurityUtils.currentUsername(), request.currentPassword(), request.newPassword());
        return ApiResponse.ok("Password changed", null);
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> me() {
        return ApiResponse.ok(Map.of(
                "username", SecurityUtils.currentUsername() == null ? "" : SecurityUtils.currentUsername(),
                "roles", SecurityUtils.currentRoles()));
    }
}
