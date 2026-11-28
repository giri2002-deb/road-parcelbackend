package com.rodie.parcel.repo;

import com.rodie.parcel.entity.TravelerDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TravelerDocumentRepository extends JpaRepository<TravelerDocument, Long> {
    @Query("SELECT d FROM TravelerDocument d WHERE d.user.id = :userId")
    List<TravelerDocument> findByUserId(@Param("userId") Long userId);
    List<TravelerDocument> findByVerificationStatus(String status);
    org.springframework.data.domain.Page<TravelerDocument> findByVerificationStatus(String status, org.springframework.data.domain.Pageable pageable);
}
