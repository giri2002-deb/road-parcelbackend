package com.rodie.parcel.service.authservices;

import com.rodie.parcel.dto.*;
import com.rodie.parcel.entity.Role;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.entity.UserRole;
import com.rodie.parcel.repo.RoleRepository;
import com.rodie.parcel.repo.UserRepository;
import com.rodie.parcel.util.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final otpsevice otpService;
    private final GoogleTokenVerifier googleTokenVerifier;

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        if (!ValidationUtils.isValidEmail(request.getEmail())) {
            throw new IllegalArgumentException("Invalid email format");
        }
        if (!ValidationUtils.isValidMobile(request.getPhone())) {
            throw new IllegalArgumentException("Invalid mobile number format");
        }

        Long requestedRoleId = validateUserRoleIdIfPresent(request.getRoleId(), null);

        userRepository.findByEmail(request.getEmail()).ifPresent(u -> {
            throw new IllegalArgumentException("Email is already registered");
        });
        userRepository.findByMobile(request.getPhone()).ifPresent(u -> {
            throw new IllegalArgumentException("Phone number is already registered");
        });

        User user = User.builder()
                .email(request.getEmail().trim())
                .username(request.getEmail().trim())
                .password(passwordEncoder.encode(request.getPassword()))
                .displayName(request.getName().trim())
                .mobile(request.getPhone().trim())
                .emailVerifiedStatus("verified")
                .mobileVerifiedStatus("verified")
                .authProvider("LOCAL")
                .isActive(true)
                .roleId(requestedRoleId)
                .build();

        if (requestedRoleId != null) {
            attachRole(user, requestedRoleId);
        }

        userRepository.save(user);

        String jwtToken = jwtService.generateToken(user);

        return buildAuthResponse("User registered successfully", user, jwtToken, true, false);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String identifier = request.getEmailOrMobile();
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("Email or mobile is required");
        }

        final String loginIdentifier = identifier.trim();
        if (!ValidationUtils.isValidEmailOrMobile(loginIdentifier)) {
            throw new IllegalArgumentException("Invalid email or mobile format");
        }

        User user = userRepository.findByEmail(loginIdentifier)
                .orElseGet(() -> userRepository.findByMobile(loginIdentifier)
                        .orElseThrow(() -> new BadCredentialsException("User not found with this email or mobile")));

        if (Boolean.FALSE.equals(user.getIsActive())) {
            throw new AccessDeniedException("Your account has been deactivated. Please contact support.");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new BadCredentialsException("Enter correct password");
        }

        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);

        String jwtToken = jwtService.generateToken(user);

        return buildAuthResponse("User logged in successfully", user, jwtToken, false, resolveRoleId(user) == null);
    }

    @Transactional
    public AuthResponse googleLogin(GoogleLoginRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Google login payload is required");
        }

        Long requestedRoleId = validateUserRoleIdIfPresent(request.getRoleId(), request.getRole());
        GoogleTokenVerifier.GoogleUserInfo googleUser =
                googleTokenVerifier.verify(request.getIdToken(), request.getAccessToken());

        User user = userRepository.findByGoogleId(googleUser.getSub())
                .or(() -> userRepository.findByEmail(googleUser.getEmail()))
                .orElse(null);

        boolean isNewUser = (user == null);

        if (isNewUser) {
            String mobile = null;
            if (request.getMobile() != null && !request.getMobile().isBlank()) {
                String trimmedMobile = request.getMobile().trim();
                if (!ValidationUtils.isValidMobile(trimmedMobile)) {
                    throw new IllegalArgumentException("Invalid mobile number format");
                }
                if (Boolean.TRUE.equals(userRepository.existsByMobile(trimmedMobile))) {
                    throw new IllegalArgumentException("Phone number is already registered");
                }
                mobile = trimmedMobile;
            }

            user = User.builder()
                    .email(googleUser.getEmail())
                    .username(googleUser.getEmail())
                    .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                    .displayName(googleUser.getName())
                    .mobile(mobile)
                    .photoURL(googleUser.getPicture())
                    .googleId(googleUser.getSub())
                    .authProvider("GOOGLE")
                    .emailVerifiedStatus("verified")
                    .mobileVerifiedStatus(mobile != null ? "pending" : "pending")
                    .isActive(true)
                    .lastLogin(LocalDateTime.now())
                    .roleId(requestedRoleId)
                    .build();

            if (requestedRoleId != null) {
                attachRole(user, requestedRoleId);
            }
        } else {
            if (Boolean.FALSE.equals(user.getIsActive())) {
                throw new AccessDeniedException("Your account has been deactivated. Please contact support.");
            }
            if (user.getGoogleId() == null || user.getGoogleId().isBlank()) {
                user.setGoogleId(googleUser.getSub());
            }
            if (user.getAuthProvider() == null || user.getAuthProvider().isBlank()) {
                user.setAuthProvider("GOOGLE");
            }
            if ((user.getDisplayName() == null || user.getDisplayName().isBlank()) && googleUser.getName() != null) {
                user.setDisplayName(googleUser.getName());
            }
            if ((user.getPhotoURL() == null || user.getPhotoURL().isBlank()) && googleUser.getPicture() != null) {
                user.setPhotoURL(googleUser.getPicture());
            }
            user.setEmailVerifiedStatus("verified");
            user.setLastLogin(LocalDateTime.now());

            if (requestedRoleId != null) {
                Long currentRoleId = resolveRoleId(user);
                if (currentRoleId != null && (currentRoleId == 3L || currentRoleId == 4L)) {
                    throw new IllegalArgumentException("Admin accounts cannot switch to role 1 or 2 via Google login");
                }
                user.setRoleId(requestedRoleId);
                attachRole(user, requestedRoleId);
            }
        }

        userRepository.save(user);

        String jwtToken = jwtService.generateToken(user);
        Long activeRoleId = resolveRoleId(user);
        boolean requiresRoleSelection = (activeRoleId == null);

        String msg = requiresRoleSelection
                ? "Google login successful. Please select role 1 (SENDER) or 2 (TRAVELER)."
                : "Google login successful";

        return buildAuthResponse(msg, user, jwtToken, isNewUser, requiresRoleSelection);
    }

    @Transactional
    public AuthResponse selectRole(String username, SelectRoleRequest request) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Not authenticated");
        }
        Long requestedRoleId = validateUserRoleIdIfPresent(
                request != null ? request.getRoleId() : null,
                request != null ? request.getRole() : null
        );
        if (requestedRoleId == null) {
            throw new IllegalArgumentException("roleId must be 1 (SENDER) or 2 (TRAVELER)");
        }

        User user = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                        .orElseThrow(() -> new IllegalArgumentException("User not found")));

        Long currentRoleId = resolveRoleId(user);
        if (currentRoleId != null && (currentRoleId == 3L || currentRoleId == 4L)) {
            throw new IllegalArgumentException("Admin accounts cannot change role via this endpoint");
        }

        user.setRoleId(requestedRoleId);
        attachRole(user, requestedRoleId);
        userRepository.save(user);

        String jwtToken = jwtService.generateToken(user);
        return buildAuthResponse("Role selected successfully", user, jwtToken, false, false);
    }

    @Transactional
    public AuthResponse changePassword(ChangePasswordRequest request) {
        String identifier = request.getEmailOrMobile();
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("Email or mobile is required");
        }
        if (!ValidationUtils.isValidEmailOrMobile(identifier)) {
            throw new IllegalArgumentException("Invalid email or mobile format");
        }

        User user = userRepository.findByEmail(identifier)
                .orElseGet(() -> userRepository.findByMobile(identifier)
                        .orElseThrow(() -> new IllegalArgumentException("Invalid email or mobile")));

        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Enter a different password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        String jwtToken = jwtService.generateToken(user);
        return buildAuthResponse("Password changed successfully", user, jwtToken, false, resolveRoleId(user) == null);
    }

    @Transactional
    public AuthResponse resetPassword(String emailOrMobile, String newPassword) {
        if (emailOrMobile == null || emailOrMobile.isBlank()) {
            throw new IllegalArgumentException("Email or mobile is required");
        }
        if (!ValidationUtils.isValidEmailOrMobile(emailOrMobile)) {
            throw new IllegalArgumentException("Invalid email or mobile format");
        }
        if (newPassword == null || newPassword.length() < 6 || newPassword.length() > 50) {
            throw new IllegalArgumentException("Password must be between 6 and 50 characters");
        }

        User user = userRepository.findByEmail(emailOrMobile)
                .orElseGet(() -> userRepository.findByMobile(emailOrMobile)
                        .orElseThrow(() -> new IllegalArgumentException("User not found")));

        if (passwordEncoder.matches(newPassword, user.getPassword())) {
            throw new IllegalArgumentException("Enter a different password");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        if (emailOrMobile.contains("@")) {
            user.setEmailVerifiedStatus("verified");
        } else {
            user.setMobileVerifiedStatus("verified");
        }
        userRepository.save(user);

        otpService.clearOtp(emailOrMobile);

        String jwtToken = jwtService.generateToken(user);
        return buildAuthResponse("Password reset successfully", user, jwtToken, false, resolveRoleId(user) == null);
    }

    private Long validateUserRoleIdIfPresent(Long roleId, String roleName) {
        Long resolved = roleId;
        if (resolved == null && roleName != null && !roleName.isBlank()) {
            String normalized = roleName.trim().toUpperCase();
            if ("1".equals(normalized) || "SENDER".equals(normalized) || "ROLE_SENDER".equals(normalized)) {
                resolved = 1L;
            } else if ("2".equals(normalized) || "TRAVELER".equals(normalized) || "TRAVELLER".equals(normalized) || "ROLE_TRAVELER".equals(normalized)) {
                resolved = 2L;
            } else {
                throw new IllegalArgumentException("Only role 1 (SENDER) or 2 (TRAVELER) is allowed");
            }
        }
        if (resolved != null && resolved != 1L && resolved != 2L) {
            throw new IllegalArgumentException("Only roleId 1 (SENDER) or 2 (TRAVELER) is allowed");
        }
        return resolved;
    }

    private void attachRole(User user, Long roleId) {
        String roleName = roleId == 2L ? "TRAVELER" : "SENDER";
        Role role = roleRepository.findByName(roleName)
                .or(() -> roleRepository.findById(roleId))
                .orElseGet(() -> roleRepository.save(Role.builder().name(roleName).build()));

        boolean alreadyPresent = user.getUserRoles().stream()
                .anyMatch(ur -> ur.getRole() != null && roleName.equalsIgnoreCase(ur.getRole().getName()));

        if (!alreadyPresent) {
            user.getUserRoles().add(UserRole.builder()
                    .user(user)
                    .role(role)
                    .status("APPROVED")
                    .approvedAt(LocalDateTime.now())
                    .build());
        }
    }

    private Long resolveRoleId(User user) {
        if (user.getRoleId() != null) {
            return user.getRoleId();
        }
        if (user.getUserRoles() != null && !user.getUserRoles().isEmpty()) {
            return user.getUserRoles().stream()
                    .filter(ur -> ur.getRole() != null)
                    .map(ur -> ur.getRole().getId())
                    .findFirst()
                    .orElse(null);
        }
        return null;
    }

    private String resolveRoleName(Long roleId) {
        if (roleId == null) {
            return null;
        }
        if (roleId == 1L) return "SENDER";
        if (roleId == 2L) return "TRAVELER";
        if (roleId == 3L) return "ADMIN";
        if (roleId == 4L) return "SUPER_ADMIN";
        return roleRepository.findById(roleId).map(Role::getName).orElse(null);
    }

    private AuthResponse buildAuthResponse(
            String message,
            User user,
            String jwtToken,
            boolean isNewUser,
            boolean requiresRoleSelection) {
        Long roleId = resolveRoleId(user);
        List<String> roles = user.getRoles() != null
                ? user.getRoles().stream().map(Role::getName).collect(Collectors.toList())
                : List.of();

        return AuthResponse.builder()
                .message(message)
                .token(jwtToken)
                .id(user.getId())
                .email(user.getEmail())
                .displayName(user.getDisplayName())
                .mobile(user.getMobile())
                .photoURL(user.getPhotoURL())
                .authProvider(user.getAuthProvider())
                .roleId(roleId)
                .role(resolveRoleName(roleId))
                .roles(roles)
                .newUser(isNewUser)
                .requiresRoleSelection(requiresRoleSelection)
                .travelerVerified(Boolean.TRUE.equals(user.getTravelerVerified()))
                .travelerVerificationStatus(user.getTravelerVerificationStatus())
                .lastLogin(user.getLastLogin())
                .verification(user.getVerification())
                .build();
    }
}
