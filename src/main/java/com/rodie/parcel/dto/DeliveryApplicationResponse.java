package com.rodie.parcel.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryApplicationResponse {
    private String applicationId;
    private String parcelId;
    private String routeId;
    private Long travelerId;
    private String travelerName;
    private String travelerPhoto;
    private Boolean travelerVerified;
    private String travelerVerificationStatus;
    private Double rating;
    private Integer totalReviews;
    private Integer completedDeliveries;
    private String vehicleType;
    private Double routeDistanceKm;
    private String parcelPrice;
    private String routeFrom;
    private String routeTo;
    private String travelDate;
    private String status;
    private String appliedAt;
}
