package com.rodie.parcel.controller;

import com.rodie.parcel.dto.*;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.UserRepository;
import com.rodie.parcel.service.userservices.UserService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final UserRepository userRepository;

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user", description = "Retrieves user details for the currently logged-in user.")
    public ResponseEntity<UserResponse> getMyProfile(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        return ResponseEntity.ok(userService.getUserDetails(principal.getUsername()));
    }

    @GetMapping("/me/roles")
    @Operation(summary = "Get current user's roles", description = "Retrieves all roles currently assigned to the logged-in user.")
    public ResponseEntity<List<String>> getMyRoles(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        return ResponseEntity.ok(userService.getUserRoles(principal.getUsername()));
    }

    @PostMapping("/me/roles/sender")
    @Operation(summary = "Register as SENDER", description = "Assigns the SENDER role to the current authenticated user.")
    public ResponseEntity<UserResponse> registerAsSender(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        return ResponseEntity.ok(userService.addSenderRole(principal.getUsername()));
    }

    @PostMapping("/me/roles/traveler")
    @Operation(summary = "Register as TRAVELER", description = "Assigns the TRAVELER role to the current authenticated user.")
    public ResponseEntity<UserResponse> registerAsTraveler(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        return ResponseEntity.ok(userService.addTravelerRole(principal.getUsername()));
    }

    @DeleteMapping("/me/roles/traveler")
    @Operation(summary = "Remove TRAVELER role", description = "Removes the TRAVELER role from the current authenticated user.")
    public ResponseEntity<UserResponse> removeTravelerRole(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        return ResponseEntity.ok(userService.removeTravelerRole(principal.getUsername()));
    }

    @PostMapping("/roles/apply")
    @Operation(summary = "Apply for a Role", description = "Applies for SENDER or TRAVELER role.")
    public ResponseEntity<UserResponse> applyForRole(
            @AuthenticationPrincipal UserDetails principal,
            @RequestParam String role) {
        if (principal == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        if ("SENDER".equalsIgnoreCase(role)) {
            return ResponseEntity.ok(userService.addSenderRole(principal.getUsername()));
        } else if ("TRAVELER".equalsIgnoreCase(role)) {
            return ResponseEntity.ok(userService.addTravelerRole(principal.getUsername()));
        } else {
            throw new IllegalArgumentException("Invalid role");
        }
    }

    @GetMapping("/detail")
    @Operation(summary = "Get user details by ID", description = "Retrieves details of a user by their ID.")
    public ResponseEntity<UserResponse> getUserById(@RequestParam Long userId) {
        return ResponseEntity.ok(userService.getUserById(userId));
    }

    @GetMapping("/{userId}/profile")
    @Operation(summary = "View user profile", description = "Retrieves safe public profile details of a user.")
    public ResponseEntity<UserProfileResponse> getUserProfile(@PathVariable String userId) {
        return ResponseEntity.ok(userService.getUserProfile(userId));
    }

    @PutMapping("/profile-image")
    @Operation(summary = "Update profile image", description = "Updates the profile image URL for the current user.")
    public ResponseEntity<UserResponse> updateProfileImage(
            @Valid @RequestBody UpdateProfileImageRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        return ResponseEntity.ok(userService.updateProfileImage(principal.getUsername(), request.getImageurl()));
    }

    @PutMapping("/update")
    @Operation(summary = "Update user details", description = "Securely updates username, email, mobile, display name, or photo URL.")
    public ResponseEntity<UserResponse> updateUser(
            @Valid @RequestBody UserUpdateRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            throw new IllegalArgumentException("Not authenticated");
        }
        User currentUser = userRepository.findByEmail(principal.getUsername())
                .orElseGet(() -> userRepository.findByMobile(principal.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("Authenticated user not found")));
        
        boolean isAdmin = principal.getAuthorities().stream()
                .anyMatch(auth -> auth.getAuthority().equals("ROLE_3") || auth.getAuthority().equals("ROLE_ADMIN"));
        
        if (!currentUser.getId().equals(request.getUserId()) && !isAdmin) {
            throw new AccessDeniedException("You are not authorized to update this user's details");
        }
        return ResponseEntity.ok(userService.updateUser(request));
    }
}
