package com.rodie.parcel.service;

import com.rodie.parcel.dto.*;
import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.DeliveryApplicationRepository;
import com.rodie.parcel.repo.DeliveryRepository;
import com.rodie.parcel.repo.ParcelRepository;
import com.rodie.parcel.repo.PaymentRepository;
import com.rodie.parcel.repo.ReviewRepository;
import com.rodie.parcel.repo.TrackingEventRepository;
import com.rodie.parcel.repo.UserRepository;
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
    private final DeliveryApplicationRepository deliveryApplicationRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;
    private final ReviewRepository reviewRepository;
    private final ReviewService reviewService;
    private final com.rodie.parcel.repo.RouteRepository routeRepository;
    private final PricingService pricingService;
    private final LocationService locationService;
    private final VerificationService verificationService;
    private final RouteMatchingService routeMatchingService;
    private final com.rodie.parcel.config.RouteMatchingProperties matchingProperties;
    private final Random random = new Random();

    @Transactional
    public ApiResponse createParcel(CreateParcelRequest request, String username) {
        User sender = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found")));

        LocalDate deliveryDate = LocalDate.parse(request.getDeliveryDate());
        LocalDate pickupDate = (request.getPickupDate() != null && !request.getPickupDate().isBlank())
                ? LocalDate.parse(request.getPickupDate())
                : LocalDate.now();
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

        boolean autoPublish = Boolean.TRUE.equals(request.getPublish());
        String initialStatus = autoPublish ? "AVAILABLE" : "CREATED";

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
                .pickupDate(pickupDate)
                .verificationStatus("APPROVED")
                .title(request.getTitle())
                .size(request.getSize())
                .pickupLat(pickupLat)
                .pickupLng(pickupLng)
                .destinationLat(destinationLat)
                .destinationLng(destinationLng)
                .distance(calculatedDistance)
                .priceAmount(resolvedPrice)
                .paymentStatus("UNPAID")
                .status(initialStatus)
                .build();

        parcelRepository.save(parcel);

        trackingService.logEvent(parcel, null, "CREATED", "Parcel order created successfully");
        if (autoPublish) {
            trackingService.logEvent(parcel, null, "AVAILABLE", "Parcel published and available for travelers");
        }

        notificationService.sendNotification(
                sender.getId(),
                autoPublish ? "Parcel Created & Published" : "Parcel Created",
                autoPublish
                        ? "Your parcel order " + parcelId + " is now published and available for travelers."
                        : "Your parcel order " + parcelId + " has been created.",
                autoPublish ? "PARCEL_PUBLISHED" : "PARCEL_CREATED"
        );

        java.util.Map<String, Object> metadata = new java.util.LinkedHashMap<>();
        metadata.put("price", resolvedPrice);
        metadata.put("distance", calculatedDistance);
        metadata.put("paymentStatus", "UNPAID");

        return ApiResponse.builder()
                .success(true)
                .message(autoPublish ? "Parcel created and published successfully" : "Parcel created successfully")
                .parcelId(parcelId)
                .status(initialStatus)
                .data(metadata)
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
        if (parcel.getVerificationStatus() == null || parcel.getVerificationStatus().isBlank()) {
            parcel.setVerificationStatus("APPROVED");
        }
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

    @Transactional(readOnly = true, noRollbackFor = IllegalArgumentException.class)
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

        // When both origin and destination are provided, run route-corridor geolocation matching
        if (hasFrom && hasTo) {
            try {
                boolean hasExplicitRadius = radiusKm != null && radiusKm > 0;
                Double corridorRadius = hasExplicitRadius
                        ? Math.min(radiusKm, matchingProperties.getMaxCorridorRadiusKm())
                        : matchingProperties.getDefaultCorridorRadiusKm();
                RouteParcelSearchRequest.RouteParcelSearchRequestBuilder reqBuilder = RouteParcelSearchRequest.builder()
                        .fromLocation(from)
                        .toLocation(to)
                        .fromLat(fromLat)
                        .fromLng(fromLng)
                        .toLat(toLat)
                        .toLng(toLng)
                        .corridorRadiusKm(corridorRadius)
                        .includeDetourMatches(true);
                if (hasExplicitRadius) {
                    reqBuilder.pickupRadiusKm(radiusKm);
                    reqBuilder.deliveryRadiusKm(radiusKm);
                    reqBuilder.maxDetourKm(Math.max(matchingProperties.getMaxDetourDistanceKm(), radiusKm));
                }
                RouteParcelSearchResponse routeResult = routeMatchingService.searchParcelsByRoute(
                        reqBuilder.build(), username);
                return routeResult.getParcels().stream()
                        .map(this::toParcelResponse)
                        .collect(Collectors.toList());
            } catch (IllegalArgumentException ex) {
                log.debug("Route coordinate resolution fell back to text matching: {}", ex.getMessage());
            }
        }

        double effectiveRadiusKm = (radiusKm != null && radiusKm > 0) ? radiusKm : 50.0;
        java.util.Map<String, LocationSearchResponse> geocodeCache = new java.util.HashMap<>();

        SearchPoint fromPoint = hasFrom ? resolveSearchPoint(from, fromLat, fromLng, geocodeCache) : null;
        SearchPoint toPoint = hasTo ? resolveSearchPoint(to, toLat, toLng, geocodeCache) : null;
        SearchPoint singlePoint = (!hasFrom && !hasTo && hasSingleLocation)
                ? resolveSearchPoint(location, lat, lng, geocodeCache)
                : null;

        LocalDate minDate = matchingProperties.isExcludeExpiredParcels()
                ? LocalDate.now()
                : LocalDate.of(1970, 1, 1);
        List<Parcel> candidates = loadSingleSearchCandidates(
                fromPoint, toPoint, singlePoint, effectiveRadiusKm, minDate);

        List<ParcelResponse> matched = new java.util.ArrayList<>();
        for (Parcel parcel : candidates) {
            if (matchingProperties.isExcludeExpiredParcels()
                    && parcel.getDeliveryDate() != null && parcel.getDeliveryDate().isBefore(minDate)) {
                continue;
            }
            if (parcel.getVerificationStatus() != null
                    && !"APPROVED".equalsIgnoreCase(parcel.getVerificationStatus())
                    && !"VERIFIED".equalsIgnoreCase(parcel.getVerificationStatus())) {
                continue;
            }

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
    public List<ParcelResponse> getAvailableParcels(String username) {
        if (username != null) {
            verificationService.assertTravelerVerified(username);
        }
        return parcelRepository.findByStatus("AVAILABLE")
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true, noRollbackFor = IllegalArgumentException.class)
    public List<ParcelResponse> getMatchingParcels(String username) {
        verificationService.assertTravelerVerified(username);

        User traveler = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Traveler not found")));

        List<com.rodie.parcel.entity.Route> myRoutes = routeRepository.findByTraveler(traveler);
        java.util.Map<String, ParcelResponse> deduped = new java.util.LinkedHashMap<>();

        for (com.rodie.parcel.entity.Route route : myRoutes) {
            if (route.getStatus() != null && !"ACTIVE".equalsIgnoreCase(route.getStatus())) {
                continue;
            }
            try {
                RouteParcelSearchResponse routeMatch = routeMatchingService.matchParcelsForSavedRoute(
                        route.getRouteId(), null, null, username);
                for (RouteMatchedParcelResponse card : routeMatch.getParcels()) {
                    ParcelResponse mapped = toParcelResponse(card);
                    ParcelResponse existing = deduped.get(mapped.getParcelId());
                    if (existing == null || (mapped.getMatchScore() != null
                            && (existing.getMatchScore() == null || mapped.getMatchScore() > existing.getMatchScore()))) {
                        deduped.put(mapped.getParcelId(), mapped);
                    }
                }
            } catch (IllegalArgumentException ex) {
                log.debug("Falling back to text match for route {}: {}", route.getRouteId(), ex.getMessage());
                for (Parcel parcel : parcelRepository.findByStatus("AVAILABLE")) {
                    if (parcel.getPickupRegion() != null && parcel.getDeliveryRegion() != null
                            && parcel.getPickupRegion().toLowerCase().contains(route.getFromRegion().toLowerCase().split(",")[0].trim())
                            && parcel.getDeliveryRegion().toLowerCase().contains(route.getToRegion().toLowerCase().split(",")[0].trim())) {
                        deduped.putIfAbsent(parcel.getParcelId(), mapToResponse(parcel));
                    }
                }
            }
        }

        List<ParcelResponse> results = new java.util.ArrayList<>(deduped.values());
        results.sort(Comparator.comparingDouble(
                (ParcelResponse r) -> r.getMatchScore() != null ? r.getMatchScore() : 0.0).reversed());
        return results;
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

        if ("PICKED_UP".equals(parcel.getStatus())
                || "IN_TRANSIT".equals(parcel.getStatus())
                || "OTP_VERIFIED".equals(parcel.getStatus())
                || "COMPLETED".equals(parcel.getStatus())
                || "CANCELLED".equals(parcel.getStatus())) {
            throw new IllegalArgumentException("Cannot cancel parcel in status: " + parcel.getStatus());
        }

        // Refund any escrowed payment & cancel pending delivery/applications
        paymentService.refundOnCancel(parcel);
        deliveryRepository.findByParcelParcelId(parcel.getParcelId()).ifPresent(delivery -> {
            delivery.setStatus("CANCELLED");
            deliveryRepository.save(delivery);
        });
        deliveryApplicationRepository.findByParcelParcelId(parcel.getParcelId()).forEach(app -> {
            if ("PENDING".equals(app.getStatus()) || "ACCEPTED".equals(app.getStatus())) {
                app.setStatus("CANCELLED");
                deliveryApplicationRepository.save(app);
            }
        });

        parcel.setStatus("CANCELLED");
        parcelRepository.save(parcel);

        trackingService.logEvent(parcel, null, "CANCELLED", "Parcel cancelled by sender");
    }

    /**
     * Updates the receiver mobile (and optional receiver name) on a parcel.
     * Permitted for the parcel sender or the assigned traveler prior to OTP verification.
     */
    @Transactional
    public ParcelResponse updateReceiverDetails(String parcelId, UpdateReceiverRequest request, String username) {
        User caller = resolveUser(username);

        Parcel parcel = parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new IllegalArgumentException("Parcel not found"));

        boolean isSender = parcel.getSender() != null && parcel.getSender().getId().equals(caller.getId());
        boolean isAssignedTraveler = deliveryRepository.findByParcelParcelId(parcel.getParcelId())
                .map(d -> d.getTraveler() != null && d.getTraveler().getId().equals(caller.getId()))
                .orElse(false);

        if (!isSender && !isAssignedTraveler) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Only the parcel sender or assigned traveler can update receiver details");
        }

        if ("OTP_VERIFIED".equals(parcel.getStatus())
                || "COMPLETED".equals(parcel.getStatus())
                || "CANCELLED".equals(parcel.getStatus())) {
            throw new IllegalArgumentException("Cannot update receiver details in status: " + parcel.getStatus());
        }

        String updatedMobile = request.getReceiverMobile().trim();
        boolean mobileChanged = !updatedMobile.equals(parcel.getReceiverMobile());
        parcel.setReceiverMobile(updatedMobile);
        if (mobileChanged) {
            // Clear any previously generated OTP tied to the old receiver mobile
            parcel.setDeliveryOtp(null);
        }

        if (request.getReceiverName() != null && !request.getReceiverName().isBlank()) {
            parcel.setReceiverName(request.getReceiverName().trim());
        }

        parcelRepository.save(parcel);
        trackingService.logEvent(parcel, null, "RECEIVER_UPDATED",
                "Receiver details updated to " + parcel.getReceiverName() + " (" + parcel.getReceiverMobile() + ")");

        return mapToResponse(parcel);
    }

    private User resolveUser(String username) {
        return userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                        .orElseThrow(() -> new IllegalArgumentException("User not found")));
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

        com.rodie.parcel.entity.Payment payment = paymentRepository.findByParcelParcelId(p.getParcelId()).orElse(null);
        com.rodie.parcel.entity.Review review = reviewRepository.findByParcelParcelId(p.getParcelId()).orElse(null);
        int applicationCount = deliveryApplicationRepository.findByParcelParcelId(p.getParcelId()).size();

        String resolvedPaymentStatus = payment != null
                ? payment.getStatus()
                : (p.getPaymentStatus() != null ? p.getPaymentStatus() : "UNPAID");
        boolean senderPaid = payment != null && Boolean.TRUE.equals(payment.getSenderPaid());
        boolean travelerPaid = payment != null && Boolean.TRUE.equals(payment.getTravelerPaid());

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
                .pickupDate(p.getPickupDate() != null ? p.getPickupDate().toString()
                        : (p.getCreatedAt() != null ? p.getCreatedAt().toLocalDate().toString() : null))
                .verificationStatus(p.getVerificationStatus() != null ? p.getVerificationStatus() : "APPROVED")
                .senderName(p.getSender() != null ? p.getSender().getDisplayName() : null)
                .senderMobile(p.getSender() != null ? p.getSender().getMobile() : null)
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
                .deliveryOtp(p.getDeliveryOtp())
                .paymentStatus(resolvedPaymentStatus)
                .senderPaid(senderPaid)
                .travelerPaid(travelerPaid)
                .paymentId(payment != null ? payment.getPaymentId() : null)
                .payoutStatus(payment != null ? payment.getPayoutStatus() : "NOT_PAID")
                .ratingSubmitted(review != null)
                .myRating(review != null ? review.getRating() : null)
                .applicationCount(applicationCount)
                .trackingEvents(trackingEvents)
                .build();

        // If parcel is assigned, payment pending, or in transit, fetch delivery info to get assigned traveler
        if (!"CREATED".equals(p.getStatus()) && !"AVAILABLE".equals(p.getStatus()) && !"CANCELLED".equals(p.getStatus())) {
            deliveryRepository.findByParcelParcelId(p.getParcelId()).ifPresent(delivery -> {
                User traveler = delivery.getTraveler();
                if (traveler != null) {
                    double avgRating = reviewService.getAverageRating(traveler.getId());
                    response.setAssignedTraveler(ParcelResponse.AssignedTraveler.builder()
                            .id("USR" + traveler.getId())
                            .name(traveler.getDisplayName())
                            .mobile(traveler.getMobile())
                            .profileImage(traveler.getPhotoURL())
                            .rating(avgRating)
                            .build());
                }
            });
        }

        return response;
    }

    private List<Parcel> loadSingleSearchCandidates(
            SearchPoint fromPoint,
            SearchPoint toPoint,
            SearchPoint singlePoint,
            double radiusKm,
            LocalDate minDate) {
        double padKm = radiusKm + 2.0;
        java.util.Map<String, Parcel> byId = new java.util.LinkedHashMap<>();

        if (singlePoint != null && singlePoint.lat != null && singlePoint.lng != null) {
            com.rodie.parcel.util.GeoUtils.BoundingBox bbox =
                    com.rodie.parcel.util.GeoUtils.boundingBoxForPoint(singlePoint.lat, singlePoint.lng, padKm);
            parcelRepository.findAvailableInEndpointBoundingBox(
                    bbox.minLat(), bbox.maxLat(), bbox.minLng(), bbox.maxLng(), minDate)
                    .forEach(p -> byId.putIfAbsent(p.getParcelId(), p));
            parcelRepository.findAvailableWithoutCoordinates(minDate)
                    .forEach(p -> byId.putIfAbsent(p.getParcelId(), p));
            return new java.util.ArrayList<>(byId.values());
        }
        if (fromPoint != null && fromPoint.lat != null && fromPoint.lng != null) {
            com.rodie.parcel.util.GeoUtils.BoundingBox bbox =
                    com.rodie.parcel.util.GeoUtils.boundingBoxForPoint(fromPoint.lat, fromPoint.lng, padKm);
            parcelRepository.findAvailableInPickupBoundingBox(
                    bbox.minLat(), bbox.maxLat(), bbox.minLng(), bbox.maxLng(), minDate)
                    .forEach(p -> byId.putIfAbsent(p.getParcelId(), p));
            parcelRepository.findAvailableWithoutCoordinates(minDate)
                    .forEach(p -> byId.putIfAbsent(p.getParcelId(), p));
            return new java.util.ArrayList<>(byId.values());
        }
        if (toPoint != null && toPoint.lat != null && toPoint.lng != null) {
            com.rodie.parcel.util.GeoUtils.BoundingBox bbox =
                    com.rodie.parcel.util.GeoUtils.boundingBoxForPoint(toPoint.lat, toPoint.lng, padKm);
            parcelRepository.findAvailableInDeliveryBoundingBox(
                    bbox.minLat(), bbox.maxLat(), bbox.minLng(), bbox.maxLng(), minDate)
                    .forEach(p -> byId.putIfAbsent(p.getParcelId(), p));
            parcelRepository.findAvailableWithoutCoordinates(minDate)
                    .forEach(p -> byId.putIfAbsent(p.getParcelId(), p));
            return new java.util.ArrayList<>(byId.values());
        }
        return parcelRepository.findByStatus("AVAILABLE");
    }

    private ParcelResponse toParcelResponse(RouteMatchedParcelResponse card) {
        return ParcelResponse.builder()
                .parcelId(card.getParcelId())
                .pickupLocation(card.getPickupLocation())
                .deliveryLocation(card.getDeliveryLocation())
                .parcelType(card.getParcelType())
                .weight(card.getWeight())
                .description(card.getDescription())
                .deliveryDate(card.getDeliveryDeadline())
                .pickupDate(card.getPickupDate())
                .status(card.getStatus())
                .verificationStatus(card.getVerificationStatus())
                .senderId(card.getSender() != null ? card.getSender().getId() : null)
                .senderName(card.getSender() != null ? card.getSender().getName() : null)
                .senderMobile(card.getSender() != null ? card.getSender().getMobile() : null)
                .title(card.getTitle())
                .size(card.getSize())
                .pickupLat(card.getPickupLat())
                .pickupLng(card.getPickupLng())
                .destinationLat(card.getDestinationLat())
                .destinationLng(card.getDestinationLng())
                .distance(card.getPickupToDeliveryDistanceKm() != null
                        ? String.format("%.2f km", card.getPickupToDeliveryDistanceKm()) : null)
                .price(card.getRewardAmount())
                .pickupDistanceKm(card.getPickupDistanceFromOriginKm())
                .deliveryDistanceKm(card.getDeliveryDistanceFromDestinationKm())
                .distanceFromRouteKm(card.getDistanceFromRouteKm())
                .estimatedDetourKm(card.getEstimatedDetourKm())
                .matchScore(card.getMatchScore())
                .matchType(card.getMatchType())
                .canApply(card.getCanApply())
                .alreadyApplied(card.getAlreadyApplied())
                .trackingEvents(card.getTrackingEvents())
                .build();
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
        java.util.LinkedHashSet<String> queries = new java.util.LinkedHashSet<>();
        if (primaryQuery != null && !primaryQuery.isBlank()) {
            queries.add(primaryQuery.trim());
        }
        if (fallbackQuery != null && !fallbackQuery.isBlank()) {
            queries.add(fallbackQuery.trim());
        }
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
                log.debug("Geolocation lookup fallback for query '{}': {}", query, ex.getMessage());
            }
        }
        return null;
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
