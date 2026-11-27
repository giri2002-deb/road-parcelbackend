package com.rodie.parcel.controller;

import com.rodie.parcel.dto.ApiResponse;
import com.rodie.parcel.dto.CreateParcelRequest;
import com.rodie.parcel.dto.ParcelResponse;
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
@RequestMapping("/api/parcels")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Parcel Controller", description = "APIs for creating, publishing, and searching parcels")
public class ParcelController {

    private final ParcelService parcelService;

    @PostMapping
    @Operation(summary = "Create a new parcel", description = "Allows a sender to register a package in the CREATED status.")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    public ResponseEntity<ApiResponse> createParcel(
            @Valid @RequestBody CreateParcelRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        ApiResponse response = parcelService.createParcel(request, principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{parcelId}/publish")
    @Operation(summary = "Publish a parcel", description = "Makes the parcel visible to travelers in the search list (Transitions status CREATED -> AVAILABLE).")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    public ResponseEntity<ApiResponse> publishParcel(
            @PathVariable String parcelId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        ApiResponse response = parcelService.publishParcel(parcelId, principal.getUsername());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/my")
    @Operation(summary = "Get current user's parcels", description = "Retrieves a list of parcels registered by the currently logged-in sender.")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    public ResponseEntity<List<ParcelResponse>> getMyParcels(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(parcelService.getMyParcels(principal.getUsername()));
    }

    @GetMapping({"/search", "/search/geo"})
    @Operation(
            summary = "Search available parcels nearby pickup and/or delivery locations",
            description = "Allows an admin-verified traveler to search all available surrounding parcels within radiusKm using pickup ('from'/'fromLat','fromLng'), delivery ('to'/'toLat','toLng'), both, or a single nearby location ('location'/'lat','lng'), returning each parcel with distance info and its tracking event list."
    )
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<List<ParcelResponse>> searchParcels(
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) Double fromLat,
            @RequestParam(required = false) Double fromLng,
            @RequestParam(required = false) Double toLat,
            @RequestParam(required = false) Double toLng,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(defaultValue = "50.0") Double radiusKm,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(parcelService.searchParcels(
                from, to, fromLat, fromLng, toLat, toLng, location, lat, lng, radiusKm, principal.getUsername()));
    }

    @GetMapping("/available")
    @Operation(summary = "Get all available parcels", description = "Retrieves a list of all available parcels for admin-verified travelers.")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<List<ParcelResponse>> getAvailableParcels(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(parcelService.getAvailableParcels(principal.getUsername()));
    }

    @GetMapping("/matching")
    @Operation(summary = "Get matching parcels", description = "Retrieves available parcels that match the current traveler's active routes.")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<List<ParcelResponse>> getMatchingParcels(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(parcelService.getMatchingParcels(principal.getUsername()));
    }

    @GetMapping("/{parcelId}")
    @Operation(summary = "Get parcel details", description = "Retrieves complete details of a specific parcel.")
    public ResponseEntity<ParcelResponse> getParcelDetails(@PathVariable String parcelId) {
        return ResponseEntity.ok(parcelService.getParcelDetails(parcelId));
    }

    @PutMapping("/{parcelId}/cancel")
    @Operation(summary = "Cancel a parcel", description = "Allows the sender to cancel their parcel.")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    public ResponseEntity<ApiResponse> cancelParcel(
            @PathVariable String parcelId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        parcelService.cancelParcel(parcelId, principal.getUsername());
        return ResponseEntity.ok(ApiResponse.builder()
                .success(true)
                .message("Parcel cancelled successfully")
                .parcelId(parcelId)
                .status("CANCELLED")
                .build());
    }
}
