package com.rodie.parcel.controller;

import com.rodie.parcel.dto.*;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.UserRepository;
import com.rodie.parcel.service.authservices.AuthService;
import com.rodie.parcel.service.authservices.otpsevice;
import com.rodie.parcel.service.userservices.UserService;
import com.rodie.parcel.util.ValidationUtils;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final otpsevice otpService;
    private final UserService userService;
    private final UserRepository userRepository;

    @PostMapping("/signup")
    @Operation(summary = "Register a new user", description = "Registers a new user and returns their profile and JWT access token directly.")
    public ResponseEntity<AuthResponse> signup(@Valid @RequestBody SignupRequest request) {
        return ResponseEntity.ok(authService.signup(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Log in a user", description = "Authenticates a user with email and password, returning their profile and a JWT access token.")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/google")
    @Operation(summary = "Log in or register with Google", description = "Verifies a Google ID token or access token, logs in or registers the user, and assigns/returns exact role 1 (SENDER) or 2 (TRAVELER).")
    public ResponseEntity<AuthResponse> googleLogin(@RequestBody GoogleLoginRequest request) {
        return ResponseEntity.ok(authService.googleLogin(request));
    }

    @PostMapping({"/select-role", "/google/role"})
    @Operation(summary = "Select user role (1 or 2)", description = "Allows an authenticated user (e.g. after Google login) to select exact role 1 (SENDER) or 2 (TRAVELER) and receive an updated JWT.")
    public ResponseEntity<AuthResponse> selectRole(
            @AuthenticationPrincipal UserDetails principal,
            @RequestBody SelectRoleRequest request) {
        if (principal == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        return ResponseEntity.ok(authService.selectRole(principal.getUsername(), request));
    }

    @PostMapping("/send-otp")
    @Operation(summary = "Send OTP to user's email or mobile", description = "Generates and sends a 6-digit verification code to the specified email or mobile number.")
    public ResponseEntity<java.util.Map<String, String>> sendOtp(@RequestParam String emailOrMobile) {
        if (!ValidationUtils.isValidEmailOrMobile(emailOrMobile)) {
            throw new IllegalArgumentException("Invalid email or mobile format");
        }
        if (emailOrMobile.contains("@")) {
            otpService.sendEmailOtp(emailOrMobile);
            return ResponseEntity.ok(java.util.Map.of("message", "Email OTP sent successfully"));
        } else {
            String otp = otpService.sendMobileOtp(emailOrMobile);
            java.util.Map<String, String> response = new java.util.HashMap<>();
            response.put("message", "Mobile OTP sent successfully");
            response.put("otp", otp);
            return ResponseEntity.ok(response);
        }
    }

    @PostMapping("/verify-otp")
    @Operation(summary = "Verify email or mobile OTP", description = "Verifies the 6-digit OTP code sent to the user's email or mobile number.")
    public ResponseEntity<java.util.Map<String, String>> verifyOtp(
            @RequestParam String emailOrMobile,
            @RequestParam String otp) {
        if (!ValidationUtils.isValidEmailOrMobile(emailOrMobile)) {
            throw new IllegalArgumentException("Invalid email or mobile format");
        }
        if (emailOrMobile.contains("@")) {
            otpService.verifyEmailOtp(emailOrMobile, otp);
            return ResponseEntity.ok(java.util.Map.of("message", "Email verified successfully"));
        } else {
            otpService.verifyMobileOtp(emailOrMobile, otp);
            return ResponseEntity.ok(java.util.Map.of("message", "Mobile number verified successfully"));
        }
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Send OTP for forgot password", description = "Generates and sends an OTP to registered email or mobile number.")
    public ResponseEntity<java.util.Map<String, String>> forgotPassword(@RequestParam String emailOrMobile) {
        if (!ValidationUtils.isValidEmailOrMobile(emailOrMobile)) {
            throw new IllegalArgumentException("Invalid email or mobile format");
        }
        String otp = otpService.sendOtpForForgotPassword(emailOrMobile);
        java.util.Map<String, String> response = new java.util.HashMap<>();
        response.put("message", "Forgot password OTP sent successfully");
        response.put("otp", otp);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password using OTP", description = "Resets the user's password using the verified OTP and returns an access token.")
    public ResponseEntity<AuthResponse> resetPassword(@Valid @RequestBody ForgotPasswordResetRequest request) {
        return ResponseEntity.ok(authService.resetPassword(request.getEmailOrMobile(), request.getNewPassword()));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change user password", description = "Allows a logged-in user to change their password.")
    public ResponseEntity<AuthResponse> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return ResponseEntity.ok(authService.changePassword(request));
    }

    @GetMapping("/me")
    @Operation(summary = "Get current user profile", description = "Retrieves profile of the authenticated user.")
    public ResponseEntity<UserResponse> getCurrentUser(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        return ResponseEntity.ok(userService.getUserDetails(principal.getUsername()));
    }
}
