package com.rodie.parcel.dto;

import lombok.Data;

@Data
public class TravelerDocumentRequest {
    private String documentType;
    private String documentNumber;
    private String documentUrl;
}
