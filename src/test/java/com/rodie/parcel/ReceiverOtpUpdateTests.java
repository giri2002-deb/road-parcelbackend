package com.rodie.parcel;

import com.rodie.parcel.config.RouteMatchingProperties;
import com.rodie.parcel.dto.ParcelResponse;
import com.rodie.parcel.dto.UpdateReceiverRequest;
import com.rodie.parcel.entity.Delivery;
import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.*;
import com.rodie.parcel.service.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReceiverOtpUpdateTests {

    @Mock private ParcelRepository parcelRepository;
    @Mock private UserRepository userRepository;
    @Mock private TrackingService trackingService;
    @Mock private TrackingEventRepository trackingEventRepository;
    @Mock private NotificationService notificationService;
    @Mock private DeliveryRepository deliveryRepository;
    @Mock private DeliveryApplicationRepository deliveryApplicationRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private PaymentService paymentService;
    @Mock private ReviewRepository reviewRepository;
    @Mock private ReviewService reviewService;
    @Mock private RouteRepository routeRepository;
    @Mock private PricingService pricingService;
    @Mock private LocationService locationService;
    @Mock private VerificationService verificationService;
    @Mock private RouteMatchingService routeMatchingService;
    @Mock private RouteMatchingProperties matchingProperties;

    @InjectMocks
    private ParcelService parcelService;

    @Test
    void updateReceiverDetails_UpdatesMobileNameAndClearsStaleOtp() {
        User sender = User.builder().id(1L).email("sender@test.com").displayName("Sender").build();
        User traveler = User.builder().id(2L).email("traveler@test.com").displayName("Traveler").build();
        User outsider = User.builder().id(3L).email("other@test.com").displayName("Other").build();

        Parcel parcel = Parcel.builder()
                .id(10L)
                .parcelId("PAR001")
                .sender(sender)
                .receiverName("Dummy")
                .receiverMobile("0000000000")
                .pickupRegion("Salem")
                .pickupAddress("Addr 1")
                .deliveryRegion("Chennai")
                .deliveryAddress("Addr 2")
                .deliveryDate(LocalDate.now().plusDays(1))
                .status("IN_TRANSIT")
                .deliveryOtp("123456")
                .build();

        Delivery delivery = Delivery.builder().id(20L).deliveryId("DEL001").parcel(parcel).traveler(traveler).status("IN_TRANSIT").build();

        when(userRepository.findByEmail("traveler@test.com")).thenReturn(Optional.of(traveler));
        when(userRepository.findByEmail("other@test.com")).thenReturn(Optional.of(outsider));
        when(parcelRepository.findByParcelId("PAR001")).thenReturn(Optional.of(parcel));
        when(deliveryRepository.findByParcelParcelId("PAR001")).thenReturn(Optional.of(delivery));
        when(trackingEventRepository.findByParcelParcelIdOrderByCreatedAtAsc("PAR001")).thenReturn(Collections.emptyList());
        when(paymentRepository.findByParcelParcelId("PAR001")).thenReturn(Optional.empty());
        when(reviewRepository.findByParcelParcelId("PAR001")).thenReturn(Optional.empty());
        when(deliveryApplicationRepository.findByParcelParcelId("PAR001")).thenReturn(Collections.emptyList());
        when(userRepository.findByMobile("9876500001")).thenReturn(Optional.empty());

        UpdateReceiverRequest req = UpdateReceiverRequest.builder()
                .receiverName("Real Receiver")
                .receiverMobile("9876500001")
                .build();

        assertThrows(AccessDeniedException.class,
                () -> parcelService.updateReceiverDetails("PAR001", req, "other@test.com"));

        ParcelResponse updated = parcelService.updateReceiverDetails("PAR001", req, "traveler@test.com");
        assertEquals("Real Receiver", updated.getReceiverName());
        assertEquals("9876500001", updated.getReceiverMobile());
        assertNull(updated.getDeliveryOtp());
        verify(parcelRepository).save(parcel);
        verify(trackingService).logEvent(eq(parcel), isNull(), eq("RECEIVER_UPDATED"), contains("9876500001"));
    }
}
