package com.rodie.parcel.controller;

import com.rodie.parcel.dto.ApiResponse;
import com.rodie.parcel.dto.CreateParcelRequest;
import com.rodie.parcel.dto.ParcelResponse;
import com.rodie.parcel.dto.ReviewRequest;
import com.rodie.parcel.dto.ReviewResponse;
import com.rodie.parcel.dto.RouteMatchedParcelResponse;
import com.rodie.parcel.dto.RouteParcelSearchRequest;
import com.rodie.parcel.dto.RouteParcelSearchResponse;
import com.rodie.parcel.dto.UpdateReceiverRequest;
import com.rodie.parcel.service.ParcelService;
import com.rodie.parcel.service.ReviewService;
import com.rodie.parcel.service.RouteMatchingService;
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
    private final RouteMatchingService routeMatchingService;
    private final ReviewService reviewService;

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
            summary = "Search available parcels by route corridor or nearby pickup/delivery locations",
            description = "Allows an admin-verified traveler to search available parcels along a route ('from' and 'to'), nearby a pickup location ('from' only), nearby a delivery location ('to' only), or nearby any single GPS/text location ('location'/'lat','lng')."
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
            @RequestParam(required = false) Double radiusKm,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(parcelService.searchParcels(
                from, to, fromLat, fromLng, toLat, toLng, location, lat, lng, radiusKm, principal.getUsername()));
    }

    @PostMapping("/search/route")
    @Operation(
            summary = "Route-based geolocation parcel search",
            description = "Scans the road route geometry between source and destination coordinates, identifies parcels within the configurable route corridor and detour thresholds, and returns ranked traveler parcel cards with route geometry."
    )
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<RouteParcelSearchResponse> searchParcelsByRoute(
            @RequestBody RouteParcelSearchRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(routeMatchingService.searchParcelsByRoute(request, principal.getUsername()));
    }

    @GetMapping("/search/route")
    @Operation(
            summary = "Route-based geolocation parcel search (query parameters)",
            description = "Query-parameter variant for scanning available parcels along the travel route corridor between source and destination."
    )
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<RouteParcelSearchResponse> searchParcelsByRouteQuery(
            @RequestParam(required = false) String fromLocation,
            @RequestParam(required = false) String toLocation,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @RequestParam(required = false) String fromRegion,
            @RequestParam(required = false) String toRegion,
            @RequestParam(required = false) Double fromLat,
            @RequestParam(required = false) Double fromLng,
            @RequestParam(required = false) Double toLat,
            @RequestParam(required = false) Double toLng,
            @RequestParam(required = false) Double currentLat,
            @RequestParam(required = false) Double currentLng,
            @RequestParam(required = false) String travelDate,
            @RequestParam(required = false) String vehicleType,
            @RequestParam(required = false) Double availableWeight,
            @RequestParam(required = false) Double corridorRadiusKm,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(required = false) Double pickupRadiusKm,
            @RequestParam(required = false) Double deliveryRadiusKm,
            @RequestParam(required = false) Double maxDetourKm,
            @RequestParam(defaultValue = "true") Boolean includeDetourMatches,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String resolvedFrom = firstNonBlank(fromLocation, from, fromRegion);
        String resolvedTo = firstNonBlank(toLocation, to, toRegion);
        Double resolvedCorridor = corridorRadiusKm != null ? corridorRadiusKm : radiusKm;
        RouteParcelSearchRequest request = RouteParcelSearchRequest.builder()
                .fromLocation(resolvedFrom)
                .toLocation(resolvedTo)
                .fromLat(fromLat)
                .fromLng(fromLng)
                .toLat(toLat)
                .toLng(toLng)
                .currentLat(currentLat)
                .currentLng(currentLng)
                .travelDate(travelDate)
                .vehicleType(vehicleType)
                .availableWeight(availableWeight)
                .corridorRadiusKm(resolvedCorridor)
                .pickupRadiusKm(pickupRadiusKm)
                .deliveryRadiusKm(deliveryRadiusKm)
                .maxDetourKm(maxDetourKm)
                .includeDetourMatches(includeDetourMatches)
                .build();
        return ResponseEntity.ok(routeMatchingService.searchParcelsByRoute(request, principal.getUsername()));
    }

    @GetMapping("/nearby")
    @Operation(
            summary = "Discover nearby available parcels by GPS coordinates",
            description = "Finds approved, available parcels whose pickup or delivery location is within radiusKm of the given GPS coordinates or location text."
    )
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    public ResponseEntity<List<RouteMatchedParcelResponse>> getNearbyParcels(
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(required = false) Double radius,
            @RequestParam(required = false) Double maxWeight,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Double resolvedLat = lat != null ? lat : latitude;
        Double resolvedLng = lng != null ? lng : longitude;
        String resolvedLocation = firstNonBlank(location, query, city);
        Double resolvedRadius = radiusKm != null ? radiusKm : radius;
        return ResponseEntity.ok(routeMatchingService.findNearbyParcels(
                resolvedLat, resolvedLng, resolvedLocation, resolvedRadius, maxWeight, principal.getUsername()));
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

    @PostMapping({"/{parcelId}/rating", "/{parcelId}/rate-traveler"})
    @Operation(summary = "Rate traveler for a parcel", description = "Allows the parcel sender to rate the assigned traveler after delivery completion.")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    public ResponseEntity<ReviewResponse> rateTraveler(
            @PathVariable String parcelId,
            @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviewService.rateTravelerForParcel(parcelId, request, principal.getUsername()));
    }

    @GetMapping("/{parcelId}/rating")
    @Operation(summary = "Get traveler rating for a parcel", description = "Retrieves the traveler rating submitted for a specific parcel.")
    public ResponseEntity<ReviewResponse> getParcelRating(
            @PathVariable String parcelId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(reviewService.getParcelRating(parcelId, principal.getUsername()));
    }

    @PutMapping("/{parcelId}/receiver")
    @Operation(summary = "Update parcel receiver details", description = "Allows the parcel sender or assigned traveler to update the receiver's mobile number or name before OTP verification.")
    @PreAuthorize("hasAnyRole('1', 'SENDER', '2', 'TRAVELER')")
    public ResponseEntity<ParcelResponse> updateReceiver(
            @PathVariable String parcelId,
            @Valid @RequestBody UpdateReceiverRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(parcelService.updateReceiverDetails(parcelId, request, principal.getUsername()));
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

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return null;
    }
}
