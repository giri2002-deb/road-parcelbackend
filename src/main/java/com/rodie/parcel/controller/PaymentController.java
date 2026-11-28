package com.rodie.parcel.controller;

import com.rodie.parcel.dto.PaymentRequest;
import com.rodie.parcel.dto.PaymentResponse;
import com.rodie.parcel.dto.TravelerEarningsResponse;
import com.rodie.parcel.service.PaymentService;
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
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Payment Controller", description = "APIs for parcel escrow payments after traveler acceptance and checking traveler payouts")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/parcel/{parcelId}")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    @Operation(summary = "Pay for accepted parcel", description = "Sender completes escrow payment after accepting a traveler application, unlocking parcel pickup.")
    public ResponseEntity<PaymentResponse> payForParcel(
            @PathVariable String parcelId,
            @Valid @RequestBody PaymentRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(paymentService.payForParcel(parcelId, request, principal.getUsername()));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    @Operation(summary = "Submit parcel payment", description = "Sender submits payment with parcelId in the request body after accepting a traveler.")
    public ResponseEntity<PaymentResponse> submitPayment(
            @Valid @RequestBody PaymentRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(paymentService.payForParcel(request.getParcelId(), request, principal.getUsername()));
    }

    @GetMapping("/parcel/{parcelId}")
    @Operation(summary = "Get payment status for parcel", description = "Checks payment status, senderPaid, travelerPaid, and payoutStatus for a parcel.")
    public ResponseEntity<PaymentResponse> getPaymentByParcel(
            @PathVariable String parcelId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(paymentService.getPaymentByParcelId(parcelId, principal.getUsername()));
    }

    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    @Operation(summary = "Get sender payments", description = "Lists all parcel payments made by or pending for the logged-in sender.")
    public ResponseEntity<List<PaymentResponse>> getMyPayments(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(paymentService.getSenderPayments(principal.getUsername()));
    }

    @GetMapping({"/traveler/my", "/traveler/earnings"})
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    @Operation(summary = "Get traveler earnings and payout status", description = "Shows total earned (paid), pending escrow, awaiting sender payment, and all traveler payment transactions.")
    public ResponseEntity<TravelerEarningsResponse> getTravelerEarnings(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(paymentService.getTravelerEarnings(principal.getUsername()));
    }

    @GetMapping("/traveler/list")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    @Operation(summary = "Get traveler payment list", description = "Lists all payment records associated with the logged-in traveler.")
    public ResponseEntity<List<PaymentResponse>> getTravelerPayments(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(paymentService.getTravelerPayments(principal.getUsername()));
    }

    @GetMapping("/{paymentId}")
    @Operation(summary = "Get payment by paymentId", description = "Retrieves payment and traveler payout details by payment ID.")
    public ResponseEntity<PaymentResponse> getPaymentById(
            @PathVariable String paymentId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(paymentService.getPaymentById(paymentId, principal.getUsername()));
    }

    @PostMapping("/{paymentId}/disburse")
    @PreAuthorize("hasAnyRole('3', '4', 'ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "Disburse escrow payment to traveler", description = "Admin endpoint to disburse escrowed funds to traveler after delivery completion.")
    public ResponseEntity<PaymentResponse> disbursePayment(@PathVariable String paymentId) {
        return ResponseEntity.ok(paymentService.disburseByPaymentId(paymentId));
    }
}
