package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TravelerProfileRequest {

    @NotBlank(message = "Provider type is required")
    private String providerType; // INDIVIDUAL, AGENCY

    @NotBlank(message = "Transport mode is required")
    private String transportMode; // BIKE, CAR, etc.

    private String vehicleNumber;
    private String idProofUrl;
    private String currentRegionId;
    private Boolean isAvailable;
}
