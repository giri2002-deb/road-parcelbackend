package com.rodie.parcel.controller;

import com.rodie.parcel.dto.ReviewRequest;
import com.rodie.parcel.dto.ReviewResponse;
import com.rodie.parcel.dto.TravelerRatingSummaryResponse;
import com.rodie.parcel.service.ReviewService;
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
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "Review & Rating Controller", description = "APIs for sender rating travelers based on parcels and viewing traveler ratings")
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    @Operation(summary = "Rate traveler for a parcel", description = "Allows the parcel sender to rate the assigned traveler after delivery completion.")
    public ResponseEntity<ReviewResponse> createReview(
            @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviewService.rateTravelerForParcel(request.getParcelId(), request, principal.getUsername()));
    }

    @PostMapping("/parcel/{parcelId}")
    @PreAuthorize("hasAnyRole('1', 'SENDER')")
    @Operation(summary = "Rate traveler by parcel ID", description = "Allows the parcel sender to submit a 1-5 rating and comment for the traveler who delivered the parcel.")
    public ResponseEntity<ReviewResponse> rateTravelerForParcel(
            @PathVariable String parcelId,
            @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviewService.rateTravelerForParcel(parcelId, request, principal.getUsername()));
    }

    @GetMapping("/parcel/{parcelId}")
    @Operation(summary = "Get rating for a parcel", description = "Retrieves the traveler rating submitted for a specific parcel.")
    public ResponseEntity<ReviewResponse> getParcelRating(
            @PathVariable String parcelId,
            @AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(reviewService.getParcelRating(parcelId, principal.getUsername()));
    }

    @GetMapping("/traveler/{travelerId}")
    @Operation(summary = "Get traveler ratings summary", description = "Retrieves average rating, rating breakdown, and all reviews for a traveler.")
    public ResponseEntity<TravelerRatingSummaryResponse> getTravelerRatings(@PathVariable String travelerId) {
        return ResponseEntity.ok(reviewService.getTravelerRatings(travelerId));
    }

    @GetMapping("/my")
    @Operation(summary = "Get my reviews", description = "Retrieves reviews given (for senders) or received (for travelers) for the current user.")
    public ResponseEntity<List<ReviewResponse>> getMyReviews(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(reviewService.getMyReviews(principal.getUsername()));
    }

    @GetMapping("/given")
    @Operation(summary = "Get reviews given by current user", description = "Retrieves all traveler ratings submitted by the logged-in sender.")
    public ResponseEntity<List<ReviewResponse>> getReviewsGiven(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(reviewService.getReviewsGiven(principal.getUsername()));
    }

    @GetMapping("/received")
    @Operation(summary = "Get reviews received by current user", description = "Retrieves all ratings received by the logged-in traveler.")
    public ResponseEntity<List<ReviewResponse>> getReviewsReceived(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(reviewService.getReviewsReceived(principal.getUsername()));
    }
}
