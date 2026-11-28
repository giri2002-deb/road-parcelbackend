package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateReceiverRequest {

    private String receiverName;

    @NotBlank(message = "Receiver mobile is required")
    private String receiverMobile;
}
