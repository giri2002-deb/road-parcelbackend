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
    private Double rating;
    private Integer completedDeliveries;
    private String routeFrom;
    private String routeTo;
    private String travelDate;
    private String status;
    private String appliedAt;
}
