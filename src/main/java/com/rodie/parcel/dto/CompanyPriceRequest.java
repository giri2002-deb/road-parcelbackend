package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyPriceRequest {

    @NotNull(message = "Price per km is required")
    @Positive(message = "Price per km must be positive")
    private Double pricePerKm;

    private Double baseFare;

    private String currency;
}
