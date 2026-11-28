package com.rodie.parcel.service;

import com.rodie.parcel.dto.ApiResponse;
import com.rodie.parcel.dto.DeliveryApplicationRequest;
import com.rodie.parcel.dto.DeliveryApplicationResponse;
import com.rodie.parcel.dto.PaymentResponse;
import com.rodie.parcel.entity.*;
import com.rodie.parcel.repo.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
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
    private final PaymentService paymentService;
    private final ReviewService reviewService;
    private final Random random = new Random();

    @Transactional
    public DeliveryApplicationResponse applyForDelivery(DeliveryApplicationRequest request, String username) {
        verificationService.assertTravelerVerified(username);

        User traveler = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                        .orElseThrow(() -> new IllegalArgumentException("Traveler not found")));

        Parcel parcel = resolveParcel(request.getParcelId());

        if (!"AVAILABLE".equals(parcel.getStatus())) {
            throw new IllegalArgumentException("Parcel is not available for applications");
        }

        if (parcel.getSender().getId().equals(traveler.getId())) {
            throw new IllegalArgumentException("You cannot apply to deliver your own parcel");
        }

        Route route = null;
        try {
            Long numId = Long.parseLong(request.getRouteId());
            route = routeRepository.findById(numId).orElse(null);
        } catch (NumberFormatException ignored) {
        }
        if (route == null) {
            route = routeRepository.findByRouteId(request.getRouteId())
                    .orElseThrow(() -> new IllegalArgumentException("Route not found"));
        }

        if (!route.getTraveler().getId().equals(traveler.getId())) {
            throw new AccessDeniedException("Route does not belong to you");
        }

        if (route.getStatus() != null && !"ACTIVE".equalsIgnoreCase(route.getStatus())) {
            throw new IllegalArgumentException("Selected route is not active");
        }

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

        Parcel parcel = resolveParcel(parcelId);

        if (!parcel.getSender().getId().equals(sender.getId())) {
            throw new AccessDeniedException("You do not own this parcel");
        }

        return applicationRepository.findByParcelParcelId(parcel.getParcelId()).stream()
                .map(this::mapToResponse)
                .sorted(Comparator
                        .comparing((DeliveryApplicationResponse r) -> Boolean.TRUE.equals(r.getTravelerVerified())).reversed()
                        .thenComparing(Comparator.comparingDouble((DeliveryApplicationResponse r) -> r.getRating() != null ? r.getRating() : 0.0).reversed())
                        .thenComparing(Comparator.comparingInt((DeliveryApplicationResponse r) -> r.getCompletedDeliveries() != null ? r.getCompletedDeliveries() : 0).reversed())
                        .thenComparing(r -> r.getAppliedAt() != null ? r.getAppliedAt() : ""))
                .collect(Collectors.toList());
    }

    @Transactional
    public ApiResponse acceptApplication(String applicationId, String username) {
        User sender = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                        .orElseThrow(() -> new IllegalArgumentException("Sender not found")));

        DeliveryApplication targetApp = applicationRepository.findByApplicationId(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("Application not found"));

        Parcel parcel = targetApp.getParcel();
        if (!parcel.getSender().getId().equals(sender.getId())) {
            throw new AccessDeniedException("Only parcel owner can accept/reject traveler");
        }

        if (!"AVAILABLE".equals(parcel.getStatus())) {
            throw new IllegalArgumentException("Parcel is no longer available for assignment");
        }

        if (!"PENDING".equals(targetApp.getStatus())) {
            throw new IllegalArgumentException("Application is not in PENDING status");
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

        // Move parcel to PAYMENT_PENDING so the next step is sender payment
        parcel.setStatus("PAYMENT_PENDING");
        parcel.setPaymentStatus("PENDING");
        parcelRepository.save(parcel);

        // Create delivery assignment in PAYMENT_PENDING state until sender pays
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
                .status("PAYMENT_PENDING")
                .build();
        deliveryRepository.save(delivery);

        // Create PENDING payment record for the next step
        PaymentResponse pendingPayment = paymentService.createPendingPaymentForAcceptedParcel(parcel, delivery);

        trackingService.logEvent(parcel, delivery, "ACCEPTED",
                "Sender accepted traveler " + targetApp.getTraveler().getDisplayName());
        trackingService.logEvent(parcel, delivery, "PAYMENT_PENDING",
                "Awaiting sender payment of " + pendingPayment.getAmount() + " " + pendingPayment.getCurrency());

        notificationService.sendNotification(
                targetApp.getTraveler().getId(),
                "Application Accepted",
                "Your delivery application for parcel " + parcel.getParcelId()
                        + " has been accepted! Waiting for sender payment before pickup.",
                "TRAVELER_ACCEPTED"
        );

        notificationService.sendNotification(
                sender.getId(),
                "Complete Payment",
                "You accepted " + targetApp.getTraveler().getDisplayName() + " for parcel " + parcel.getParcelId()
                        + ". Complete payment (" + pendingPayment.getAmount() + " " + pendingPayment.getCurrency() + ") to start delivery.",
                "PAYMENT_PENDING"
        );

        chatService.createChat(parcel.getParcelId(), username);

        return ApiResponse.builder()
                .success(true)
                .message("Traveler accepted. Proceed to payment to assign delivery.")
                .parcelId(parcel.getParcelId())
                .applicationId(targetApp.getApplicationId())
                .travelerId("USR" + targetApp.getTraveler().getId())
                .status("PAYMENT_PENDING")
                .data(pendingPayment)
                .build();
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
            throw new AccessDeniedException("Only parcel owner can accept/reject traveler");
        }

        if (!"PENDING".equals(targetApp.getStatus())) {
            throw new IllegalArgumentException("Application is not in PENDING status");
        }

        targetApp.setStatus("REJECTED");
        applicationRepository.save(targetApp);

        notificationService.sendNotification(
                targetApp.getTraveler().getId(),
                "Application Rejected",
                "Your application for parcel " + parcel.getParcelId() + " was rejected by the sender",
                "TRAVELER_REJECTED"
        );
    }

    private Parcel resolveParcel(String parcelId) {
        try {
            Long numId = Long.parseLong(parcelId);
            Optional<Parcel> byId = parcelRepository.findById(numId);
            if (byId.isPresent()) {
                return byId.get();
            }
        } catch (NumberFormatException ignored) {
        }
        return parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new IllegalArgumentException("Parcel not found"));
    }

    private DeliveryApplicationResponse mapToResponse(DeliveryApplication app) {
        User traveler = app.getTraveler();
        int completedCount = (int) deliveryRepository.findByTraveler(traveler).stream()
                .filter(d -> "COMPLETED".equals(d.getStatus()))
                .count();
        double avgRating = reviewService.getAverageRating(traveler.getId());
        int totalReviews = reviewService.getReviewCount(traveler.getId());
        boolean verified = verificationService.isTravelerVerified(traveler);

        return DeliveryApplicationResponse.builder()
                .applicationId(app.getApplicationId())
                .parcelId(app.getParcel().getParcelId())
                .routeId(app.getRoute().getRouteId())
                .travelerId(traveler.getId())
                .travelerName(traveler.getDisplayName())
                .travelerPhoto(traveler.getPhotoURL())
                .travelerVerified(verified)
                .travelerVerificationStatus(traveler.getTravelerVerificationStatus())
                .rating(avgRating)
                .totalReviews(totalReviews)
                .completedDeliveries(completedCount)
                .vehicleType(app.getRoute().getVehicleType())
                .routeDistanceKm(app.getRoute().getRouteDistanceKm())
                .parcelPrice(app.getParcel().getPriceAmount())
                .routeFrom(app.getRoute().getFromRegion())
                .routeTo(app.getRoute().getToRegion())
                .travelDate(app.getRoute().getTravelDate().toString())
                .status(app.getStatus())
                .appliedAt(app.getAppliedAt().toString())
                .build();
    }
}
