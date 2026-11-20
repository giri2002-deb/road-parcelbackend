package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryConfirmationRequest {

    @NotBlank(message = "Receiver name is required")
    private String receiverName;

    @NotBlank(message = "Receiver phone number is required")
    private String receiverPhone;

    private String receiverSignatureUrl;
    private String receiverPhotoUrl;
    private Integer feedbackRating;
    private String feedbackText;
}
