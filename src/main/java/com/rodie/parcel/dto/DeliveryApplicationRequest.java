package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryApplicationRequest {

    @NotBlank(message = "Parcel ID is required")
    private String parcelId;

    @NotBlank(message = "Route ID is required")
    private String routeId;
}
