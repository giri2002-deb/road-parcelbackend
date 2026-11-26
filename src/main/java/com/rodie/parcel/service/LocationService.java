package com.rodie.parcel.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rodie.parcel.dto.LocationSearchResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class LocationService {

    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${google.maps.api-key:}")
    private String googleMapsApiKey;

    private static final String NOMINATIM_SEARCH_URL = "https://nominatim.openstreetmap.org/search";
    private static final String NOMINATIM_REVERSE_URL = "https://nominatim.openstreetmap.org/reverse";
    private static final String GOOGLE_GEOCODE_URL = "https://maps.googleapis.com/maps/api/geocode/json";

    /**
     * Searches locations by text query and returns matching results with latitude and longitude.
     * Uses Google Maps Geocoding API if an API key is configured; otherwise uses free OpenStreetMap Nominatim.
     */
    public List<LocationSearchResponse> searchLocations(String query, int limit) {
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Search query is required");
        }
        int safeLimit = Math.max(1, Math.min(limit, 15));

        if (googleMapsApiKey != null && !googleMapsApiKey.isBlank()) {
            return searchWithGoogleMaps(query.trim(), safeLimit);
        }
        return searchWithNominatim(query.trim(), safeLimit);
    }

    /**
     * Reverse geocodes latitude and longitude to a human-readable location.
     */
    public LocationSearchResponse reverseGeocode(Double lat, Double lng) {
        if (lat == null || lng == null) {
            throw new IllegalArgumentException("Latitude and longitude are required");
        }
        if (googleMapsApiKey != null && !googleMapsApiKey.isBlank()) {
            return reverseWithGoogleMaps(lat, lng);
        }
        return reverseWithNominatim(lat, lng);
    }

    private List<LocationSearchResponse> searchWithNominatim(String query, int limit) {
        String url = UriComponentsBuilder.fromHttpUrl(NOMINATIM_SEARCH_URL)
                .queryParam("q", query)
                .queryParam("format", "json")
                .queryParam("addressdetails", 1)
                .queryParam("limit", limit)
                .toUriString();

        ResponseEntity<String> response = restTemplate.exchange(
                url, HttpMethod.GET, nominatimEntity(), String.class);

        List<LocationSearchResponse> results = new ArrayList<>();
        try {
            JsonNode root = objectMapper.readTree(response.getBody());
            if (root != null && root.isArray()) {
                for (JsonNode item : root) {
                    results.add(parseNominatimNode(item));
                }
            }
        } catch (Exception e) {
            log.error("Failed to parse Nominatim search response", e);
            throw new IllegalStateException("Failed to fetch location results");
        }
        return results;
    }

    private LocationSearchResponse reverseWithNominatim(Double lat, Double lng) {
        String url = UriComponentsBuilder.fromHttpUrl(NOMINATIM_REVERSE_URL)
                .queryParam("lat", lat)
                .queryParam("lon", lng)
                .queryParam("format", "json")
                .queryParam("addressdetails", 1)
                .toUriString();

        ResponseEntity<String> response = restTemplate.exchange(
                url, HttpMethod.GET, nominatimEntity(), String.class);

        try {
            JsonNode root = objectMapper.readTree(response.getBody());
            if (root == null || root.has("error")) {
                throw new IllegalArgumentException("Location not found for given coordinates");
            }
            return parseNominatimNode(root);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to parse Nominatim reverse response", e);
            throw new IllegalStateException("Failed to reverse geocode coordinates");
        }
    }

    private List<LocationSearchResponse> searchWithGoogleMaps(String query, int limit) {
        String url = UriComponentsBuilder.fromHttpUrl(GOOGLE_GEOCODE_URL)
                .queryParam("address", query)
                .queryParam("key", googleMapsApiKey)
                .toUriString();

        String body = restTemplate.getForObject(url, String.class);
        List<LocationSearchResponse> results = new ArrayList<>();
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode items = root.path("results");
            if (items.isArray()) {
                for (int i = 0; i < items.size() && results.size() < limit; i++) {
                    results.add(parseGoogleNode(items.get(i)));
                }
            }
        } catch (Exception e) {
            log.error("Failed to parse Google Maps search response", e);
            throw new IllegalStateException("Failed to fetch location results");
        }
        return results;
    }

    private LocationSearchResponse reverseWithGoogleMaps(Double lat, Double lng) {
        String url = UriComponentsBuilder.fromHttpUrl(GOOGLE_GEOCODE_URL)
                .queryParam("latlng", lat + "," + lng)
                .queryParam("key", googleMapsApiKey)
                .toUriString();

        String body = restTemplate.getForObject(url, String.class);
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode items = root.path("results");
            if (!items.isArray() || items.isEmpty()) {
                throw new IllegalArgumentException("Location not found for given coordinates");
            }
            return parseGoogleNode(items.get(0));
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to parse Google Maps reverse response", e);
            throw new IllegalStateException("Failed to reverse geocode coordinates");
        }
    }

    private HttpEntity<Void> nominatimEntity() {
        HttpHeaders headers = new HttpHeaders();
        headers.set("User-Agent", "RoadParcelApp/1.0");
        headers.set("Accept", "application/json");
        return new HttpEntity<>(headers);
    }

    private LocationSearchResponse parseNominatimNode(JsonNode node) {
        JsonNode addr = node.path("address");
        String city = firstNonBlank(
                addr.path("city").asText(null),
                addr.path("town").asText(null),
                addr.path("village").asText(null),
                addr.path("county").asText(null)
        );
        return LocationSearchResponse.builder()
                .name(node.path("name").asText(city))
                .displayName(node.path("display_name").asText(null))
                .latitude(node.hasNonNull("lat") ? Double.parseDouble(node.get("lat").asText()) : null)
                .longitude(node.hasNonNull("lon") ? Double.parseDouble(node.get("lon").asText()) : null)
                .city(city)
                .state(addr.path("state").asText(null))
                .country(addr.path("country").asText(null))
                .postcode(addr.path("postcode").asText(null))
                .build();
    }

    private LocationSearchResponse parseGoogleNode(JsonNode node) {
        JsonNode loc = node.path("geometry").path("location");
        String city = null;
        String state = null;
        String country = null;
        String postcode = null;
        for (JsonNode comp : node.path("address_components")) {
            for (JsonNode type : comp.path("types")) {
                String t = type.asText();
                if ("locality".equals(t) && city == null) city = comp.path("long_name").asText(null);
                if ("administrative_area_level_1".equals(t) && state == null) state = comp.path("long_name").asText(null);
                if ("country".equals(t) && country == null) country = comp.path("long_name").asText(null);
                if ("postal_code".equals(t) && postcode == null) postcode = comp.path("long_name").asText(null);
            }
        }
        String formatted = node.path("formatted_address").asText(null);
        return LocationSearchResponse.builder()
                .name(city != null ? city : formatted)
                .displayName(formatted)
                .latitude(loc.hasNonNull("lat") ? loc.get("lat").asDouble() : null)
                .longitude(loc.hasNonNull("lng") ? loc.get("lng").asDouble() : null)
                .city(city)
                .state(state)
                .country(country)
                .postcode(postcode)
                .build();
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }
}
