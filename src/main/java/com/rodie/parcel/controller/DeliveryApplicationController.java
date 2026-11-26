package com.rodie.parcel.controller;

import com.rodie.parcel.dto.ApiResponse;
import com.rodie.parcel.dto.DeliveryApplicationRequest;
import com.rodie.parcel.dto.DeliveryApplicationResponse;
import com.rodie.parcel.service.DeliveryApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Delivery Application Controller", description = "APIs for travelers applying to deliver parcels, and senders accepting/rejecting applications")
public class DeliveryApplicationController {

    private final DeliveryApplicationService applicationService;

    @PostMapping("/delivery-applications")
    @Operation(summary = "Traveler applies for delivery", description = "Allows a traveler to apply to deliver a specific parcel using one of their active routes.")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<DeliveryApplicationResponse> applyForDelivery(
            @Valid @RequestBody DeliveryApplicationRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        DeliveryApplicationResponse response = applicationService.applyForDelivery(request, principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/delivery-applications/my")
    @Operation(summary = "Get traveler applications", description = "Retrieves all delivery applications submitted by the logged-in traveler.")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<List<DeliveryApplicationResponse>> getMyApplications(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(applicationService.getMyApplications(principal.getUsername()));
    }

    @GetMapping("/parcels/{parcelId}/applications")
    @Operation(summary = "Get applications for a parcel", description = "Allows the parcel owner (sender) to see all traveler applications for their parcel.")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    public ResponseEntity<List<DeliveryApplicationResponse>> getParcelApplications(
            @PathVariable String parcelId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(applicationService.getParcelApplications(parcelId, principal.getUsername()));
    }

    @PutMapping("/delivery-applications/{applicationId}/accept")
    @Operation(summary = "Sender accepts traveler application", description = "Allows the parcel owner (sender) to accept a traveler application. This rejects other applications and assigns the delivery.")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    public ResponseEntity<ApiResponse> acceptApplication(
            @PathVariable String applicationId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        applicationService.acceptApplication(applicationId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.builder()
                .success(true)
                .message("Traveler accepted and delivery assigned successfully")
                .build());
    }

    @PutMapping("/delivery-applications/{applicationId}/reject")
    @Operation(summary = "Sender rejects traveler application", description = "Allows the parcel owner to reject a delivery application.")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    public ResponseEntity<ApiResponse> rejectApplication(
            @PathVariable String applicationId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        applicationService.rejectApplication(applicationId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.builder()
                .success(true)
                .message("Application rejected successfully")
                .build());
    }
}
