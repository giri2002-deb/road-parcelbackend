package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateRouteRequest {

    @NotBlank(message = "From region is required")
    private String fromRegion;

    @NotBlank(message = "To region is required")
    private String toRegion;

    @NotBlank(message = "Travel date is required")
    private String travelDate; // "2026-08-28"

    @NotNull(message = "Available weight is required")
    private Double availableWeight;
}
