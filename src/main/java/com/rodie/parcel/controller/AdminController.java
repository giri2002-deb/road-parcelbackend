package com.rodie.parcel.controller;

import com.rodie.parcel.dto.AdminVerificationActionRequest;
import com.rodie.parcel.dto.AgencyRequest;
import com.rodie.parcel.dto.ParcelResponse;
import com.rodie.parcel.dto.RegionRequest;
import com.rodie.parcel.dto.UserProfileResponse;
import com.rodie.parcel.dto.UserStatusRequest;
import com.rodie.parcel.dto.VerificationResponse;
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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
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

    @GetMapping("/verifications")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Get All Verifications for Admin Frontend", description = "Retrieves paginated verification requests (optionally filtered by status: PENDING, APPROVED, REJECTED, ALL) with user and document details.")
    public ResponseEntity<org.springframework.data.domain.Page<VerificationResponse>> getVerifications(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(adminService.getVerifications(status, pageable));
    }

    @GetMapping("/verifications/pending")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Get Pending Verifications", description = "Retrieves paginated pending verification requests for admin review.")
    public ResponseEntity<org.springframework.data.domain.Page<VerificationResponse>> getPendingVerifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(adminService.getVerifications("PENDING", pageable));
    }

    @GetMapping("/verifications/{verificationId}")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Get Verification Details", description = "Retrieves detailed verification record and documents by verification ID.")
    public ResponseEntity<VerificationResponse> getVerificationById(@PathVariable Long verificationId) {
        return ResponseEntity.ok(adminService.getTravelerApplication(verificationId));
    }

    @PutMapping("/verifications/{verificationId}/approve")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Approve Verification", description = "Approves a traveler verification request, unlocking parcel search and retrieval for that traveler.")
    public ResponseEntity<VerificationResponse> approveVerification(
            @PathVariable Long verificationId,
            @RequestBody(required = false) AdminVerificationActionRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        String adminUsername = principal != null ? principal.getUsername() : null;
        return ResponseEntity.ok(adminService.approveVerification(verificationId, adminUsername, request));
    }

    @PutMapping("/verifications/{verificationId}/reject")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    @Operation(summary = "Reject Verification", description = "Rejects a traveler verification request with reason and keeps parcel access locked.")
    public ResponseEntity<VerificationResponse> rejectVerification(
            @PathVariable Long verificationId,
            @RequestBody(required = false) AdminVerificationActionRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        String adminUsername = principal != null ? principal.getUsername() : null;
        return ResponseEntity.ok(adminService.rejectVerification(verificationId, adminUsername, request));
    }

    @GetMapping("/travelers/pending")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<org.springframework.data.domain.Page<VerificationResponse>> getPendingTravelers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size);
        return ResponseEntity.ok(adminService.getPendingTravelers(pageable));
    }

    @GetMapping("/travelers/{applicationId}")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<VerificationResponse> getTravelerApplication(@PathVariable Long applicationId) {
        return ResponseEntity.ok(adminService.getTravelerApplication(applicationId));
    }

    @PutMapping("/travelers/{applicationId}/approve")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<VerificationResponse> approveTravelerApplication(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserDetails principal) {
        String adminUsername = principal != null ? principal.getUsername() : null;
        return ResponseEntity.ok(adminService.approveVerification(applicationId, adminUsername, null));
    }

    @PutMapping("/travelers/{applicationId}/reject")
    @PreAuthorize("hasAnyRole('3', 'ADMIN')")
    public ResponseEntity<VerificationResponse> rejectTravelerApplication(
            @PathVariable Long applicationId,
            @RequestBody java.util.Map<String, String> body,
            @AuthenticationPrincipal UserDetails principal) {
        String adminUsername = principal != null ? principal.getUsername() : null;
        return ResponseEntity.ok(adminService.rejectVerification(
                applicationId, adminUsername, new AdminVerificationActionRequest(body.get("reason"), body.get("remarks"))));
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
