package com.rodie.parcel.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @Column(unique = true, nullable = false)
    private Long id;

    @PrePersist
    public void generateId() {
        if (id == null) {
            id = ThreadLocalRandom.current().nextLong(
                    1_000_000_000_000_000L,
                    10_000_000_000_000_000L
            );
        }
    }

    @Column(unique = false)
    private String username;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String password;

    @Column(name = "display_name")
    private String displayName;

    @Column(unique = true)
    private String mobile;

    @Column(name = "photo_url", columnDefinition = "TEXT")
    private String photoURL;

    @Column(name = "base_location")
    private String baseLocation;

    @Column(name = "last_login")
    private java.time.LocalDateTime lastLogin;

    @Builder.Default
    @Column(name = "email_verified_status")
    private String emailVerifiedStatus = "pending";

    @Builder.Default
    @Column(name = "mobile_verified_status")
    private String mobileVerifiedStatus = "pending";

    @Builder.Default
    @Column(name = "traveler_verified")
    private Boolean travelerVerified = false;

    @Builder.Default
    @Column(name = "traveler_verification_status")
    private String travelerVerificationStatus = "NOT_SUBMITTED"; // NOT_SUBMITTED, PENDING, UNDER_REVIEW, APPROVED, REJECTED

    @Builder.Default
    @Column(name = "is_active")
    private Boolean isActive = true;

    @Column(name = "role_id")
    private Long roleId;

    @Column(name = "google_id")
    private String googleId;

    @Builder.Default
    @Column(name = "auth_provider")
    private String authProvider = "LOCAL";

    @Builder.Default
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, fetch = FetchType.EAGER, orphanRemoval = true)
    private Set<UserRole> userRoles = new HashSet<>();

    /**
     * Convenience accessor — returns the Role objects from userRoles.
     */
    public List<Role> getRoles() {
        return userRoles.stream()
                .map(UserRole::getRole)
                .collect(Collectors.toList());
    }

    public java.util.Map<String, String> getVerification() {
        java.util.Map<String, String> verification = new java.util.HashMap<>();
        verification.put("email", emailVerifiedStatus != null ? emailVerifiedStatus : "pending");
        verification.put("mobile", mobileVerifiedStatus != null ? mobileVerifiedStatus : "pending");
        verification.put("traveler", travelerVerificationStatus != null ? travelerVerificationStatus : "NOT_SUBMITTED");
        return verification;
    }
}
