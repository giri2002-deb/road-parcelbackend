package com.rodie.parcel.controller;

import com.rodie.parcel.dto.ApiResponse;
import com.rodie.parcel.dto.DeliveryResponse;
import com.rodie.parcel.dto.UpdateReceiverRequest;
import com.rodie.parcel.dto.VerifyOtpRequest;
import com.rodie.parcel.service.DeliveryService;
import com.rodie.parcel.service.ParcelService;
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
@RequestMapping("/api/deliveries")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Delivery Controller", description = "APIs for travelers to pickup packages, update transit status, verify receiver OTP, and complete deliveries")
public class DeliveryController {

    private final DeliveryService deliveryService;
    private final ParcelService parcelService;

    @GetMapping("/my")
    @Operation(summary = "Get traveler assigned deliveries", description = "Retrieves a list of active and completed deliveries assigned to the current logged-in traveler.")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<List<DeliveryResponse>> getMyDeliveries(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(deliveryService.getMyDeliveries(principal.getUsername()));
    }

    @GetMapping("/sender/my")
    @Operation(summary = "Get sender parcel deliveries", description = "Retrieves deliveries for parcels sent by the currently logged-in sender.")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    public ResponseEntity<List<DeliveryResponse>> getSenderDeliveries(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(deliveryService.getSenderDeliveries(principal.getUsername()));
    }

    @GetMapping("/parcel/{parcelId}")
    @Operation(summary = "Get delivery by parcel ID", description = "Retrieves the delivery record associated with a specific parcel.")
    public ResponseEntity<DeliveryResponse> getDeliveryByParcel(
            @PathVariable String parcelId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(deliveryService.getDeliveryByParcelId(parcelId, principal.getUsername()));
    }

    @GetMapping("/{deliveryId}")
    @Operation(summary = "Get delivery by ID", description = "Retrieves a specific delivery by its ID.")
    public ResponseEntity<DeliveryResponse> getDelivery(
            @PathVariable String deliveryId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(deliveryService.getDeliveryById(deliveryId, principal.getUsername()));
    }

    @PutMapping("/{deliveryId}/pickup")
    @Operation(summary = "Pickup parcel", description = "Traveler marks the assigned parcel as picked up (Transitions status ASSIGNED -> PICKED_UP).")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<DeliveryResponse> pickupParcel(
            @PathVariable String deliveryId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(deliveryService.pickupParcel(deliveryId, principal.getUsername()));
    }

    @PutMapping("/{deliveryId}/start")
    @Operation(summary = "Start delivery transit", description = "Traveler marks the package as in transit (Transitions status PICKED_UP -> IN_TRANSIT).")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<DeliveryResponse> startDelivery(
            @PathVariable String deliveryId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(deliveryService.startDelivery(deliveryId, principal.getUsername()));
    }

    @PutMapping("/{deliveryId}/receiver")
    @Operation(summary = "Update receiver details for delivery", description = "Allows the parcel sender or assigned traveler to update the receiver's mobile number or name before OTP verification.")
    @PreAuthorize("hasAnyRole('1', 'SENDER', '2', 'TRAVELER')")
    public ResponseEntity<DeliveryResponse> updateReceiver(
            @PathVariable String deliveryId,
            @Valid @RequestBody UpdateReceiverRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String parcelId = deliveryService.getDeliveryById(deliveryId, principal.getUsername()).getParcelId();
        parcelService.updateReceiverDetails(parcelId, request, principal.getUsername());
        return ResponseEntity.ok(deliveryService.getDeliveryById(deliveryId, principal.getUsername()));
    }

    @PostMapping("/{deliveryId}/send-otp")
    @Operation(summary = "Send delivery verification OTP", description = "Generates and logs/sends a 6-digit OTP code to the receiver's mobile number and returns it for testing.")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<ApiResponse> sendOtp(
            @PathVariable String deliveryId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String otp = deliveryService.sendOtp(deliveryId, principal.getUsername());
        DeliveryResponse delivery = deliveryService.getDeliveryById(deliveryId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.builder()
                .success(true)
                .message("Verification OTP sent to receiver mobile successfully")
                .parcelId(delivery.getParcelId())
                .status(delivery.getStatus())
                .data(java.util.Map.of(
                        "otp", otp,
                        "receiverMobile", delivery.getParcel() != null && delivery.getParcel().getReceiverMobile() != null
                                ? delivery.getParcel().getReceiverMobile()
                                : ""
                ))
                .build());
    }

    @PostMapping("/{deliveryId}/verify-otp")
    @Operation(summary = "Verify receiver OTP", description = "Verifies the receiver's 6-digit OTP code (Transitions status IN_TRANSIT -> OTP_VERIFIED).")
    public ResponseEntity<DeliveryResponse> verifyOtp(
            @PathVariable String deliveryId,
            @Valid @RequestBody VerifyOtpRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(deliveryService.verifyOtp(deliveryId, request, principal.getUsername()));
    }

    @PutMapping("/{deliveryId}/complete")
    @Operation(summary = "Complete delivery", description = "Transitions delivery status from OTP_VERIFIED to COMPLETED (Final state).")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<DeliveryResponse> completeDelivery(
            @PathVariable String deliveryId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(deliveryService.completeDelivery(deliveryId, principal.getUsername()));
    }
}
