package com.rodie.parcel.repo;

import com.rodie.parcel.entity.TrackingEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrackingEventRepository extends JpaRepository<TrackingEvent, Long> {
    List<TrackingEvent> findByParcelParcelIdOrderByCreatedAtAsc(String parcelId);
    List<TrackingEvent> findByParcelIdOrderByCreatedAtAsc(Long parcelId);
}
