package com.rodie.parcel.repo;

import com.rodie.parcel.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByReviewedUserId(Long reviewedUserId);
    List<Review> findByReviewedUserIdOrderByCreatedAtDesc(Long reviewedUserId);
    List<Review> findByReviewerIdOrderByCreatedAtDesc(Long reviewerId);
    Optional<Review> findByParcelParcelId(String parcelId);
    Optional<Review> findByParcelParcelIdAndReviewerId(String parcelId, Long reviewerId);
    boolean existsByParcelParcelIdAndReviewerId(String parcelId, Long reviewerId);
}
