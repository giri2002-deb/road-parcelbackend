package com.rodie.parcel.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RouteMatchedParcelResponse {
    private String parcelId;
    private String title;
    private String parcelType;
    private String description;

    private String pickupLocation;
    private String pickupRegion;
    private String pickupAddress;
    private Double pickupLat;
    private Double pickupLng;

    private String deliveryLocation;
    private String deliveryRegion;
    private String deliveryAddress;
    private Double destinationLat;
    private Double destinationLng;

    private Double distanceFromRouteKm;
    private Double deliveryDistanceFromRouteKm;
    private Double pickupDistanceFromOriginKm;
    private Double deliveryDistanceFromDestinationKm;
    private Double pickupToDeliveryDistanceKm;
    private Double estimatedDetourKm;

    private Double weight;
    private String size;
    private String rewardAmount;
    private String pickupDate;
    private String deliveryDeadline;
    private String status;
    private String verificationStatus;

    private Double matchScore;
    private String matchType; // ON_ROUTE_CORRIDOR, NEAR_ORIGIN, NEAR_DESTINATION, DETOUR_COMPATIBLE
    private Boolean canApply;
    private Boolean alreadyApplied;

    private SenderInfo sender;
    private List<TrackingResponse.TrackingEventDetail> trackingEvents;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class SenderInfo {
        private String id;
        private String name;
        private String mobile;
        private String profileImage;
        private String emailVerifiedStatus;
        private String mobileVerifiedStatus;
    }
}
