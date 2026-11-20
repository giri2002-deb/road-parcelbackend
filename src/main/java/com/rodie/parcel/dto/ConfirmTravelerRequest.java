package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfirmTravelerRequest {

    @NotBlank(message = "Traveler ID is required")
    private String travelerId;

    @NotNull(message = "Confirmed status is required")
    private Boolean confirmed;
}
