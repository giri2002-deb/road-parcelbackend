package com.rodie.parcel.controller;

import com.rodie.parcel.dto.DistancePriceResponse;
import com.rodie.parcel.dto.LocationSearchResponse;
import com.rodie.parcel.dto.RouteGeometryResponse;
import com.rodie.parcel.service.LocationService;
import com.rodie.parcel.service.PricingService;
import com.rodie.parcel.service.RouteGeometryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/locations")
@RequiredArgsConstructor
@Tag(name = "Location Controller", description = "Free location search & geocoding APIs returning latitude and longitude")
public class LocationController {

    private final LocationService locationService;
    private final PricingService pricingService;
    private final RouteGeometryService routeGeometryService;

    @GetMapping("/search")
    @Operation(
            summary = "Search locations by text",
            description = "Searches for matching places and returns their latitude, longitude, and address details using free OpenStreetMap Nominatim (or Google Maps if configured)."
    )
    public ResponseEntity<List<LocationSearchResponse>> searchLocations(
            @RequestParam String query,
            @RequestParam(defaultValue = "5") int limit) {
        return ResponseEntity.ok(locationService.searchLocations(query, limit));
    }

    @GetMapping("/reverse")
    @Operation(
            summary = "Reverse geocode coordinates",
            description = "Converts latitude and longitude into a human-readable address."
    )
    public ResponseEntity<LocationSearchResponse> reverseGeocode(
            @RequestParam Double lat,
            @RequestParam Double lng) {
        return ResponseEntity.ok(locationService.reverseGeocode(lat, lng));
    }

    @GetMapping("/distance")
    @Operation(
            summary = "Calculate distance and price between coordinates",
            description = "Calculates distance in km and total price from pickup and destination latitude/longitude."
    )
    public ResponseEntity<DistancePriceResponse> calculateDistance(
            @RequestParam Double pickupLat,
            @RequestParam Double pickupLng,
            @RequestParam Double destinationLat,
            @RequestParam Double destinationLng) {
        return ResponseEntity.ok(pricingService.calculateDistanceAndPrice(pickupLat, pickupLng, destinationLat, destinationLng));
    }

    @GetMapping("/route-geometry")
    @Operation(
            summary = "Calculate road route geometry between coordinates",
            description = "Returns road polyline points, distance in km, and estimated travel duration between source and destination coordinates."
    )
    public ResponseEntity<RouteGeometryResponse> calculateRouteGeometry(
            @RequestParam Double fromLat,
            @RequestParam Double fromLng,
            @RequestParam Double toLat,
            @RequestParam Double toLng) {
        return ResponseEntity.ok(routeGeometryService.calculateRouteGeometry(fromLat, fromLng, toLat, toLng));
    }
}
