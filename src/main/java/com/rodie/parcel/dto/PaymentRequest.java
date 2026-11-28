package com.rodie.parcel.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentRequest {

    private String parcelId;

    @NotBlank(message = "Payment method is required")
    private String paymentMethod; // CARD, CASH, UPI, WALLET, NETBANKING

    private Double amount;
    private String transactionReference;
}
