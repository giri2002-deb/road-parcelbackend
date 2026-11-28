package com.rodie.parcel.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TravelerEarningsResponse {
    private Long travelerId;
    private String travelerName;
    private String currency;
    private Double totalEarned; // Sum of DISBURSED (travelerPaid = true)
    private Double pendingEscrow; // Sum of ESCROWED (senderPaid = true, awaiting delivery completion)
    private Double awaitingSenderPayment; // Sum of PENDING (accepted, waiting for sender payment)
    private Integer totalTransactions;
    private Integer paidCount;
    private Integer escrowedCount;
    private Integer pendingCount;
    private List<PaymentResponse> payments;
}
