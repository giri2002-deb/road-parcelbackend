package com.rodie.parcel.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "parcels", indexes = {
        @Index(name = "idx_parcels_status", columnList = "status"),
        @Index(name = "idx_parcels_pickup_coords", columnList = "pickup_lat, pickup_lng"),
        @Index(name = "idx_parcels_dest_coords", columnList = "destination_lat, destination_lng")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Parcel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "parcel_id", unique = true, nullable = false)
    private String parcelId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @Column(name = "receiver_name", nullable = false)
    private String receiverName;

    @Column(name = "receiver_mobile", nullable = false)
    private String receiverMobile;

    @Column(name = "pickup_region")
    private String pickupRegion;

    @Column(name = "pickup_address")
    private String pickupAddress;

    @Column(name = "delivery_region")
    private String deliveryRegion;

    @Column(name = "delivery_address")
    private String deliveryAddress;

    @Column(name = "package_type")
    private String packageType;

    @Column(nullable = false)
    private Double weight;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private String status; // CREATED, AVAILABLE, ASSIGNED, COMPLETED, CANCELLED

    @Column(name = "delivery_date", nullable = false)
    private LocalDate deliveryDate;

    @Column(name = "pickup_date")
    private LocalDate pickupDate;

    @Builder.Default
    @Column(name = "verification_status")
    private String verificationStatus = "APPROVED";

    @Column(name = "delivery_otp")
    private String deliveryOtp;

    @Column(name = "delivery_distance")
    private String distance;

    @Column(name = "price")
    private String priceAmount;

    @Builder.Default
    @Column(name = "payment_status")
    private String paymentStatus = "UNPAID"; // UNPAID, PENDING, ESCROWED, DISBURSED, REFUNDED

    @Column(name = "title")
    private String title;

    @Column(name = "size")
    private String size;

    @Column(name = "pickup_lat")
    private Double pickupLat;

    @Column(name = "pickup_lng")
    private Double pickupLng;

    @Column(name = "destination_lat")
    private Double destinationLat;

    @Column(name = "destination_lng")
    private Double destinationLng;


    @Builder.Default
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void setLastUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
