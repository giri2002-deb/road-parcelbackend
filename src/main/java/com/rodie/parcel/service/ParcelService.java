package com.rodie.parcel.service;

import com.rodie.parcel.dto.*;
import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.ParcelRepository;
import com.rodie.parcel.repo.UserRepository;
import com.rodie.parcel.repo.DeliveryRepository;
import com.rodie.parcel.entity.Delivery;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
    private final NotificationService notificationService;
    private final DeliveryRepository deliveryRepository;
    private final com.rodie.parcel.repo.RouteRepository routeRepository;
    private final PricingService pricingService;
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

        String calculatedDistance = null;
        String resolvedPrice = request.getPrice();
        if (request.getPickupLat() != null && request.getPickupLng() != null
                && request.getDestinationLat() != null && request.getDestinationLng() != null) {
            DistancePriceResponse distPrice = pricingService.calculateDistanceAndPrice(
                    request.getPickupLat(),
                    request.getPickupLng(),
                    request.getDestinationLat(),
                    request.getDestinationLng()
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
                .pickupLat(request.getPickupLat())
                .pickupLng(request.getPickupLng())
                .destinationLat(request.getDestinationLat())
                .destinationLng(request.getDestinationLng())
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
        return parcelRepository.findByPickupRegionIgnoreCaseAndDeliveryRegionIgnoreCaseAndStatus(fromRegion, toRegion, "AVAILABLE")
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> getAvailableParcels() {
        return parcelRepository.findByStatus("AVAILABLE")
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> getMatchingParcels(String username) {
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
}
