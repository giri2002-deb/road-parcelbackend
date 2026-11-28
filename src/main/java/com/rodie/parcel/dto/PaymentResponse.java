package com.rodie.parcel.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PaymentResponse {
    private String id;
    private String paymentId;
    private String parcelId;
    private String parcelStatus;
    private String deliveryId;
    private String deliveryStatus;
    private Long senderId;
    private String senderName;
    private Long travelerId;
    private String travelerName;
    private Double amount;
    private Double platformFee;
    private Double travelerAmount;
    private String currency;
    private String method;
    private String transactionReference;
    private String status; // PENDING, ESCROWED, DISBURSED, REFUNDED, FAILED
    private Boolean senderPaid;
    private Boolean travelerPaid;
    private String payoutStatus; // NOT_PAID, ESCROW_HELD, PAID, REFUNDED
    private String payoutReference;
    private String paidAt;
    private String disbursedAt;
    private String refundedAt;
    private String createdAt;
}
