package com.rodie.parcel.service;

import com.rodie.parcel.dto.DeliveryApplicationRequest;
import com.rodie.parcel.dto.DeliveryApplicationResponse;
import com.rodie.parcel.entity.*;
import com.rodie.parcel.repo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeliveryApplicationService {

    private final DeliveryApplicationRepository applicationRepository;
    private final ParcelRepository parcelRepository;
    private final RouteRepository routeRepository;
    private final UserRepository userRepository;
    private final DeliveryRepository deliveryRepository;
    private final TrackingService trackingService;
    private final NotificationService notificationService;
    private final ChatService chatService;
    private final VerificationService verificationService;
    private final Random random = new Random();

    @Transactional
    public DeliveryApplicationResponse applyForDelivery(DeliveryApplicationRequest request, String username) {
        verificationService.assertTravelerVerified(username);

        User traveler = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Traveler not found")));

        // Find parcel by numeric ID or string ID
        Parcel parcel = null;
        try {
            Long numId = Long.parseLong(request.getParcelId());
            parcel = parcelRepository.findById(numId).orElse(null);
        } catch (NumberFormatException e) {
            // Ignored
        }
        if (parcel == null) {
            parcel = parcelRepository.findByParcelId(request.getParcelId())
                    .orElseThrow(() -> new IllegalArgumentException("Parcel not found"));
        }

        if (!"AVAILABLE".equals(parcel.getStatus())) {
            throw new IllegalArgumentException("Parcel is not available for applications");
        }

        if (parcel.getSender().getId().equals(traveler.getId())) {
            throw new IllegalArgumentException("You cannot apply to deliver your own parcel");
        }

        // Find route by numeric ID or string ID
        Route route = null;
        try {
            Long numId = Long.parseLong(request.getRouteId());
            route = routeRepository.findById(numId).orElse(null);
        } catch (NumberFormatException e) {
            // Ignored
        }
        if (route == null) {
            route = routeRepository.findByRouteId(request.getRouteId())
                    .orElseThrow(() -> new IllegalArgumentException("Route not found"));
        }

        if (!route.getTraveler().getId().equals(traveler.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Route does not belong to you");
        }

        if (route.getStatus() != null && !"ACTIVE".equalsIgnoreCase(route.getStatus())) {
            throw new IllegalArgumentException("Selected route is not active");
        }

        // Prevent duplicate applications
        if (applicationRepository.findByParcelAndTraveler(parcel, traveler).isPresent()) {
            throw new IllegalArgumentException("You have already applied for this parcel");
        }

        String appId = "APP" + String.format("%05d", random.nextInt(100000));
        while (applicationRepository.findByApplicationId(appId).isPresent()) {
            appId = "APP" + String.format("%05d", random.nextInt(100000));
        }

        DeliveryApplication application = DeliveryApplication.builder()
                .applicationId(appId)
                .parcel(parcel)
                .traveler(traveler)
                .route(route)
                .status("PENDING")
                .build();

        applicationRepository.save(application);

        // Tracking & notifications
        trackingService.logEvent(parcel, null, "PENDING", "Traveler " + traveler.getDisplayName() + " applied for delivery");
        
        notificationService.sendNotification(
                parcel.getSender().getId(),
                "New Delivery Application",
                "Traveler " + traveler.getDisplayName() + " has applied for your parcel " + parcel.getParcelId(),
                "TRAVELER_APPLIED"
        );

        return mapToResponse(application);
    }

    @Transactional(readOnly = true)
    public List<DeliveryApplicationResponse> getMyApplications(String username) {
        User traveler = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Traveler not found")));

        return applicationRepository.findByTraveler(traveler).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DeliveryApplicationResponse> getParcelApplications(String parcelId, String username) {
        User sender = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found")));

        Parcel parcel = parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new IllegalArgumentException("Parcel not found"));

        if (!parcel.getSender().getId().equals(sender.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("You do not own this parcel");
        }

        return applicationRepository.findByParcelParcelId(parcelId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public void acceptApplication(String applicationId, String username) {
        User sender = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found")));

        DeliveryApplication targetApp = applicationRepository.findByApplicationId(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));

        Parcel parcel = targetApp.getParcel();
        if (!parcel.getSender().getId().equals(sender.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Only parcel owner can accept/reject traveler");
        }

        if (!"AVAILABLE".equals(parcel.getStatus())) {
            throw new IllegalArgumentException("Parcel is no longer available for assignment");
        }

        // Accept application
        targetApp.setStatus("ACCEPTED");
        targetApp.setAcceptedAt(LocalDateTime.now());
        applicationRepository.save(targetApp);

        // Reject other applications for the same parcel
        List<DeliveryApplication> otherApps = applicationRepository.findByParcelParcelId(parcel.getParcelId());
        for (DeliveryApplication app : otherApps) {
            if (!app.getId().equals(targetApp.getId()) && "PENDING".equals(app.getStatus())) {
                app.setStatus("REJECTED");
                applicationRepository.save(app);
                
                notificationService.sendNotification(
                        app.getTraveler().getId(),
                        "Application Rejected",
                        "Your application for parcel " + parcel.getParcelId() + " was not accepted",
                        "TRAVELER_REJECTED"
                );
            }
        }

        // Update parcel status to ASSIGNED
        parcel.setStatus("ASSIGNED");
        parcelRepository.save(parcel);

        // Create delivery assignment
        String deliveryId = "DEL" + String.format("%06d", random.nextInt(1000000));
        while (deliveryRepository.findByDeliveryId(deliveryId).isPresent()) {
            deliveryId = "DEL" + String.format("%06d", random.nextInt(1000000));
        }

        Delivery delivery = Delivery.builder()
                .deliveryId(deliveryId)
                .parcel(parcel)
                .traveler(targetApp.getTraveler())
                .route(targetApp.getRoute())
                .application(targetApp)
                .status("ASSIGNED")
                .build();
        deliveryRepository.save(delivery);

        // Track events
        trackingService.logEvent(parcel, delivery, "ACCEPTED", "Sender accepted traveler " + targetApp.getTraveler().getDisplayName());
        trackingService.logEvent(parcel, delivery, "ASSIGNED", "Delivery " + deliveryId + " assigned to traveler");

        // Notify traveler
        notificationService.sendNotification(
                targetApp.getTraveler().getId(),
                "Application Accepted",
                "Your delivery application for parcel " + parcel.getParcelId() + " has been accepted! Proceed to pickup.",
                "TRAVELER_ACCEPTED"
        );
        
        // Create Chat
        chatService.createChat(parcel.getParcelId(), username);
    }

    @Transactional
    public void rejectApplication(String applicationId, String username) {
        User sender = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Sender not found")));

        DeliveryApplication targetApp = applicationRepository.findByApplicationId(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));

        Parcel parcel = targetApp.getParcel();
        if (!parcel.getSender().getId().equals(sender.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("Only parcel owner can accept/reject traveler");
        }

        if (!"PENDING".equals(targetApp.getStatus())) {
            throw new IllegalArgumentException("Application is not in PENDING status");
        }

        targetApp.setStatus("REJECTED");
        applicationRepository.save(targetApp);

        // Notify traveler
        notificationService.sendNotification(
                targetApp.getTraveler().getId(),
                "Application Rejected",
                "Your application for parcel " + parcel.getParcelId() + " was rejected by the sender",
                "TRAVELER_REJECTED"
        );
    }

    private DeliveryApplicationResponse mapToResponse(DeliveryApplication app) {
        int completedCount = deliveryRepository.findByTraveler(app.getTraveler()).stream()
                .filter(d -> "COMPLETED".equals(d.getStatus()))
                .collect(Collectors.toList()).size();

        return DeliveryApplicationResponse.builder()
                .applicationId(app.getApplicationId())
                .parcelId(app.getParcel().getParcelId())
                .routeId(app.getRoute().getRouteId())
                .travelerId(app.getTraveler().getId())
                .travelerName(app.getTraveler().getDisplayName())
                .travelerPhoto(app.getTraveler().getPhotoURL())
                .rating(5.0) // Average rating
                .completedDeliveries(completedCount)
                .routeFrom(app.getRoute().getFromRegion())
                .routeTo(app.getRoute().getToRegion())
                .travelDate(app.getRoute().getTravelDate().toString())
                .status(app.getStatus())
                .appliedAt(app.getAppliedAt().toString())
                .build();
    }
}
