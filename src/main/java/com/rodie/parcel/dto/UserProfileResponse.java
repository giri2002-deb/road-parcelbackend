package com.rodie.parcel.dto;

import lombok.*;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserProfileResponse {
    private String userId;
    private String name;
    private String profileImage;
    private Double rating;
    private Integer completedDeliveries;
    private Integer totalRoutes;
    private String currentRoute;
    private List<ReviewDetail> reviews;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ReviewDetail {
        private String reviewerName;
        private Integer rating;
        private String comment;
        private String createdAt;
    }
}
