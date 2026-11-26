package com.rodie.parcel.controller;

import com.rodie.parcel.dto.AdminUserResponse;
import com.rodie.parcel.dto.SignupRequest;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.service.SuperAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/super-admin")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Super Admin Controller", description = "APIs for Super Admin administration (Required Role: SUPER_ADMIN)")
public class SuperAdminController {

    private final SuperAdminService superAdminService;

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('4', 'SUPER_ADMIN')")
    @Operation(summary = "Get Super Admin Statistics", description = "Retrieves aggregate marketplace statistics for super admins.")
    public ResponseEntity<Map<String, Object>> getStats() {
        return ResponseEntity.ok(superAdminService.getStats());
    }

    @GetMapping("/admins")
    @PreAuthorize("hasAnyRole('4', 'SUPER_ADMIN')")
    @Operation(summary = "Get All Admins", description = "Retrieves a paginated list of all admins.")
    public ResponseEntity<org.springframework.data.domain.Page<AdminUserResponse>> getAllAdmins(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(superAdminService.getAllAdmins(pageable));
    }

    @PostMapping("/admins")
    @PreAuthorize("hasAnyRole('4', 'SUPER_ADMIN')")
    @Operation(summary = "Create an Admin", description = "Creates a new Admin user.")
    public ResponseEntity<User> createAdmin(@Valid @RequestBody SignupRequest request) {
        return ResponseEntity.ok(superAdminService.createAdmin(request));
    }

    @GetMapping("/users")
    @PreAuthorize("hasAnyRole('4', 'SUPER_ADMIN')")
    @Operation(summary = "Get All Users", description = "Retrieves a paginated list of all users for super admin.")
    public ResponseEntity<org.springframework.data.domain.Page<AdminUserResponse>> getAllUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(superAdminService.getAllUsers(pageable));
    }

    @PutMapping("/users/{userId}/roles")
    @PreAuthorize("hasAnyRole('4', 'SUPER_ADMIN')")
    public ResponseEntity<User> updateUserRole(@PathVariable Long userId, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(superAdminService.updateUserRole(userId, body.get("role"), body.get("status")));
    }

    @PutMapping("/users/{userId}/status")
    @PreAuthorize("hasAnyRole('4', 'SUPER_ADMIN')")
    public ResponseEntity<User> updateUserStatus(@PathVariable Long userId, @RequestBody Map<String, Boolean> body) {
        return ResponseEntity.ok(superAdminService.updateUserStatus(userId, body.get("isActive")));
    }
}
