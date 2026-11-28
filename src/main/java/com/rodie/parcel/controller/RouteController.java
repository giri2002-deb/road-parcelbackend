package com.rodie.parcel.controller;

import com.rodie.parcel.dto.CreateRouteRequest;
import com.rodie.parcel.dto.RouteGeometryResponse;
import com.rodie.parcel.dto.RouteParcelSearchResponse;
import com.rodie.parcel.dto.RouteResponse;
import com.rodie.parcel.service.RouteGeometryService;
import com.rodie.parcel.service.RouteMatchingService;
import com.rodie.parcel.service.RouteService;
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
@RequestMapping("/api/routes")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Route Controller", description = "APIs for traveler routes management")
public class RouteController {

    private final RouteService routeService;
    private final RouteGeometryService routeGeometryService;
    private final RouteMatchingService routeMatchingService;

    @PostMapping
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    @Operation(summary = "Create traveler route", description = "Allows a user to log a travel route. Traveler identity is resolved from token.")
    public ResponseEntity<RouteResponse> createRoute(
            @Valid @RequestBody CreateRouteRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        RouteResponse response = routeService.createRoute(request, principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    @Operation(summary = "Get traveler routes", description = "Retrieves all travel routes registered by the current logged-in traveler.")
    public ResponseEntity<List<RouteResponse>> getMyRoutes(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(routeService.getMyRoutes(principal.getUsername()));
    }

    @PutMapping("/{routeId}/locations")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    @Operation(summary = "Update route drag-and-drop locations", description = "Updates exact source/destination coordinates and recalculates route geometry for an existing route.")
    public ResponseEntity<RouteResponse> updateRouteLocations(
            @PathVariable String routeId,
            @RequestBody CreateRouteRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(routeService.updateRouteLocations(routeId, request, principal.getUsername()));
    }

    @GetMapping("/nearby")
    @Operation(summary = "Find active traveller routes near a location", description = "Returns active posted traveller routes passing near the given coordinates or location name.")
    public ResponseEntity<List<RouteResponse>> getNearbyRoutes(
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Double radiusKm) {
        return ResponseEntity.ok(routeService.findNearbyRoutes(
                lat != null ? lat : latitude,
                lng != null ? lng : longitude,
                (location != null && !location.isBlank()) ? location : query,
                radiusKm));
    }

    @GetMapping("/geometry")
    @Operation(summary = "Calculate route geometry", description = "Calculates the road route polyline, distance, and duration between source and destination GPS coordinates.")
    public ResponseEntity<RouteGeometryResponse> getRouteGeometry(
            @RequestParam Double fromLat,
            @RequestParam Double fromLng,
            @RequestParam Double toLat,
            @RequestParam Double toLng) {
        return ResponseEntity.ok(routeGeometryService.calculateRouteGeometry(fromLat, fromLng, toLat, toLng));
    }

    @GetMapping("/{routeId}/matching-parcels")
    @PreAuthorize("hasAnyRole('2', 'TRAVELER')")
    @Operation(summary = "Get matching parcels for a saved route", description = "Scans available parcels along the saved traveler route corridor and returns ranked parcel cards.")
    public ResponseEntity<RouteParcelSearchResponse> getMatchingParcelsForRoute(
            @PathVariable String routeId,
            @RequestParam(required = false) Double corridorRadiusKm,
            @RequestParam(required = false) Double maxDetourKm,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(routeMatchingService.matchParcelsForSavedRoute(
                routeId, corridorRadiusKm, maxDetourKm, principal.getUsername()));
    }
}
