package com.rodie.parcel.service;

import com.rodie.parcel.dto.DeliveryResponse;
import com.rodie.parcel.dto.ParcelResponse;
import com.rodie.parcel.dto.VerifyOtpRequest;
import com.rodie.parcel.entity.Delivery;
import com.rodie.parcel.entity.Otp;
import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.Payment;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.DeliveryRepository;
import com.rodie.parcel.repo.OtpRepository;
import com.rodie.parcel.repo.ParcelRepository;
import com.rodie.parcel.repo.PaymentRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final ParcelRepository parcelRepository;
    private final UserRepository userRepository;
    private final OtpRepository otpRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;
    private final TrackingService trackingService;
    private final NotificationService notificationService;
    private final Random random = new Random();

    @Transactional
    public DeliveryResponse pickupParcel(String deliveryId, String username) {
        User traveler = resolveUser(username);

        Delivery delivery = deliveryRepository.findByDeliveryId(deliveryId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery not found"));

        if (!delivery.getTraveler().getId().equals(traveler.getId())) {
            throw new AccessDeniedException("Only assigned traveler can pickup");
        }

        if ("PAYMENT_PENDING".equals(delivery.getStatus())) {
            throw new IllegalArgumentException("Sender payment is pending. Parcel pickup is allowed only after sender completes payment.");
        }

        Optional<Payment> paymentOpt = paymentRepository.findByParcelParcelId(delivery.getParcel().getParcelId());
        if (paymentOpt.isPresent()) {
            Payment payment = paymentOpt.get();
            if (!Boolean.TRUE.equals(payment.getSenderPaid())
                    && !"ESCROWED".equalsIgnoreCase(payment.getStatus())
                    && !"DISBURSED".equalsIgnoreCase(payment.getStatus())) {
                throw new IllegalArgumentException("Sender payment is pending. Parcel pickup is allowed only after payment.");
            }
        }

        if (!"ASSIGNED".equals(delivery.getStatus())) {
            throw new IllegalArgumentException("Delivery is not in ASSIGNED status");
        }

        delivery.setStatus("PICKED_UP");
        delivery.setPickupTime(LocalDateTime.now());
        deliveryRepository.save(delivery);

        Parcel parcel = delivery.getParcel();
        parcel.setStatus("PICKED_UP");
        parcelRepository.save(parcel);

        trackingService.logEvent(parcel, delivery, "PICKED_UP", "Parcel picked up by traveler " + traveler.getDisplayName());

        notificationService.sendNotification(
                parcel.getSender().getId(),
                "Parcel Picked Up",
                "Your parcel " + parcel.getParcelId() + " has been picked up by traveler " + traveler.getDisplayName(),
                "PARCEL_PICKED_UP"
        );

        return mapToResponse(delivery);
    }

    @Transactional
    public DeliveryResponse startDelivery(String deliveryId, String username) {
        User traveler = resolveUser(username);

        Delivery delivery = deliveryRepository.findByDeliveryId(deliveryId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery not found"));

        if (!delivery.getTraveler().getId().equals(traveler.getId())) {
            throw new AccessDeniedException("Only assigned traveler can start delivery");
        }

        if (!"PICKED_UP".equals(delivery.getStatus())) {
            throw new IllegalArgumentException("Delivery must be PICKED_UP to start transit");
        }

        delivery.setStatus("IN_TRANSIT");
        delivery.setStartTime(LocalDateTime.now());
        deliveryRepository.save(delivery);

        Parcel parcel = delivery.getParcel();
        parcel.setStatus("IN_TRANSIT");
        parcelRepository.save(parcel);

        trackingService.logEvent(parcel, delivery, "IN_TRANSIT", "Parcel is in transit");

        notificationService.sendNotification(
                parcel.getSender().getId(),
                "Delivery Started",
                "Traveler " + traveler.getDisplayName() + " has started delivery for package " + parcel.getParcelId(),
                "DELIVERY_STARTED"
        );

        return mapToResponse(delivery);
    }

    @Transactional
    public String sendOtp(String deliveryId, String username) {
        User traveler = resolveUser(username);

        Delivery delivery = deliveryRepository.findByDeliveryId(deliveryId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery not found"));

        if (!delivery.getTraveler().getId().equals(traveler.getId())) {
            throw new AccessDeniedException("Only assigned traveler can trigger OTP send");
        }

        if ("PAYMENT_PENDING".equals(delivery.getStatus()) || "ASSIGNED".equals(delivery.getStatus())) {
            throw new IllegalArgumentException("Parcel must be picked up before sending delivery OTP");
        }
        if ("COMPLETED".equals(delivery.getStatus())) {
            throw new IllegalArgumentException("Delivery is already completed");
        }

        String otpCode = String.format("%06d", 100000 + random.nextInt(900000));
        LocalDateTime expiry = LocalDateTime.now().plusMinutes(15);

        Parcel parcel = delivery.getParcel();

        otpRepository.deleteByEmailOrMobile(parcel.getReceiverMobile());
        otpRepository.save(Otp.builder()
                .emailOrMobile(parcel.getReceiverMobile())
                .otpCode(otpCode)
                .otpType("DELIVERY_OTP")
                .expiresAt(expiry)
                .build());

        parcel.setDeliveryOtp(otpCode);
        parcelRepository.save(parcel);

        log.info("[SMS SERVICE] Sending Delivery Complete OTP {} to receiver: {} for parcel {}",
                otpCode, parcel.getReceiverMobile(), parcel.getParcelId());
        System.out.println("[SMS SERVICE] Delivery OTP for receiver mobile " + parcel.getReceiverMobile() + " is: " + otpCode);

        trackingService.logEvent(parcel, delivery, "OTP_SENT", "Delivery completion OTP sent to receiver mobile");

        notificationService.sendNotification(
                parcel.getSender().getId(),
                "OTP Sent to Receiver",
                "Delivery completion verification OTP was sent to receiver " + parcel.getReceiverName(),
                "OTP_SENT"
        );

        return otpCode;
    }

    @Transactional
    public DeliveryResponse verifyOtp(String deliveryId, VerifyOtpRequest request, String username) {
        Delivery delivery = deliveryRepository.findByDeliveryId(deliveryId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery not found"));

        Parcel parcel = delivery.getParcel();

        if (username != null && !username.isBlank()) {
            User caller = resolveUser(username);
            boolean isTraveler = delivery.getTraveler() != null && delivery.getTraveler().getId().equals(caller.getId());
            boolean isReceiver = caller.getMobile() != null && parcel != null
                    && caller.getMobile().equals(parcel.getReceiverMobile());
            if (!isTraveler && !isReceiver) {
                throw new AccessDeniedException("Only the assigned traveler or receiver can verify delivery OTP");
            }
        }

        if (!"PICKED_UP".equals(delivery.getStatus()) && !"IN_TRANSIT".equals(delivery.getStatus())) {
            throw new IllegalArgumentException("Delivery must be PICKED_UP or IN_TRANSIT to verify OTP");
        }

        Otp otpRecord = otpRepository.findFirstByEmailOrMobileAndOtpTypeOrderByCreatedAtDesc(parcel.getReceiverMobile(), "DELIVERY_OTP")
                .orElseThrow(() -> new IllegalArgumentException("No OTP requested for this receiver mobile"));

        if (otpRecord.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("OTP has expired");
        }

        if (!otpRecord.getOtpCode().equals(request.getOtp())) {
            throw new IllegalArgumentException("Invalid OTP code");
        }

        delivery.setStatus("OTP_VERIFIED");
        deliveryRepository.save(delivery);

        parcel.setStatus("OTP_VERIFIED");
        parcelRepository.save(parcel);

        otpRepository.delete(otpRecord);

        trackingService.logEvent(parcel, delivery, "OTP_VERIFIED", "OTP verified successfully by receiver");

        notificationService.sendNotification(
                parcel.getSender().getId(),
                "OTP Verified by Receiver",
                "Receiver OTP verified successfully for parcel " + parcel.getParcelId(),
                "OTP_VERIFIED"
        );

        return mapToResponse(delivery);
    }

    @Transactional
    public DeliveryResponse completeDelivery(String deliveryId, String username) {
        User traveler = resolveUser(username);

        Delivery delivery = deliveryRepository.findByDeliveryId(deliveryId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery not found"));

        if (!delivery.getTraveler().getId().equals(traveler.getId())) {
            throw new AccessDeniedException("Only assigned traveler can complete delivery");
        }

        if (!"OTP_VERIFIED".equals(delivery.getStatus())) {
            throw new IllegalArgumentException("OTP must be verified before completing delivery");
        }

        delivery.setStatus("COMPLETED");
        delivery.setCompletedTime(LocalDateTime.now());
        deliveryRepository.save(delivery);

        Parcel parcel = delivery.getParcel();
        parcel.setStatus("COMPLETED");
        parcelRepository.save(parcel);

        trackingService.logEvent(parcel, delivery, "DELIVERED", "Parcel successfully delivered to " + parcel.getReceiverName());
        trackingService.logEvent(parcel, delivery, "COMPLETED", "Delivery completed successfully");

        // Automatically release escrow payment to traveler on completion
        paymentService.disburseToTraveler(parcel.getParcelId());

        notificationService.sendNotification(
                parcel.getSender().getId(),
                "Delivery Completed",
                "Your package " + parcel.getParcelId() + " has been successfully delivered by " + traveler.getDisplayName() + "!",
                "DELIVERY_COMPLETED"
        );

        notificationService.sendNotification(
                traveler.getId(),
                "Delivery Completed Successfully",
                "Congratulations! You completed delivery for package " + parcel.getParcelId(),
                "DELIVERY_COMPLETED"
        );

        return mapToResponse(delivery);
    }

    @Transactional(readOnly = true)
    public List<DeliveryResponse> getMyDeliveries(String username) {
        User traveler = resolveUser(username);

        return deliveryRepository.findByTraveler(traveler).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<DeliveryResponse> getSenderDeliveries(String username) {
        User sender = resolveUser(username);
        return deliveryRepository.findByParcelSenderOrderByCreatedAtDesc(sender).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public DeliveryResponse getDeliveryByParcelId(String parcelId, String username) {
        Delivery delivery = deliveryRepository.findByParcelParcelId(parcelId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery not found for parcel: " + parcelId));
        assertCanViewDelivery(delivery, username);
        return mapToResponse(delivery);
    }

    @Transactional(readOnly = true)
    public DeliveryResponse getDeliveryById(String deliveryId, String username) {
        Delivery delivery = deliveryRepository.findByDeliveryId(deliveryId)
                .orElseThrow(() -> new IllegalArgumentException("Delivery not found"));
        assertCanViewDelivery(delivery, username);
        return mapToResponse(delivery);
    }

    public DeliveryResponse mapToResponse(Delivery d) {
        Optional<Payment> paymentOpt = paymentRepository.findByParcelParcelId(d.getParcel().getParcelId());
        Payment payment = paymentOpt.orElse(null);

        return DeliveryResponse.builder()
                .deliveryId(d.getDeliveryId())
                .parcelId(d.getParcel().getParcelId())
                .travelerId(d.getTraveler().getId().toString())
                .travelerName(d.getTraveler().getDisplayName())
                .travelerMobile(d.getTraveler().getMobile())
                .routeId(d.getRoute().getRouteId())
                .applicationId(d.getApplication().getApplicationId())
                .status(d.getStatus())
                .paymentId(payment != null ? payment.getPaymentId() : null)
                .paymentStatus(payment != null ? payment.getStatus() : d.getParcel().getPaymentStatus())
                .senderPaid(payment != null && Boolean.TRUE.equals(payment.getSenderPaid()))
                .travelerPaid(payment != null && Boolean.TRUE.equals(payment.getTravelerPaid()))
                .payoutStatus(payment != null ? payment.getPayoutStatus() : "NOT_PAID")
                .amount(payment != null ? payment.getAmount() : null)
                .pickupTime(d.getPickupTime() != null ? d.getPickupTime().toString() : null)
                .startTime(d.getStartTime() != null ? d.getStartTime().toString() : null)
                .completedTime(d.getCompletedTime() != null ? d.getCompletedTime().toString() : null)
                .createdAt(d.getCreatedAt().toString())
                .parcel(ParcelResponse.builder()
                        .parcelId(d.getParcel().getParcelId())
                        .pickupLocation(d.getParcel().getPickupRegion() + ", " + d.getParcel().getPickupAddress())
                        .deliveryLocation(d.getParcel().getDeliveryRegion() + ", " + d.getParcel().getDeliveryAddress())
                        .parcelType(d.getParcel().getPackageType())
                        .weight(d.getParcel().getWeight())
                        .description(d.getParcel().getDescription())
                        .receiverName(d.getParcel().getReceiverName())
                        .receiverMobile(d.getParcel().getReceiverMobile())
                        .deliveryDate(d.getParcel().getDeliveryDate().toString())
                        .status(d.getParcel().getStatus())
                        .price(d.getParcel().getPriceAmount())
                        .deliveryOtp(d.getParcel().getDeliveryOtp())
                        .paymentStatus(d.getParcel().getPaymentStatus())
                        .senderId("USR" + d.getParcel().getSender().getId())
                        .build())
                .build();
    }

    private void assertCanViewDelivery(Delivery delivery, String username) {
        if (username == null || username.isBlank()) {
            return;
        }
        User caller = resolveUser(username);
        boolean isTraveler = delivery.getTraveler() != null && delivery.getTraveler().getId().equals(caller.getId());
        boolean isSender = delivery.getParcel() != null && delivery.getParcel().getSender() != null
                && delivery.getParcel().getSender().getId().equals(caller.getId());
        boolean isReceiver = caller.getMobile() != null && delivery.getParcel() != null
                && caller.getMobile().equals(delivery.getParcel().getReceiverMobile());
        boolean isAdmin = caller.getRoleId() != null && (caller.getRoleId() == 3L || caller.getRoleId() == 4L);
        if (!isTraveler && !isSender && !isReceiver && !isAdmin) {
            throw new AccessDeniedException("You are not authorized to view this delivery");
        }
    }

    private User resolveUser(String username) {
        return userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                        .orElseThrow(() -> new IllegalArgumentException("User not found")));
    }
}
