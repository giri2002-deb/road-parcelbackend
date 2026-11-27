package com.rodie.parcel.dto;

import lombok.*;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminUserResponse {
    private Long id;
    private String username;
    private String email;
    private String mobile;
    private List<String> roles;
    private Map<String, String> verification;
    private Boolean travelerVerified;
    private String travelerVerificationStatus;
    private Boolean isActive;
}
