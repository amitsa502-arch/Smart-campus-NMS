package edu.campus.nms.service;

import edu.campus.nms.domain.AdminUser;
import edu.campus.nms.dto.LoginRequest;
import edu.campus.nms.dto.LoginResponse;
import edu.campus.nms.dto.RegisterUserRequest;
import edu.campus.nms.dto.UserSummaryResponse;
import edu.campus.nms.exception.DuplicateResourceException;
import edu.campus.nms.exception.ResourceNotFoundException;
import edu.campus.nms.repository.AdminUserRepository;
import edu.campus.nms.security.JwtService;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;
    private final long jwtExpirationMs;

    public AuthService(
            AdminUserRepository adminUserRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            AuditLogService auditLogService,
            @Value("${nms.security.jwt-expiration-ms}") long jwtExpirationMs
    ) {
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
        this.jwtExpirationMs = jwtExpirationMs;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username().trim(), request.password())
        );

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        AdminUser user = adminUserRepository.findByUsername(userDetails.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        user.setLastLoginAt(Instant.now());
        adminUserRepository.save(user);

        String token = jwtService.generateToken(userDetails, user.getRole().name());
        auditLogService.recordAs(user.getUsername(), "USER_LOGIN", "admin_users", String.valueOf(user.getId()), "SUCCESS", "Authenticated via JWT");

        return new LoginResponse(token, "Bearer", jwtExpirationMs, toSummary(user));
    }

    @Transactional
    public UserSummaryResponse registerUser(RegisterUserRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();

        if (adminUserRepository.existsByUsername(username)) {
            throw new DuplicateResourceException("Username already exists: " + username);
        }
        if (adminUserRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email already registered: " + email);
        }

        AdminUser user = new AdminUser();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setEnabled(true);

        AdminUser saved = adminUserRepository.save(user);
        auditLogService.record("USER_CREATE", "admin_users", String.valueOf(saved.getId()), "SUCCESS", "Created user " + saved.getUsername() + " with role " + saved.getRole());
        return toSummary(saved);
    }

    @Transactional(readOnly = true)
    public UserSummaryResponse getCurrentUser(String username) {
        AdminUser user = adminUserRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + username));
        return toSummary(user);
    }

    @Transactional(readOnly = true)
    public List<UserSummaryResponse> listUsers() {
        return adminUserRepository.findAll().stream()
                .map(this::toSummary)
                .toList();
    }

    private UserSummaryResponse toSummary(AdminUser user) {
        return new UserSummaryResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.isEnabled(),
                user.getLastLoginAt()
        );
    }
}
