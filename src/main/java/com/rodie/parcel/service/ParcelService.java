package com.rodie.parcel.service;

import com.rodie.parcel.dto.*;
import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.ParcelRepository;
import com.rodie.parcel.repo.TrackingEventRepository;
import com.rodie.parcel.repo.UserRepository;
import com.rodie.parcel.repo.DeliveryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ParcelService {

    private final ParcelRepository parcelRepository;
    private final UserRepository userRepository;
    private final TrackingService trackingService;
    private final TrackingEventRepository trackingEventRepository;
    private final NotificationService notificationService;
    private final DeliveryRepository deliveryRepository;
    private final com.rodie.parcel.repo.RouteRepository routeRepository;
    private final PricingService pricingService;
    private final LocationService locationService;
    private final VerificationService verificationService;
    private final Random random = new Random();

    @Transactional
    public ApiResponse createParcel(CreateParcelRequest request, String username) {
        User sender = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found")));

        LocalDate deliveryDate = LocalDate.parse(request.getDeliveryDate());
        String dateStr = deliveryDate.format(DateTimeFormatter.ofPattern("yyyyMMdd"));

        // Generate unique parcel ID
        String parcelId = "PAR" + dateStr + String.format("%04d", random.nextInt(10000));
        while (parcelRepository.findByParcelId(parcelId).isPresent()) {
            parcelId = "PAR" + dateStr + String.format("%04d", random.nextInt(10000));
        }

        Double pickupLat = request.getPickupLat();
        Double pickupLng = request.getPickupLng();
        if (pickupLat == null || pickupLng == null) {
            LocationSearchResponse resolvedPickup = resolveLocationSafely(
                    buildLocationQuery(request.getPickupAddress(), request.getPickupRegion()),
                    request.getPickupRegion()
            );
            if (resolvedPickup != null) {
                pickupLat = resolvedPickup.getLatitude();
                pickupLng = resolvedPickup.getLongitude();
            }
        }

        Double destinationLat = request.getDestinationLat();
        Double destinationLng = request.getDestinationLng();
        if (destinationLat == null || destinationLng == null) {
            LocationSearchResponse resolvedDest = resolveLocationSafely(
                    buildLocationQuery(request.getDeliveryAddress(), request.getDeliveryRegion()),
                    request.getDeliveryRegion()
            );
            if (resolvedDest != null) {
                destinationLat = resolvedDest.getLatitude();
                destinationLng = resolvedDest.getLongitude();
            }
        }

        String calculatedDistance = null;
        String resolvedPrice = request.getPrice();
        if (pickupLat != null && pickupLng != null
                && destinationLat != null && destinationLng != null) {
            DistancePriceResponse distPrice = pricingService.calculateDistanceAndPrice(
                    pickupLat,
                    pickupLng,
                    destinationLat,
                    destinationLng
            );
            calculatedDistance = distPrice.getDistanceText();
            if (resolvedPrice == null || resolvedPrice.isBlank()) {
                resolvedPrice = String.valueOf(distPrice.getTotalPrice());
            }
        }

        Parcel parcel = Parcel.builder()
                .parcelId(parcelId)
                .sender(sender)
                .receiverName(request.getReceiverName())
                .receiverMobile(request.getReceiverMobile())
                .pickupRegion(request.getPickupRegion())
                .pickupAddress(request.getPickupAddress())
                .deliveryRegion(request.getDeliveryRegion())
                .deliveryAddress(request.getDeliveryAddress())
                .packageType(request.getPackageType())
                .weight(request.getWeight())
                .description(request.getDescription())
                .deliveryDate(deliveryDate)
                .title(request.getTitle())
                .size(request.getSize())
                .pickupLat(pickupLat)
                .pickupLng(pickupLng)
                .destinationLat(destinationLat)
                .destinationLng(destinationLng)
                .distance(calculatedDistance)
                .priceAmount(resolvedPrice)
                .status("CREATED")
                .build();

        parcelRepository.save(parcel);

        trackingService.logEvent(parcel, null, "CREATED", "Parcel order created successfully");

        notificationService.sendNotification(
                sender.getId(),
                "Parcel Created",
                "Your parcel order " + parcelId + " has been created.",
                "PARCEL_CREATED"
        );

        return ApiResponse.builder()
                .success(true)
                .message("Parcel created successfully")
                .parcelId(parcelId)
                .status("CREATED")
                .build();
    }

    @Transactional
    public ApiResponse publishParcel(String parcelId, String username) {
        User sender = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found")));

        Parcel parcel = parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new IllegalArgumentException("Parcel not found"));

        if (!parcel.getSender().getId().equals(sender.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("You do not own this parcel");
        }

        if (!"CREATED".equals(parcel.getStatus())) {
            throw new IllegalArgumentException("Only CREATED parcels can be published");
        }

        parcel.setStatus("AVAILABLE");
        parcelRepository.save(parcel);

        trackingService.logEvent(parcel, null, "AVAILABLE", "Parcel published and available for travelers");

        notificationService.sendNotification(
                sender.getId(),
                "Parcel Published",
                "Your parcel " + parcelId + " is now published and available for travelers.",
                "PARCEL_PUBLISHED"
        );

        return ApiResponse.builder()
                .success(true)
                .message("Parcel published successfully")
                .parcelId(parcelId)
                .status("AVAILABLE")
                .build();
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> getMyParcels(String username) {
        User sender = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found")));

        return parcelRepository.findBySender(sender).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> searchParcels(String fromRegion, String toRegion) {
        return searchParcels(fromRegion, toRegion, null, null, null, null, null, null, null, 50.0, null);
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> searchParcels(
            String from,
            String to,
            Double fromLat,
            Double fromLng,
            Double toLat,
            Double toLng,
            Double radiusKm,
            String username) {
        return searchParcels(from, to, fromLat, fromLng, toLat, toLng, null, null, null, radiusKm, username);
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> searchParcels(
            String from,
            String to,
            Double fromLat,
            Double fromLng,
            Double toLat,
            Double toLng,
            String location,
            Double lat,
            Double lng,
            Double radiusKm,
            String username) {

        if (username != null) {
            verificationService.assertTravelerVerified(username);
        }

        boolean hasFrom = hasSearchInput(from, fromLat, fromLng);
        boolean hasTo = hasSearchInput(to, toLat, toLng);
        boolean hasSingleLocation = hasSearchInput(location, lat, lng);

        if (!hasFrom && !hasTo && !hasSingleLocation) {
            throw new IllegalArgumentException(
                    "At least one search location ('from', 'to', 'location', or coordinates) is required");
        }

        double effectiveRadiusKm = (radiusKm != null && radiusKm > 0) ? radiusKm : 50.0;
        java.util.Map<String, LocationSearchResponse> geocodeCache = new java.util.HashMap<>();

        SearchPoint fromPoint = hasFrom ? resolveSearchPoint(from, fromLat, fromLng, geocodeCache) : null;
        SearchPoint toPoint = hasTo ? resolveSearchPoint(to, toLat, toLng, geocodeCache) : null;
        SearchPoint singlePoint = (!hasFrom && !hasTo && hasSingleLocation)
                ? resolveSearchPoint(location, lat, lng, geocodeCache)
                : null;

        List<ParcelResponse> matched = new java.util.ArrayList<>();
        for (Parcel parcel : parcelRepository.findByStatus("AVAILABLE")) {
            Double pickupDist = null;
            Double deliveryDist = null;

            if (singlePoint != null) {
                LocationMatchResult pickupResult = evaluateLocationMatch(
                        singlePoint,
                        parcel.getPickupLat(),
                        parcel.getPickupLng(),
                        parcel.getPickupRegion(),
                        parcel.getPickupAddress(),
                        effectiveRadiusKm,
                        geocodeCache
                );
                LocationMatchResult deliveryResult = evaluateLocationMatch(
                        singlePoint,
                        parcel.getDestinationLat(),
                        parcel.getDestinationLng(),
                        parcel.getDeliveryRegion(),
                        parcel.getDeliveryAddress(),
                        effectiveRadiusKm,
                        geocodeCache
                );

                pickupDist = pickupResult.distanceKm;
                deliveryDist = deliveryResult.distanceKm;

                if (!pickupResult.matches && !deliveryResult.matches) {
                    continue;
                }
            } else {
                if (fromPoint != null) {
                    LocationMatchResult pickupResult = evaluateLocationMatch(
                            fromPoint,
                            parcel.getPickupLat(),
                            parcel.getPickupLng(),
                            parcel.getPickupRegion(),
                            parcel.getPickupAddress(),
                            effectiveRadiusKm,
                            geocodeCache
                    );
                    pickupDist = pickupResult.distanceKm;
                    if (!pickupResult.matches) {
                        continue;
                    }
                }

                if (toPoint != null) {
                    LocationMatchResult deliveryResult = evaluateLocationMatch(
                            toPoint,
                            parcel.getDestinationLat(),
                            parcel.getDestinationLng(),
                            parcel.getDeliveryRegion(),
                            parcel.getDeliveryAddress(),
                            effectiveRadiusKm,
                            geocodeCache
                    );
                    deliveryDist = deliveryResult.distanceKm;
                    if (!deliveryResult.matches) {
                        continue;
                    }
                }
            }

            ParcelResponse resp = mapToResponse(parcel);
            resp.setPickupDistanceKm(pickupDist);
            resp.setDeliveryDistanceKm(deliveryDist);
            matched.add(resp);
        }

        matched.sort(Comparator.comparingDouble(resp -> {
            if (singlePoint != null) {
                double p = resp.getPickupDistanceKm() != null ? resp.getPickupDistanceKm() : 10_000.0;
                double d = resp.getDeliveryDistanceKm() != null ? resp.getDeliveryDistanceKm() : 10_000.0;
                return Math.min(p, d);
            }
            double total = 0.0;
            if (fromPoint != null) {
                total += resp.getPickupDistanceKm() != null ? resp.getPickupDistanceKm() : 10_000.0;
            }
            if (toPoint != null) {
                total += resp.getDeliveryDistanceKm() != null ? resp.getDeliveryDistanceKm() : 10_000.0;
            }
            return total;
        }));

        return matched;
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> getAvailableParcels() {
        return getAvailableParcels(null);
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> getAvailableParcels(String username) {
        if (username != null) {
            verificationService.assertTravelerVerified(username);
        }
        return parcelRepository.findByStatus("AVAILABLE")
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> getMatchingParcels(String username) {
        verificationService.assertTravelerVerified(username);

        User traveler = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Traveler not found")));

        List<com.rodie.parcel.entity.Route> myRoutes = routeRepository.findByTraveler(traveler);
        
        return parcelRepository.findByStatus("AVAILABLE").stream()
                .filter(parcel -> myRoutes.stream().anyMatch(route -> 
                    parcel.getPickupRegion() != null && parcel.getDeliveryRegion() != null &&
                    parcel.getPickupRegion().toLowerCase().contains(route.getFromRegion().toLowerCase().split(",")[0].trim()) &&
                    parcel.getDeliveryRegion().toLowerCase().contains(route.getToRegion().toLowerCase().split(",")[0].trim())
                ))
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ParcelResponse getParcelDetails(String parcelId) {
        Parcel parcel = parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new IllegalArgumentException("Parcel not found"));
        return mapToResponse(parcel);
    }

    @Transactional
    public void cancelParcel(String parcelId, String username) {
        User sender = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found")));

        Parcel parcel = parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new IllegalArgumentException("Parcel not found"));

        if (!parcel.getSender().getId().equals(sender.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("You do not own this parcel");
        }

        if ("COMPLETED".equals(parcel.getStatus()) || "CANCELLED".equals(parcel.getStatus())) {
            throw new IllegalArgumentException("Cannot cancel parcel in status: " + parcel.getStatus());
        }

        parcel.setStatus("CANCELLED");
        parcelRepository.save(parcel);

        trackingService.logEvent(parcel, null, "CANCELLED", "Parcel cancelled by sender");
    }

    public ParcelResponse mapToResponse(Parcel p) {
        // Resolve receiver user by mobile (if registered)
        String receiverId = null;
        Long receiverRoleId = null;
        if (p.getReceiverMobile() != null && !p.getReceiverMobile().isBlank()) {
            java.util.Optional<User> receiverOpt = userRepository.findByMobile(p.getReceiverMobile());
            if (receiverOpt.isPresent()) {
                User receiver = receiverOpt.get();
                receiverId = "USR" + receiver.getId();
                receiverRoleId = receiver.getRoleId();
            }
        }

        List<TrackingResponse.TrackingEventDetail> trackingEvents = trackingEventRepository
                .findByParcelParcelIdOrderByCreatedAtAsc(p.getParcelId())
                .stream()
                .map(e -> TrackingResponse.TrackingEventDetail.builder()
                        .status(e.getStatus())
                        .description(e.getDescription())
                        .createdAt(e.getCreatedAt() != null ? e.getCreatedAt().toString() : null)
                        .build())
                .collect(Collectors.toList());

        ParcelResponse response = ParcelResponse.builder()
                .parcelId(p.getParcelId())
                .pickupLocation(p.getPickupRegion() + ", " + p.getPickupAddress())
                .deliveryLocation(p.getDeliveryRegion() + ", " + p.getDeliveryAddress())
                .parcelType(p.getPackageType())
                .weight(p.getWeight())
                .description(p.getDescription())
                .receiverName(p.getReceiverName())
                .receiverMobile(p.getReceiverMobile())
                .receiverId(receiverId)
                .receiverRoleId(receiverRoleId)
                .deliveryDate(p.getDeliveryDate().toString())
                .status(p.getStatus())
                .senderId("USR" + p.getSender().getId())
                .title(p.getTitle())
                .size(p.getSize())
                .pickupLat(p.getPickupLat())
                .pickupLng(p.getPickupLng())
                .destinationLat(p.getDestinationLat())
                .destinationLng(p.getDestinationLng())
                .distance(p.getDistance())
                .price(p.getPriceAmount())
                .pickupOtp(p.getPickupOtp())
                .deliveryOtp(p.getDeliveryOtp())
                .trackingEvents(trackingEvents)
                .build();

        // If parcel is assigned or in transit, fetch delivery info to get assigned traveler
        if (!"CREATED".equals(p.getStatus()) && !"AVAILABLE".equals(p.getStatus()) && !"CANCELLED".equals(p.getStatus())) {
            deliveryRepository.findByParcelParcelId(p.getParcelId()).ifPresent(delivery -> {
                User traveler = delivery.getTraveler();
                if (traveler != null) {
                    response.setAssignedTraveler(ParcelResponse.AssignedTraveler.builder()
                            .id("USR" + traveler.getId())
                            .name(traveler.getDisplayName())
                            .mobile(traveler.getMobile())
                            .profileImage(traveler.getPhotoURL())
                            .rating(4.8) // Default rating or fetch from TravelerProfile
                            .build());
                }
            });
        }

        return response;
    }

    private boolean hasSearchInput(String text, Double lat, Double lng) {
        return (text != null && !text.isBlank()) || (lat != null && lng != null);
    }

    private SearchPoint resolveSearchPoint(
            String text,
            Double lat,
            Double lng,
            java.util.Map<String, LocationSearchResponse> geocodeCache) {
        String rawText = (text != null && !text.isBlank()) ? text.trim() : null;
        Double resolvedLat = lat;
        Double resolvedLng = lng;
        String resolvedCity = rawText;

        if ((resolvedLat == null || resolvedLng == null) && rawText != null) {
            LocationSearchResponse loc = resolveLocationCached(rawText, null, geocodeCache);
            if (loc != null) {
                resolvedLat = loc.getLatitude();
                resolvedLng = loc.getLongitude();
                if (loc.getCity() != null && !loc.getCity().isBlank()) {
                    resolvedCity = loc.getCity();
                }
            }
        }
        return new SearchPoint(resolvedLat, resolvedLng, rawText, resolvedCity);
    }

    private LocationMatchResult evaluateLocationMatch(
            SearchPoint searchPoint,
            Double parcelLat,
            Double parcelLng,
            String parcelRegion,
            String parcelAddress,
            double radiusKm,
            java.util.Map<String, LocationSearchResponse> geocodeCache) {
        Double targetLat = parcelLat;
        Double targetLng = parcelLng;

        if (searchPoint.lat != null && searchPoint.lng != null) {
            if (targetLat == null || targetLng == null) {
                LocationSearchResponse resolvedParcelLoc = resolveLocationCached(
                        buildLocationQuery(parcelAddress, parcelRegion),
                        parcelRegion,
                        geocodeCache
                );
                if (resolvedParcelLoc != null) {
                    targetLat = resolvedParcelLoc.getLatitude();
                    targetLng = resolvedParcelLoc.getLongitude();
                }
            }

            if (targetLat != null && targetLng != null) {
                double dist = roundTwoDecimals(pricingService.haversineKm(
                        searchPoint.lat, searchPoint.lng, targetLat, targetLng));
                return new LocationMatchResult(dist <= radiusKm, dist);
            }

            if (searchPoint.resolvedCity == null && searchPoint.rawText == null) {
                searchPoint.resolvedCity = resolveReverseCitySafely(searchPoint.lat, searchPoint.lng);
            }
        }

        boolean textMatch = matchesCityText(parcelRegion, parcelAddress, searchPoint.rawText, searchPoint.resolvedCity);
        return new LocationMatchResult(textMatch, null);
    }

    private LocationSearchResponse resolveLocationCached(
            String primaryQuery,
            String fallbackQuery,
            java.util.Map<String, LocationSearchResponse> geocodeCache) {
        for (String query : new String[]{primaryQuery, fallbackQuery}) {
            if (query == null || query.isBlank()) {
                continue;
            }
            String key = query.trim().toLowerCase();
            LocationSearchResponse cached = geocodeCache.get(key);
            if (cached == null) {
                LocationSearchResponse fetched = resolveLocationSafely(query.trim(), null);
                cached = fetched != null ? fetched : LocationSearchResponse.builder().build();
                geocodeCache.put(key, cached);
            }
            if (cached.getLatitude() != null && cached.getLongitude() != null) {
                return cached;
            }
        }
        return null;
    }

    private String resolveReverseCitySafely(Double lat, Double lng) {
        if (lat == null || lng == null) {
            return "";
        }
        try {
            LocationSearchResponse reversed = locationService.reverseGeocode(lat, lng);
            if (reversed != null) {
                if (reversed.getCity() != null && !reversed.getCity().isBlank()) {
                    return reversed.getCity();
                }
                if (reversed.getName() != null && !reversed.getName().isBlank()) {
                    return reversed.getName();
                }
            }
        } catch (Exception ex) {
            log.debug("Reverse geocode fallback for ({}, {}): {}", lat, lng, ex.getMessage());
        }
        return "";
    }

    private LocationSearchResponse resolveLocationSafely(String primaryQuery, String fallbackQuery) {
        for (String query : new String[]{primaryQuery, fallbackQuery}) {
            if (query == null || query.isBlank()) {
                continue;
            }
            try {
                List<LocationSearchResponse> results = locationService.searchLocations(query.trim(), 1);
                if (results != null && !results.isEmpty()) {
                    LocationSearchResponse first = results.get(0);
                    if (first.getLatitude() != null && first.getLongitude() != null) {
                        return first;
                    }
                }
            } catch (Exception ex) {
                log.debug("Geolocation lookup fallback for query '{}': {}", query, ex.getMessage());
            }
        }
        return null;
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

    private boolean matchesCityText(String region, String address, String rawQuery, String resolvedCity) {
        String haystack = ((region != null ? region : "") + " " + (address != null ? address : "")).toLowerCase();
        if (haystack.isBlank()) {
            return false;
        }
        for (String candidate : new String[]{rawQuery, resolvedCity}) {
            if (candidate == null || candidate.isBlank()) {
                continue;
            }
            for (String part : candidate.toLowerCase().split(",")) {
                String token = part.trim();
                if (!token.isEmpty() && haystack.contains(token)) {
                    return true;
                }
            }
        }
        return false;
    }

    private double roundTwoDecimals(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static final class SearchPoint {
        private final Double lat;
        private final Double lng;
        private final String rawText;
        private String resolvedCity;

        private SearchPoint(Double lat, Double lng, String rawText, String resolvedCity) {
            this.lat = lat;
            this.lng = lng;
            this.rawText = rawText;
            this.resolvedCity = resolvedCity;
        }
    }

    private static final class LocationMatchResult {
        private final boolean matches;
        private final Double distanceKm;

        private LocationMatchResult(boolean matches, Double distanceKm) {
            this.matches = matches;
            this.distanceKm = distanceKm;
        }
    }
}
