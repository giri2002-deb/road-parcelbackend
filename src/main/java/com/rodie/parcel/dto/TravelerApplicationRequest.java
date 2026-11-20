package com.rodie.parcel.dto;

import lombok.Data;
import java.util.List;

@Data
public class TravelerApplicationRequest {
    private List<TravelerDocumentRequest> documents;
}
