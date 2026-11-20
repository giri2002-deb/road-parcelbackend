package com.rodie.parcel.repo;

import com.rodie.parcel.entity.DeliveryApplication;
import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface DeliveryApplicationRepository extends JpaRepository<DeliveryApplication, Long> {
    Optional<DeliveryApplication> findByApplicationId(String applicationId);
    List<DeliveryApplication> findByParcelParcelId(String parcelId);
    List<DeliveryApplication> findByParcelId(Long parcelId);
    List<DeliveryApplication> findByParcelParcelIdAndStatus(String parcelId, String status);
    Optional<DeliveryApplication> findByParcelAndTravelerAndStatus(Parcel parcel, User traveler, String status);
    Optional<DeliveryApplication> findByParcelAndTraveler(Parcel parcel, User traveler);
    List<DeliveryApplication> findByTraveler(User traveler);
}
