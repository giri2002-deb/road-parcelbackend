package com.rodie.parcel.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "otps")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Otp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email_or_mobile", nullable = false)
    private String emailOrMobile;

    @Column(name = "otp_code", nullable = false)
    private String otpCode;

    @Column(name = "otp_type", nullable = false)
    private String otpType; // EMAIL_VERIFICATION, PHONE_VERIFICATION, PASSWORD_RESET, DELIVERY_PICKUP, DELIVERY_COMPLETE

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Builder.Default
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
