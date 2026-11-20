package com.rodie.parcel.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryResponse {
    private String deliveryId;
    private String parcelId;
    private String travelerId;
    private String travelerName;
    private String travelerMobile;
    private String routeId;
    private String applicationId;
    private String status;
    private String pickupTime;
    private String startTime;
    private String completedTime;
    private String createdAt;
    private ParcelResponse parcel;
}
