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
public class TravelerVerificationRequest {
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
    private List<TravelerDocumentRequest> documents;
}
