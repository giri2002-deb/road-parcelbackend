package com.rodie.parcel.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DistancePriceResponse {
    private Double pickupLat;
    private Double pickupLng;
    private Double destinationLat;
    private Double destinationLng;
    private Double distanceKm;
    private String distanceText;
    private Double pricePerKm;
    private Double baseFare;
    private Double totalPrice;
    private String currency;
}
