package com.rodie.parcel.dto;

import lombok.*;

import java.util.List;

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
    private String fromAddress;
    private String toAddress;
    private Double fromLat;
    private Double fromLng;
    private Double toLat;
    private Double toLng;
    private Double currentLat;
    private Double currentLng;
    private String vehicleType;
    private Double routeDistanceKm;
    private List<GeoPointDto> routePoints;
    private String travelDate;
    private Double availableWeight;
    private String status;
    private String createdAt;
}
