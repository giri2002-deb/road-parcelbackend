package com.rodie.parcel.controller;

import com.rodie.parcel.dto.TravelerApplicationRequest;
import com.rodie.parcel.dto.VerificationResponse;
import com.rodie.parcel.entity.TravelerDocument;
import com.rodie.parcel.service.TravelerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/traveler")
@RequiredArgsConstructor
public class TravelerController {

    private final TravelerService travelerService;

    @PostMapping("/application")
    public ResponseEntity<VerificationResponse> submitApplication(
            @AuthenticationPrincipal UserDetails principal,
            @RequestBody TravelerApplicationRequest request) {
        if (principal == null) throw new IllegalArgumentException("Not authenticated");
        return ResponseEntity.ok(travelerService.submitApplication(principal.getUsername(), request));
    }

    @GetMapping("/application")
    public ResponseEntity<VerificationResponse> getApplication(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) throw new IllegalArgumentException("Not authenticated");
        return ResponseEntity.ok(travelerService.getApplication(principal.getUsername()));
    }

    @GetMapping("/documents")
    public ResponseEntity<List<TravelerDocument>> getDocuments(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) throw new IllegalArgumentException("Not authenticated");
        return ResponseEntity.ok(travelerService.getDocuments(principal.getUsername()));
    }
}
