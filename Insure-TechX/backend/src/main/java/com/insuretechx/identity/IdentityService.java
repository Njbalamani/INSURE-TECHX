package com.insuretechx.identity;

import com.insuretechx.audit.Audited;
import com.insuretechx.common.ApiException;
import com.insuretechx.common.PageResponse;
import com.insuretechx.common.enums.Role;
import com.insuretechx.customer.CustomerService;
import com.insuretechx.customer.dto.CustomerDtos.CustomerRequest;
import com.insuretechx.customer.dto.CustomerDtos.CustomerResponse;
import com.insuretechx.identity.dto.AuthDtos.AuthResponse;
import com.insuretechx.identity.dto.AuthDtos.CustomerRegistration;
import com.insuretechx.identity.dto.AuthDtos.LoginRequest;
import com.insuretechx.identity.dto.AuthDtos.RegisterRequest;
import com.insuretechx.identity.dto.AuthDtos.UserDto;
import com.insuretechx.identity.entity.User;
import com.insuretechx.identity.repository.UserRepository;
import com.insuretechx.security.CustomUserDetailsService;
import com.insuretechx.security.JwtService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

@Service
@Transactional
public class IdentityService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final CustomUserDetailsService userDetailsService;
    private final JwtService jwtService;
    private final CustomerService customerService;

    public IdentityService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                           AuthenticationManager authenticationManager, CustomUserDetailsService userDetailsService,
                           JwtService jwtService, CustomerService customerService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.userDetailsService = userDetailsService;
        this.jwtService = jwtService;
        this.customerService = customerService;
    }

    @Audited(action = "LOGIN", entityType = "User")
    public AuthResponse login(LoginRequest request) {
        String username = request.username() == null ? "" : request.username();
        User user = userRepository.findByUsernameIgnoreCase(username)
                .or(() -> userRepository.findByEmailIgnoreCase(username))
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));
        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(user.getUsername(), request.password()));
        UserDetails details = userDetailsService.loadUserByUsername(user.getUsername());
        String token = jwtService.generateToken(details, user.getId(), user.getCustomerId());
        return new AuthResponse(token, "Bearer", user.getUsername(), user.getFullName(),
                user.getRoles(), user.getId(), user.getCustomerId(), jwtService.getTtlSeconds());
    }

    @Audited(action = "USER_CREATED", entityType = "User")
    public UserDto register(RegisterRequest request) {
        Set<Role> roles = request.roles() == null || request.roles().isEmpty()
                ? Set.of(Role.CUSTOMER) : request.roles();
        if (roles.contains(Role.SUPER_ADMIN)) {
            throw ApiException.forbidden("SUPER_ADMIN cannot be self-registered");
        }
        validateUnique(request.username(), request.email());
        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName());
        user.setPhone(request.phone());
        user.setRoles(new LinkedHashSet<>(roles));
        return toDto(userRepository.save(user));
    }

    @Audited(action = "CUSTOMER_REGISTERED", entityType = "User")
    public AuthResponse registerCustomer(CustomerRegistration request) {
        validateUnique(request.username(), request.email());
        if (request.dateOfBirth() != null && LocalDate.parse(request.dateOfBirth()).isAfter(LocalDate.now())) {
            throw ApiException.badRequest("Date of birth cannot be in the future");
        }
        String[] names = (request.fullName() == null ? request.username() : request.fullName()).trim().split("\\s+", 2);
        CustomerResponse customer = customerService.create(new CustomerRequest(
                names[0], names.length > 1 ? names[1] : "", request.email(), request.phone(),
                request.dateOfBirth() == null ? null : LocalDate.parse(request.dateOfBirth()),
                null, request.nationalId(),                 null, null, request.city(), null, null, request.country(),
                null, null, "Self-registered through customer portal"));
        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName());
        user.setPhone(request.phone());
        user.setCustomerId(customer.id());
        user.setRoles(new LinkedHashSet<>(Set.of(Role.CUSTOMER)));
        User saved = userRepository.save(user);
        UserDetails details = userDetailsService.loadUserByUsername(saved.getUsername());
        String token = jwtService.generateToken(details, saved.getId(), saved.getCustomerId());
        return new AuthResponse(token, "Bearer", saved.getUsername(), saved.getFullName(),
                saved.getRoles(), saved.getId(), saved.getCustomerId(), jwtService.getTtlSeconds());
    }

    @Transactional(readOnly = true)
    public PageResponse<UserDto> search(String q, Pageable pageable) {
        Page<User> page = (q == null || q.isBlank())
                ? userRepository.findAll(pageable) : userRepository.search(q, pageable);
        return PageResponse.from(page, this::toDto);
    }

    @Transactional(readOnly = true)
    public UserDto get(Long id) {
        return toDto(userRepository.findById(id).orElseThrow(() -> ApiException.notFound("User not found")));
    }

    @Audited(action = "USER_UPDATED", entityType = "User")
    public UserDto updateRoles(Long id, Set<Role> roles) {
        User user = userRepository.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
        user.setRoles(new LinkedHashSet<>(roles));
        return toDto(userRepository.save(user));
    }

    @Audited(action = "USER_STATUS_CHANGED", entityType = "User")
    public UserDto setEnabled(Long id, boolean enabled) {
        User user = userRepository.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
        user.setEnabled(enabled);
        return toDto(userRepository.save(user));
    }

    public void changePassword(String username, String currentPassword, String newPassword) {
        User user = userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    private void validateUnique(String username, String email) {
        if (userRepository.existsByUsernameIgnoreCase(username)) throw ApiException.conflict("Username already exists");
        if (email != null && userRepository.existsByEmailIgnoreCase(email)) throw ApiException.conflict("Email already exists");
    }

    private UserDto toDto(User user) {
        return new UserDto(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(), user.getPhone(),
                user.getBranchName(), user.getCustomerId(), user.isEnabled(), user.getRoles());
    }
}
