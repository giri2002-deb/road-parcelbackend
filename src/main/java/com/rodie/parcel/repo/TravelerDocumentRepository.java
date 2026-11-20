package com.rodie.parcel.repo;

import com.rodie.parcel.entity.TravelerDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TravelerDocumentRepository extends JpaRepository<TravelerDocument, Long> {
    List<TravelerDocument> findByUserId(Long userId);
    List<TravelerDocument> findByVerificationStatus(String status);
    org.springframework.data.domain.Page<TravelerDocument> findByVerificationStatus(String status, org.springframework.data.domain.Pageable pageable);
}
