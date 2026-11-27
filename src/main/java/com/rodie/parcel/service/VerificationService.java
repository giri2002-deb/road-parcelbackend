package com.rodie.parcel.service;

import com.rodie.parcel.dto.TravelerDocumentRequest;
import com.rodie.parcel.dto.TravelerVerificationRequest;
import com.rodie.parcel.dto.VerificationResponse;
import com.rodie.parcel.entity.TravelerApplication;
import com.rodie.parcel.entity.TravelerDocument;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.TravelerApplicationRepository;
import com.rodie.parcel.repo.TravelerDocumentRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VerificationService {

    private final TravelerApplicationRepository applicationRepository;
    private final TravelerDocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final Random random = new Random();

    @Transactional
    public VerificationResponse submitVerification(String username, TravelerVerificationRequest request) {
        User user = resolveUser(username);

        boolean hasGovernmentId = hasText(request.getGovernmentIdType())
                && (hasText(request.getGovernmentIdNumber()) || hasText(request.getGovernmentIdUrl()));
        boolean hasDocuments = request.getDocuments() != null && !request.getDocuments().isEmpty();

        if (!hasGovernmentId && !hasText(request.getGovernmentIdUrl()) && !hasDocuments) {
            throw new IllegalArgumentException(
                    "Please provide government ID details or at least one verification document.");
        }

        Optional<TravelerApplication> existingOpt = applicationRepository.findByUserId(user.getId());
        if (existingOpt.isPresent()) {
            String currentStatus = existingOpt.get().getStatus();
            if ("PENDING".equalsIgnoreCase(currentStatus) || "UNDER_REVIEW".equalsIgnoreCase(currentStatus)) {
                throw new IllegalArgumentException("Your verification request is already pending admin review.");
            }
            if ("APPROVED".equalsIgnoreCase(currentStatus)) {
                throw new IllegalArgumentException("Your traveler verification is already approved.");
            }
        }

        TravelerApplication application = existingOpt.orElseGet(TravelerApplication::new);
        if (!hasText(application.getVerificationCode())) {
            application.setVerificationCode(generateVerificationCode());
        }

        application.setUser(user);
        application.setStatus("PENDING");
        application.setSubmittedAt(LocalDateTime.now());
        application.setApprovedAt(null);
        application.setRejectedAt(null);
        application.setApprovedBy(null);
        application.setRejectionReason(null);
        application.setAdminRemarks(null);

        application.setFullName(hasText(request.getFullName()) ? request.getFullName().trim() : user.getDisplayName());
        application.setPhone(hasText(request.getPhone()) ? request.getPhone().trim() : user.getMobile());
        application.setGovernmentIdType(trimOrNull(request.getGovernmentIdType()));
        application.setGovernmentIdNumber(trimOrNull(request.getGovernmentIdNumber()));
        application.setGovernmentIdUrl(trimOrNull(request.getGovernmentIdUrl()));
        application.setSelfieUrl(trimOrNull(request.getSelfieUrl()));
        application.setVehicleType(trimOrNull(request.getVehicleType()));
        application.setVehicleNumber(trimOrNull(request.getVehicleNumber()));
        application.setDrivingLicenseNumber(trimOrNull(request.getDrivingLicenseNumber()));
        application.setDrivingLicenseUrl(trimOrNull(request.getDrivingLicenseUrl()));
        application.setAddress(trimOrNull(request.getAddress()));
        application.setNotes(trimOrNull(request.getNotes()));

        applicationRepository.save(application);

        if (hasDocuments) {
            for (TravelerDocumentRequest docReq : request.getDocuments()) {
                if (docReq == null || !hasText(docReq.getDocumentUrl())) {
                    continue;
                }
                TravelerDocument doc = TravelerDocument.builder()
                        .user(user)
                        .documentType(hasText(docReq.getDocumentType()) ? docReq.getDocumentType().trim() : "ID_PROOF")
                        .documentNumber(trimOrNull(docReq.getDocumentNumber()))
                        .documentUrl(docReq.getDocumentUrl().trim())
                        .verificationStatus("PENDING")
                        .build();
                documentRepository.save(doc);
            }
        }

        if (hasText(request.getGovernmentIdUrl()) && !containsUrl(request.getDocuments(), request.getGovernmentIdUrl())) {
            documentRepository.save(TravelerDocument.builder()
                    .user(user)
                    .documentType(hasText(request.getGovernmentIdType())
                            ? request.getGovernmentIdType().trim()
                            : "GOVERNMENT_ID")
                    .documentNumber(trimOrNull(request.getGovernmentIdNumber()))
                    .documentUrl(request.getGovernmentIdUrl().trim())
                    .verificationStatus("PENDING")
                    .build());
        }

        if (hasText(request.getDrivingLicenseUrl()) && !containsUrl(request.getDocuments(), request.getDrivingLicenseUrl())) {
            documentRepository.save(TravelerDocument.builder()
                    .user(user)
                    .documentType("DRIVING_LICENSE")
                    .documentNumber(trimOrNull(request.getDrivingLicenseNumber()))
                    .documentUrl(request.getDrivingLicenseUrl().trim())
                    .verificationStatus("PENDING")
                    .build());
        }

        user.setTravelerVerified(false);
        user.setTravelerVerificationStatus("PENDING");
        userRepository.save(user);

        notificationService.sendNotification(
                user.getId(),
                "Verification Submitted",
                "Your traveler verification (" + application.getVerificationCode() + ") has been submitted and is awaiting admin approval.",
                "VERIFICATION_SUBMITTED"
        );

        return mapToResponse(application);
    }

    @Transactional(readOnly = true)
    public VerificationResponse getMyVerification(String username) {
        User user = resolveUser(username);
        Optional<TravelerApplication> appOpt = applicationRepository.findByUserId(user.getId());
        if (appOpt.isEmpty()) {
            boolean approved = Boolean.TRUE.equals(user.getTravelerVerified())
                    || "APPROVED".equalsIgnoreCase(user.getTravelerVerificationStatus());
            return VerificationResponse.builder()
                    .userId(user.getId())
                    .userName(user.getDisplayName() != null ? user.getDisplayName() : user.getUsername())
                    .userEmail(user.getEmail())
                    .userMobile(user.getMobile())
                    .userPhotoUrl(user.getPhotoURL())
                    .fullName(user.getDisplayName())
                    .phone(user.getMobile())
                    .status(approved ? "APPROVED" : (hasText(user.getTravelerVerificationStatus())
                            ? user.getTravelerVerificationStatus()
                            : "NOT_SUBMITTED"))
                    .canAccessParcels(approved)
                    .documents(Collections.emptyList())
                    .build();
        }
        return mapToResponse(appOpt.get());
    }

    @Transactional(readOnly = true)
    public boolean isTravelerVerified(User user) {
        if (user == null) {
            return false;
        }
        if (isAdminUser(user)) {
            return true;
        }
        if (Boolean.TRUE.equals(user.getTravelerVerified())
                || "APPROVED".equalsIgnoreCase(user.getTravelerVerificationStatus())) {
            return true;
        }
        return applicationRepository.findByUserId(user.getId())
                .map(app -> "APPROVED".equalsIgnoreCase(app.getStatus()))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public void assertTravelerVerified(String username) {
        if (!hasText(username)) {
            throw new AccessDeniedException("Authentication required to access parcels.");
        }
        User user = resolveUser(username);
        if (isTravelerVerified(user)) {
            return;
        }

        Optional<TravelerApplication> appOpt = applicationRepository.findByUserId(user.getId());
        String status = appOpt.map(TravelerApplication::getStatus)
                .orElse(hasText(user.getTravelerVerificationStatus())
                        ? user.getTravelerVerificationStatus()
                        : "NOT_SUBMITTED");

        if ("PENDING".equalsIgnoreCase(status) || "UNDER_REVIEW".equalsIgnoreCase(status)) {
            throw new AccessDeniedException(
                    "Your traveler verification is pending admin approval. You can access parcels after admin approval.");
        }
        if ("REJECTED".equalsIgnoreCase(status)) {
            String reason = appOpt.map(TravelerApplication::getRejectionReason).orElse(null);
            String suffix = hasText(reason) ? ": " + reason : "";
            throw new AccessDeniedException(
                    "Your traveler verification was rejected" + suffix + ". Please resubmit verification for admin approval.");
        }
        throw new AccessDeniedException(
                "Traveler verification required. Please submit your verification and wait for admin approval before accessing parcels.");
    }

    @Transactional(readOnly = true)
    public VerificationResponse mapToResponse(TravelerApplication app) {
        User user = app.getUser();
        List<TravelerDocument> docs = user != null
                ? documentRepository.findByUserId(user.getId())
                : Collections.emptyList();

        List<VerificationResponse.DocumentSummary> docSummaries = docs.stream()
                .map(doc -> VerificationResponse.DocumentSummary.builder()
                        .id(doc.getId())
                        .documentType(doc.getDocumentType())
                        .documentNumber(doc.getDocumentNumber())
                        .documentUrl(doc.getDocumentUrl())
                        .verificationStatus(doc.getVerificationStatus())
                        .rejectionReason(doc.getRejectionReason())
                        .uploadedAt(doc.getUploadedAt() != null ? doc.getUploadedAt().toString() : null)
                        .verifiedAt(doc.getVerifiedAt() != null ? doc.getVerifiedAt().toString() : null)
                        .build())
                .collect(Collectors.toList());

        boolean canAccess = "APPROVED".equalsIgnoreCase(app.getStatus())
                || (user != null && Boolean.TRUE.equals(user.getTravelerVerified()));

        return VerificationResponse.builder()
                .id(app.getId())
                .verificationCode(app.getVerificationCode())
                .userId(user != null ? user.getId() : null)
                .userName(user != null ? (user.getDisplayName() != null ? user.getDisplayName() : user.getUsername()) : null)
                .userEmail(user != null ? user.getEmail() : null)
                .userMobile(user != null ? user.getMobile() : null)
                .userPhotoUrl(user != null ? user.getPhotoURL() : null)
                .fullName(app.getFullName())
                .phone(app.getPhone())
                .governmentIdType(app.getGovernmentIdType())
                .governmentIdNumber(app.getGovernmentIdNumber())
                .governmentIdUrl(app.getGovernmentIdUrl())
                .selfieUrl(app.getSelfieUrl())
                .vehicleType(app.getVehicleType())
                .vehicleNumber(app.getVehicleNumber())
                .drivingLicenseNumber(app.getDrivingLicenseNumber())
                .drivingLicenseUrl(app.getDrivingLicenseUrl())
                .address(app.getAddress())
                .notes(app.getNotes())
                .status(app.getStatus())
                .canAccessParcels(canAccess)
                .rejectionReason(app.getRejectionReason())
                .adminRemarks(app.getAdminRemarks())
                .approvedBy(app.getApprovedBy())
                .submittedAt(app.getSubmittedAt() != null ? app.getSubmittedAt().toString() : null)
                .approvedAt(app.getApprovedAt() != null ? app.getApprovedAt().toString() : null)
                .rejectedAt(app.getRejectedAt() != null ? app.getRejectedAt().toString() : null)
                .documents(docSummaries)
                .build();
    }

    private User resolveUser(String username) {
        return userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                        .orElseThrow(() -> new IllegalArgumentException("User not found: " + username)));
    }

    private boolean isAdminUser(User user) {
        if (user.getRoleId() != null && (user.getRoleId() == 3L || user.getRoleId() == 4L)) {
            return true;
        }
        return user.getRoles().stream()
                .anyMatch(r -> "ADMIN".equalsIgnoreCase(r.getName()) || "SUPER_ADMIN".equalsIgnoreCase(r.getName()));
    }

    private String generateVerificationCode() {
        String datePart = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String code = "VER" + datePart + String.format("%04d", random.nextInt(10000));
        while (applicationRepository.findByVerificationCode(code).isPresent()) {
            code = "VER" + datePart + String.format("%04d", random.nextInt(10000));
        }
        return code;
    }

    private boolean containsUrl(List<TravelerDocumentRequest> documents, String url) {
        if (documents == null || !hasText(url)) {
            return false;
        }
        String trimmed = url.trim();
        return documents.stream()
                .anyMatch(d -> d != null && hasText(d.getDocumentUrl()) && trimmed.equals(d.getDocumentUrl().trim()));
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String trimOrNull(String value) {
        return hasText(value) ? value.trim() : null;
    }
}
