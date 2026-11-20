package com.rodie.parcel.service;

import com.rodie.parcel.dto.TrackingResponse;
import com.rodie.parcel.entity.Delivery;
import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.TrackingEvent;
import com.rodie.parcel.repo.ParcelRepository;
import com.rodie.parcel.repo.TrackingEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TrackingService {

    private final TrackingEventRepository trackingEventRepository;
    private final ParcelRepository parcelRepository;

    @Transactional
    public void logEvent(Parcel parcel, Delivery delivery, String status, String description) {
        TrackingEvent event = TrackingEvent.builder()
                .parcel(parcel)
                .delivery(delivery)
                .status(status)
                .description(description)
                .build();
        trackingEventRepository.save(event);
    }

    @Transactional(readOnly = true)
    public TrackingResponse getTrackingTimeline(String parcelId) {
        Parcel parcel = parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new IllegalArgumentException("Parcel not found"));

        List<TrackingEvent> events = trackingEventRepository.findByParcelParcelIdOrderByCreatedAtAsc(parcelId);

        List<TrackingResponse.TrackingEventDetail> details = events.stream()
                .map(e -> TrackingResponse.TrackingEventDetail.builder()
                        .status(e.getStatus())
                        .description(e.getDescription())
                        .createdAt(e.getCreatedAt().toString())
                        .build())
                .collect(Collectors.toList());

        return TrackingResponse.builder()
                .parcelId(parcel.getParcelId())
                .status(parcel.getStatus())
                .events(details)
                .build();
    }
}
