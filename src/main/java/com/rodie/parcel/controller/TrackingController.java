package com.rodie.parcel.controller;

import com.rodie.parcel.dto.TrackingResponse;
import com.rodie.parcel.service.TrackingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tracking")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Tracking Controller", description = "APIs for tracking parcel status events and route timeline")
public class TrackingController {

    private final TrackingService trackingService;

    @GetMapping("/parcel/{parcelId}")
    @Operation(summary = "Get tracking details", description = "Retrieves the status checklist events timeline for a specific package.")
    public ResponseEntity<TrackingResponse> getTrackingTimeline(@PathVariable String parcelId) {
        return ResponseEntity.ok(trackingService.getTrackingTimeline(parcelId));
    }
}
