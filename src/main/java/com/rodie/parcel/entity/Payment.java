package com.rodie.parcel.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "payments", indexes = {
        @Index(name = "idx_payments_parcel_id", columnList = "parcel_id"),
        @Index(name = "idx_payments_sender_id", columnList = "sender_id"),
        @Index(name = "idx_payments_traveler_id", columnList = "traveler_id"),
        @Index(name = "idx_payments_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "payment_id", unique = true, nullable = false)
    private String paymentId;

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "parcel_id", nullable = false, unique = true)
    private Parcel parcel;

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "delivery_id")
    private Delivery delivery;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "traveler_id", nullable = false)
    private User traveler;

    @Column(nullable = false)
    private Double amount;

    @Builder.Default
    @Column(name = "platform_fee")
    private Double platformFee = 0.0;

    @Column(name = "traveler_amount")
    private Double travelerAmount;

    @Builder.Default
    @Column(nullable = false)
    private String currency = "INR";

    @Column(name = "payment_method")
    private String paymentMethod; // CARD, CASH, UPI, WALLET, NETBANKING

    @Column(name = "transaction_reference")
    private String transactionReference;

    @Builder.Default
    @Column(nullable = false)
    private String status = "PENDING"; // PENDING, ESCROWED, DISBURSED, REFUNDED, FAILED

    @Builder.Default
    @Column(name = "sender_paid", nullable = false)
    private Boolean senderPaid = false;

    @Builder.Default
    @Column(name = "traveler_paid", nullable = false)
    private Boolean travelerPaid = false;

    @Builder.Default
    @Column(name = "payout_status", nullable = false)
    private String payoutStatus = "NOT_PAID"; // NOT_PAID, ESCROW_HELD, PAID, REFUNDED

    @Column(name = "payout_reference")
    private String payoutReference;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "disbursed_at")
    private LocalDateTime disbursedAt;

    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    @Builder.Default
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void setLastUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
