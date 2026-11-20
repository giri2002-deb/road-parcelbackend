package com.rodie.parcel.service;

import com.rodie.parcel.dto.AgencyRequest;
import com.rodie.parcel.dto.ParcelResponse;
import com.rodie.parcel.dto.RegionRequest;
import com.rodie.parcel.dto.UserProfileResponse;
import com.rodie.parcel.entity.Agency;
import com.rodie.parcel.entity.Region;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.AgencyRepository;
import com.rodie.parcel.repo.ParcelRepository;
import com.rodie.parcel.repo.RegionRepository;
import com.rodie.parcel.repo.UserRepository;
import com.rodie.parcel.service.userservices.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final ParcelRepository parcelRepository;
    private final RegionRepository regionRepository;
    private final AgencyRepository agencyRepository;
    private final ParcelService parcelService;
    private final UserService userService;
    private final com.rodie.parcel.repo.TravelerApplicationRepository travelerApplicationRepository;
    private final com.rodie.parcel.repo.TravelerDocumentRepository travelerDocumentRepository;
    private final com.rodie.parcel.repo.RoleRepository roleRepository;
    private final com.rodie.parcel.repo.DeliveryApplicationRepository deliveryApplicationRepository;
    private final com.rodie.parcel.repo.DeliveryRepository deliveryRepository;

        @Transactional(readOnly = true)
        public Map<String, Object> getStats() {
        List<User> users = userRepository.findAll();
        List<com.rodie.parcel.entity.Parcel> parcels = parcelRepository.findAll();
        List<com.rodie.parcel.entity.Delivery> deliveries = deliveryRepository.findAll();

        long travelers = users.stream()
            .filter(user -> user.getRoles().stream().anyMatch(role -> "TRAVELER".equalsIgnoreCase(role.getName())))
            .count();
        long completed = parcels.stream()
            .filter(parcel -> "COMPLETED".equalsIgnoreCase(parcel.getStatus()))
            .count();
        long activeDeliveries = deliveries.stream()
            .filter(delivery -> !"COMPLETED".equalsIgnoreCase(delivery.getStatus())
                && !"CANCELLED".equalsIgnoreCase(delivery.getStatus()))
            .count();
        long pendingApps = travelerApplicationRepository.findByStatus("PENDING").size();

        return Map.of(
            "totalUsers", users.size(),
            "travelers", travelers,
            "senders", users.size() - travelers,
            "totalOrders", parcels.size(),
            "completed", completed,
            "activeDeliveries", activeDeliveries,
            "revenue", 0,
            "pendingApps", pendingApps
        );
        }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.rodie.parcel.dto.AdminUserResponse> getAllUsers(org.springframework.data.domain.Pageable pageable) {
        return userRepository.findAll(pageable).map(user -> com.rodie.parcel.dto.AdminUserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .mobile(user.getMobile())
                .roles(user.getRoles().stream().map(com.rodie.parcel.entity.Role::getName).collect(Collectors.toList()))
                .verification(user.getVerification())
                .isActive(user.getIsActive())
                .build());
    }

    @Transactional(readOnly = true)
    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    @Transactional
    public User updateUserStatus(Long id, Boolean isActive) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        user.setIsActive(isActive);
        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<ParcelResponse> getAllParcels(org.springframework.data.domain.Pageable pageable) {
        return parcelRepository.findAll(pageable)
                .map(parcelService::mapToResponse);
    }

    @Transactional(readOnly = true)
    public List<UserProfileResponse> getAllTravelers() {
        return userRepository.findAll().stream()
                .filter(u -> u.getRoles().stream().anyMatch(r -> r.getName().equalsIgnoreCase("TRAVELER")))
                .map(u -> userService.getUserProfile(u.getId().toString()))
                .collect(Collectors.toList());
    }

    @Transactional
    public Region createRegion(RegionRequest request) {
        if (regionRepository.existsById(request.getId())) {
            throw new IllegalArgumentException("Region code already exists");
        }
        Region region = Region.builder()
                .id(request.getId())
                .name(request.getName())
                .build();
        return regionRepository.save(region);
    }

    @Transactional
    public Region updateRegion(String id, RegionRequest request) {
        Region region = regionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Region not found"));
        region.setName(request.getName());
        return regionRepository.save(region);
    }

    @Transactional
    public Agency createAgency(AgencyRequest request) {
        Agency agency = Agency.builder()
                .name(request.getName())
                .email(request.getEmail())
                .phone(request.getPhone())
                .address(request.getAddress())
                .build();
        return agencyRepository.save(agency);
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.rodie.parcel.entity.TravelerApplication> getPendingTravelers(org.springframework.data.domain.Pageable pageable) {
        return travelerApplicationRepository.findByStatus("PENDING", pageable);
    }

    @Transactional(readOnly = true)
    public com.rodie.parcel.entity.TravelerApplication getTravelerApplication(Long id) {
        return travelerApplicationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Traveler application not found"));
    }

    @Transactional
    public com.rodie.parcel.entity.TravelerApplication approveTravelerApplication(Long id) {
        com.rodie.parcel.entity.TravelerApplication app = travelerApplicationRepository.findById(id).orElseThrow();
        app.setStatus("APPROVED");
        app.setApprovedAt(java.time.LocalDateTime.now());
        
        // Approve Traveler Role
        User user = app.getUser();
        java.util.Optional<com.rodie.parcel.entity.UserRole> travelerRole = user.getUserRoles().stream()
                .filter(ur -> "TRAVELER".equals(ur.getRole().getName()))
                .findFirst();

        if (travelerRole.isPresent()) {
            com.rodie.parcel.entity.UserRole ur = travelerRole.get();
            ur.setStatus("APPROVED");
            ur.setApprovedAt(java.time.LocalDateTime.now());
        } else {
            com.rodie.parcel.entity.Role role = roleRepository.findByName("TRAVELER").orElseThrow();
            user.getUserRoles().add(com.rodie.parcel.entity.UserRole.builder()
                    .user(user).role(role).status("APPROVED").approvedAt(java.time.LocalDateTime.now()).build());
        }
        userRepository.save(user);

        return travelerApplicationRepository.save(app);
    }

    @Transactional
    public com.rodie.parcel.entity.TravelerApplication rejectTravelerApplication(Long id, String reason) {
        com.rodie.parcel.entity.TravelerApplication app = travelerApplicationRepository.findById(id).orElseThrow();
        app.setStatus("REJECTED");
        app.setRejectedAt(java.time.LocalDateTime.now());
        app.setRejectionReason(reason);
        
        // Reject Traveler Role
        User user = app.getUser();
        user.getUserRoles().stream()
                .filter(ur -> "TRAVELER".equals(ur.getRole().getName()))
                .findFirst()
                .ifPresent(ur -> {
                    ur.setStatus("REJECTED");
                });
        userRepository.save(user);

        return travelerApplicationRepository.save(app);
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.rodie.parcel.entity.TravelerDocument> getPendingDocuments(org.springframework.data.domain.Pageable pageable) {
        return travelerDocumentRepository.findByVerificationStatus("PENDING", pageable);
    }

    @Transactional
    public com.rodie.parcel.entity.TravelerDocument approveDocument(Long id) {
        com.rodie.parcel.entity.TravelerDocument doc = travelerDocumentRepository.findById(id).orElseThrow();
        doc.setVerificationStatus("VERIFIED");
        doc.setVerifiedAt(java.time.LocalDateTime.now());
        return travelerDocumentRepository.save(doc);
    }

    @Transactional
    public com.rodie.parcel.entity.TravelerDocument rejectDocument(Long id, String reason) {
        com.rodie.parcel.entity.TravelerDocument doc = travelerDocumentRepository.findById(id).orElseThrow();
        doc.setVerificationStatus("REJECTED");
        doc.setRejectionReason(reason);
        return travelerDocumentRepository.save(doc);
    }

    @Transactional
    public User updateUserRolesAccess(Long userId, String roleName, String status) {
        User user = userRepository.findById(userId).orElseThrow();
        com.rodie.parcel.entity.Role role = roleRepository.findByName(roleName).orElseThrow();

        // If explicitly assigning a primary role, reject the other mutually exclusive role
        if ("APPROVED".equalsIgnoreCase(status)) {
            if ("SENDER".equalsIgnoreCase(roleName)) {
                user.getUserRoles().stream()
                    .filter(ur -> "TRAVELER".equalsIgnoreCase(ur.getRole().getName()))
                    .forEach(ur -> ur.setStatus("REJECTED"));
            } else if ("TRAVELER".equalsIgnoreCase(roleName)) {
                user.getUserRoles().stream()
                    .filter(ur -> "SENDER".equalsIgnoreCase(ur.getRole().getName()) || "USER".equalsIgnoreCase(ur.getRole().getName()))
                    .forEach(ur -> ur.setStatus("REJECTED"));
            }
        }

        java.util.Optional<com.rodie.parcel.entity.UserRole> existingRole = user.getUserRoles().stream()
                .filter(ur -> ur.getRole().getName().equalsIgnoreCase(roleName))
                .findFirst();

        if (existingRole.isPresent()) {
            existingRole.get().setStatus(status.toUpperCase());
            if ("APPROVED".equalsIgnoreCase(status)) {
                existingRole.get().setApprovedAt(java.time.LocalDateTime.now());
            }
        } else {
            com.rodie.parcel.entity.UserRole newRole = com.rodie.parcel.entity.UserRole.builder()
                    .user(user)
                    .role(role)
                    .status(status.toUpperCase())
                    .build();
            if ("APPROVED".equalsIgnoreCase(status)) {
                newRole.setApprovedAt(java.time.LocalDateTime.now());
            }
            user.getUserRoles().add(newRole);
        }

        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.rodie.parcel.dto.DeliveryApplicationResponse> getDeliveryApplications(org.springframework.data.domain.Pageable pageable) {
        return deliveryApplicationRepository.findAll(pageable)
                .map(app -> com.rodie.parcel.dto.DeliveryApplicationResponse.builder()
                        .applicationId(app.getApplicationId())
                        .parcelId(app.getParcel().getParcelId())
                        .routeId(app.getRoute().getRouteId())
                        .travelerId(app.getTraveler().getId())
                        .travelerName(app.getTraveler().getDisplayName())
                        .travelerPhoto(app.getTraveler().getPhotoURL())
                        .rating(5.0)
                        .completedDeliveries(0) // Can fetch actual if needed
                        .routeFrom(app.getRoute().getFromRegion())
                        .routeTo(app.getRoute().getToRegion())
                        .travelDate(app.getRoute().getTravelDate().toString())
                        .status(app.getStatus())
                        .appliedAt(app.getAppliedAt() != null ? app.getAppliedAt().toString() : "")
                        .build());
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.rodie.parcel.entity.Delivery> getAllDeliveries(org.springframework.data.domain.Pageable pageable) {
        return deliveryRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<com.rodie.parcel.dto.PaymentResponse> getPayments(org.springframework.data.domain.Pageable pageable) {
        return parcelRepository.findAll(pageable).map(parcel -> {
            com.rodie.parcel.entity.Delivery delivery = deliveryRepository.findByParcelParcelId(parcel.getParcelId()).orElse(null);
            return com.rodie.parcel.dto.PaymentResponse.builder()
                    .id("TXN_" + parcel.getId())
                    .parcelId(parcel.getParcelId())
                    .senderName(parcel.getSender() != null ? parcel.getSender().getDisplayName() : "Unknown")
                    .travelerName(delivery != null && delivery.getTraveler() != null ? delivery.getTraveler().getDisplayName() : null)
                    .amount(parcel.getWeight() * 100) // Dummy calculation for amount
                    .method("UPI")
                    .status("COMPLETED".equals(parcel.getStatus()) ? "DISBURSED" : "ESCROWED")
                    .createdAt(parcel.getCreatedAt().toString())
                    .build();
        });
    }
}
