package com.rodie.parcel.controller;

import com.rodie.parcel.dto.TravelerVerificationRequest;
import com.rodie.parcel.dto.VerificationResponse;
import com.rodie.parcel.service.VerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/verifications")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Verification Controller", description = "APIs for traveler KYC verification submission and status tracking")
public class VerificationController {

    private final VerificationService verificationService;

    @PostMapping({"/submit", ""})
    @Operation(
            summary = "Submit traveler verification",
            description = "Submits traveler identity, vehicle, and document details for admin review. Once approved by an admin, the traveler can access parcels."
    )
    public ResponseEntity<VerificationResponse> submitVerification(
            @AuthenticationPrincipal UserDetails principal,
            @RequestBody TravelerVerificationRequest request) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(verificationService.submitVerification(principal.getUsername(), request));
    }

    @GetMapping({"/me", "/status"})
    @Operation(
            summary = "Get current user's verification status",
            description = "Returns the current verification status (NOT_SUBMITTED, PENDING, APPROVED, REJECTED), submitted details, and whether parcel access is unlocked."
    )
    public ResponseEntity<VerificationResponse> getMyVerification(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(verificationService.getMyVerification(principal.getUsername()));
    }
}
