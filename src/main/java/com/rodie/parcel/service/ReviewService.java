package com.rodie.parcel.service;

import com.rodie.parcel.dto.ReviewRequest;
import com.rodie.parcel.dto.ReviewResponse;
import com.rodie.parcel.dto.TravelerRatingSummaryResponse;
import com.rodie.parcel.entity.Delivery;
import com.rodie.parcel.entity.Parcel;
import com.rodie.parcel.entity.Review;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.DeliveryRepository;
import com.rodie.parcel.repo.ParcelRepository;
import com.rodie.parcel.repo.ReviewRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final ParcelRepository parcelRepository;
    private final DeliveryRepository deliveryRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Transactional
    public ReviewResponse rateTravelerForParcel(String parcelId, ReviewRequest request, String username) {
        if (parcelId == null || parcelId.isBlank()) {
            throw new IllegalArgumentException("Parcel ID is required");
        }
        if (request == null || request.getRating() == null) {
            throw new IllegalArgumentException("Rating is required");
        }
        if (request.getRating() < 1 || request.getRating() > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }

        User sender = resolveUser(username);
        Parcel parcel = resolveParcel(parcelId);

        if (!parcel.getSender().getId().equals(sender.getId())) {
            throw new AccessDeniedException("Only the parcel sender can rate the traveler for this parcel");
        }

        Delivery delivery = deliveryRepository.findByParcelParcelId(parcel.getParcelId())
                .orElseThrow(() -> new IllegalArgumentException("No traveler delivery found for this parcel"));

        if (!"COMPLETED".equalsIgnoreCase(delivery.getStatus()) && !"COMPLETED".equalsIgnoreCase(parcel.getStatus())) {
            throw new IllegalArgumentException("You can rate the traveler only after the parcel delivery is completed");
        }

        if (reviewRepository.existsByParcelParcelIdAndReviewerId(parcel.getParcelId(), sender.getId())) {
            throw new IllegalArgumentException("You have already rated the traveler for this parcel");
        }

        User traveler = delivery.getTraveler();
        String trimmedComment = request.getComment() != null ? request.getComment().trim() : null;

        Review review = Review.builder()
                .parcel(parcel)
                .reviewer(sender)
                .reviewedUser(traveler)
                .rating(request.getRating())
                .comment(trimmedComment)
                .build();

        reviewRepository.save(review);

        notificationService.sendNotification(
                traveler.getId(),
                "New Traveler Rating Received",
                sender.getDisplayName() + " rated you " + request.getRating() + "/5 stars for parcel " + parcel.getParcelId(),
                "TRAVELER_RATED"
        );

        return mapToResponse(review, delivery.getDeliveryId());
    }

    @Transactional(readOnly = true)
    public ReviewResponse getParcelRating(String parcelId, String username) {
        Parcel parcel = resolveParcel(parcelId);
        Optional<Delivery> deliveryOpt = deliveryRepository.findByParcelParcelId(parcel.getParcelId());

        if (username != null && !username.isBlank()) {
            User caller = resolveUser(username);
            boolean isSender = parcel.getSender() != null && parcel.getSender().getId().equals(caller.getId());
            boolean isTraveler = deliveryOpt.isPresent()
                    && deliveryOpt.get().getTraveler() != null
                    && deliveryOpt.get().getTraveler().getId().equals(caller.getId());
            boolean isAdmin = caller.getRoleId() != null && (caller.getRoleId() == 3L || caller.getRoleId() == 4L);
            if (!isSender && !isTraveler && !isAdmin) {
                throw new AccessDeniedException("You are not authorized to view this parcel's rating");
            }
        }

        Optional<Review> reviewOpt = reviewRepository.findByParcelParcelId(parcel.getParcelId());
        if (reviewOpt.isPresent()) {
            String deliveryId = deliveryOpt.map(Delivery::getDeliveryId).orElse(null);
            return mapToResponse(reviewOpt.get(), deliveryId);
        }

        User traveler = deliveryOpt.map(Delivery::getTraveler).orElse(null);
        Double avg = traveler != null ? getAverageRating(traveler.getId()) : 0.0;
        int totalReviews = traveler != null ? getReviewCount(traveler.getId()) : 0;

        return ReviewResponse.builder()
                .parcelId(parcel.getParcelId())
                .deliveryId(deliveryOpt.map(Delivery::getDeliveryId).orElse(null))
                .travelerId(traveler != null ? traveler.getId() : null)
                .travelerName(traveler != null ? traveler.getDisplayName() : null)
                .travelerPhoto(traveler != null ? traveler.getPhotoURL() : null)
                .travelerAverageRating(avg)
                .totalReviews(totalReviews)
                .rated(false)
                .build();
    }

    @Transactional(readOnly = true)
    public TravelerRatingSummaryResponse getTravelerRatings(String travelerIdStr) {
        Long travelerId = parseUserId(travelerIdStr);
        User traveler = userRepository.findById(travelerId)
                .orElseThrow(() -> new IllegalArgumentException("Traveler not found"));

        List<Review> reviews = reviewRepository.findByReviewedUserIdOrderByCreatedAtDesc(travelerId);
        double avg = calculateAverage(reviews);

        Map<Integer, Long> breakdown = new LinkedHashMap<>();
        for (int stars = 5; stars >= 1; stars--) {
            final int s = stars;
            breakdown.put(s, reviews.stream().filter(r -> r.getRating() != null && r.getRating() == s).count());
        }

        int completedDeliveries = (int) deliveryRepository.findByTraveler(traveler).stream()
                .filter(d -> "COMPLETED".equalsIgnoreCase(d.getStatus()))
                .count();

        List<ReviewResponse> reviewResponses = reviews.stream()
                .map(r -> mapToResponse(r, null))
                .collect(Collectors.toList());

        return TravelerRatingSummaryResponse.builder()
                .travelerId(traveler.getId())
                .travelerName(traveler.getDisplayName() != null ? traveler.getDisplayName() : traveler.getUsername())
                .travelerPhoto(traveler.getPhotoURL())
                .travelerVerified(Boolean.TRUE.equals(traveler.getTravelerVerified())
                        || "APPROVED".equalsIgnoreCase(traveler.getTravelerVerificationStatus()))
                .averageRating(avg)
                .totalReviews(reviews.size())
                .completedDeliveries(completedDeliveries)
                .ratingBreakdown(breakdown)
                .reviews(reviewResponses)
                .build();
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> getMyReviews(String username) {
        User user = resolveUser(username);
        if (Long.valueOf(2L).equals(user.getRoleId())) {
            return reviewRepository.findByReviewedUserIdOrderByCreatedAtDesc(user.getId()).stream()
                    .map(r -> mapToResponse(r, null))
                    .collect(Collectors.toList());
        }
        return reviewRepository.findByReviewerIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(r -> mapToResponse(r, null))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> getReviewsGiven(String username) {
        User user = resolveUser(username);
        return reviewRepository.findByReviewerIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(r -> mapToResponse(r, null))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> getReviewsReceived(String username) {
        User user = resolveUser(username);
        return reviewRepository.findByReviewedUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(r -> mapToResponse(r, null))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public double getAverageRating(Long userId) {
        if (userId == null) {
            return 0.0;
        }
        return calculateAverage(reviewRepository.findByReviewedUserId(userId));
    }

    @Transactional(readOnly = true)
    public int getReviewCount(Long userId) {
        if (userId == null) {
            return 0;
        }
        return reviewRepository.findByReviewedUserId(userId).size();
    }

    private double calculateAverage(List<Review> reviews) {
        if (reviews == null || reviews.isEmpty()) {
            return 0.0;
        }
        double sum = reviews.stream()
                .filter(r -> r.getRating() != null)
                .mapToDouble(Review::getRating)
                .sum();
        return BigDecimal.valueOf(sum / reviews.size())
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private ReviewResponse mapToResponse(Review review, String deliveryId) {
        User traveler = review.getReviewedUser();
        List<Review> travelerReviews = traveler != null
                ? reviewRepository.findByReviewedUserId(traveler.getId())
                : List.of();

        return ReviewResponse.builder()
                .id(review.getId())
                .parcelId(review.getParcel() != null ? review.getParcel().getParcelId() : null)
                .deliveryId(deliveryId)
                .reviewerId(review.getReviewer() != null ? review.getReviewer().getId() : null)
                .reviewerName(review.getReviewer() != null ? review.getReviewer().getDisplayName() : null)
                .travelerId(traveler != null ? traveler.getId() : null)
                .travelerName(traveler != null ? traveler.getDisplayName() : null)
                .travelerPhoto(traveler != null ? traveler.getPhotoURL() : null)
                .rating(review.getRating())
                .comment(review.getComment())
                .travelerAverageRating(calculateAverage(travelerReviews))
                .totalReviews(travelerReviews.size())
                .rated(true)
                .createdAt(review.getCreatedAt() != null ? review.getCreatedAt().toString() : null)
                .build();
    }

    private User resolveUser(String username) {
        return userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                        .orElseThrow(() -> new IllegalArgumentException("User not found")));
    }

    private Parcel resolveParcel(String parcelId) {
        try {
            Long numericId = Long.parseLong(parcelId);
            Optional<Parcel> byNumeric = parcelRepository.findById(numericId);
            if (byNumeric.isPresent()) {
                return byNumeric.get();
            }
        } catch (NumberFormatException ignored) {
        }
        return parcelRepository.findByParcelId(parcelId)
                .orElseThrow(() -> new IllegalArgumentException("Parcel not found: " + parcelId));
    }

    private Long parseUserId(String userIdStr) {
        String clean = userIdStr.startsWith("USR") ? userIdStr.substring(3) : userIdStr;
        try {
            return Long.parseLong(clean);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid traveler ID format: " + userIdStr);
        }
    }
}
