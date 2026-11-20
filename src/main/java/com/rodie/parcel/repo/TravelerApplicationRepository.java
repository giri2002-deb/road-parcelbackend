package com.rodie.parcel.repo;

import com.rodie.parcel.entity.TravelerApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TravelerApplicationRepository extends JpaRepository<TravelerApplication, Long> {
    Optional<TravelerApplication> findByUserId(Long userId);
    List<TravelerApplication> findByStatus(String status);
    org.springframework.data.domain.Page<TravelerApplication> findByStatus(String status, org.springframework.data.domain.Pageable pageable);
}
