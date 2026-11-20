package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AcceptApplicationRequest {

    @NotNull(message = "Accepted value must be true or false")
    private Boolean accepted;
}
