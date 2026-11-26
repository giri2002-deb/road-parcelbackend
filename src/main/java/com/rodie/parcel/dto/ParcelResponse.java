package com.rodie.parcel.dto;

import lombok.*;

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
    private String pickupOtp;
    private String deliveryOtp;
    private AssignedTraveler assignedTraveler;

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
