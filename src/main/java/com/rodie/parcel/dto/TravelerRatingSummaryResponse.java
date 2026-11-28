package com.rodie.parcel.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TravelerRatingSummaryResponse {
    private Long travelerId;
    private String travelerName;
    private String travelerPhoto;
    private Boolean travelerVerified;
    private Double averageRating;
    private Integer totalReviews;
    private Integer completedDeliveries;
    private Map<Integer, Long> ratingBreakdown;
    private List<ReviewResponse> reviews;
}
