package com.rodie.parcel.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RouteParcelSearchRequest {
    @JsonAlias({"from", "fromRegion", "source", "origin", "pickupLocation"})
    private String fromLocation;

    @JsonAlias({"to", "toRegion", "destination", "target", "deliveryLocation"})
    private String toLocation;

    @JsonAlias({"fromLatitude", "sourceLat", "pickupLat"})
    private Double fromLat;

    @JsonAlias({"fromLongitude", "sourceLng", "pickupLng"})
    private Double fromLng;

    @JsonAlias({"toLatitude", "destinationLat", "destLat"})
    private Double toLat;

    @JsonAlias({"toLongitude", "destinationLng", "destLng"})
    private Double toLng;

    @JsonAlias({"currentLatitude"})
    private Double currentLat;

    @JsonAlias({"currentLongitude"})
    private Double currentLng;

    private String travelDate; // YYYY-MM-DD
    private String vehicleType;
    private Double availableWeight;

    @JsonAlias({"radiusKm", "radius", "corridorKm"})
    private Double corridorRadiusKm;

    private Double pickupRadiusKm;
    private Double deliveryRadiusKm;
    private Double maxDetourKm;
    private Boolean includeDetourMatches;
}
