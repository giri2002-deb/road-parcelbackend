package com.rodie.parcel.repo;

import com.rodie.parcel.entity.TravelerApplication;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TravelerApplicationRepository extends JpaRepository<TravelerApplication, Long> {
    Optional<TravelerApplication> findByUserId(Long userId);
    Optional<TravelerApplication> findByVerificationCode(String verificationCode);
    List<TravelerApplication> findByStatus(String status);
    Page<TravelerApplication> findByStatus(String status, Pageable pageable);
    Page<TravelerApplication> findByStatusOrderBySubmittedAtDesc(String status, Pageable pageable);
    Page<TravelerApplication> findAllByOrderBySubmittedAtDesc(Pageable pageable);
}
