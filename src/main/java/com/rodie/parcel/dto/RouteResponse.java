package com.rodie.parcel.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RouteResponse {
    private String routeId;
    private Long travelerId;
    private String fromRegion;
    private String toRegion;
    private String travelDate;
    private Double availableWeight;
    private String status;
    private String createdAt;
}
