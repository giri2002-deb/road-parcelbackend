package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegionRequest {

    @NotBlank(message = "Region ID is required")
    private String id;

    @NotBlank(message = "Region name is required")
    private String name;
}
