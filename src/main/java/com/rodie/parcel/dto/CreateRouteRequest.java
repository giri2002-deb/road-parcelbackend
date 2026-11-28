package com.rodie.parcel.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateRouteRequest {

    @JsonAlias({"from", "fromLocation", "source", "origin"})
    private String fromRegion;

    @JsonAlias({"to", "toLocation", "destination", "target"})
    private String toRegion;

    private String fromAddress;

    private String toAddress;

    @NotBlank(message = "Travel date is required")
    private String travelDate; // "2026-08-28"

    @NotNull(message = "Available weight is required")
    @JsonAlias({"weight", "capacityKg"})
    private Double availableWeight;

    @JsonAlias({"fromLatitude", "sourceLat"})
    private Double fromLat;

    @JsonAlias({"fromLongitude", "sourceLng"})
    private Double fromLng;

    @JsonAlias({"toLatitude", "destinationLat", "destLat"})
    private Double toLat;

    @JsonAlias({"toLongitude", "destinationLng", "destLng"})
    private Double toLng;

    private Double currentLat;
    private Double currentLng;
    private String vehicleType;
}
