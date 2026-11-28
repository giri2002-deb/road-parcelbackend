package com.rodie.parcel.service.userservices;

import com.rodie.parcel.dto.UserProfileResponse;
import com.rodie.parcel.dto.UserResponse;
import com.rodie.parcel.dto.UserUpdateRequest;
import com.rodie.parcel.entity.Role;
import com.rodie.parcel.entity.Route;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.DeliveryRepository;
import com.rodie.parcel.repo.ReviewRepository;
import com.rodie.parcel.repo.RouteRepository;
import com.rodie.parcel.repo.RoleRepository;
import com.rodie.parcel.repo.UserRepository;
import com.rodie.parcel.util.ValidationUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final ReviewRepository reviewRepository;
    private final RouteRepository routeRepository;
    private final DeliveryRepository deliveryRepository;

    @Transactional(readOnly = true)
    public UserResponse getUserDetails(String usernameOrEmailOrMobile) {
        User user = userRepository.findByEmail(usernameOrEmailOrMobile)
                .orElseGet(() -> userRepository.findByMobile(usernameOrEmailOrMobile)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        UserResponse response = mapToUserResponse(user);
        response.setMessage("User details retrieved successfully");
        return response;
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        UserResponse response = mapToUserResponse(user);
        response.setMessage("User details retrieved successfully");
        return response;
    }

    @Transactional
    public UserResponse updateProfileImage(String usernameOrEmailOrMobile, String photoURL) {
        User user = userRepository.findByEmail(usernameOrEmailOrMobile)
                .orElseGet(() -> userRepository.findByMobile(usernameOrEmailOrMobile)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        user.setPhotoURL(photoURL);
        userRepository.save(user);
        UserResponse response = mapToUserResponse(user);
        response.setMessage("Profile image updated successfully");
        return response;
    }

    @Transactional
    public UserResponse updateUser(UserUpdateRequest request) {
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (request.getUsername() != null && !request.getUsername().isBlank()) {
            String newUsername = request.getUsername().trim();
            if (!newUsername.equals(user.getUsername())) {
                if (userRepository.existsByUsername(newUsername)) {
                    throw new IllegalArgumentException("Username is already taken");
                }
                user.setUsername(newUsername);
            }
        }

        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            String newEmail = request.getEmail().trim();
            if (!ValidationUtils.isValidEmail(newEmail)) {
                throw new IllegalArgumentException("Invalid email format");
            }
            if (!newEmail.equals(user.getEmail())) {
                if (userRepository.existsByEmail(newEmail)) {
                    throw new IllegalArgumentException("Email is already taken");
                }
                user.setEmail(newEmail);
                user.setEmailVerifiedStatus("pending");
            }
        }

        if (request.getMobile() != null && !request.getMobile().isBlank()) {
            String newMobile = request.getMobile().trim();
            if (!ValidationUtils.isValidMobile(newMobile)) {
                throw new IllegalArgumentException("Invalid mobile format");
            }
            if (!newMobile.equals(user.getMobile())) {
                if (userRepository.existsByMobile(newMobile)) {
                    throw new IllegalArgumentException("Mobile number is already registered");
                }
                user.setMobile(newMobile);
                user.setMobileVerifiedStatus("pending");
            }
        }

        if (request.getDisplayName() != null) {
            user.setDisplayName(request.getDisplayName());
        }

        if (request.getPhotoURL() != null) {
            user.setPhotoURL(request.getPhotoURL());
        }

        if (request.getBaseLocation() != null) {
            user.setBaseLocation(request.getBaseLocation());
        }

        userRepository.save(user);
        UserResponse response = mapToUserResponse(user);
        response.setMessage("User details updated successfully");
        return response;
    }

    @Transactional(readOnly = true)
    public List<String> getUserRoles(String usernameOrEmailOrMobile) {
        User user = userRepository.findByEmail(usernameOrEmailOrMobile)
                .orElseGet(() -> userRepository.findByMobile(usernameOrEmailOrMobile)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));
        return user.getRoles().stream().map(Role::getName).collect(Collectors.toList());
    }

    @Transactional
    public UserResponse addSenderRole(String usernameOrEmailOrMobile) {
        User user = userRepository.findByEmail(usernameOrEmailOrMobile)
                .orElseGet(() -> userRepository.findByMobile(usernameOrEmailOrMobile)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        Role senderRole = roleRepository.findByName("SENDER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("SENDER").build()));

        if (user.getUserRoles() == null) {
            user.setUserRoles(new HashSet<>());
        }
        boolean hasSender = user.getUserRoles().stream().anyMatch(ur -> "SENDER".equals(ur.getRole().getName()));
        if (!hasSender) {
            user.getUserRoles().add(com.rodie.parcel.entity.UserRole.builder()
                .user(user)
                .role(senderRole)
                .status("APPROVED")
                .approvedAt(java.time.LocalDateTime.now())
                .build());
        }
        user.setRoleId(senderRole.getId() != null ? senderRole.getId() : 1L);
        userRepository.save(user);

        UserResponse response = mapToUserResponse(user);
        response.setMessage("Sender role registered successfully");
        return response;
    }

    @Transactional
    public UserResponse addTravelerRole(String usernameOrEmailOrMobile) {
        User user = userRepository.findByEmail(usernameOrEmailOrMobile)
                .orElseGet(() -> userRepository.findByMobile(usernameOrEmailOrMobile)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        Role travelerRole = roleRepository.findByName("TRAVELER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("TRAVELER").build()));

        if (user.getUserRoles() == null) {
            user.setUserRoles(new HashSet<>());
        }
        boolean hasTraveler = user.getUserRoles().stream().anyMatch(ur -> "TRAVELER".equals(ur.getRole().getName()));
        if (!hasTraveler) {
            user.getUserRoles().add(com.rodie.parcel.entity.UserRole.builder()
                .user(user)
                .role(travelerRole)
                .status("APPROVED")
                .approvedAt(java.time.LocalDateTime.now())
                .build());
        }
        user.setRoleId(travelerRole.getId() != null ? travelerRole.getId() : 2L);
        userRepository.save(user);

        UserResponse response = mapToUserResponse(user);
        response.setMessage("Traveler role registered successfully");
        return response;
    }

    @Transactional
    public UserResponse removeTravelerRole(String usernameOrEmailOrMobile) {
        User user = userRepository.findByEmail(usernameOrEmailOrMobile)
                .orElseGet(() -> userRepository.findByMobile(usernameOrEmailOrMobile)
                .orElseThrow(() -> new IllegalArgumentException("User not found")));

        if (user.getUserRoles() != null) {
            user.getUserRoles().removeIf(ur -> "TRAVELER".equals(ur.getRole().getName()));
            if (Long.valueOf(2L).equals(user.getRoleId())) {
                Long fallbackRoleId = user.getUserRoles().stream()
                        .filter(ur -> ur.getRole() != null)
                        .map(ur -> ur.getRole().getId())
                        .findFirst()
                        .orElse(null);
                user.setRoleId(fallbackRoleId);
            }
            userRepository.save(user);
        }

        UserResponse response = mapToUserResponse(user);
        response.setMessage("Traveler role removed successfully");
        return response;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getUserProfile(String userIdStr) {
        String numericId = userIdStr.startsWith("USR") ? userIdStr.substring(3) : userIdStr;
        Long userId;
        try {
            userId = Long.parseLong(numericId);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid user ID format");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        // Fetch actual completed deliveries count
        int completedCount = deliveryRepository.findByTraveler(user).stream()
                .filter(d -> "COMPLETED".equals(d.getStatus()))
                .collect(Collectors.toList()).size();

        // Fetch actual routes count
        List<Route> routes = routeRepository.findByTraveler(user);
        int routesCount = routes.size();

        // Fetch latest active route description if any
        String currentRouteDesc = "No active route";
        List<Route> activeRoutes = routes.stream()
                .filter(r -> "ACTIVE".equals(r.getStatus()))
                .collect(Collectors.toList());
        if (!activeRoutes.isEmpty()) {
            Route latest = activeRoutes.get(0);
            currentRouteDesc = latest.getFromRegion() + " ➔ " + latest.getToRegion() + " (" + latest.getTravelDate().toString() + ")";
        }

        // Fetch reviews
        List<UserProfileResponse.ReviewDetail> reviews = reviewRepository.findByReviewedUserId(userId).stream()
                .map(r -> UserProfileResponse.ReviewDetail.builder()
                        .reviewerName(r.getReviewer().getDisplayName())
                        .rating(r.getRating())
                        .comment(r.getComment())
                        .createdAt(r.getCreatedAt().toString())
                        .build())
                .collect(Collectors.toList());

        // Calculate average rating
        double ratingAvg = 0.0;
        if (!reviews.isEmpty()) {
            double total = reviews.stream().mapToDouble(UserProfileResponse.ReviewDetail::getRating).sum();
            ratingAvg = Math.round((total / reviews.size()) * 100.0) / 100.0;
        }

        return UserProfileResponse.builder()
                .userId(userIdStr.startsWith("USR") ? userIdStr : "USR" + userIdStr)
                .name(user.getDisplayName() != null ? user.getDisplayName() : user.getUsername())
                .profileImage(user.getPhotoURL() != null ? user.getPhotoURL() : "https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?w=150")
                .rating(ratingAvg)
                .completedDeliveries(completedCount)
                .totalRoutes(routesCount)
                .currentRoute(currentRouteDesc)
                .reviews(reviews)
                .build();
    }

    private UserResponse mapToUserResponse(User user) {
        Long resolvedRoleId = user.getRoleId();
        if (resolvedRoleId == null && user.getUserRoles() != null && !user.getUserRoles().isEmpty()) {
            resolvedRoleId = user.getUserRoles().stream()
                    .filter(ur -> ur.getRole() != null)
                    .map(ur -> ur.getRole().getId())
                    .findFirst()
                    .orElse(null);
        }
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .email(user.getEmail())
                .displayName(user.getDisplayName())
                .mobile(user.getMobile())
                .photoURL(user.getPhotoURL())
                .baseLocation(user.getBaseLocation())
                .roleId(resolvedRoleId)
                .authProvider(user.getAuthProvider())
                .googleConnected(user.getGoogleId() != null && !user.getGoogleId().isBlank())
                .emailVerifiedStatus(user.getEmailVerifiedStatus())
                .mobileVerifiedStatus(user.getMobileVerifiedStatus())
                .travelerVerified(Boolean.TRUE.equals(user.getTravelerVerified()))
                .travelerVerificationStatus(user.getTravelerVerificationStatus())
                .roles(user.getRoles() != null ? user.getRoles().stream().map(Role::getName).collect(Collectors.toList()) : Collections.emptyList())
                .build();
    }
}
