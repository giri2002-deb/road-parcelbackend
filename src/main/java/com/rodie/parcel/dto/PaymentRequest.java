package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRequest {

    @NotBlank(message = "Payment method is required")
    private String paymentMethod; // CARD, CASH, UPI

    private Double amount;
    private String transactionReference;
}
