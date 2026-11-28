package com.rodie.parcel.repo;

import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ParcelRepository extends JpaRepository<Parcel, Long> {
    Optional<Parcel> findByParcelId(String parcelId);
    List<Parcel> findBySender(User sender);
    List<Parcel> findByStatus(String status);
    
    List<Parcel> findByPickupRegionIgnoreCaseAndDeliveryRegionIgnoreCaseAndStatus(
            String pickupRegion,
            String deliveryRegion,
            String status
    );

    List<Parcel> findByReceiverMobile(String mobile);

    @Query("""
            SELECT p FROM Parcel p
            WHERE p.status = 'AVAILABLE'
              AND (p.verificationStatus IS NULL OR UPPER(p.verificationStatus) IN ('APPROVED', 'VERIFIED'))
              AND (p.deliveryDate IS NULL OR p.deliveryDate >= :minDate)
              AND p.pickupLat IS NOT NULL AND p.pickupLng IS NOT NULL
              AND p.pickupLat BETWEEN :minLat AND :maxLat
              AND p.pickupLng BETWEEN :minLng AND :maxLng
            """)
    List<Parcel> findAvailableInPickupBoundingBox(
            @Param("minLat") Double minLat,
            @Param("maxLat") Double maxLat,
            @Param("minLng") Double minLng,
            @Param("maxLng") Double maxLng,
            @Param("minDate") LocalDate minDate
    );

    @Query("""
            SELECT p FROM Parcel p
            WHERE p.status = 'AVAILABLE'
              AND (p.verificationStatus IS NULL OR UPPER(p.verificationStatus) IN ('APPROVED', 'VERIFIED'))
              AND (p.deliveryDate IS NULL OR p.deliveryDate >= :minDate)
              AND p.destinationLat IS NOT NULL AND p.destinationLng IS NOT NULL
              AND p.destinationLat BETWEEN :minLat AND :maxLat
              AND p.destinationLng BETWEEN :minLng AND :maxLng
            """)
    List<Parcel> findAvailableInDeliveryBoundingBox(
            @Param("minLat") Double minLat,
            @Param("maxLat") Double maxLat,
            @Param("minLng") Double minLng,
            @Param("maxLng") Double maxLng,
            @Param("minDate") LocalDate minDate
    );

    @Query("""
            SELECT p FROM Parcel p
            WHERE p.status = 'AVAILABLE'
              AND (p.verificationStatus IS NULL OR UPPER(p.verificationStatus) IN ('APPROVED', 'VERIFIED'))
              AND (p.deliveryDate IS NULL OR p.deliveryDate >= :minDate)
              AND (
                    (p.pickupLat BETWEEN :minLat AND :maxLat AND p.pickupLng BETWEEN :minLng AND :maxLng)
                 OR (p.destinationLat BETWEEN :minLat AND :maxLat AND p.destinationLng BETWEEN :minLng AND :maxLng)
              )
            """)
    List<Parcel> findAvailableInEndpointBoundingBox(
            @Param("minLat") Double minLat,
            @Param("maxLat") Double maxLat,
            @Param("minLng") Double minLng,
            @Param("maxLng") Double maxLng,
            @Param("minDate") LocalDate minDate
    );

    @Query("""
            SELECT p FROM Parcel p
            WHERE p.status = 'AVAILABLE'
              AND (p.verificationStatus IS NULL OR UPPER(p.verificationStatus) IN ('APPROVED', 'VERIFIED'))
              AND (p.deliveryDate IS NULL OR p.deliveryDate >= :minDate)
              AND (p.pickupLat IS NULL OR p.pickupLng IS NULL OR p.destinationLat IS NULL OR p.destinationLng IS NULL)
            """)
    List<Parcel> findAvailableWithoutCoordinates(
            @Param("minDate") LocalDate minDate
    );
}
