package com.rodie.parcel.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rodie.parcel.config.RouteMatchingProperties;
import com.rodie.parcel.dto.GeoPointDto;
import com.rodie.parcel.dto.RouteGeometryResponse;
import com.rodie.parcel.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Resolves actual road route geometry between two GPS coordinates using Google Directions or free OSRM,
 * falling back cleanly to an interpolated geodesic polyline when external routing is unavailable.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RouteGeometryService {

    private static final String GOOGLE_DIRECTIONS_URL = "https://maps.googleapis.com/maps/api/directions/json";

    private final ObjectMapper objectMapper;
    private final RouteMatchingProperties matchingProperties;
    private final RestTemplate restTemplate = createTimeoutRestTemplate();

    @Value("${google.maps.api-key:}")
    private String googleMapsApiKey;

    private static RestTemplate createTimeoutRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(4000);
        factory.setReadTimeout(5000);
        return new RestTemplate(factory);
    }

    public RouteGeometryResponse calculateRouteGeometry(
            Double fromLat,
            Double fromLng,
            Double toLat,
            Double toLng) {
        if (fromLat == null || fromLng == null || toLat == null || toLng == null) {
            throw new IllegalArgumentException("Source and destination latitude/longitude are required");
        }

        if (googleMapsApiKey != null && !googleMapsApiKey.isBlank()) {
            RouteGeometryResponse googleResult = fetchGoogleDirections(fromLat, fromLng, toLat, toLng);
            if (googleResult != null) {
                return googleResult;
            }
        }

        RouteGeometryResponse osrmResult = fetchOsrmRoute(fromLat, fromLng, toLat, toLng);
        if (osrmResult != null) {
            return osrmResult;
        }

        List<GeoPointDto> fallbackPoints = GeoUtils.interpolateGeodesicPolyline(fromLat, fromLng, toLat, toLng, 2.0);
        double directKm = GeoUtils.roundTwoDecimals(GeoUtils.haversineKm(fromLat, fromLng, toLat, toLng));
        double estMinutes = GeoUtils.roundTwoDecimals((directKm / 50.0) * 60.0);

        return RouteGeometryResponse.builder()
                .fromLat(fromLat)
                .fromLng(fromLng)
                .toLat(toLat)
                .toLng(toLng)
                .distanceKm(directKm)
                .durationMinutes(estMinutes)
                .geometrySource("GEODESIC_FALLBACK")
                .points(fallbackPoints)
                .build();
    }

    public String serializePoints(List<GeoPointDto> points) {
        if (points == null || points.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(points);
        } catch (Exception ex) {
            log.warn("Failed to serialize route geometry points: {}", ex.getMessage());
            return null;
        }
    }

    public List<GeoPointDto> deserializePoints(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyList();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<GeoPointDto>>() {});
        } catch (Exception ex) {
            log.warn("Failed to parse cached route geometry JSON: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private RouteGeometryResponse fetchOsrmRoute(Double fromLat, Double fromLng, Double toLat, Double toLng) {
        String baseUrl = matchingProperties.getOsrmBaseUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            return null;
        }
        String normalizedBase = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        String url = String.format(
                "%s/route/v1/driving/%s,%s;%s,%s?overview=full&geometries=geojson",
                normalizedBase, fromLng, fromLat, toLng, toLat
        );

        try {
            String body = restTemplate.getForObject(url, String.class);
            JsonNode root = objectMapper.readTree(body);
            if (!"Ok".equalsIgnoreCase(root.path("code").asText())) {
                return null;
            }
            JsonNode routes = root.path("routes");
            if (!routes.isArray() || routes.isEmpty()) {
                return null;
            }
            JsonNode primary = routes.get(0);
            JsonNode coords = primary.path("geometry").path("coordinates");
            if (!coords.isArray() || coords.size() < 2) {
                return null;
            }

            List<GeoPointDto> points = new ArrayList<>(coords.size());
            for (JsonNode pt : coords) {
                if (pt.isArray() && pt.size() >= 2) {
                    points.add(new GeoPointDto(pt.get(1).asDouble(), pt.get(0).asDouble()));
                }
            }

            double distanceKm = GeoUtils.roundTwoDecimals(primary.path("distance").asDouble(0.0) / 1000.0);
            double durationMinutes = GeoUtils.roundTwoDecimals(primary.path("duration").asDouble(0.0) / 60.0);

            return RouteGeometryResponse.builder()
                    .fromLat(fromLat)
                    .fromLng(fromLng)
                    .toLat(toLat)
                    .toLng(toLng)
                    .distanceKm(distanceKm)
                    .durationMinutes(durationMinutes)
                    .geometrySource("OSRM")
                    .points(points)
                    .build();
        } catch (Exception ex) {
            log.debug("OSRM route geometry lookup failed ({},{} -> {},{}): {}",
                    fromLat, fromLng, toLat, toLng, ex.getMessage());
            return null;
        }
    }

    private RouteGeometryResponse fetchGoogleDirections(Double fromLat, Double fromLng, Double toLat, Double toLng) {
        String url = UriComponentsBuilder.fromHttpUrl(GOOGLE_DIRECTIONS_URL)
                .queryParam("origin", fromLat + "," + fromLng)
                .queryParam("destination", toLat + "," + toLng)
                .queryParam("key", googleMapsApiKey)
                .toUriString();

        try {
            String body = restTemplate.getForObject(url, String.class);
            JsonNode root = objectMapper.readTree(body);
            if (!"OK".equalsIgnoreCase(root.path("status").asText())) {
                return null;
            }
            JsonNode routes = root.path("routes");
            if (!routes.isArray() || routes.isEmpty()) {
                return null;
            }
            JsonNode primary = routes.get(0);
            String encoded = primary.path("overview_polyline").path("points").asText(null);
            List<GeoPointDto> points = decodePolyline(encoded);
            if (points.size() < 2) {
                return null;
            }

            double totalMeters = 0.0;
            double totalSeconds = 0.0;
            for (JsonNode leg : primary.path("legs")) {
                totalMeters += leg.path("distance").path("value").asDouble(0.0);
                totalSeconds += leg.path("duration").path("value").asDouble(0.0);
            }

            return RouteGeometryResponse.builder()
                    .fromLat(fromLat)
                    .fromLng(fromLng)
                    .toLat(toLat)
                    .toLng(toLng)
                    .distanceKm(GeoUtils.roundTwoDecimals(totalMeters / 1000.0))
                    .durationMinutes(GeoUtils.roundTwoDecimals(totalSeconds / 60.0))
                    .geometrySource("GOOGLE_DIRECTIONS")
                    .points(points)
                    .build();
        } catch (Exception ex) {
            log.debug("Google Directions lookup failed: {}", ex.getMessage());
            return null;
        }
    }

    private List<GeoPointDto> decodePolyline(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return Collections.emptyList();
        }
        List<GeoPointDto> poly = new ArrayList<>();
        int index = 0;
        int len = encoded.length();
        int lat = 0;
        int lng = 0;

        while (index < len) {
            int b;
            int shift = 0;
            int result = 0;
            do {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
            } while (b >= 0x20 && index < len);
            int dlat = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
            lat += dlat;

            shift = 0;
            result = 0;
            while (index < len) {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
                if (b < 0x20) {
                    break;
                }
            }
            int dlng = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
            lng += dlng;

            poly.add(new GeoPointDto(lat / 1E5, lng / 1E5));
        }
        return poly;
    }
}
