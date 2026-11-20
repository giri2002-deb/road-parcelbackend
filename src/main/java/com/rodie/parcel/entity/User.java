package com.rodie.parcel.entity;

import jakarta.persistence.*;
import lombok.*;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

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

    @Column(name = "last_login")
    private java.time.LocalDateTime lastLogin;

    @Builder.Default
    @Column(name = "email_verified_status")
    private String emailVerifiedStatus = "pending";

    @Builder.Default
    @Column(name = "mobile_verified_status")
    private String mobileVerifiedStatus = "pending";

    @Builder.Default
    @Column(name = "is_active")
    private Boolean isActive = true;

    @Builder.Default
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private Set<UserRole> userRoles = new HashSet<>();

    @Transient
    public Set<Role> getRoles() {
        if (userRoles == null) return new HashSet<>();
        return userRoles.stream()
                .filter(ur -> "APPROVED".equals(ur.getStatus()))
                .map(UserRole::getRole)
                .collect(java.util.stream.Collectors.toSet());
    }

    public java.util.Map<String, String> getVerification() {
        java.util.Map<String, String> verification = new java.util.HashMap<>();
        verification.put("email", emailVerifiedStatus != null ? emailVerifiedStatus : "pending");
        verification.put("mobile", mobileVerifiedStatus != null ? mobileVerifiedStatus : "pending");
        return verification;
    }
}
