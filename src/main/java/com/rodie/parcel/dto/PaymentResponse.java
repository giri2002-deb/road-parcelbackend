package com.rodie.parcel.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentResponse {
    private String id;
    private String parcelId;
    private String senderName;
    private String travelerName;
    private Double amount;
    private String method;
    private String status;
    private String createdAt;
}
