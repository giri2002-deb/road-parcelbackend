package com.rodie.parcel.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TravelerResponse {
    private String travelerId;
    private String name;
    private String profileImage;
    private Double rating;
    private TravelRouteDto travelRoute;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TravelRouteDto {
        private String from;
        private String to;
        private String travelDate;
    }
}
