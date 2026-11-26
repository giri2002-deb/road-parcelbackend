package com.rodie.parcel.controller;

import com.rodie.parcel.dto.AgencyRequest;
import com.rodie.parcel.dto.ParcelResponse;
import com.rodie.parcel.dto.RegionRequest;
import com.rodie.parcel.dto.UserProfileResponse;
import com.rodie.parcel.dto.UserStatusRequest;
import com.rodie.parcel.entity.Agency;
import com.rodie.parcel.entity.Region;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.service.AdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Admin Controller", description = "APIs for system administration (Required Role: ADMIN)")
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Get Admin Statistics", description = "Retrieves aggregate marketplace statistics.")
    public ResponseEntity<Map<String, Object>> getStats() {
        return ResponseEntity.ok(adminService.getStats());
    }

    @GetMapping("/users")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Get All Users", description = "Retrieves a paginated list of all users in the system.")
    public ResponseEntity<org.springframework.data.domain.Page<com.rodie.parcel.dto.AdminUserResponse>> getAllUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(adminService.getAllUsers(pageable));
    }

    @GetMapping("/users/{id}")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Get User Details", description = "Retrieves details of a specific user by ID.")
    public ResponseEntity<User> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(adminService.getUserById(id));
    }

    @PutMapping("/users/{id}/status")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Activate/Deactivate User", description = "Activates or deactivates a user account.")
    public ResponseEntity<User> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UserStatusRequest request) {
        return ResponseEntity.ok(adminService.updateUserStatus(id, request.getIsActive()));
    }

    @GetMapping("/parcels")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Get All Parcels", description = "Retrieves a paginated list of all parcels in the system.")
    public ResponseEntity<org.springframework.data.domain.Page<ParcelResponse>> getAllParcels(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(adminService.getAllParcels(pageable));
    }

    @GetMapping("/travelers")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Get All Travelers", description = "Retrieves all traveler profiles in the system.")
    public ResponseEntity<List<UserProfileResponse>> getAllTravelers() {
        return ResponseEntity.ok(adminService.getAllTravelers());
    }

    @PostMapping("/regions")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Create Region", description = "Creates a new geographic region.")
    public ResponseEntity<Region> createRegion(@Valid @RequestBody RegionRequest request) {
        return ResponseEntity.ok(adminService.createRegion(request));
    }

    @PutMapping("/regions/{id}")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Update Region", description = "Updates details of an existing region.")
    public ResponseEntity<Region> updateRegion(
            @PathVariable String id,
            @Valid @RequestBody RegionRequest request) {
        return ResponseEntity.ok(adminService.updateRegion(id, request));
    }

    @PostMapping("/agencies")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Create Agency", description = "Creates a new provider agency.")
    public ResponseEntity<Agency> createAgency(@Valid @RequestBody AgencyRequest request) {
        return ResponseEntity.ok(adminService.createAgency(request));
    }

    @GetMapping("/users/{userId}/roles")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<java.util.List<com.rodie.parcel.entity.UserRole>> getUserRolesAccess(@PathVariable Long userId) {
        User user = adminService.getUserById(userId);
        return ResponseEntity.ok(new java.util.ArrayList<>(user.getUserRoles()));
    }

    @PutMapping("/users/{userId}/roles")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<User> updateUserRolesAccess(@PathVariable Long userId, @RequestBody java.util.Map<String, String> body) {
        return ResponseEntity.ok(adminService.updateUserRolesAccess(userId, body.get("role"), body.get("status")));
    }

    @GetMapping("/travelers/pending")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<org.springframework.data.domain.Page<com.rodie.parcel.entity.TravelerApplication>> getPendingTravelers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(adminService.getPendingTravelers(pageable));
    }

    @GetMapping("/travelers/{applicationId}")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<com.rodie.parcel.entity.TravelerApplication> getTravelerApplication(@PathVariable Long applicationId) {
        return ResponseEntity.ok(adminService.getTravelerApplication(applicationId));
    }

    @PutMapping("/travelers/{applicationId}/approve")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<com.rodie.parcel.entity.TravelerApplication> approveTravelerApplication(@PathVariable Long applicationId) {
        return ResponseEntity.ok(adminService.approveTravelerApplication(applicationId));
    }

    @PutMapping("/travelers/{applicationId}/reject")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<com.rodie.parcel.entity.TravelerApplication> rejectTravelerApplication(@PathVariable Long applicationId, @RequestBody java.util.Map<String, String> body) {
        return ResponseEntity.ok(adminService.rejectTravelerApplication(applicationId, body.get("reason")));
    }

    @GetMapping("/documents/pending")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<org.springframework.data.domain.Page<com.rodie.parcel.entity.TravelerDocument>> getPendingDocuments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(adminService.getPendingDocuments(pageable));
    }

    @PutMapping("/documents/{documentId}/approve")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<com.rodie.parcel.entity.TravelerDocument> approveDocument(@PathVariable Long documentId) {
        return ResponseEntity.ok(adminService.approveDocument(documentId));
    }

    @PutMapping("/documents/{documentId}/reject")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<com.rodie.parcel.entity.TravelerDocument> rejectDocument(@PathVariable Long documentId, @RequestBody java.util.Map<String, String> body) {
        return ResponseEntity.ok(adminService.rejectDocument(documentId, body.get("reason")));
    }

    @GetMapping("/delivery-applications")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<org.springframework.data.domain.Page<com.rodie.parcel.dto.DeliveryApplicationResponse>> getDeliveryApplications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(adminService.getDeliveryApplications(pageable));
    }

    @GetMapping("/deliveries")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<org.springframework.data.domain.Page<com.rodie.parcel.entity.Delivery>> getAllDeliveries(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(adminService.getAllDeliveries(pageable));
    } 

    @GetMapping("/payments")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<org.springframework.data.domain.Page<com.rodie.parcel.dto.PaymentResponse>> getPayments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(adminService.getPayments(pageable));
    }
}
