package com.rodie.parcel;

import com.rodie.parcel.dto.*;
import com.rodie.parcel.entity.*;
import com.rodie.parcel.repo.*;
import com.rodie.parcel.service.*;
import com.rodie.parcel.service.authservices.AuthService;
import com.rodie.parcel.service.authservices.GoogleTokenVerifier;
import com.rodie.parcel.service.authservices.JwtService;
import com.rodie.parcel.service.authservices.otpsevice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ParcelFeatureWorkflowTests {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private JwtService jwtService;
    @Mock private otpsevice otpService;
    @Mock private GoogleTokenVerifier googleTokenVerifier;

    @Mock private ParcelRepository parcelRepository;
    @Mock private RouteRepository routeRepository;
    @Mock private DeliveryRepository deliveryRepository;
    @Mock private DeliveryApplicationRepository applicationRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private ReviewRepository reviewRepository;
    @Mock private PricingService pricingService;
    @Mock private TrackingService trackingService;
    @Mock private NotificationService notificationService;
    @Mock private ChatService chatService;
    @Mock private VerificationService verificationService;
    @Mock private OtpRepository otpRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private AuthService authService;
    private PaymentService paymentService;
    private ReviewService reviewService;
    private DeliveryApplicationService deliveryApplicationService;
    private DeliveryService deliveryService;

    @BeforeEach
    void setup() {
        authService = new AuthService(
                userRepository, roleRepository, passwordEncoder, jwtService, otpService, googleTokenVerifier);
        paymentService = new PaymentService(
                paymentRepository, parcelRepository, deliveryRepository, userRepository,
                pricingService, trackingService, notificationService);
        reviewService = new ReviewService(
                reviewRepository, parcelRepository, deliveryRepository, userRepository, notificationService);
        deliveryApplicationService = new DeliveryApplicationService(
                applicationRepository, parcelRepository, routeRepository, userRepository,
                deliveryRepository, trackingService, notificationService, chatService,
                verificationService, paymentService, reviewService);
        deliveryService = new DeliveryService(
                deliveryRepository, parcelRepository, userRepository, otpRepository,
                paymentRepository, paymentService, trackingService, notificationService);
    }

    @Test
    void googleLogin_AssignsExactRole1Or2AndRejectsInvalidRole() {
        Role senderRole = Role.builder().id(1L).name("SENDER").build();
        Role travelerRole = Role.builder().id(2L).name("TRAVELER").build();

        when(googleTokenVerifier.verify("google-id-token", null))
                .thenReturn(new GoogleTokenVerifier.GoogleUserInfo(
                        "sub-123", "alice@gmail.com", "Alice", "https://pic.test/a.png", true));
        when(userRepository.findByGoogleId("sub-123")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("alice@gmail.com")).thenReturn(Optional.empty());
        when(roleRepository.findByName("SENDER")).thenReturn(Optional.of(senderRole));
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-sender");

        AuthResponse senderAuth = authService.googleLogin(GoogleLoginRequest.builder()
                .idToken("google-id-token")
                .roleId(1L)
                .build());

        assertEquals(1L, senderAuth.getRoleId());
        assertEquals("SENDER", senderAuth.getRole());
        assertEquals("jwt-sender", senderAuth.getToken());
        assertEquals(Boolean.FALSE, senderAuth.getRequiresRoleSelection());
        assertEquals("GOOGLE", senderAuth.getAuthProvider());

        // Role 2 (TRAVELER)
        when(googleTokenVerifier.verify("google-id-token-2", null))
                .thenReturn(new GoogleTokenVerifier.GoogleUserInfo(
                        "sub-456", "bob@gmail.com", "Bob", "https://pic.test/b.png", true));
        when(userRepository.findByGoogleId("sub-456")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("bob@gmail.com")).thenReturn(Optional.empty());
        when(roleRepository.findByName("TRAVELER")).thenReturn(Optional.of(travelerRole));
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-traveler");

        AuthResponse travelerAuth = authService.googleLogin(GoogleLoginRequest.builder()
                .idToken("google-id-token-2")
                .roleId(2L)
                .build());

        assertEquals(2L, travelerAuth.getRoleId());
        assertEquals("TRAVELER", travelerAuth.getRole());
        assertEquals("jwt-traveler", travelerAuth.getToken());

        // Reject role 3 (ADMIN)
        assertThrows(IllegalArgumentException.class, () -> authService.googleLogin(GoogleLoginRequest.builder()
                .idToken("google-id-token")
                .roleId(3L)
                .build()));
    }

    @Test
    void acceptApplication_Payment_Pickup_Complete_DisbursesTravelerAndAllowsSenderRating() {
        User sender = User.builder().id(101L).email("sender@test.com").displayName("Sender One").roleId(1L).build();
        User traveler = User.builder().id(202L).email("traveler@test.com").displayName("Traveler Pro")
                .roleId(2L).travelerVerified(true).travelerVerificationStatus("APPROVED").build();

        Parcel parcel = Parcel.builder()
                .id(1L).parcelId("PAR202611280001").sender(sender)
                .receiverName("Recv").receiverMobile("9876543210")
                .pickupRegion("Salem").deliveryRegion("Chennai")
                .weight(2.0).deliveryDate(LocalDate.now().plusDays(2))
                .priceAmount("500.0").status("AVAILABLE").paymentStatus("UNPAID")
                .build();

        Route route = Route.builder()
                .id(10L).routeId("TRV202611280001").traveler(traveler)
                .fromRegion("Salem").toRegion("Chennai")
                .travelDate(LocalDate.now().plusDays(1)).availableWeight(5.0).status("ACTIVE")
                .build();

        DeliveryApplication app = DeliveryApplication.builder()
                .id(20L).applicationId("APP00001").parcel(parcel).traveler(traveler).route(route).status("PENDING")
                .build();

        when(userRepository.findByEmail("sender@test.com")).thenReturn(Optional.of(sender));
        when(userRepository.findByEmail("traveler@test.com")).thenReturn(Optional.of(traveler));
        when(applicationRepository.findByApplicationId("APP00001")).thenReturn(Optional.of(app));
        when(applicationRepository.findByParcelParcelId("PAR202611280001")).thenReturn(List.of(app));
        when(deliveryRepository.findByDeliveryId(anyString())).thenReturn(Optional.empty());
        when(pricingService.getActiveCompanyPrice()).thenReturn(CompanyPrice.builder().currency("INR").build());

        Map<String, Payment> paymentStore = new HashMap<>();
        when(paymentRepository.findByParcelParcelId("PAR202611280001"))
                .thenAnswer(inv -> Optional.ofNullable(paymentStore.get("PAR202611280001")));
        when(paymentRepository.findByPaymentId(anyString()))
                .thenAnswer(inv -> paymentStore.values().stream()
                        .filter(p -> p.getPaymentId().equals(inv.getArgument(0))).findFirst());
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            paymentStore.put(p.getParcel().getParcelId(), p);
            return p;
        });

        Map<String, Delivery> deliveryStore = new HashMap<>();
        when(deliveryRepository.save(any(Delivery.class))).thenAnswer(inv -> {
            Delivery d = inv.getArgument(0);
            deliveryStore.put(d.getDeliveryId(), d);
            return d;
        });
        when(parcelRepository.findByParcelId("PAR202611280001")).thenReturn(Optional.of(parcel));

        // 1. Accept application -> parcel moves to PAYMENT_PENDING
        ApiResponse acceptResp = deliveryApplicationService.acceptApplication("APP00001", "sender@test.com");
        assertTrue(acceptResp.isSuccess());
        assertEquals("PAYMENT_PENDING", acceptResp.getStatus());
        assertEquals("PAYMENT_PENDING", parcel.getStatus());
        assertEquals("PENDING", parcel.getPaymentStatus());

        Delivery createdDelivery = deliveryStore.values().iterator().next();
        assertEquals("PAYMENT_PENDING", createdDelivery.getStatus());

        when(deliveryRepository.findByDeliveryId(createdDelivery.getDeliveryId())).thenReturn(Optional.of(createdDelivery));
        when(deliveryRepository.findByParcelParcelId("PAR202611280001")).thenReturn(Optional.of(createdDelivery));

        // Pickup must be blocked before payment
        assertThrows(IllegalArgumentException.class,
                () -> deliveryService.pickupParcel(createdDelivery.getDeliveryId(), "traveler@test.com"));

        // 2. Sender pays -> ESCROWED, parcel/delivery move to ASSIGNED
        PaymentResponse paidResp = paymentService.payForParcel(
                "PAR202611280001",
                PaymentRequest.builder().paymentMethod("UPI").amount(500.0).build(),
                "sender@test.com");
        assertEquals("ESCROWED", paidResp.getStatus());
        assertTrue(paidResp.getSenderPaid());
        assertFalse(paidResp.getTravelerPaid());
        assertEquals("ESCROW_HELD", paidResp.getPayoutStatus());
        assertEquals("ASSIGNED", parcel.getStatus());
        assertEquals("ASSIGNED", createdDelivery.getStatus());

        // 3. Traveler picks up, starts transit, verifies OTP, and completes delivery -> travelerPaid = true
        deliveryService.pickupParcel(createdDelivery.getDeliveryId(), "traveler@test.com");
        assertEquals("PICKED_UP", createdDelivery.getStatus());

        deliveryService.startDelivery(createdDelivery.getDeliveryId(), "traveler@test.com");
        assertEquals("IN_TRANSIT", createdDelivery.getStatus());

        Map<String, Otp> otpStore = new HashMap<>();
        when(otpRepository.save(any(Otp.class))).thenAnswer(inv -> {
            Otp saved = inv.getArgument(0);
            otpStore.put(saved.getEmailOrMobile(), saved);
            return saved;
        });
        when(otpRepository.findFirstByEmailOrMobileAndOtpTypeOrderByCreatedAtDesc("9876543210", "DELIVERY_OTP"))
                .thenAnswer(inv -> Optional.ofNullable(otpStore.get("9876543210")));

        String sentOtp = deliveryService.sendOtp(createdDelivery.getDeliveryId(), "traveler@test.com");
        assertNotNull(sentOtp);
        assertEquals(6, sentOtp.length());
        assertEquals(sentOtp, parcel.getDeliveryOtp());

        DeliveryResponse verifiedDelivery = deliveryService.verifyOtp(
                createdDelivery.getDeliveryId(),
                VerifyOtpRequest.builder().otp(sentOtp).build(),
                "traveler@test.com");
        assertEquals("OTP_VERIFIED", verifiedDelivery.getStatus());

        DeliveryResponse completedDelivery = deliveryService.completeDelivery(
                createdDelivery.getDeliveryId(), "traveler@test.com");

        assertEquals("COMPLETED", completedDelivery.getStatus());
        assertEquals("DISBURSED", completedDelivery.getPaymentStatus());
        assertTrue(completedDelivery.getSenderPaid());
        assertTrue(completedDelivery.getTravelerPaid());
        assertEquals("PAID", completedDelivery.getPayoutStatus());

        // Traveler earnings check
        when(paymentRepository.findByTravelerOrderByCreatedAtDesc(traveler))
                .thenReturn(List.of(paymentStore.get("PAR202611280001")));
        TravelerEarningsResponse earnings = paymentService.getTravelerEarnings("traveler@test.com");
        assertEquals(500.0, earnings.getTotalEarned());
        assertEquals(0.0, earnings.getPendingEscrow());
        assertEquals(1, earnings.getPaidCount());

        // 4. Sender rates traveler based on parcel
        when(reviewRepository.existsByParcelParcelIdAndReviewerId("PAR202611280001", 101L)).thenReturn(false);
        Review savedReview = Review.builder()
                .id(1L).parcel(parcel).reviewer(sender).reviewedUser(traveler).rating(5).comment("Fast & safe!")
                .build();
        when(reviewRepository.findByReviewedUserId(202L)).thenReturn(List.of(savedReview));

        ReviewResponse ratingResp = reviewService.rateTravelerForParcel(
                "PAR202611280001",
                ReviewRequest.builder().rating(5).comment("Fast & safe!").build(),
                "sender@test.com");

        assertEquals(5, ratingResp.getRating());
        assertEquals("PAR202611280001", ratingResp.getParcelId());
        assertEquals(202L, ratingResp.getTravelerId());
        assertEquals(5.0, ratingResp.getTravelerAverageRating());
        assertTrue(ratingResp.getRated());
    }
}
