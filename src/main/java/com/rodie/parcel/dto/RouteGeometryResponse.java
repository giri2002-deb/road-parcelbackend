package com.rodie.parcel.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RouteGeometryResponse {
    private Double fromLat;
    private Double fromLng;
    private Double toLat;
    private Double toLng;
    private Double distanceKm;
    private Double durationMinutes;
    private String geometrySource; // OSRM, GOOGLE_DIRECTIONS, GEODESIC_FALLBACK
    private List<GeoPointDto> points;
}
