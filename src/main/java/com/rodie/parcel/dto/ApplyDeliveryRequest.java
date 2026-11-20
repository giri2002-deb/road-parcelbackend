package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplyDeliveryRequest {

    @NotBlank(message = "Route ID is required")
    private String routeId;
}
