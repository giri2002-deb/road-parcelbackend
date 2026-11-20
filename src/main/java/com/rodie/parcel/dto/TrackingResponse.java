package com.rodie.parcel.dto;

import lombok.*;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TrackingResponse {
    private String parcelId;
    private String status;
    private List<TrackingEventDetail> events;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TrackingEventDetail {
        private String status;
        private String description;
        private String createdAt;
    }
}
