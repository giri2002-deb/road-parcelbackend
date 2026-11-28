package com.rodie.parcel.dto;

import lombok.*;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ParcelResponse {
    private String parcelId;
    private String pickupLocation;
    private String deliveryLocation;
    private String parcelType;
    private Double weight;
    private String description;
    private String receiverName;
    private String receiverMobile;
    private String deliveryDate;
    private String status;
    private String senderId;

    // New order fields
    private String title;
    private String size;
    private Double pickupLat;
    private Double pickupLng;
    private Double destinationLat;
    private Double destinationLng;
    private String distance;
    private String price;

    // Receiver user info (resolved from mobile)
    private String receiverId;
    private Long receiverRoleId;

    // Delivery info
    private String deliveryOtp;
    private AssignedTraveler assignedTraveler;

    // Geolocation search distances & tracking timeline list
    private Double pickupDistanceKm;
    private Double deliveryDistanceKm;
    private Double distanceFromRouteKm;
    private Double estimatedDetourKm;
    private Double matchScore;
    private String matchType;
    private String pickupDate;
    private String verificationStatus;
    private String senderName;
    private String senderMobile;
    private Boolean canApply;
    private Boolean alreadyApplied;
    private String paymentStatus;
    private Boolean senderPaid;
    private Boolean travelerPaid;
    private String paymentId;
    private String payoutStatus;
    private Boolean ratingSubmitted;
    private Integer myRating;
    private Integer applicationCount;
    private List<TrackingResponse.TrackingEventDetail> trackingEvents;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class AssignedTraveler {
        private String id;
        private String name;
        private String mobile;
        private String profileImage;
        private Double rating;
    }
}
