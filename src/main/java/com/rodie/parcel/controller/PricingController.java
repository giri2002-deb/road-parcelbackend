package com.rodie.parcel.controller;

import com.rodie.parcel.dto.CompanyPriceRequest;
import com.rodie.parcel.dto.DistancePriceResponse;
import com.rodie.parcel.entity.CompanyPrice;
import com.rodie.parcel.service.PricingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pricing")
@RequiredArgsConstructor
@Tag(name = "Pricing & Distance Controller", description = "Company per-km pricing and distance/price calculation APIs")
public class PricingController {

    private final PricingService pricingService;

    @GetMapping
    @Operation(summary = "Get active company price", description = "Returns the current active company price per km and base fare.")
    public ResponseEntity<CompanyPrice> getActivePrice() {
        return ResponseEntity.ok(pricingService.getActiveCompanyPrice());
    }

    @GetMapping("/all")
    @SecurityRequirement(name = "BearerAuth")
    @PreAuthorize("hasAnyRole('3', '4', 'ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "Get all company price history", description = "Returns all company price records.")
    public ResponseEntity<List<CompanyPrice>> getAllPrices() {
        return ResponseEntity.ok(pricingService.getAllCompanyPrices());
    }

    @PostMapping
    @SecurityRequirement(name = "BearerAuth")
    @PreAuthorize("hasAnyRole('3', '4', 'ADMIN', 'SUPER_ADMIN')")
    @Operation(summary = "Create/Update company price per km", description = "Creates a new active company price per km and deactivates older pricing.")
    public ResponseEntity<CompanyPrice> saveCompanyPrice(@Valid @RequestBody CompanyPriceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pricingService.saveCompanyPrice(request));
    }

    @GetMapping("/calculate")
    @Operation(summary = "Calculate distance and price", description = "Calculates distance in km and total price from pickup and destination latitude/longitude using the active company price.")
    public ResponseEntity<DistancePriceResponse> calculateDistanceAndPrice(
            @RequestParam Double pickupLat,
            @RequestParam Double pickupLng,
            @RequestParam Double destinationLat,
            @RequestParam Double destinationLng) {
        return ResponseEntity.ok(pricingService.calculateDistanceAndPrice(pickupLat, pickupLng, destinationLat, destinationLng));
    }
}
