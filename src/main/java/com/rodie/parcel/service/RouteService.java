package com.rodie.parcel.service;

import com.rodie.parcel.config.RouteMatchingProperties;
import com.rodie.parcel.dto.CreateRouteRequest;
import com.rodie.parcel.dto.GeoPointDto;
import com.rodie.parcel.dto.LocationSearchResponse;
import com.rodie.parcel.dto.RouteGeometryResponse;
import com.rodie.parcel.dto.RouteResponse;
import com.rodie.parcel.entity.Role;
import com.rodie.parcel.entity.Route;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.RoleRepository;
import com.rodie.parcel.repo.RouteRepository;
import com.rodie.parcel.repo.UserRepository;
import com.rodie.parcel.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RouteService {

    private final RouteRepository routeRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final LocationService locationService;
    private final RouteGeometryService routeGeometryService;
    private final RouteMatchingProperties matchingProperties;
    private final Random random = new Random();

    @Transactional
    public RouteResponse createRoute(CreateRouteRequest request, String username) {
        User traveler = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Traveler not found")));

        // Auto-assign TRAVELER role if they don't have it
        boolean hasTravelerRole = traveler.getRoles().stream()
                .anyMatch(role -> role.getName().equalsIgnoreCase("TRAVELER"));
        if (!hasTravelerRole) {
            Role travelerRole = roleRepository.findByName("TRAVELER")
                    .orElseGet(() -> roleRepository.save(Role.builder().name("TRAVELER").build()));
            traveler.getUserRoles().add(com.rodie.parcel.entity.UserRole.builder()
                    .user(traveler)
                    .role(travelerRole)
                    .status("APPROVED")
                    .approvedAt(java.time.LocalDateTime.now())
                    .build());
            if (traveler.getRoleId() == null) {
                traveler.setRoleId(travelerRole.getId() != null ? travelerRole.getId() : 2L);
            }
            userRepository.save(traveler);
            log.info("Assigned TRAVELER role to user {}", traveler.getEmail());
        }

        boolean hasFromText = hasText(request.getFromRegion()) || hasText(request.getFromAddress());
        boolean hasFromCoords = request.getFromLat() != null && request.getFromLng() != null;
        boolean hasToText = hasText(request.getToRegion()) || hasText(request.getToAddress());
        boolean hasToCoords = request.getToLat() != null && request.getToLng() != null;

        if (!hasFromText && !hasFromCoords) {
            throw new IllegalArgumentException("Source location ('fromRegion' or 'fromLat'/'fromLng') is required");
        }
        if (!hasToText && !hasToCoords) {
            throw new IllegalArgumentException("Destination location ('toRegion' or 'toLat'/'toLng') is required");
        }

        LocalDate travelDate = LocalDate.parse(request.getTravelDate());
        String dateStr = travelDate.format(DateTimeFormatter.ofPattern("yyyyMMdd"));

        // Generate unique route ID
        String routeId = "TRV" + dateStr + String.format("%04d", random.nextInt(10000));
        while (routeRepository.findByRouteId(routeId).isPresent()) {
            routeId = "TRV" + dateStr + String.format("%04d", random.nextInt(10000));
        }

        EndpointResolution endpoints = resolveRouteEndpoints(request);

        Double routeDistanceKm = null;
        String routeGeometryJson = null;
        if (endpoints.fromLat != null && endpoints.fromLng != null
                && endpoints.toLat != null && endpoints.toLng != null) {
            RouteGeometryResponse geometry = routeGeometryService.calculateRouteGeometry(
                    endpoints.fromLat, endpoints.fromLng, endpoints.toLat, endpoints.toLng);
            routeDistanceKm = geometry.getDistanceKm();
            routeGeometryJson = routeGeometryService.serializePoints(geometry.getPoints());
        }

        Route route = Route.builder()
                .routeId(routeId)
                .traveler(traveler)
                .fromRegion(endpoints.fromRegion)
                .toRegion(endpoints.toRegion)
                .fromAddress(endpoints.fromAddress)
                .toAddress(endpoints.toAddress)
                .fromLat(endpoints.fromLat)
                .fromLng(endpoints.fromLng)
                .toLat(endpoints.toLat)
                .toLng(endpoints.toLng)
                .currentLat(request.getCurrentLat())
                .currentLng(request.getCurrentLng())
                .vehicleType(request.getVehicleType())
                .routeDistanceKm(routeDistanceKm)
                .routeGeometryJson(routeGeometryJson)
                .travelDate(travelDate)
                .availableWeight(request.getAvailableWeight())
                .status("ACTIVE")
                .build();

        routeRepository.save(route);

        return mapToResponse(route);
    }

    @Transactional
    public RouteResponse updateRouteLocations(String routeId, CreateRouteRequest request, String username) {
        User traveler = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Traveler not found")));

        Route route = routeRepository.findByRouteId(routeId)
                .orElseThrow(() -> new IllegalArgumentException("Route not found: " + routeId));

        if (!route.getTraveler().getId().equals(traveler.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("You do not own this route");
        }

        CreateRouteRequest merged = CreateRouteRequest.builder()
                .fromRegion(hasText(request.getFromRegion()) ? request.getFromRegion() : route.getFromRegion())
                .toRegion(hasText(request.getToRegion()) ? request.getToRegion() : route.getToRegion())
                .fromAddress(hasText(request.getFromAddress()) ? request.getFromAddress() : route.getFromAddress())
                .toAddress(hasText(request.getToAddress()) ? request.getToAddress() : route.getToAddress())
                .fromLat(request.getFromLat() != null ? request.getFromLat() : route.getFromLat())
                .fromLng(request.getFromLng() != null ? request.getFromLng() : route.getFromLng())
                .toLat(request.getToLat() != null ? request.getToLat() : route.getToLat())
                .toLng(request.getToLng() != null ? request.getToLng() : route.getToLng())
                .currentLat(request.getCurrentLat() != null ? request.getCurrentLat() : route.getCurrentLat())
                .currentLng(request.getCurrentLng() != null ? request.getCurrentLng() : route.getCurrentLng())
                .vehicleType(hasText(request.getVehicleType()) ? request.getVehicleType() : route.getVehicleType())
                .availableWeight(request.getAvailableWeight() != null ? request.getAvailableWeight() : route.getAvailableWeight())
                .travelDate(hasText(request.getTravelDate()) ? request.getTravelDate() : route.getTravelDate().toString())
                .build();

        EndpointResolution endpoints = resolveRouteEndpoints(merged);
        route.setFromRegion(endpoints.fromRegion);
        route.setToRegion(endpoints.toRegion);
        route.setFromAddress(endpoints.fromAddress);
        route.setToAddress(endpoints.toAddress);
        route.setFromLat(endpoints.fromLat);
        route.setFromLng(endpoints.fromLng);
        route.setToLat(endpoints.toLat);
        route.setToLng(endpoints.toLng);
        route.setCurrentLat(merged.getCurrentLat());
        route.setCurrentLng(merged.getCurrentLng());
        route.setVehicleType(merged.getVehicleType());
        if (merged.getAvailableWeight() != null) {
            route.setAvailableWeight(merged.getAvailableWeight());
        }

        if (endpoints.fromLat != null && endpoints.fromLng != null
                && endpoints.toLat != null && endpoints.toLng != null) {
            RouteGeometryResponse geometry = routeGeometryService.calculateRouteGeometry(
                    endpoints.fromLat, endpoints.fromLng, endpoints.toLat, endpoints.toLng);
            route.setRouteDistanceKm(geometry.getDistanceKm());
            route.setRouteGeometryJson(routeGeometryService.serializePoints(geometry.getPoints()));
        }

        routeRepository.save(route);
        return mapToResponse(route);
    }

    @Transactional(readOnly = true)
    public List<RouteResponse> getMyRoutes(String username) {
        User traveler = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Traveler not found")));

        return routeRepository.findByTraveler(traveler).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<RouteResponse> findNearbyRoutes(Double lat, Double lng, String location, Double radiusKm) {
        double effectiveRadius = (radiusKm != null && radiusKm > 0) ? radiusKm : 25.0;
        Double resolvedLat = lat;
        Double resolvedLng = lng;
        String rawQuery = trimOrNull(location);

        if ((resolvedLat == null || resolvedLng == null) && rawQuery != null) {
            LocationSearchResponse loc = resolveLocationSafely(rawQuery, null);
            if (loc != null) {
                resolvedLat = loc.getLatitude();
                resolvedLng = loc.getLongitude();
            }
        }

        if (resolvedLat == null && resolvedLng == null && rawQuery == null) {
            throw new IllegalArgumentException("Location or coordinates ('lat', 'lng') are required");
        }

        final Double searchLat = resolvedLat;
        final Double searchLng = resolvedLng;
        LocalDate today = LocalDate.now();
        List<RouteResponse> matched = new ArrayList<>();

        for (Route route : routeRepository.findAll()) {
            if (route.getStatus() != null && !"ACTIVE".equalsIgnoreCase(route.getStatus())) {
                continue;
            }
            if (route.getTravelDate() != null && route.getTravelDate().isBefore(today)) {
                continue;
            }

            boolean matches = false;
            if (searchLat != null && searchLng != null) {
                List<GeoPointDto> points = routeGeometryService.deserializePoints(route.getRouteGeometryJson());
                if (points.size() >= 2) {
                    double[] cum = GeoUtils.cumulativeDistancesKm(points);
                    GeoUtils.PolylineProjection proj = GeoUtils.projectPointOntoPolyline(searchLat, searchLng, points, cum);
                    matches = proj.distanceFromRouteKm() <= effectiveRadius;
                } else if (route.getFromLat() != null && route.getFromLng() != null
                        && route.getToLat() != null && route.getToLng() != null) {
                    List<GeoPointDto> fallback = GeoUtils.interpolateGeodesicPolyline(
                            route.getFromLat(), route.getFromLng(), route.getToLat(), route.getToLng(), 2.0);
                    double[] cum = GeoUtils.cumulativeDistancesKm(fallback);
                    GeoUtils.PolylineProjection proj = GeoUtils.projectPointOntoPolyline(searchLat, searchLng, fallback, cum);
                    matches = proj.distanceFromRouteKm() <= effectiveRadius;
                } else {
                    if (route.getFromLat() != null && route.getFromLng() != null) {
                        matches = GeoUtils.haversineKm(searchLat, searchLng, route.getFromLat(), route.getFromLng()) <= effectiveRadius;
                    }
                    if (!matches && route.getToLat() != null && route.getToLng() != null) {
                        matches = GeoUtils.haversineKm(searchLat, searchLng, route.getToLat(), route.getToLng()) <= effectiveRadius;
                    }
                }
            }

            if (!matches && rawQuery != null) {
                String haystack = ((route.getFromRegion() != null ? route.getFromRegion() : "") + " "
                        + (route.getToRegion() != null ? route.getToRegion() : "") + " "
                        + (route.getFromAddress() != null ? route.getFromAddress() : "") + " "
                        + (route.getToAddress() != null ? route.getToAddress() : "")).toLowerCase();
                matches = haystack.contains(rawQuery.toLowerCase().split(",")[0].trim());
            }

            if (matches) {
                matched.add(mapToResponse(route));
            }
        }
        return matched;
    }

    public RouteResponse mapToResponse(Route route) {
        List<GeoPointDto> points = route.getRouteGeometryJson() != null
                ? routeGeometryService.deserializePoints(route.getRouteGeometryJson())
                : Collections.emptyList();

        return RouteResponse.builder()
                .routeId(route.getRouteId())
                .travelerId(route.getTraveler().getId())
                .fromRegion(route.getFromRegion())
                .toRegion(route.getToRegion())
                .fromAddress(route.getFromAddress())
                .toAddress(route.getToAddress())
                .fromLat(route.getFromLat())
                .fromLng(route.getFromLng())
                .toLat(route.getToLat())
                .toLng(route.getToLng())
                .currentLat(route.getCurrentLat())
                .currentLng(route.getCurrentLng())
                .vehicleType(route.getVehicleType())
                .routeDistanceKm(route.getRouteDistanceKm())
                .routePoints(points)
                .travelDate(route.getTravelDate().toString())
                .availableWeight(route.getAvailableWeight())
                .status(route.getStatus())
                .createdAt(route.getCreatedAt().toString())
                .build();
    }

    private EndpointResolution resolveRouteEndpoints(CreateRouteRequest request) {
        Double fromLat = request.getFromLat();
        Double fromLng = request.getFromLng();
        Double toLat = request.getToLat();
        Double toLng = request.getToLng();
        String fromRegion = trimOrNull(request.getFromRegion());
        String toRegion = trimOrNull(request.getToRegion());
        String fromAddress = trimOrNull(request.getFromAddress());
        String toAddress = trimOrNull(request.getToAddress());

        // Reverse geocode drag-and-drop coordinates when text label is omitted
        if (fromLat != null && fromLng != null && (fromRegion == null || fromAddress == null)) {
            LocationSearchResponse rev = reverseGeocodeSafely(fromLat, fromLng);
            if (rev != null) {
                if (fromRegion == null) {
                    fromRegion = firstNonBlank(rev.getCity(), rev.getName(), rev.getDisplayName());
                }
                if (fromAddress == null) {
                    fromAddress = rev.getDisplayName();
                }
            }
            if (fromRegion == null) {
                fromRegion = String.format("%.4f, %.4f", fromLat, fromLng);
            }
        }

        if (toLat != null && toLng != null && (toRegion == null || toAddress == null)) {
            LocationSearchResponse rev = reverseGeocodeSafely(toLat, toLng);
            if (rev != null) {
                if (toRegion == null) {
                    toRegion = firstNonBlank(rev.getCity(), rev.getName(), rev.getDisplayName());
                }
                if (toAddress == null) {
                    toAddress = rev.getDisplayName();
                }
            }
            if (toRegion == null) {
                toRegion = String.format("%.4f, %.4f", toLat, toLng);
            }
        }

        // Closest-pair disambiguation if both coordinates are missing
        if ((fromLat == null || fromLng == null) && (toLat == null || toLng == null)) {
            List<LocationSearchResponse> fromCandidates = resolveCandidatesSafely(firstNonBlank(fromAddress, fromRegion), fromRegion);
            List<LocationSearchResponse> toCandidates = resolveCandidatesSafely(firstNonBlank(toAddress, toRegion), toRegion);
            LocationSearchResponse bestFrom = null;
            LocationSearchResponse bestTo = null;
            double bestDist = Double.MAX_VALUE;
            for (LocationSearchResponse fc : fromCandidates) {
                if (fc.getLatitude() == null || fc.getLongitude() == null) continue;
                for (LocationSearchResponse tc : toCandidates) {
                    if (tc.getLatitude() == null || tc.getLongitude() == null) continue;
                    double d = GeoUtils.haversineKm(fc.getLatitude(), fc.getLongitude(), tc.getLatitude(), tc.getLongitude());
                    if (d < bestDist) {
                        bestDist = d;
                        bestFrom = fc;
                        bestTo = tc;
                    }
                }
            }
            if (bestFrom != null && bestTo != null) {
                fromLat = bestFrom.getLatitude();
                fromLng = bestFrom.getLongitude();
                toLat = bestTo.getLatitude();
                toLng = bestTo.getLongitude();
                if (fromAddress == null) fromAddress = bestFrom.getDisplayName();
                if (toAddress == null) toAddress = bestTo.getDisplayName();
            }
        }

        if (fromLat == null || fromLng == null) {
            LocationSearchResponse resolvedFrom = resolveLocationSafely(firstNonBlank(fromAddress, fromRegion), fromRegion);
            if (resolvedFrom != null) {
                fromLat = resolvedFrom.getLatitude();
                fromLng = resolvedFrom.getLongitude();
                if (fromAddress == null) fromAddress = resolvedFrom.getDisplayName();
            }
        }

        if (toLat == null || toLng == null) {
            LocationSearchResponse resolvedTo = resolveLocationSafely(firstNonBlank(toAddress, toRegion), toRegion);
            if (resolvedTo != null) {
                toLat = resolvedTo.getLatitude();
                toLng = resolvedTo.getLongitude();
                if (toAddress == null) toAddress = resolvedTo.getDisplayName();
            }
        }

        if (fromRegion == null) fromRegion = fromAddress;
        if (toRegion == null) toRegion = toAddress;

        return new EndpointResolution(fromRegion, toRegion, fromAddress, toAddress, fromLat, fromLng, toLat, toLng);
    }

    private List<LocationSearchResponse> resolveCandidatesSafely(String primaryQuery, String fallbackQuery) {
        LinkedHashSet<String> queries = new LinkedHashSet<>();
        if (hasText(primaryQuery)) queries.add(primaryQuery.trim());
        if (hasText(fallbackQuery)) queries.add(fallbackQuery.trim());
        for (String q : queries) {
            try {
                List<LocationSearchResponse> results = locationService.searchLocations(q, 5);
                if (results != null && !results.isEmpty()) {
                    return results;
                }
            } catch (Exception ex) {
                log.debug("Route candidate lookup failed for '{}': {}", q, ex.getMessage());
            }
        }
        return Collections.emptyList();
    }

    private LocationSearchResponse resolveLocationSafely(String primaryQuery, String fallbackQuery) {
        LinkedHashSet<String> queries = new LinkedHashSet<>();
        if (hasText(primaryQuery)) queries.add(primaryQuery.trim());
        if (hasText(fallbackQuery)) queries.add(fallbackQuery.trim());
        String combined = (fallbackQuery != null ? fallbackQuery : "") + "," + (primaryQuery != null ? primaryQuery : "");
        for (String token : combined.split(",")) {
            String trimmed = token.trim();
            if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("India")
                    || trimmed.equalsIgnoreCase("Tamil Nadu") || trimmed.equalsIgnoreCase("Road")) {
                continue;
            }
            if (trimmed.matches("\\d{6}")) {
                queries.add(trimmed + ", India");
            } else if (trimmed.length() >= 3 && !trimmed.contains(" - ")) {
                queries.add(trimmed);
            }
        }
        for (String query : queries) {
            try {
                List<LocationSearchResponse> results = locationService.searchLocations(query, 5);
                LocationSearchResponse preferred = pickPreferredLocation(results);
                if (preferred != null) {
                    return preferred;
                }
            } catch (Exception ex) {
                log.debug("Route geocoding fallback for '{}': {}", query, ex.getMessage());
            }
        }
        return null;
    }

    private LocationSearchResponse reverseGeocodeSafely(Double lat, Double lng) {
        try {
            return locationService.reverseGeocode(lat, lng);
        } catch (Exception ex) {
            log.debug("Route reverse geocode fallback for ({}, {}): {}", lat, lng, ex.getMessage());
            return null;
        }
    }

    private LocationSearchResponse pickPreferredLocation(List<LocationSearchResponse> results) {
        if (results == null || results.isEmpty()) {
            return null;
        }
        String preferredCountry = matchingProperties.getPreferredCountry();
        if (hasText(preferredCountry)) {
            String target = preferredCountry.trim().toLowerCase();
            for (LocationSearchResponse candidate : results) {
                if (candidate.getLatitude() == null || candidate.getLongitude() == null) continue;
                String country = candidate.getCountry() != null ? candidate.getCountry().toLowerCase() : "";
                String display = candidate.getDisplayName() != null ? candidate.getDisplayName().toLowerCase() : "";
                if (country.contains(target) || display.contains(target)) {
                    return candidate;
                }
            }
        }
        for (LocationSearchResponse candidate : results) {
            if (candidate.getLatitude() != null && candidate.getLongitude() != null) {
                return candidate;
            }
        }
        return null;
    }

    private boolean hasText(String v) {
        return v != null && !v.isBlank();
    }

    private String trimOrNull(String v) {
        return hasText(v) ? v.trim() : null;
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (hasText(v)) return v.trim();
        }
        return null;
    }

    private record EndpointResolution(
            String fromRegion,
            String toRegion,
            String fromAddress,
            String toAddress,
            Double fromLat,
            Double fromLng,
            Double toLat,
            Double toLng) {
    }
}
