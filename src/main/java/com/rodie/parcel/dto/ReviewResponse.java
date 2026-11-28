package com.rodie.parcel.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReviewResponse {
    private Long id;
    private String parcelId;
    private String deliveryId;
    private Long reviewerId;
    private String reviewerName;
    private Long travelerId;
    private String travelerName;
    private String travelerPhoto;
    private Integer rating;
    private String comment;
    private Double travelerAverageRating;
    private Integer totalReviews;
    private Boolean rated;
    private String createdAt;
}
