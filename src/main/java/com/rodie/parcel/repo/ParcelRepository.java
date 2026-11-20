package com.rodie.parcel.repo;

import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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
}
