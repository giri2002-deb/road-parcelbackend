package com.rodie.parcel.controller;

import com.rodie.parcel.dto.CreateRouteRequest;
import com.rodie.parcel.dto.RouteResponse;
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
}
