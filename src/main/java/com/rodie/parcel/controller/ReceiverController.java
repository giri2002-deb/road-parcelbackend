package com.rodie.parcel.controller;

import com.rodie.parcel.dto.ParcelResponse;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.UserRepository;
import com.rodie.parcel.service.ReceiverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/receiver")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Receiver Controller", description = "APIs for receivers to check packages assigned to their mobile number")
public class ReceiverController {

    private final ReceiverService receiverService;
    private final UserRepository userRepository;

    @GetMapping("/parcels")
    @Operation(summary = "Get parcels assigned to receiver", description = "Retrieves all parcels where the receiver's mobile matches the current logged-in user's mobile.")
    public ResponseEntity<List<ParcelResponse>> getReceiverParcels(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        User user = userRepository.findByEmail(principal.getUsername())
                .orElseGet(() -> userRepository.findByMobile(principal.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        if (user.getMobile() == null || user.getMobile().isBlank()) {
            return ResponseEntity.ok(List.of());
        }

        return ResponseEntity.ok(receiverService.getReceiverParcels(user.getMobile()));
    }
}
