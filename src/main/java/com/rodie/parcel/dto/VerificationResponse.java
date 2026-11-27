package com.rodie.parcel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationResponse {
    private Long id;
    private String verificationCode;
    private Long userId;
    private String userName;
    private String userEmail;
    private String userMobile;
    private String userPhotoUrl;
    private String fullName;
    private String phone;
    private String governmentIdType;
    private String governmentIdNumber;
    private String governmentIdUrl;
    private String selfieUrl;
    private String vehicleType;
    private String vehicleNumber;
    private String drivingLicenseNumber;
    private String drivingLicenseUrl;
    private String address;
    private String notes;
    private String status;
    private Boolean canAccessParcels;
    private String rejectionReason;
    private String adminRemarks;
    private Long approvedBy;
    private String submittedAt;
    private String approvedAt;
    private String rejectedAt;
    private List<DocumentSummary> documents;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class DocumentSummary {
        private Long id;
        private String documentType;
        private String documentNumber;
        private String documentUrl;
        private String verificationStatus;
        private String rejectionReason;
        private String uploadedAt;
        private String verifiedAt;
    }
}
