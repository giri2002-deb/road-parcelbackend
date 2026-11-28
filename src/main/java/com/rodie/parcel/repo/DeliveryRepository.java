package com.rodie.parcel.repo;

import com.rodie.parcel.entity.Delivery;
import com.rodie.parcel.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DeliveryRepository extends JpaRepository<Delivery, Long> {
    Optional<Delivery> findByDeliveryId(String deliveryId);
    Optional<Delivery> findByParcelParcelId(String parcelId);
    List<Delivery> findByTraveler(User traveler);
    List<Delivery> findByParcelSenderOrderByCreatedAtDesc(User sender);
}
