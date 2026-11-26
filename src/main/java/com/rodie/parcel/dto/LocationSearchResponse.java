package com.rodie.parcel.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
 public class LocationSearchResponse {
    private String name;
    private String displayName;
    private Double latitude;
    private Double longitude;
    private String city;
    private String state;
    private String country;
    private String postcode;
}
