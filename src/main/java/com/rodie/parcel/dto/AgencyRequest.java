package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AgencyRequest {

    @NotBlank(message = "Agency name is required")
    private String name;

    private String email;
    private String phone;
    private String address;
}
