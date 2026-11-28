package com.rodie.parcel.service;

import com.rodie.parcel.dto.PaymentRequest;
import com.rodie.parcel.dto.PaymentResponse;
import com.rodie.parcel.dto.TravelerEarningsResponse;
import com.rodie.parcel.entity.CompanyPrice;
import com.rodie.parcel.entity.Delivery;
import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.Payment;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.DeliveryRepository;
import com.rodie.parcel.repo.ParcelRepository;
import com.rodie.parcel.repo.PaymentRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private static final Set<String> ALLOWED_METHODS = Set.of("CARD", "CASH", "UPI", "WALLET", "NETBANKING");

    private final PaymentRepository paymentRepository;
    private final ParcelRepository parcelRepository;
    private final DeliveryRepository deliveryRepository;
    private final UserRepository userRepository;
    private final PricingService pricingService;
    private final TrackingService trackingService;
    private final NotificationService notificationService;
    private final Random random = new Random();

    @Transactional
    public PaymentResponse createPendingPaymentForAcceptedParcel(Parcel parcel, Delivery delivery) {
        Optional<Payment> existingOpt = paymentRepository.findByParcelParcelId(parcel.getParcelId());
        double resolvedAmount = resolveParcelAmount(parcel);
        CompanyPrice activePrice = pricingService.getActiveCompanyPrice();
        String currency = activePrice != null && activePrice.getCurrency() != null
                ? activePrice.getCurrency()
                : "INR";

        Payment payment;
        if (existingOpt.isPresent()) {
            payment = existingOpt.get();
            if ("ESCROWED".equalsIgnoreCase(payment.getStatus()) || "DISBURSED".equalsIgnoreCase(payment.getStatus())) {
                return mapToResponse(payment);
            }
            payment.setDelivery(delivery);
            payment.setTraveler(delivery.getTraveler());
            payment.setAmount(resolvedAmount);
            payment.setPlatformFee(0.0);
            payment.setTravelerAmount(resolvedAmount);
            payment.setCurrency(currency);
            payment.setStatus("PENDING");
            payment.setSenderPaid(false);
            payment.setTravelerPaid(false);
            payment.setPayoutStatus("NOT_PAID");
        } else {
            payment = Payment.builder()
                    .paymentId(generatePaymentId())
                    .parcel(parcel)
                    .delivery(delivery)
                    .sender(parcel.getSender())
                    .traveler(delivery.getTraveler())
                    .amount(resolvedAmount)
                    .platformFee(0.0)
                    .travelerAmount(resolvedAmount)
                    .currency(currency)
                    .status("PENDING")
                    .senderPaid(false)
                    .travelerPaid(false)
                    .payoutStatus("NOT_PAID")
                    .build();
        }

        paymentRepository.save(payment);
        parcel.setPaymentStatus("PENDING");
        parcelRepository.save(parcel);

        return mapToResponse(payment);
    }

    @Transactional
    public PaymentResponse payForParcel(String parcelId, PaymentRequest request, String username) {
        if (parcelId == null || parcelId.isBlank()) {
            throw new IllegalArgumentException("Parcel ID is required");
        }
        if (request == null || request.getPaymentMethod() == null || request.getPaymentMethod().isBlank()) {
            throw new IllegalArgumentException("Payment method is required");
        }

        String method = request.getPaymentMethod().trim().toUpperCase();
        if (!ALLOWED_METHODS.contains(method)) {
            throw new IllegalArgumentException("Unsupported payment method. Allowed: " + ALLOWED_METHODS);
        }

        User sender = resolveUser(username);
        Parcel parcel = resolveParcel(parcelId);

        if (!parcel.getSender().getId().equals(sender.getId())) {
            throw new AccessDeniedException("Only the parcel owner (sender) can pay for this parcel");
        }

        if (!"PAYMENT_PENDING".equalsIgnoreCase(parcel.getStatus()) && !"ASSIGNED".equalsIgnoreCase(parcel.getStatus())) {
            throw new IllegalArgumentException("Accept a traveler application before making payment. Current parcel status: " + parcel.getStatus());
        }

        Delivery delivery = deliveryRepository.findByParcelParcelId(parcel.getParcelId())
                .orElseThrow(() -> new IllegalArgumentException("No accepted traveler delivery found for this parcel"));

        Payment payment = paymentRepository.findByParcelParcelId(parcel.getParcelId())
                .orElseGet(() -> {
                    double amt = resolveParcelAmount(parcel);
                    CompanyPrice activePrice = pricingService.getActiveCompanyPrice();
                    String curr = activePrice != null && activePrice.getCurrency() != null ? activePrice.getCurrency() : "INR";
                    return Payment.builder()
                            .paymentId(generatePaymentId())
                            .parcel(parcel)
                            .delivery(delivery)
                            .sender(sender)
                            .traveler(delivery.getTraveler())
                            .amount(amt)
                            .platformFee(0.0)
                            .travelerAmount(amt)
                            .currency(curr)
                            .status("PENDING")
                            .senderPaid(false)
                            .travelerPaid(false)
                            .payoutStatus("NOT_PAID")
                            .build();
                });

        if (Boolean.TRUE.equals(payment.getSenderPaid())
                || "ESCROWED".equalsIgnoreCase(payment.getStatus())
                || "DISBURSED".equalsIgnoreCase(payment.getStatus())) {
            throw new IllegalArgumentException("Payment has already been completed for this parcel");
        }

        double expectedAmount = payment.getAmount() != null ? payment.getAmount() : 0.0;
        if (request.getAmount() != null) {
            if (request.getAmount() <= 0) {
                throw new IllegalArgumentException("Payment amount must be greater than zero");
            }
            if (expectedAmount > 0 && Math.abs(request.getAmount() - expectedAmount) > 1.0) {
                throw new IllegalArgumentException(
                        "Payment amount mismatch. Expected " + expectedAmount + " " + payment.getCurrency());
            }
            if (expectedAmount <= 0) {
                expectedAmount = roundTwoDecimals(request.getAmount());
                payment.setAmount(expectedAmount);
                payment.setTravelerAmount(expectedAmount);
            }
        } else if (expectedAmount <= 0) {
            throw new IllegalArgumentException("Payment amount could not be determined; please provide amount");
        }

        String txnRef = (request.getTransactionReference() != null && !request.getTransactionReference().isBlank())
                ? request.getTransactionReference().trim()
                : generateTransactionRef();

        payment.setDelivery(delivery);
        payment.setTraveler(delivery.getTraveler());
        payment.setPaymentMethod(method);
        payment.setTransactionReference(txnRef);
        payment.setStatus("ESCROWED");
        payment.setSenderPaid(true);
        payment.setTravelerPaid(false);
        payment.setPayoutStatus("ESCROW_HELD");
        payment.setPaidAt(LocalDateTime.now());
        paymentRepository.save(payment);

        // Unlock delivery for traveler pickup
        parcel.setStatus("ASSIGNED");
        parcel.setPaymentStatus("ESCROWED");
        parcelRepository.save(parcel);

        delivery.setStatus("ASSIGNED");
        deliveryRepository.save(delivery);

        trackingService.logEvent(parcel, delivery, "PAYMENT_COMPLETED",
                "Sender paid " + payment.getAmount() + " " + payment.getCurrency() + " via " + method + " (Ref: " + txnRef + ")");
        trackingService.logEvent(parcel, delivery, "ASSIGNED",
                "Payment verified; delivery " + delivery.getDeliveryId() + " is ready for traveler pickup");

        notificationService.sendNotification(
                sender.getId(),
                "Payment Successful",
                "Your payment of " + payment.getAmount() + " " + payment.getCurrency() + " for parcel " + parcel.getParcelId() + " is confirmed and held safely in escrow.",
                "PAYMENT_COMPLETED"
        );

        notificationService.sendNotification(
                delivery.getTraveler().getId(),
                "Payment Received - Ready for Pickup",
                "Sender completed payment for parcel " + parcel.getParcelId() + ". You can now pick up the parcel!",
                "PAYMENT_RECEIVED"
        );

        return mapToResponse(payment);
    }

    @Transactional
    public PaymentResponse disburseToTraveler(String parcelId) {
        Optional<Payment> paymentOpt = paymentRepository.findByParcelParcelId(parcelId);
        if (paymentOpt.isEmpty()) {
            log.debug("No payment record found to disburse for parcel {}", parcelId);
            return null;
        }

        Payment payment = paymentOpt.get();
        if (Boolean.TRUE.equals(payment.getTravelerPaid()) || "DISBURSED".equalsIgnoreCase(payment.getStatus())) {
            return mapToResponse(payment);
        }

        if (!"ESCROWED".equalsIgnoreCase(payment.getStatus())) {
            log.warn("Cannot disburse payment {} for parcel {} in status {}",
                    payment.getPaymentId(), parcelId, payment.getStatus());
            return mapToResponse(payment);
        }

        String payoutRef = generatePayoutRef();
        payment.setStatus("DISBURSED");
        payment.setTravelerPaid(true);
        payment.setPayoutStatus("PAID");
        payment.setPayoutReference(payoutRef);
        payment.setDisbursedAt(LocalDateTime.now());
        paymentRepository.save(payment);

        Parcel parcel = payment.getParcel();
        parcel.setPaymentStatus("DISBURSED");
        parcelRepository.save(parcel);

        trackingService.logEvent(parcel, payment.getDelivery(), "PAYMENT_DISBURSED",
                "Payout of " + payment.getTravelerAmount() + " " + payment.getCurrency()
                        + " released to traveler " + payment.getTraveler().getDisplayName() + " (Ref: " + payoutRef + ")");

        notificationService.sendNotification(
                payment.getTraveler().getId(),
                "Payment Credited",
                "You have been paid " + payment.getTravelerAmount() + " " + payment.getCurrency()
                        + " for completing delivery of parcel " + parcel.getParcelId() + "!",
                "TRAVELER_PAID"
        );

        notificationService.sendNotification(
                payment.getSender().getId(),
                "Payment Released to Traveler",
                "Escrow payment of " + payment.getAmount() + " " + payment.getCurrency()
                        + " for parcel " + parcel.getParcelId() + " has been released to " + payment.getTraveler().getDisplayName() + ".",
                "PAYMENT_DISBURSED"
        );

        return mapToResponse(payment);
    }

    @Transactional
    public PaymentResponse disburseByPaymentId(String paymentId) {
        Payment payment = paymentRepository.findByPaymentId(paymentId)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + paymentId));

        if (!"COMPLETED".equalsIgnoreCase(payment.getParcel().getStatus())
                && (payment.getDelivery() == null || !"COMPLETED".equalsIgnoreCase(payment.getDelivery().getStatus()))) {
            throw new IllegalArgumentException("Cannot disburse payment before delivery is completed");
        }
        return disburseToTraveler(payment.getParcel().getParcelId());
    }

    @Transactional
    public void refundOnCancel(Parcel parcel) {
        paymentRepository.findByParcelParcelId(parcel.getParcelId()).ifPresent(payment -> {
            if ("ESCROWED".equalsIgnoreCase(payment.getStatus())) {
                payment.setStatus("REFUNDED");
                payment.setPayoutStatus("REFUNDED");
                payment.setRefundedAt(LocalDateTime.now());
                paymentRepository.save(payment);

                parcel.setPaymentStatus("REFUNDED");
                parcelRepository.save(parcel);

                notificationService.sendNotification(
                        payment.getSender().getId(),
                        "Payment Refunded",
                        "Your payment of " + payment.getAmount() + " " + payment.getCurrency()
                                + " for cancelled parcel " + parcel.getParcelId() + " has been refunded.",
                        "PAYMENT_REFUNDED"
                );
            } else if ("PENDING".equalsIgnoreCase(payment.getStatus())) {
                payment.setStatus("FAILED");
                payment.setPayoutStatus("NOT_PAID");
                paymentRepository.save(payment);

                parcel.setPaymentStatus("CANCELLED");
                parcelRepository.save(parcel);
            }
        });
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentByParcelId(String parcelId, String username) {
        Parcel parcel = resolveParcel(parcelId);
        Payment payment = paymentRepository.findByParcelParcelId(parcel.getParcelId())
                .orElseThrow(() -> new IllegalArgumentException("No payment record found for parcel: " + parcel.getParcelId()));
        assertCanViewPayment(payment, username);
        return mapToResponse(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPaymentById(String paymentId, String username) {
        Payment payment = paymentRepository.findByPaymentId(paymentId)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + paymentId));
        assertCanViewPayment(payment, username);
        return mapToResponse(payment);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getSenderPayments(String username) {
        User sender = resolveUser(username);
        return paymentRepository.findBySenderOrderByCreatedAtDesc(sender).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getTravelerPayments(String username) {
        User traveler = resolveUser(username);
        return paymentRepository.findByTravelerOrderByCreatedAtDesc(traveler).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public TravelerEarningsResponse getTravelerEarnings(String username) {
        User traveler = resolveUser(username);
        List<Payment> payments = paymentRepository.findByTravelerOrderByCreatedAtDesc(traveler);

        double totalEarned = 0.0;
        double pendingEscrow = 0.0;
        double awaitingSender = 0.0;
        int paidCount = 0;
        int escrowedCount = 0;
        int pendingCount = 0;

        for (Payment p : payments) {
            double amt = p.getTravelerAmount() != null ? p.getTravelerAmount() : (p.getAmount() != null ? p.getAmount() : 0.0);
            if (Boolean.TRUE.equals(p.getTravelerPaid()) || "DISBURSED".equalsIgnoreCase(p.getStatus())) {
                totalEarned += amt;
                paidCount++;
            } else if ("ESCROWED".equalsIgnoreCase(p.getStatus())) {
                pendingEscrow += amt;
                escrowedCount++;
            } else if ("PENDING".equalsIgnoreCase(p.getStatus())) {
                awaitingSender += amt;
                pendingCount++;
            }
        }

        CompanyPrice activePrice = pricingService.getActiveCompanyPrice();
        String currency = activePrice != null && activePrice.getCurrency() != null ? activePrice.getCurrency() : "INR";

        return TravelerEarningsResponse.builder()
                .travelerId(traveler.getId())
                .travelerName(traveler.getDisplayName() != null ? traveler.getDisplayName() : traveler.getUsername())
                .currency(currency)
                .totalEarned(roundTwoDecimals(totalEarned))
                .pendingEscrow(roundTwoDecimals(pendingEscrow))
                .awaitingSenderPayment(roundTwoDecimals(awaitingSender))
                .totalTransactions(payments.size())
                .paidCount(paidCount)
                .escrowedCount(escrowedCount)
                .pendingCount(pendingCount)
                .payments(payments.stream().map(this::mapToResponse).collect(Collectors.toList()))
                .build();
    }

    @Transactional(readOnly = true)
    public boolean isParcelPaidBySender(String parcelId) {
        return paymentRepository.findByParcelParcelId(parcelId)
                .map(p -> Boolean.TRUE.equals(p.getSenderPaid())
                        || "ESCROWED".equalsIgnoreCase(p.getStatus())
                        || "DISBURSED".equalsIgnoreCase(p.getStatus()))
                .orElse(false);
    }

    public PaymentResponse mapToResponse(Payment p) {
        return PaymentResponse.builder()
                .id(p.getPaymentId())
                .paymentId(p.getPaymentId())
                .parcelId(p.getParcel() != null ? p.getParcel().getParcelId() : null)
                .parcelStatus(p.getParcel() != null ? p.getParcel().getStatus() : null)
                .deliveryId(p.getDelivery() != null ? p.getDelivery().getDeliveryId() : null)
                .deliveryStatus(p.getDelivery() != null ? p.getDelivery().getStatus() : null)
                .senderId(p.getSender() != null ? p.getSender().getId() : null)
                .senderName(p.getSender() != null ? p.getSender().getDisplayName() : null)
                .travelerId(p.getTraveler() != null ? p.getTraveler().getId() : null)
                .travelerName(p.getTraveler() != null ? p.getTraveler().getDisplayName() : null)
                .amount(p.getAmount())
                .platformFee(p.getPlatformFee())
                .travelerAmount(p.getTravelerAmount())
                .currency(p.getCurrency())
                .method(p.getPaymentMethod())
                .transactionReference(p.getTransactionReference())
                .status(p.getStatus())
                .senderPaid(Boolean.TRUE.equals(p.getSenderPaid()))
                .travelerPaid(Boolean.TRUE.equals(p.getTravelerPaid()))
                .payoutStatus(p.getPayoutStatus())
                .payoutReference(p.getPayoutReference())
                .paidAt(p.getPaidAt() != null ? p.getPaidAt().toString() : null)
                .disbursedAt(p.getDisbursedAt() != null ? p.getDisbursedAt().toString() : null)
                .refundedAt(p.getRefundedAt() != null ? p.getRefundedAt().toString() : null)
                .createdAt(p.getCreatedAt() != null ? p.getCreatedAt().toString() : null)
                .build();
    }

    private void assertCanViewPayment(Payment payment, String username) {
        if (username == null || username.isBlank()) {
            throw new AccessDeniedException("Authentication required");
        }
        User caller = resolveUser(username);
        boolean isSender = payment.getSender() != null && payment.getSender().getId().equals(caller.getId());
        boolean isTraveler = payment.getTraveler() != null && payment.getTraveler().getId().equals(caller.getId());
        boolean isAdmin = caller.getRoleId() != null && (caller.getRoleId() == 3L || caller.getRoleId() == 4L);
        if (!isSender && !isTraveler && !isAdmin) {
            throw new AccessDeniedException("You are not authorized to view this payment");
        }
    }

    private double resolveParcelAmount(Parcel parcel) {
        if (parcel.getPriceAmount() != null && !parcel.getPriceAmount().isBlank()) {
            String numeric = parcel.getPriceAmount().replaceAll("[^0-9.]", "");
            if (!numeric.isBlank()) {
                try {
                    double parsed = Double.parseDouble(numeric);
                    if (parsed > 0) {
                        return roundTwoDecimals(parsed);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        if (parcel.getPickupLat() != null && parcel.getPickupLng() != null
                && parcel.getDestinationLat() != null && parcel.getDestinationLng() != null) {
            double computed = pricingService.calculateDistanceAndPrice(
                    parcel.getPickupLat(), parcel.getPickupLng(),
                    parcel.getDestinationLat(), parcel.getDestinationLng()
            ).getTotalPrice();
            if (computed > 0) {
                return roundTwoDecimals(computed);
            }
        }
        double weight = parcel.getWeight() != null && parcel.getWeight() > 0 ? parcel.getWeight() : 1.0;
        return roundTwoDecimals(weight * 100.0);
    }

    private User resolveUser(String username) {
        return userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                        .orElseThrow(() -> new IllegalArgumentException("User not found")));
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
                .orElseThrow(() -> new IllegalArgumentException("Parcel not found: " + parcelId));
    }

    private String generatePaymentId() {
        String datePart = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String id = "PAY" + datePart + String.format("%05d", random.nextInt(100000));
        while (paymentRepository.findByPaymentId(id).isPresent()) {
            id = "PAY" + datePart + String.format("%05d", random.nextInt(100000));
        }
        return id;
    }

    private String generateTransactionRef() {
        return "TXN" + System.currentTimeMillis() + String.format("%04d", random.nextInt(10000));
    }

    private String generatePayoutRef() {
        return "PAYOUT" + System.currentTimeMillis() + String.format("%04d", random.nextInt(10000));
    }

    private double roundTwoDecimals(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
