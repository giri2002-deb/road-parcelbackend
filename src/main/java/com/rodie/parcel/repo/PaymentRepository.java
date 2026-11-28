package com.rodie.parcel.repo;

import com.rodie.parcel.entity.Payment;
import com.rodie.parcel.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByPaymentId(String paymentId);
    Optional<Payment> findByParcelParcelId(String parcelId);
    Optional<Payment> findByDeliveryDeliveryId(String deliveryId);
    List<Payment> findBySenderOrderByCreatedAtDesc(User sender);
    List<Payment> findByTravelerOrderByCreatedAtDesc(User traveler);
    List<Payment> findByStatusOrderByCreatedAtDesc(String status);
}
