package com.rodie.parcel.service.authservices;

import com.rodie.parcel.dto.AuthResponse;
import com.rodie.parcel.dto.ChangePasswordRequest;
import com.rodie.parcel.dto.LoginRequest;
import com.rodie.parcel.dto.SignupRequest;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.entity.UserRole;
import com.rodie.parcel.repo.RoleRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.rodie.parcel.util.ValidationUtils;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final otpsevice otpService;

    @Transactional
    public AuthResponse signup(SignupRequest request) {
        if (!ValidationUtils.isValidEmail(request.getEmail())) {
            throw new IllegalArgumentException("Invalid email format");
        }
        if (!ValidationUtils.isValidMobile(request.getPhone())) {
            throw new IllegalArgumentException("Invalid mobile number format");
        }

        userRepository.findByEmail(request.getEmail()).ifPresent(u -> {
            throw new IllegalArgumentException("Email is already registered");
        });
        userRepository.findByMobile(request.getPhone()).ifPresent(u -> {
            throw new IllegalArgumentException("Phone number is already registered");
        });

        User user = User.builder()
                .email(request.getEmail())
                .username(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .displayName(request.getName())
                .mobile(request.getPhone())
                .emailVerifiedStatus("verified")
                .mobileVerifiedStatus("verified")
                .roleId(request.getRoleId())
                .build();

        if (request.getRoleId() != null) {
            roleRepository.findById(request.getRoleId()).ifPresent(role -> {
                UserRole userRole = UserRole.builder()
                        .user(user)
                        .role(role)
                        .status("APPROVED")
                        .approvedAt(LocalDateTime.now())
                        .build();
                user.getUserRoles().add(userRole);
            });
        }

        userRepository.save(user);

        String jwtToken = jwtService.generateToken(user);

        return AuthResponse.builder()
                .message("User registered successfully")
                .token(jwtToken)
                .id(user.getId())
                .email(user.getEmail())
                .displayName(user.getDisplayName())
                .mobile(user.getMobile())
                .roleId(resolveRoleId(user))
                .build();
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

        // Find by email first, then mobile
        User user = userRepository.findByEmail(loginIdentifier)
                .orElseGet(() -> userRepository.findByMobile(loginIdentifier)
                        .orElseThrow(() ->
                                new BadCredentialsException(
                                        "User not found with this email or mobile"
                                )
                        ));

        // User found -> check password
        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPassword())) {

            throw new BadCredentialsException("Enter correct password");
        }

        // Update last login
        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);

        // Generate JWT
        String jwtToken = jwtService.generateToken(user);

        Long roleId = resolveRoleId(user);

        return AuthResponse.builder()
                .message("User logged in successfully")
                .token(jwtToken)
                .id(user.getId())
                .email(user.getEmail())
                .displayName(user.getDisplayName())
                .mobile(user.getMobile())
                .roleId(roleId)
                .build();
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

        return AuthResponse.builder()
                .message("Password changed successfully")
                .token(jwtToken)
                .id(user.getId())
                .email(user.getEmail())
                .displayName(user.getDisplayName())
                .mobile(user.getMobile())
                .roleId(resolveRoleId(user))
                .build();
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

        return AuthResponse.builder()
                .message("Password reset successfully")
                .token(jwtToken)
                .id(user.getId())
                .email(user.getEmail())
                .displayName(user.getDisplayName())
                .mobile(user.getMobile())
                .roleId(resolveRoleId(user))
                .build();
    }
}
