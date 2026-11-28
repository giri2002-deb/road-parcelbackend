package com.rodie.parcel.service;

import com.rodie.parcel.config.RouteMatchingProperties;
import com.rodie.parcel.dto.*;
import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.Route;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.*;
import com.rodie.parcel.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Core route-corridor and GPS proximity parcel matching engine.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RouteMatchingService {

    private final ParcelRepository parcelRepository;
    private final RouteRepository routeRepository;
    private final UserRepository userRepository;
    private final DeliveryApplicationRepository deliveryApplicationRepository;
    private final TrackingEventRepository trackingEventRepository;
    private final LocationService locationService;
    private final RouteGeometryService routeGeometryService;
    private final VerificationService verificationService;
    private final RouteMatchingProperties matchingProperties;

    @Transactional(readOnly = true, noRollbackFor = IllegalArgumentException.class)
    public RouteParcelSearchResponse searchParcelsByRoute(RouteParcelSearchRequest request, String username) {
        if (request == null) {
            throw new IllegalArgumentException("Route search request is required");
        }

        User traveler = null;
        if (username != null) {
            verificationService.assertTravelerVerified(username);
            traveler = resolveUser(username);
        }

        Map<String, LocationSearchResponse> geocodeCache = new HashMap<>();

        EndpointPair pair = resolveEndpointPair(
                request.getFromLocation(),
                request.getFromLat() != null ? request.getFromLat() : request.getCurrentLat(),
                request.getFromLng() != null ? request.getFromLng() : request.getCurrentLng(),
                request.getToLocation(),
                request.getToLat(),
                request.getToLng(),
                geocodeCache
        );
        ResolvedEndpoint origin = pair.origin;
        ResolvedEndpoint destination = pair.destination;

        RouteGeometryResponse geometry = routeGeometryService.calculateRouteGeometry(
                origin.lat, origin.lng, destination.lat, destination.lng);

        return executeRouteMatching(
                origin,
                destination,
                geometry,
                request,
                traveler,
                geocodeCache
        );
    }

    @Transactional(readOnly = true, noRollbackFor = IllegalArgumentException.class)
    public RouteParcelSearchResponse matchParcelsForSavedRoute(
            String routeId,
            Double corridorRadiusKm,
            Double maxDetourKm,
            String username) {
        if (username != null) {
            verificationService.assertTravelerVerified(username);
        }
        User traveler = username != null ? resolveUser(username) : null;

        Route route = routeRepository.findByRouteId(routeId)
                .orElseThrow(() -> new IllegalArgumentException("Route not found: " + routeId));

        if (traveler != null && !route.getTraveler().getId().equals(traveler.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("You do not own this route");
        }

        Map<String, LocationSearchResponse> geocodeCache = new HashMap<>();
        ResolvedEndpoint origin = resolveEndpoint(
                route.getFromRegion(),
                route.getFromLat(),
                route.getFromLng(),
                "Route source",
                geocodeCache
        );
        ResolvedEndpoint destination = resolveEndpoint(
                route.getToRegion(),
                route.getToLat(),
                route.getToLng(),
                "Route destination",
                geocodeCache
        );

        List<GeoPointDto> cachedPoints = routeGeometryService.deserializePoints(route.getRouteGeometryJson());
        RouteGeometryResponse geometry;
        if (cachedPoints.size() >= 2) {
            double distKm = route.getRouteDistanceKm() != null
                    ? route.getRouteDistanceKm()
                    : GeoUtils.roundTwoDecimals(sumPolylineKm(cachedPoints));
            geometry = RouteGeometryResponse.builder()
                    .fromLat(origin.lat)
                    .fromLng(origin.lng)
                    .toLat(destination.lat)
                    .toLng(destination.lng)
                    .distanceKm(distKm)
                    .durationMinutes(GeoUtils.roundTwoDecimals((distKm / 50.0) * 60.0))
                    .geometrySource("CACHED_ROUTE")
                    .points(cachedPoints)
                    .build();
        } else {
            geometry = routeGeometryService.calculateRouteGeometry(
                    origin.lat, origin.lng, destination.lat, destination.lng);
        }

        RouteParcelSearchRequest req = RouteParcelSearchRequest.builder()
                .fromLocation(route.getFromRegion())
                .toLocation(route.getToRegion())
                .fromLat(origin.lat)
                .fromLng(origin.lng)
                .toLat(destination.lat)
                .toLng(destination.lng)
                .currentLat(route.getCurrentLat())
                .currentLng(route.getCurrentLng())
                .travelDate(route.getTravelDate() != null ? route.getTravelDate().toString() : null)
                .vehicleType(route.getVehicleType())
                .availableWeight(route.getAvailableWeight())
                .corridorRadiusKm(corridorRadiusKm)
                .maxDetourKm(maxDetourKm)
                .includeDetourMatches(true)
                .build();

        return executeRouteMatching(origin, destination, geometry, req, traveler, geocodeCache);
    }

    @Transactional(readOnly = true, noRollbackFor = IllegalArgumentException.class)
    public List<RouteMatchedParcelResponse> findNearbyParcels(
            Double lat,
            Double lng,
            String location,
            Double radiusKm,
            Double maxWeight,
            String username) {
        User traveler = null;
        if (username != null) {
            verificationService.assertTravelerVerified(username);
            traveler = resolveUser(username);
        }

        Map<String, LocationSearchResponse> geocodeCache = new HashMap<>();
        ResolvedEndpoint center = resolveEndpoint(
                location,
                lat,
                lng,
                "Search location ('location' or 'lat'/'lng')",
                geocodeCache
        );

        double effectiveRadiusKm = (radiusKm != null && radiusKm > 0)
                ? radiusKm
                : matchingProperties.getDefaultPickupRadiusKm();
        LocalDate minDate = matchingProperties.isExcludeExpiredParcels()
                ? LocalDate.now()
                : LocalDate.of(1970, 1, 1);
        GeoUtils.BoundingBox bbox = GeoUtils.boundingBoxForPoint(center.lat, center.lng, effectiveRadiusKm + 2.0);

        List<Parcel> candidates = collectCandidates(
                parcelRepository.findAvailableInEndpointBoundingBox(
                        bbox.minLat(), bbox.maxLat(), bbox.minLng(), bbox.maxLng(), minDate),
                parcelRepository.findAvailableWithoutCoordinates(minDate)
        );

        Set<Long> appliedParcelIds = loadAppliedParcelIds(traveler);
        List<RouteMatchedParcelResponse> results = new ArrayList<>();

        for (Parcel parcel : candidates) {
            if (!isParcelEligible(parcel, minDate, maxWeight)) {
                continue;
            }
            boolean isOwnParcel = traveler != null && parcel.getSender() != null
                    && parcel.getSender().getId().equals(traveler.getId());

            ResolvedCoords coords = resolveParcelCoordinates(parcel, geocodeCache);
            Double pickupDist = (coords.pickupLat != null && coords.pickupLng != null)
                    ? GeoUtils.roundTwoDecimals(GeoUtils.haversineKm(
                            center.lat, center.lng, coords.pickupLat, coords.pickupLng))
                    : null;
            Double deliveryDist = (coords.destLat != null && coords.destLng != null)
                    ? GeoUtils.roundTwoDecimals(GeoUtils.haversineKm(
                            center.lat, center.lng, coords.destLat, coords.destLng))
                    : null;

            boolean pickupInRange = pickupDist != null && pickupDist <= effectiveRadiusKm;
            boolean deliveryInRange = deliveryDist != null && deliveryDist <= effectiveRadiusKm;
            if (!pickupInRange && !deliveryInRange) {
                continue;
            }

            double nearestDist = Math.min(
                    pickupDist != null ? pickupDist : Double.MAX_VALUE,
                    deliveryDist != null ? deliveryDist : Double.MAX_VALUE
            );
            double score = GeoUtils.roundTwoDecimals(
                    Math.max(0.0, 100.0 * (1.0 - (nearestDist / Math.max(effectiveRadiusKm, 1.0))))
            );

            String matchType = pickupInRange && deliveryInRange
                    ? "NEAR_ORIGIN_AND_DESTINATION"
                    : (pickupInRange ? "NEAR_ORIGIN" : "NEAR_DESTINATION");

            Double pickupToDelivery = (coords.pickupLat != null && coords.pickupLng != null
                    && coords.destLat != null && coords.destLng != null)
                    ? GeoUtils.roundTwoDecimals(GeoUtils.haversineKm(
                            coords.pickupLat, coords.pickupLng, coords.destLat, coords.destLng))
                    : null;

            results.add(buildMatchedCard(
                    parcel,
                    coords,
                    nearestDist,
                    deliveryDist,
                    pickupDist,
                    deliveryDist,
                    pickupToDelivery,
                    0.0,
                    score,
                    matchType,
                    !isOwnParcel,
                    appliedParcelIds.contains(parcel.getId())
            ));
        }

        results.sort(Comparator.comparingDouble(RouteMatchedParcelResponse::getDistanceFromRouteKm)
                .thenComparing(Comparator.comparingDouble(RouteMatchedParcelResponse::getMatchScore).reversed()));
        return results;
    }

    private RouteParcelSearchResponse executeRouteMatching(
            ResolvedEndpoint origin,
            ResolvedEndpoint destination,
            RouteGeometryResponse geometry,
            RouteParcelSearchRequest request,
            User traveler,
            Map<String, LocationSearchResponse> geocodeCache) {

        double corridorRadiusKm = clampCorridorRadius(request.getCorridorRadiusKm());
        double pickupRadiusKm = (request.getPickupRadiusKm() != null && request.getPickupRadiusKm() > 0)
                ? request.getPickupRadiusKm()
                : matchingProperties.getDefaultPickupRadiusKm();
        double deliveryRadiusKm = (request.getDeliveryRadiusKm() != null && request.getDeliveryRadiusKm() > 0)
                ? request.getDeliveryRadiusKm()
                : matchingProperties.getDefaultDeliveryRadiusKm();
        double maxDetourKm = (request.getMaxDetourKm() != null && request.getMaxDetourKm() >= 0)
                ? request.getMaxDetourKm()
                : matchingProperties.getMaxDetourDistanceKm();
        boolean includeDetour = request.getIncludeDetourMatches() == null || request.getIncludeDetourMatches();

        LocalDate today = LocalDate.now();
        LocalDate travelDate = parseDateSafely(request.getTravelDate());
        LocalDate minDate = matchingProperties.isExcludeExpiredParcels()
                ? ((travelDate != null && travelDate.isAfter(today)) ? travelDate : today)
                : LocalDate.of(1970, 1, 1);

        List<GeoPointDto> routePoints = geometry.getPoints();
        double[] cumulativeDistances = GeoUtils.cumulativeDistancesKm(routePoints);
        double routeDistanceKm = geometry.getDistanceKm() != null
                ? geometry.getDistanceKm()
                : (cumulativeDistances.length > 0 ? cumulativeDistances[cumulativeDistances.length - 1] : 0.0);

        double scanPaddingKm = Math.max(Math.max(corridorRadiusKm, maxDetourKm),
                Math.max(pickupRadiusKm, deliveryRadiusKm)) + 5.0;
        GeoUtils.BoundingBox bbox = GeoUtils.boundingBoxForPolyline(routePoints, scanPaddingKm);

        List<Parcel> candidates = collectCandidates(
                parcelRepository.findAvailableInPickupBoundingBox(
                        bbox.minLat(), bbox.maxLat(), bbox.minLng(), bbox.maxLng(), minDate),
                parcelRepository.findAvailableWithoutCoordinates(minDate)
        );

        Set<Long> appliedParcelIds = loadAppliedParcelIds(traveler);
        double refOriginLat = request.getCurrentLat() != null ? request.getCurrentLat() : origin.lat;
        double refOriginLng = request.getCurrentLng() != null ? request.getCurrentLng() : origin.lng;

        List<RouteMatchedParcelResponse> matchedCards = new ArrayList<>();
        for (Parcel parcel : candidates) {
            if (!isParcelEligible(parcel, minDate, request.getAvailableWeight())) {
                continue;
            }
            boolean isOwnParcel = traveler != null && parcel.getSender() != null
                    && parcel.getSender().getId().equals(traveler.getId());

            ResolvedCoords coords = resolveParcelCoordinates(parcel, geocodeCache);
            if (coords.pickupLat == null || coords.pickupLng == null
                    || coords.destLat == null || coords.destLng == null) {
                continue;
            }

            GeoUtils.PolylineProjection pickupProj = GeoUtils.projectPointOntoPolyline(
                    coords.pickupLat, coords.pickupLng, routePoints, cumulativeDistances);
            GeoUtils.PolylineProjection deliveryProj = GeoUtils.projectPointOntoPolyline(
                    coords.destLat, coords.destLng, routePoints, cumulativeDistances);

            double pickupFromRouteKm = GeoUtils.roundTwoDecimals(pickupProj.distanceFromRouteKm());
            double deliveryFromRouteKm = GeoUtils.roundTwoDecimals(deliveryProj.distanceFromRouteKm());
            double pickupFromOriginKm = GeoUtils.roundTwoDecimals(
                    GeoUtils.haversineKm(refOriginLat, refOriginLng, coords.pickupLat, coords.pickupLng));
            double deliveryToDestKm = GeoUtils.roundTwoDecimals(
                    GeoUtils.haversineKm(coords.destLat, coords.destLng, destination.lat, destination.lng));
            double pickupToDeliveryKm = GeoUtils.roundTwoDecimals(
                    GeoUtils.haversineKm(coords.pickupLat, coords.pickupLng, coords.destLat, coords.destLng));

            // Directional compatibility check along route
            if (!isDirectionCompatible(
                    origin, destination, coords, pickupProj, deliveryProj,
                    pickupFromOriginKm, deliveryToDestKm, corridorRadiusKm, routeDistanceKm)) {
                continue;
            }

            double estimatedDetourKm = GeoUtils.roundTwoDecimals(estimateDetourKm(
                    origin, destination, routePoints, cumulativeDistances,
                    coords, pickupProj, deliveryProj, routeDistanceKm));

            boolean pickupInCorridor = pickupFromRouteKm <= corridorRadiusKm
                    || pickupFromOriginKm <= pickupRadiusKm;
            boolean deliveryInCorridor = deliveryToDestKm <= deliveryRadiusKm
                    || deliveryFromRouteKm <= corridorRadiusKm;

            boolean corridorMatch = pickupInCorridor && deliveryInCorridor;
            boolean detourMatch = includeDetour
                    && estimatedDetourKm <= maxDetourKm
                    && pickupFromRouteKm <= matchingProperties.getMaxCorridorRadiusKm()
                    && (deliveryFromRouteKm <= matchingProperties.getMaxCorridorRadiusKm()
                    || deliveryToDestKm <= Math.max(deliveryRadiusKm, maxDetourKm));

            if (!corridorMatch && !detourMatch) {
                continue;
            }

            String matchType = classifyMatchType(
                    pickupFromOriginKm, deliveryToDestKm, pickupRadiusKm, deliveryRadiusKm, corridorMatch);

            double matchScore = computeMatchScore(
                    pickupFromRouteKm,
                    deliveryFromRouteKm,
                    pickupFromOriginKm,
                    deliveryToDestKm,
                    estimatedDetourKm,
                    corridorRadiusKm,
                    deliveryRadiusKm,
                    maxDetourKm,
                    routeDistanceKm,
                    parcel.getWeight(),
                    request.getAvailableWeight()
            );

            matchedCards.add(buildMatchedCard(
                    parcel,
                    coords,
                    pickupFromRouteKm,
                    deliveryFromRouteKm,
                    pickupFromOriginKm,
                    deliveryToDestKm,
                    pickupToDeliveryKm,
                    estimatedDetourKm,
                    matchScore,
                    matchType,
                    !isOwnParcel,
                    appliedParcelIds.contains(parcel.getId())
            ));
        }

        matchedCards.sort(Comparator
                .comparingDouble(RouteMatchedParcelResponse::getMatchScore).reversed()
                .thenComparingDouble(RouteMatchedParcelResponse::getEstimatedDetourKm)
                .thenComparingDouble(RouteMatchedParcelResponse::getDistanceFromRouteKm));

        return RouteParcelSearchResponse.builder()
                .fromLocation(origin.label)
                .toLocation(destination.label)
                .fromLat(origin.lat)
                .fromLng(origin.lng)
                .toLat(destination.lat)
                .toLng(destination.lng)
                .travelDate(request.getTravelDate())
                .vehicleType(request.getVehicleType())
                .routeDistanceKm(geometry.getDistanceKm())
                .estimatedDurationMinutes(geometry.getDurationMinutes())
                .geometrySource(geometry.getGeometrySource())
                .corridorRadiusKm(corridorRadiusKm)
                .pickupRadiusKm(pickupRadiusKm)
                .deliveryRadiusKm(deliveryRadiusKm)
                .maxDetourKm(maxDetourKm)
                .totalMatches(matchedCards.size())
                .routePoints(routePoints)
                .parcels(matchedCards)
                .build();
    }

    private boolean isDirectionCompatible(
            ResolvedEndpoint origin,
            ResolvedEndpoint destination,
            ResolvedCoords coords,
            GeoUtils.PolylineProjection pickupProj,
            GeoUtils.PolylineProjection deliveryProj,
            double pickupFromOriginKm,
            double deliveryToDestKm,
            double corridorRadiusKm,
            double routeDistanceKm) {

        double toleranceKm = matchingProperties.getDirectionToleranceKm();
        if (deliveryProj.routeProgressKm() < pickupProj.routeProgressKm() - toleranceKm) {
            return false;
        }

        // Reject parcels whose pickup and delivery are both before the origin and moving backward
        if (pickupProj.routeProgressKm() <= 0.5 && deliveryProj.routeProgressKm() <= 0.5) {
            double deliveryToOrigin = GeoUtils.haversineKm(coords.destLat, coords.destLng, origin.lat, origin.lng);
            if (pickupFromOriginKm > corridorRadiusKm && deliveryToOrigin < pickupFromOriginKm) {
                return false;
            }
        }

        // Check overall vector dot-product when parcel endpoints are far from route endpoints
        double midLatRad = Math.toRadians((origin.lat + destination.lat) / 2.0);
        double kx = Math.max(0.1, Math.cos(midLatRad));
        double rx = (destination.lng - origin.lng) * kx;
        double ry = destination.lat - origin.lat;
        double px = (coords.destLng - coords.pickupLng) * kx;
        double py = coords.destLat - coords.pickupLat;
        double dot = rx * px + ry * py;
        double parcelSpan = GeoUtils.haversineKm(coords.pickupLat, coords.pickupLng, coords.destLat, coords.destLng);

        if (parcelSpan > toleranceKm && routeDistanceKm > toleranceKm && dot < 0) {
            // Allow only if both pickup and delivery lie strictly inside destination/origin radii
            return pickupFromOriginKm <= corridorRadiusKm && deliveryToDestKm <= corridorRadiusKm;
        }

        return true;
    }

    private double estimateDetourKm(
            ResolvedEndpoint origin,
            ResolvedEndpoint destination,
            List<GeoPointDto> routePoints,
            double[] cumulativeDistances,
            ResolvedCoords coords,
            GeoUtils.PolylineProjection pickupProj,
            GeoUtils.PolylineProjection deliveryProj,
            double routeDistanceKm) {

        double pickupWindowDetour = localWindowDetourKm(
                coords.pickupLat, coords.pickupLng, pickupProj, routePoints, cumulativeDistances);
        double deliveryWindowDetour = localWindowDetourKm(
                coords.destLat, coords.destLng, deliveryProj, routePoints, cumulativeDistances);

        // Full-trip direct comparison (origin -> pickup -> delivery -> destination) - direct(origin -> destination)
        double directHaversine = GeoUtils.haversineKm(origin.lat, origin.lng, destination.lat, destination.lng);
        double viaParcel = GeoUtils.haversineKm(origin.lat, origin.lng, coords.pickupLat, coords.pickupLng)
                + GeoUtils.haversineKm(coords.pickupLat, coords.pickupLng, coords.destLat, coords.destLng)
                + GeoUtils.haversineKm(coords.destLat, coords.destLng, destination.lat, destination.lng);
        double fullTripDetour = Math.max(0.0, viaParcel - directHaversine);

        double localSum = pickupWindowDetour + deliveryWindowDetour;
        if (routePoints.size() <= 4 || routeDistanceKm <= 80.0) {
            return Math.min(localSum, fullTripDetour);
        }
        return localSum;
    }

    private double localWindowDetourKm(
            double lat,
            double lng,
            GeoUtils.PolylineProjection proj,
            List<GeoPointDto> routePoints,
            double[] cumulativeDistances) {
        if (routePoints == null || routePoints.size() < 2) {
            return proj.distanceFromRouteKm();
        }
        int seg = Math.max(0, Math.min(routePoints.size() - 2, proj.nearestSegmentIndex()));
        int startIdx = Math.max(0, seg - 3);
        int endIdx = Math.min(routePoints.size() - 1, seg + 4);
        GeoPointDto startPt = routePoints.get(startIdx);
        GeoPointDto endPt = routePoints.get(endIdx);

        double baselineAlongRoute = (cumulativeDistances != null && cumulativeDistances.length > endIdx)
                ? (cumulativeDistances[endIdx] - cumulativeDistances[startIdx])
                : GeoUtils.haversineKm(startPt.getLat(), startPt.getLng(), endPt.getLat(), endPt.getLng());

        double viaPoint = GeoUtils.haversineKm(startPt.getLat(), startPt.getLng(), lat, lng)
                + GeoUtils.haversineKm(lat, lng, endPt.getLat(), endPt.getLng());

        return Math.max(0.0, viaPoint - baselineAlongRoute);
    }

    private String classifyMatchType(
            double pickupFromOriginKm,
            double deliveryToDestKm,
            double pickupRadiusKm,
            double deliveryRadiusKm,
            boolean corridorMatch) {
        if (!corridorMatch) {
            return "DETOUR_COMPATIBLE";
        }
        if (pickupFromOriginKm <= pickupRadiusKm && deliveryToDestKm <= deliveryRadiusKm) {
            return "EXACT_ROUTE";
        }
        if (pickupFromOriginKm <= pickupRadiusKm) {
            return "NEAR_ORIGIN";
        }
        if (deliveryToDestKm <= deliveryRadiusKm) {
            return "NEAR_DESTINATION";
        }
        return "ON_ROUTE_CORRIDOR";
    }

    private double computeMatchScore(
            double pickupFromRouteKm,
            double deliveryFromRouteKm,
            double pickupFromOriginKm,
            double deliveryToDestKm,
            double estimatedDetourKm,
            double corridorRadiusKm,
            double deliveryRadiusKm,
            double maxDetourKm,
            double routeDistanceKm,
            Double parcelWeight,
            Double availableWeight) {

        double routeDenom = Math.max(matchingProperties.getMaxCorridorRadiusKm(), Math.max(corridorRadiusKm, 1.0));
        double routeScore = 35.0 * Math.max(0.0, 1.0 - (pickupFromRouteKm / routeDenom));
        double detourScore = 25.0 * Math.max(0.0, 1.0 - (estimatedDetourKm / Math.max(maxDetourKm, 1.0)));
        double minDeliveryGap = Math.min(deliveryFromRouteKm, deliveryToDestKm);
        double deliveryDenom = Math.max(deliveryRadiusKm, Math.max(corridorRadiusKm, 1.0));
        double deliveryScore = 20.0 * Math.max(0.0, 1.0 - (minDeliveryGap / deliveryDenom));
        double originScore = 10.0 * Math.max(0.0, 1.0 - (Math.min(pickupFromOriginKm, routeDistanceKm) / Math.max(routeDistanceKm, 1.0)));
        double capacityScore = 10.0;
        if (availableWeight != null && availableWeight > 0 && parcelWeight != null) {
            capacityScore = 10.0 * Math.max(0.2, 1.0 - (parcelWeight / (availableWeight * 2.0)));
        }

        return GeoUtils.roundTwoDecimals(
                Math.min(100.0, routeScore + detourScore + deliveryScore + originScore + capacityScore));
    }

    private double clampCorridorRadius(Double requestedRadiusKm) {
        double maxRadius = matchingProperties.getMaxCorridorRadiusKm();
        if (requestedRadiusKm == null || requestedRadiusKm <= 0) {
            return Math.min(matchingProperties.getDefaultCorridorRadiusKm(), maxRadius);
        }
        return Math.min(requestedRadiusKm, maxRadius);
    }

    private boolean isParcelEligible(Parcel parcel, LocalDate minDate, Double maxWeight) {
        if (!"AVAILABLE".equalsIgnoreCase(parcel.getStatus())) {
            return false;
        }
        if (parcel.getVerificationStatus() != null
                && !"APPROVED".equalsIgnoreCase(parcel.getVerificationStatus())
                && !"VERIFIED".equalsIgnoreCase(parcel.getVerificationStatus())) {
            return false;
        }
        if (parcel.getDeliveryDate() != null && parcel.getDeliveryDate().isBefore(minDate)) {
            return false;
        }
        if (maxWeight != null && parcel.getWeight() != null && parcel.getWeight() > maxWeight) {
            return false;
        }
        return true;
    }

    private List<Parcel> collectCandidates(List<Parcel> primary, List<Parcel> fallback) {
        Map<String, Parcel> byId = new LinkedHashMap<>();
        if (primary != null) {
            for (Parcel p : primary) {
                byId.putIfAbsent(p.getParcelId(), p);
            }
        }
        if (fallback != null) {
            for (Parcel p : fallback) {
                byId.putIfAbsent(p.getParcelId(), p);
            }
        }
        return new ArrayList<>(byId.values());
    }

    private Set<Long> loadAppliedParcelIds(User traveler) {
        if (traveler == null) {
            return Collections.emptySet();
        }
        return deliveryApplicationRepository.findByTraveler(traveler).stream()
                .map(app -> app.getParcel().getId())
                .collect(Collectors.toSet());
    }

    private EndpointPair resolveEndpointPair(
            String fromText, Double fromLat, Double fromLng,
            String toText, Double toLat, Double toLng,
            Map<String, LocationSearchResponse> geocodeCache) {

        boolean hasFromCoords = fromLat != null && fromLng != null;
        boolean hasToCoords = toLat != null && toLng != null;

        if (hasFromCoords || hasToCoords) {
            ResolvedEndpoint origin = resolveEndpoint(
                    fromText, fromLat, fromLng, "Source ('fromLocation' or 'fromLat'/'fromLng')", geocodeCache);
            ResolvedEndpoint destination = resolveEndpoint(
                    toText, toLat, toLng, "Destination ('toLocation' or 'toLat'/'toLng')", geocodeCache);
            return new EndpointPair(origin, destination);
        }

        List<LocationSearchResponse> fromCandidates = fetchCandidates(
                fromText, "Source ('fromLocation' or 'fromLat'/'fromLng')");
        List<LocationSearchResponse> toCandidates = fetchCandidates(
                toText, "Destination ('toLocation' or 'toLat'/'toLng')");

        LocationSearchResponse bestFrom = null;
        LocationSearchResponse bestTo = null;
        double bestDistance = Double.MAX_VALUE;

        for (LocationSearchResponse fc : fromCandidates) {
            if (fc.getLatitude() == null || fc.getLongitude() == null) {
                continue;
            }
            for (LocationSearchResponse tc : toCandidates) {
                if (tc.getLatitude() == null || tc.getLongitude() == null) {
                    continue;
                }
                double dist = GeoUtils.haversineKm(
                        fc.getLatitude(), fc.getLongitude(), tc.getLatitude(), tc.getLongitude());
                if (dist < bestDistance) {
                    bestDistance = dist;
                    bestFrom = fc;
                    bestTo = tc;
                }
            }
        }

        if (bestFrom != null && bestTo != null) {
            return new EndpointPair(
                    toResolvedEndpoint(bestFrom, fromText),
                    toResolvedEndpoint(bestTo, toText)
            );
        }

        return new EndpointPair(
                resolveEndpoint(fromText, fromLat, fromLng, "Source ('fromLocation' or 'fromLat'/'fromLng')", geocodeCache),
                resolveEndpoint(toText, toLat, toLng, "Destination ('toLocation' or 'toLat'/'toLng')", geocodeCache)
        );
    }

    private List<LocationSearchResponse> fetchCandidates(String text, String fieldLabel) {
        String trimmed = (text != null && !text.isBlank()) ? text.trim() : null;
        if (trimmed == null) {
            throw new IllegalArgumentException(fieldLabel + " is required");
        }
        for (String query : buildCandidateQueries(trimmed, null)) {
            try {
                List<LocationSearchResponse> results = locationService.searchLocations(query, 5);
                if (results != null && !results.isEmpty()) {
                    return results;
                }
            } catch (Exception ex) {
                log.debug("Candidate geocode failed for '{}': {}", query, ex.getMessage());
            }
        }
        throw new IllegalArgumentException("Could not resolve coordinates for " + fieldLabel + ": " + trimmed);
    }

    private ResolvedEndpoint toResolvedEndpoint(LocationSearchResponse loc, String fallbackText) {
        String label = (loc.getCity() != null && !loc.getCity().isBlank())
                ? loc.getCity()
                : (fallbackText != null ? fallbackText.trim() : "");
        return new ResolvedEndpoint(loc.getLatitude(), loc.getLongitude(), label);
    }

    private ResolvedEndpoint resolveEndpoint(
            String text,
            Double lat,
            Double lng,
            String fieldLabel,
            Map<String, LocationSearchResponse> geocodeCache) {
        String trimmed = (text != null && !text.isBlank()) ? text.trim() : null;
        if (lat != null && lng != null) {
            String label = trimmed != null ? trimmed : String.format("%.4f, %.4f", lat, lng);
            return new ResolvedEndpoint(lat, lng, label);
        }
        if (trimmed != null) {
            LocationSearchResponse loc = resolveLocationCached(trimmed, null, geocodeCache);
            if (loc != null && loc.getLatitude() != null && loc.getLongitude() != null) {
                return toResolvedEndpoint(loc, trimmed);
            }
            throw new IllegalArgumentException("Could not resolve coordinates for " + fieldLabel + ": " + trimmed);
        }
        throw new IllegalArgumentException(fieldLabel + " is required");
    }

    private ResolvedCoords resolveParcelCoordinates(Parcel parcel, Map<String, LocationSearchResponse> geocodeCache) {
        Double pLat = parcel.getPickupLat();
        Double pLng = parcel.getPickupLng();
        if (pLat == null || pLng == null) {
            LocationSearchResponse pLoc = resolveLocationFromCandidates(
                    buildCandidateQueries(parcel.getPickupAddress(), parcel.getPickupRegion()),
                    geocodeCache
            );
            if (pLoc != null) {
                pLat = pLoc.getLatitude();
                pLng = pLoc.getLongitude();
            }
        }

        Double dLat = parcel.getDestinationLat();
        Double dLng = parcel.getDestinationLng();
        if (dLat == null || dLng == null) {
            LocationSearchResponse dLoc = resolveLocationFromCandidates(
                    buildCandidateQueries(parcel.getDeliveryAddress(), parcel.getDeliveryRegion()),
                    geocodeCache
            );
            if (dLoc != null) {
                dLat = dLoc.getLatitude();
                dLng = dLoc.getLongitude();
            }
        }

        return new ResolvedCoords(pLat, pLng, dLat, dLng);
    }

    private List<String> buildCandidateQueries(String address, String region) {
        LinkedHashSet<String> queries = new LinkedHashSet<>();
        String full = buildLocationQuery(address, region);
        if (full != null && !full.isBlank()) {
            queries.add(full);
        }
        if (region != null && !region.isBlank()) {
            queries.add(region.trim());
        }
        String combined = ((region != null ? region : "") + "," + (address != null ? address : ""));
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
        return new ArrayList<>(queries);
    }

    private LocationSearchResponse resolveLocationFromCandidates(
            List<String> candidates,
            Map<String, LocationSearchResponse> geocodeCache) {
        for (String query : candidates) {
            LocationSearchResponse resolved = resolveLocationCached(query, null, geocodeCache);
            if (resolved != null) {
                return resolved;
            }
        }
        return null;
    }

    private LocationSearchResponse resolveLocationCached(
            String primaryQuery,
            String fallbackQuery,
            Map<String, LocationSearchResponse> geocodeCache) {
        for (String query : new String[]{primaryQuery, fallbackQuery}) {
            if (query == null || query.isBlank()) {
                continue;
            }
            String key = query.trim().toLowerCase();
            LocationSearchResponse cached = geocodeCache.get(key);
            if (cached == null) {
                LocationSearchResponse fetched = null;
                try {
                    List<LocationSearchResponse> results = locationService.searchLocations(query.trim(), 5);
                    LocationSearchResponse preferred = pickPreferredLocation(results);
                    if (preferred != null) {
                        fetched = preferred;
                    }
                } catch (Exception ex) {
                    log.debug("Location geocode failed for '{}': {}", query, ex.getMessage());
                }
                cached = fetched != null ? fetched : LocationSearchResponse.builder().build();
                geocodeCache.put(key, cached);
            }
            if (cached.getLatitude() != null && cached.getLongitude() != null) {
                return cached;
            }
        }
        return null;
    }

    private RouteMatchedParcelResponse buildMatchedCard(
            Parcel p,
            ResolvedCoords coords,
            Double distanceFromRouteKm,
            Double deliveryDistanceFromRouteKm,
            Double pickupFromOriginKm,
            Double deliveryToDestKm,
            Double pickupToDeliveryKm,
            Double estimatedDetourKm,
            Double matchScore,
            String matchType,
            boolean canApplyOwnerCheck,
            boolean alreadyApplied) {

        User sender = p.getSender();
        List<TrackingResponse.TrackingEventDetail> trackingEvents = trackingEventRepository
                .findByParcelParcelIdOrderByCreatedAtAsc(p.getParcelId())
                .stream()
                .map(e -> TrackingResponse.TrackingEventDetail.builder()
                        .status(e.getStatus())
                        .description(e.getDescription())
                        .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().toString() : null)
                        .build())
                .collect(Collectors.toList());

        String pickupDateStr = p.getPickupDate() != null
                ? p.getPickupDate().toString()
                : (p.getCreatedAt() != null ? p.getCreatedAt().toLocalDate().toString() : null);

        String verification = (p.getVerificationStatus() != null && !p.getVerificationStatus().isBlank())
                ? p.getVerificationStatus()
                : "APPROVED";

        return RouteMatchedParcelResponse.builder()
                .parcelId(p.getParcelId())
                .title(p.getTitle())
                .parcelType(p.getPackageType())
                .description(p.getDescription())
                .pickupLocation(buildDisplayLocation(p.getPickupRegion(), p.getPickupAddress()))
                .pickupRegion(p.getPickupRegion())
                .pickupAddress(p.getPickupAddress())
                .pickupLat(coords.pickupLat)
                .pickupLng(coords.pickupLng)
                .deliveryLocation(buildDisplayLocation(p.getDeliveryRegion(), p.getDeliveryAddress()))
                .deliveryRegion(p.getDeliveryRegion())
                .deliveryAddress(p.getDeliveryAddress())
                .destinationLat(coords.destLat)
                .destinationLng(coords.destLng)
                .distanceFromRouteKm(distanceFromRouteKm)
                .deliveryDistanceFromRouteKm(deliveryDistanceFromRouteKm)
                .pickupDistanceFromOriginKm(pickupFromOriginKm)
                .deliveryDistanceFromDestinationKm(deliveryToDestKm)
                .pickupToDeliveryDistanceKm(pickupToDeliveryKm)
                .estimatedDetourKm(estimatedDetourKm)
                .weight(p.getWeight())
                .size(p.getSize())
                .rewardAmount(p.getPriceAmount())
                .pickupDate(pickupDateStr)
                .deliveryDeadline(p.getDeliveryDate() != null ? p.getDeliveryDate().toString() : null)
                .status(p.getStatus())
                .verificationStatus(verification)
                .matchScore(matchScore)
                .matchType(matchType)
                .canApply("AVAILABLE".equalsIgnoreCase(p.getStatus()) && canApplyOwnerCheck && !alreadyApplied)
                .alreadyApplied(alreadyApplied)
                .sender(sender != null ? RouteMatchedParcelResponse.SenderInfo.builder()
                        .id("USR" + sender.getId())
                        .name(sender.getDisplayName() != null ? sender.getDisplayName() : sender.getUsername())
                        .mobile(sender.getMobile())
                        .profileImage(sender.getPhotoURL())
                        .emailVerifiedStatus(sender.getEmailVerifiedStatus())
                        .mobileVerifiedStatus(sender.getMobileVerifiedStatus())
                        .build() : null)
                .trackingEvents(trackingEvents)
                .build();
    }

    private String buildLocationQuery(String address, String region) {
        if (address != null && !address.isBlank() && region != null && !region.isBlank()) {
            return address.trim() + ", " + region.trim();
        }
        if (region != null && !region.isBlank()) {
            return region.trim();
        }
        return address != null ? address.trim() : null;
    }

    private String buildDisplayLocation(String region, String address) {
        if (region != null && !region.isBlank() && address != null && !address.isBlank()) {
            return region.trim() + ", " + address.trim();
        }
        return region != null && !region.isBlank() ? region.trim() : address;
    }

    private LocalDate parseDateSafely(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(dateStr.trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private double sumPolylineKm(List<GeoPointDto> points) {
        double[] cum = GeoUtils.cumulativeDistancesKm(points);
        return cum.length > 0 ? cum[cum.length - 1] : 0.0;
    }

    private User resolveUser(String username) {
        return userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                        .orElseThrow(() -> new IllegalArgumentException("Traveler not found")));
    }

    private LocationSearchResponse pickPreferredLocation(List<LocationSearchResponse> results) {
        if (results == null || results.isEmpty()) {
            return null;
        }
        String preferredCountry = matchingProperties.getPreferredCountry();
        if (preferredCountry != null && !preferredCountry.isBlank()) {
            String target = preferredCountry.trim().toLowerCase();
            for (LocationSearchResponse candidate : results) {
                if (candidate.getLatitude() == null || candidate.getLongitude() == null) {
                    continue;
                }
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

    private record ResolvedEndpoint(double lat, double lng, String label) {
    }

    private record EndpointPair(ResolvedEndpoint origin, ResolvedEndpoint destination) {
    }

    private record ResolvedCoords(Double pickupLat, Double pickupLng, Double destLat, Double destLng) {
    }
}
