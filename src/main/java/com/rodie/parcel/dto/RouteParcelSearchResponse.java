package com.rodie.parcel.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RouteParcelSearchResponse {
    private String fromLocation;
    private String toLocation;
    private Double fromLat;
    private Double fromLng;
    private Double toLat;
    private Double toLng;
    private String travelDate;
    private String vehicleType;
    private Double routeDistanceKm;
    private Double estimatedDurationMinutes;
    private String geometrySource;
    private Double corridorRadiusKm;
    private Double pickupRadiusKm;
    private Double deliveryRadiusKm;
    private Double maxDetourKm;
    private Integer totalMatches;
    private List<GeoPointDto> routePoints;
    private List<RouteMatchedParcelResponse> parcels;
}
