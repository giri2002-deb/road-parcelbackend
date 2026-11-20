package com.rodie.parcel.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "routes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Route {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "route_id", unique = true, nullable = false)
    private String routeId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "traveler_id", nullable = false)
    private User traveler;

    @Column(name = "from_region", nullable = false)
    private String fromRegion;

    @Column(name = "to_region", nullable = false)
    private String toRegion;

    @Column(name = "travel_date", nullable = false)
    private LocalDate travelDate;

    @Column(name = "available_weight", nullable = false)
    private Double availableWeight;

    @Column(nullable = false)
    private String status; // ACTIVE, COMPLETED, CANCELLED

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
